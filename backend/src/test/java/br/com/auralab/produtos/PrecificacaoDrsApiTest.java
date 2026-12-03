package br.com.auralab.produtos;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import br.com.auralab.PostgresTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest @AutoConfigureMockMvc
class PrecificacaoDrsApiTest extends PostgresTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  private void entrada(int custo, int preco) throws Exception {
    mvc.perform(post("/api/v1/produtos/1/entradas-estoque").contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(Map.of("quantidade", 1, "valorCusto", custo, "dataEntrada", "2026-12-01"))))
        .andExpect(status().isCreated()).andExpect(jsonPath("$.precoCalculado").value(preco));
  }

  private Map<String,Object> dados(int preco, boolean autorizar, Integer minimo) {
    var d = new HashMap<String,Object>();
    d.put("nome", "Creme revisado"); d.put("marca", "Aura"); d.put("descricao", "Descrição");
    d.put("imagemUrl", "https://example.com/creme.png"); d.put("categorias", List.of("FACE"));
    d.put("grupoPrecificacao", "PADRAO"); d.put("preco", preco); d.put("estoque", 25); d.put("visivel", true);
    d.put("autorizarAbaixoMargem", autorizar); d.put("minimoConfirmado", minimo);
    return d;
  }

  @Test void RN0051_maiorCustoPermaneceAposEntradaMenorEEstoqueZero() throws Exception {
    jdbc.update("insert into grupo_precificacao values ('TESTE20','Teste 20',20) on conflict (codigo) do nothing");
    jdbc.update("update produto set grupo_precificacao_codigo='TESTE20' where id=1");
    entrada(100,120);
    jdbc.update("update produto set estoque=0 where id=1");
    entrada(80,120);
    assertThat(jdbc.queryForObject("select valor_custo from produto where id=1", BigDecimal.class)).isEqualByComparingTo("100");
    assertThat(jdbc.queryForList("select valor_custo from entrada_estoque order by id", BigDecimal.class))
        .containsExactly(new BigDecimal("100.00"), new BigDecimal("80.00"));
    entrada(110,132);
  }

  @Test void RN0014_RNF0012_autorizacaoExplicitaRevalidaMinimoEAudita() throws Exception {
    entrada(100,150);
    var corpo = dados(120,false,null);
    mvc.perform(patch("/api/v1/produtos/1").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo)))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("PRECO_ABAIXO_MARGEM"))
        .andExpect(jsonPath("$.campos.precoMinimo").value("150.00"));
    assertThat(jdbc.queryForObject("select count(*) from auditoria_produto where operacao='EDITAR_PRODUTO'", Integer.class)).isZero();
    // Uma entrada concorrente aumenta a base entre a primeira tentativa e a confirmação.
    entrada(120,180);
    corpo = dados(120,true,150);
    mvc.perform(patch("/api/v1/produtos/1").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo)))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.precoMinimo").value("180.00"));
    corpo = dados(120,true,180);
    mvc.perform(patch("/api/v1/produtos/1").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo)))
        .andExpect(status().isOk()).andExpect(jsonPath("$.preco").value(120));
    assertThat(jdbc.queryForObject("select dados_novos->>'autorizacaoAbaixoMargem' from auditoria_produto where operacao='EDITAR_PRODUTO'", String.class)).isEqualTo("true");
    assertThat(jdbc.queryForObject("select ator from auditoria_produto where operacao='EDITAR_PRODUTO'", String.class)).isEqualTo("ADMIN_DEMO");
    // Edição descritiva preserva exceção, sem exigir outra autorização.
    mvc.perform(patch("/api/v1/produtos/1").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(dados(120,false,null))))
        .andExpect(status().isOk());
    entrada(80,180);
  }

  @Test void RN0014_limiteGrupoESemCusto() throws Exception {
    mvc.perform(patch("/api/v1/produtos/1").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(dados(10,false,null))))
        .andExpect(status().isOk());
    entrada(100,150);
    for (int valor : List.of(160,150))
      mvc.perform(patch("/api/v1/produtos/1").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(dados(valor,false,null))))
          .andExpect(status().isOk());
    var corpo = dados(150,false,null); corpo.put("grupoPrecificacao", "PREMIUM");
    mvc.perform(patch("/api/v1/produtos/1").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo)))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.precoMinimo").value("180.00"));
  }
}
