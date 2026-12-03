package br.com.auralab.vendas;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.auralab.PostgresTest;
import br.com.auralab.TempoVendaTeste;
import br.com.auralab.vendas.api.dto.*;
import br.com.auralab.vendas.service.*;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TempoVendaTeste.class)
class AnaliseVendasApiTest extends PostgresTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired TempoVendaTeste.Relogio relogio;
  @Autowired VendaService vendas;
  @Autowired CicloPedidoService ciclo;

  @BeforeEach void tempo() { relogio.reiniciar(); }

  private void adicionar(long produto, int quantidade) throws Exception {
    mvc.perform(post("/api/v1/clientes/1/carrinho/itens")
        .contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(Map.of("produtoId", produto, "quantidade", quantidade))))
        .andExpect(status().isCreated());
  }

  private long comprar(long... produtos) throws Exception {
    return finalizarCompra(null, produtos);
  }

  /** Compra com resultado forçado da operadora simulada (APROVADO, REPROVADO ou FALHA). */
  private long comprarComOperadora(long produto, String resultado) throws Exception {
    return finalizarCompra(resultado, produto);
  }

  private long finalizarCompra(String resultadoOperadora, long... produtos) throws Exception {
    for (long id : produtos) adicionar(id, 1);
    long cartao = jdbc.queryForObject("insert into cartao(cliente_id,bandeira_id,titular,ultimos_quatro,preferencial,ativo) "
        + "values(1,1,'MARINA COSTA','1111',false,true) returning id", Long.class);
    if (resultadoOperadora != null)
      jdbc.update("insert into resultado_operadora_cartao(cartao_id,resultado) values (?,?)",
          cartao, resultadoOperadora);
    var resumo = mvc.perform(post("/api/v1/clientes/1/carrinho/resumo")
        .contentType(MediaType.APPLICATION_JSON).content("{\"enderecoId\":1}"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    var total = json.readTree(resumo).path("total").decimalValue();
    long pedido = vendas.finalizar(1L, new CheckoutInput(1L, null, false, null, List.of(),
        List.of(new ParcelaCartaoInput(cartao, null, false, total)))).id();
    ciclo.validar(pedido);
    return pedido;
  }

  private void entregar(long pedido) throws Exception {
    mvc.perform(post("/api/v1/admin/pedidos/" + pedido + "/despacho")
        .contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isOk());
    mvc.perform(post("/api/v1/admin/pedidos/" + pedido + "/entrega")
        .contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isOk());
  }

  private JsonNode consultar(String inicio, String fim, String... categorias) throws Exception {
    var requisicao = get("/api/v1/admin/analise-vendas")
        .header("X-Demo-Perfil", "ADMIN_DEMO").param("inicio", inicio).param("fim", fim)
        .param("categorias", categorias);
    return json.readTree(mvc.perform(requisicao).andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString());
  }

  @Test void RF0055_RNF0043_RN0073_valorMensalMesVazioEMudancaDePeriodo() throws Exception {
    jdbc.update("delete from produto_categoria where produto_id=1");
    jdbc.update("insert into produto_categoria values(1,'FACE')");
    long outubro = comprar(1);
    BigDecimal total = jdbc.queryForObject("select total from pedido where id=?", BigDecimal.class, outubro);
    // RN0074: APROVADA já integra o histórico.
    var aprovada = consultar("2026-09-01", "2026-11-30", "FACE");
    assertThat(aprovada.path("meses").toString()).isEqualTo("[\"2026-09\",\"2026-10\",\"2026-11\"]");
    assertThat(aprovada.path("series").get(0).path("valores").get(1).decimalValue()).isEqualByComparingTo(total);
    entregar(outubro);
    var entregue = consultar("2026-09-01", "2026-11-30", "FACE");
    assertThat(entregue.path("series").get(0).path("valores").get(1).decimalValue()).isEqualByComparingTo(total);
    // RN0073: meses sem venda valem R$ 0,00 e mantêm a linha contínua.
    assertThat(entregue.path("series").get(0).path("valores").get(0).decimalValue()).isZero();
    assertThat(entregue.path("series").get(0).path("valores").get(2).decimalValue()).isZero();
    relogio.avancar(Duration.ofDays(31));
    long novembro = comprar(1);
    entregar(novembro);
    assertThat(consultar("2026-10-01", "2026-10-31", "FACE").path("series").get(0).path("valores").size()).isEqualTo(1);
    assertThat(consultar("2026-11-01", "2026-11-30", "FACE").path("series").get(0).path("valores").get(0).decimalValue()).isPositive();
  }

  /** RN0074: somente estados atuais APROVADA, EM_TRANSPORTE e ENTREGUE entram. */
  @Test void RN0074_apenasEstadosAtuaisDoDrsEntramNoCalculo() throws Exception {
    jdbc.update("delete from produto_categoria where produto_id=1");
    jdbc.update("insert into produto_categoria values(1,'FACE')");
    long pedido = comprar(1);
    BigDecimal total = jdbc.queryForObject("select total from pedido where id=?", BigDecimal.class, pedido);
    assertThat(statusAtual(pedido)).isEqualTo("APROVADA");
    assertThat(valorDeOutubro("FACE")).as("APROVADA").isEqualByComparingTo(total);
    mvc.perform(post("/api/v1/admin/pedidos/" + pedido + "/despacho")
        .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
    assertThat(statusAtual(pedido)).isEqualTo("EM_TRANSPORTE");
    assertThat(valorDeOutubro("FACE")).as("EM_TRANSPORTE").isEqualByComparingTo(total);
    mvc.perform(post("/api/v1/admin/pedidos/" + pedido + "/entrega")
        .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
    assertThat(statusAtual(pedido)).isEqualTo("ENTREGUE");
    assertThat(valorDeOutubro("FACE")).as("ENTREGUE").isEqualByComparingTo(total);
    // Troca integral fica fora do gráfico, mesmo com evidência histórica de entrega.
    for (String depoisDaEntrega : List.of("EM_TROCA", "TROCA_AUTORIZADA", "TROCADO")) {
      jdbc.update("update pedido set status=? where id=?", depoisDaEntrega, pedido);
      assertThat(valorDeOutubro("FACE")).as(depoisDaEntrega).isZero();
    }
    // Estados que nunca chegaram a ENTREGUE continuam fora do cálculo.
    long naoEntregue = comprar(1);
    for (String fora : List.of("EM_PROCESSAMENTO", "REPROVADA")) {
      jdbc.update("update pedido set status=? where id=?", fora, naoEntregue);
      assertThat(valorDeOutubro("FACE")).as(fora).isZero();
    }
  }

  /** RN0074 pelo fluxo real: reprovação da operadora não entra no gráfico. */
  @Test void RN0074_compraReprovadaPelaOperadoraNaoEContabilizada() throws Exception {
    jdbc.update("delete from produto_categoria where produto_id=1");
    jdbc.update("insert into produto_categoria values(1,'FACE')");
    long reprovado = comprarComOperadora(1, "REPROVADO");
    assertThat(statusAtual(reprovado)).isEqualTo("REPROVADA");
    assertThat(valorDeOutubro("FACE")).isZero();
    long aprovado = comprar(1);
    assertThat(valorDeOutubro("FACE")).isPositive();
  }

  private String statusAtual(long pedido) {
    return jdbc.queryForObject("select status from pedido where id=?", String.class, pedido);
  }

  private BigDecimal valorDeOutubro(String categoria) throws Exception {
    return consultar("2026-10-01", "2026-10-31", categoria)
        .path("series").get(0).path("valores").get(0).decimalValue();
  }

  @Test void RF0055_rateioMultiplasCategoriasIncluiFreteECentavos() throws Exception {
    jdbc.update("delete from produto_categoria where produto_id in (1,2)");
    jdbc.update("insert into produto_categoria values(1,'FACE'),(1,'MAQUIAGEM'),(2,'SKINCARE')");
    long pedido = comprar(1, 2);
    entregar(pedido);
    var resultado = consultar("2026-10-01", "2026-10-31", "FACE", "MAQUIAGEM", "SKINCARE");
    var soma = BigDecimal.ZERO;
    for (var serie : resultado.path("series")) soma = soma.add(serie.path("valores").get(0).decimalValue());
    var total = jdbc.queryForObject("select total from pedido where id=?", BigDecimal.class, pedido);
    assertThat(soma).isEqualByComparingTo(total);
    assertThat(resultado.path("series").size()).isEqualTo(3);
    assertThat(total).isEqualByComparingTo("238.80");
    assertThat(resultado.path("series").get(0).path("valores").get(0).decimalValue()).isEqualByComparingTo("48.84");
    assertThat(resultado.path("series").get(1).path("valores").get(0).decimalValue()).isEqualByComparingTo("48.84");
    assertThat(resultado.path("series").get(2).path("valores").get(0).decimalValue()).isEqualByComparingTo("141.12");
    // A categoria atual reclassifica o histórico sem alterar o total do pedido.
    jdbc.update("delete from produto_categoria where produto_id=2");
    jdbc.update("insert into produto_categoria values(2,'OLHOS')");
    assertThat(consultar("2026-10-01", "2026-10-31", "SKINCARE")
        .path("series").get(0).path("valores").get(0).decimalValue()).isZero();
  }

  @Test void RN0072_periodoDeveCobrirDeUmAVinteEQuatroMeses() throws Exception {
    assertThat(consultar("2024-02-01", "2024-02-29", "FACE").path("meses").size()).isEqualTo(1);
    // RN0072: até 24 meses civis; dias extremos podem ser parciais.
    assertThat(consultar("2026-10-01", "2026-10-31", "FACE").path("meses").size()).isEqualTo(1);
    assertThat(consultar("2026-01-01", "2027-12-31", "FACE").path("meses").size()).isEqualTo(24);
    for (String[] excedente : List.of(new String[] {"2026-01-01", "2028-01-31"},
        new String[] {"2026-01-31", "2028-12-01"}))
      mvc.perform(get("/api/v1/admin/analise-vendas").header("X-Demo-Perfil", "ADMIN_DEMO")
          .param("inicio", excedente[0]).param("fim", excedente[1]).param("categorias", "FACE"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.codigo").value("PERIODO_INVALIDO"))
          .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("24 meses")));
  }

  @Test void RF0056_datasExatasIncluemUltimoDiaEExcluemVizinhos() throws Exception {
    jdbc.update("delete from produto_categoria where produto_id=1");
    jdbc.update("insert into produto_categoria values(1,'FACE')");
    long antes = comprar(1), primeiro = comprar(1), ultimo = comprar(1), depois = comprar(1);
    jdbc.update("update pedido set criado_em='2025-11-09 23:59:59-03' where id=?", antes);
    jdbc.update("update pedido set criado_em='2025-11-10 00:00:00-03' where id=?", primeiro);
    jdbc.update("update pedido set criado_em='2026-03-15 23:59:59-03' where id=?", ultimo);
    jdbc.update("update pedido set criado_em='2026-03-16 00:00:00-03' where id=?", depois);
    var resultado = consultar("2025-11-10", "2026-03-15", "FACE");
    var valores = resultado.path("series").get(0).path("valores");
    assertThat(valores.size()).isEqualTo(5);
    assertThat(valores.get(0).decimalValue()).isEqualByComparingTo("106.90");
    assertThat(valores.get(4).decimalValue()).isEqualByComparingTo("106.90");
    assertThat(valores.get(1).decimalValue()).isZero();
    assertThat(consultar("2026-03-15", "2026-03-15", "FACE").path("meses").size()).isEqualTo(1);
  }

  @Test void RF0055_datasCategoriasEPerfilInvalidos() throws Exception {
    mvc.perform(get("/api/v1/admin/analise-vendas").header("X-Demo-Perfil", "CLIENTE_DEMO")
        .param("inicio", "2026-10-01").param("fim", "2026-10-31").param("categorias", "FACE"))
        .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
    mvc.perform(get("/api/v1/admin/analise-vendas").param("inicio", "2026-10-01")
        .param("fim", "2026-10-31").param("categorias", "FACE"))
        .andExpect(status().isForbidden());
    for (String[] params : List.of(new String[]{"2026-11-01", "2026-10-01", "FACE"},
        new String[]{"2026-10-01", "2026-10-31", "INEXISTENTE"}))
      mvc.perform(get("/api/v1/admin/analise-vendas").header("X-Demo-Perfil", "ADMIN_DEMO")
          .param("inicio", params[0]).param("fim", params[1]).param("categorias", params[2]))
          .andExpect(status().isBadRequest());
    mvc.perform(get("/api/v1/admin/analise-vendas").header("X-Demo-Perfil", "ADMIN_DEMO")
        .param("inicio", "2026-10-01").param("fim", "2026-10-31")
        .param("categorias", "FACE", "FACE")).andExpect(status().isBadRequest());
  }
}
