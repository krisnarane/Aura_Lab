package br.com.auralab.e2e;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.auralab.PostgresTest;
import br.com.auralab.e2e.pages.InteracaoNavegador;
import br.com.auralab.TempoVendaTeste;
import br.com.auralab.vendas.api.dto.*;
import br.com.auralab.vendas.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;
import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.*;
import org.openqa.selenium.support.ui.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(TempoVendaTeste.class)
class AnaliseVendasIT extends PostgresTest {
  @LocalServerPort int port;
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired VendaService vendas;
  @Autowired CicloPedidoService ciclo;
  @Autowired TempoVendaTeste.Relogio relogio;
  WebDriver driver;
  @org.junit.jupiter.api.io.TempDir java.nio.file.Path downloads;

  @AfterEach void fechar() { if (driver != null) driver.quit(); }

  private long comprar(long produto) throws Exception {
    return comprar(produto, null);
  }

  /** {@code resultadoOperadora} nulo usa o padrão APROVADO da operadora simulada. */
  private long comprar(long produto, String resultadoOperadora) throws Exception {
    mvc.perform(post("/api/v1/clientes/1/carrinho/itens").contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(Map.of("produtoId", produto, "quantidade", 1))))
        .andExpect(status().isCreated());
    long cartao = jdbc.queryForObject("insert into cartao(cliente_id,bandeira_id,titular,ultimos_quatro,preferencial,ativo) "
        + "values(1,1,'MARINA COSTA','1111',false,true) returning id", Long.class);
    if (resultadoOperadora != null)
      jdbc.update("insert into resultado_operadora_cartao(cartao_id,resultado) values (?,?)",
          cartao, resultadoOperadora);
    var resumo = json.readTree(mvc.perform(post("/api/v1/clientes/1/carrinho/resumo")
        .contentType(MediaType.APPLICATION_JSON).content("{\"enderecoId\":1}"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    long pedido = vendas.finalizar(1L, new CheckoutInput(1L, null, false, null, List.of(),
        List.of(new ParcelaCartaoInput(cartao, null, false, resumo.path("total").decimalValue())))).id();
    ciclo.validar(pedido);
    return pedido;
  }

  private void entregar(long pedido) throws Exception {
    mvc.perform(post("/api/v1/admin/pedidos/" + pedido + "/despacho").contentType(MediaType.APPLICATION_JSON)
        .content("{}")).andExpect(status().isOk());
    mvc.perform(post("/api/v1/admin/pedidos/" + pedido + "/entrega").contentType(MediaType.APPLICATION_JSON)
        .content("{}")).andExpect(status().isOk());
  }

  private WebElement esperar(String seletor) {
    return new WebDriverWait(driver, Duration.ofSeconds(15))
        .until(d -> d.findElement(By.cssSelector(seletor)));
  }

  private String moeda(long pedido) {
    BigDecimal total = jdbc.queryForObject("select total from pedido where id=?", BigDecimal.class, pedido);
    return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))
        .format(total).replaceAll("[\\s\\u00a0]", "");
  }

  private void consultar(String inicio, String fim, String... categorias) {
    var form = esperar("#analise-form");
    var comeco = form.findElement(By.name("inicio"));
    var termino = form.findElement(By.name("fim"));
    ((JavascriptExecutor) driver).executeScript("arguments[0].value=arguments[2];arguments[1].value=arguments[3]", comeco, termino, inicio, fim);
    // Caixas de seleção das categorias controladas explicitamente para a demonstração.
    ((JavascriptExecutor) driver).executeScript(
        "for(const c of arguments[0].querySelectorAll('input[name=\"categorias\"]'))c.checked=arguments[1].includes(c.value)",
        form, Arrays.asList(categorias));
    var anterior = driver.findElements(By.cssSelector("[data-testid='tabela-vendas']"));
    InteracaoNavegador.clicar(driver, form.findElement(By.cssSelector("button[type=submit]")));
    if (!anterior.isEmpty()) new WebDriverWait(driver, Duration.ofSeconds(15))
        .until(ExpectedConditions.stalenessOf(anterior.get(0)));
    esperar("[data-testid='tabela-vendas']");
  }

  @Test void RF0055_RNF0043_roteiroSeteCenariosDoGrafico() throws Exception {
    relogio.reiniciar();
    jdbc.update("delete from produto_categoria where produto_id in (1,2)");
    jdbc.update("insert into produto_categoria values(1,'FACE'),(2,'SKINCARE')");
    long outubro = comprar(1);
    entregar(outubro);
    relogio.avancar(Duration.ofDays(31));
    // RN0074: a compra reprovada pela operadora não é contabilizada no gráfico.
    comprar(2, "REPROVADO");
    var options = new ChromeOptions();
    if (Boolean.parseBoolean(System.getProperty("selenium.headless", "true"))) options.addArguments("--headless=new");
    options.addArguments("--window-size=1440,1200", "--lang=pt-BR");
    options.setExperimentalOption("prefs", Map.of("download.default_directory", downloads.toAbsolutePath().toString(), "download.prompt_for_download", false));
    driver = new ChromeDriver(options);
    driver.get("http://localhost:" + port + "/admin/dashboard");
    consultar("2026-10-01", "2026-11-30", "FACE");
    assertThat(esperar("[data-testid='grafico-vendas']").getAttribute("role")).isEqualTo("img");
    assertThat(esperar("[data-testid='ponto-FACE-2026-10']").getAttribute("aria-label")).contains("10/2026", "R$");
    assertThat(esperar("[data-testid='valor-FACE-2026-10']").getText().replaceAll("[\\s\\u00a0]", ""))
        .isEqualTo(moeda(outubro));
    consultar("2026-10-01", "2026-11-30", "FACE", "SKINCARE");
    assertThat(esperar("[data-testid='serie-SKINCARE']")).isNotNull();
    assertThat(esperar("[data-testid='valor-SKINCARE-2026-11']").getText()).contains("0,00");
    // RNF0043: uma linha por categoria selecionada. RNF0045: legenda com nome e cor, embaixo.
    assertThat(driver.findElements(By.cssSelector("[data-testid='serie-FACE'] polyline"))).isNotEmpty();
    assertThat(driver.findElements(By.cssSelector("[data-testid='serie-SKINCARE'] polyline"))).isNotEmpty();
    String corFace = esperar("[data-testid='serie-FACE'] polyline").getCssValue("stroke");
    String corSkin = esperar("[data-testid='serie-SKINCARE'] polyline").getCssValue("stroke");
    assertThat(corFace).isNotEqualTo(corSkin);
    assertThat(corFace).isEqualTo(esperar("[data-testid='ponto-FACE-2026-10']").getCssValue("fill"));
    assertThat(((JavascriptExecutor)driver).executeScript("return getComputedStyle(arguments[0]).stroke === getComputedStyle(arguments[1]).backgroundColor", esperar("[data-testid='serie-FACE'] polyline"), esperar("[data-testid='legenda-vendas'] span span"))).isEqualTo(true);
    assertThat(esperar("[data-testid='exportar-csv']").isEnabled()).isTrue();
    InteracaoNavegador.clicar(driver, esperar("[data-testid='exportar-csv']"));
    var arquivo = downloads.resolve("vendas-2026-10-01-2026-11-30.csv");
    new WebDriverWait(driver, Duration.ofSeconds(15)).until(d -> java.nio.file.Files.exists(arquivo));
    String csv = java.nio.file.Files.readString(arquivo);
    assertThat(csv).startsWith("\uFEFF").contains("\"11/2026\";\"SKINCARE\";\"Skincare\";0,00");
    String valorTabela = esperar("[data-testid='valor-FACE-2026-10']").getText().replace("R$", "").replace(".", "").replaceAll("[\\s\\u00a0]", "");
    assertThat(csv).contains("\"10/2026\";\"FACE\";\"Face\";" + valorTabela);
    java.nio.file.Files.createDirectories(java.nio.file.Path.of("target/screenshots"));
    java.nio.file.Files.write(java.nio.file.Path.of("target/screenshots/dashboard-drs.png"), ((TakesScreenshot)driver).getScreenshotAs(OutputType.BYTES));
    ((JavascriptExecutor) driver).executeScript("arguments[0].dispatchEvent(new Event('input',{bubbles:true}))", esperar("[name='inicio']"));
    assertThat(esperar("[data-testid='exportar-csv']").isEnabled()).isFalse();
    consultar("2026-10-01", "2026-11-30", "SKINCARE");
    assertThat(esperar("[data-testid='serie-SKINCARE'] polyline").getCssValue("stroke")).isEqualTo(corSkin);
    consultar("2026-10-01", "2026-11-30", "FACE", "SKINCARE");
    var legenda = esperar("[data-testid='legenda-vendas']");
    assertThat(legenda.getText()).contains("Face", "Skincare");
    assertThat(legenda.getLocation().getY())
        .as("RNF0045: legenda abaixo do gráfico")
        .isGreaterThan(esperar("[data-testid='grafico-vendas']").getLocation().getY());
    // RN0074: APROVADA já entra no gráfico.
    long novembro = comprar(2);
    consultar("2026-10-01", "2026-11-30", "FACE", "SKINCARE");
    assertThat(esperar("[data-testid='valor-SKINCARE-2026-11']").getText()).doesNotContain("0,00");
    // Após a entrega, mantém a contabilização.
    entregar(novembro);
    consultar("2026-10-01", "2026-11-30", "FACE", "SKINCARE");
    assertThat(esperar("[data-testid='valor-SKINCARE-2026-11']").getText().replaceAll("[\\s\\u00a0]", ""))
        .isEqualTo(moeda(novembro));
    // RF0056: filtro preserva dias parciais, inclusive o último dia.
    consultar("2026-10-02", "2026-10-30", "FACE");
    assertThat(driver.findElement(By.name("inicio")).getAttribute("value")).isEqualTo("2026-10-02");
    assertThat(driver.findElement(By.name("fim")).getAttribute("value")).isEqualTo("2026-10-30");
    consultar("2026-10-01", "2026-10-31", "FACE", "SKINCARE");
    assertThat(driver.findElements(By.cssSelector("[data-testid='valor-SKINCARE-2026-11']"))).isEmpty();
    InteracaoNavegador.clicar(driver, driver.findElement(By.cssSelector("[data-perfil='CLIENTE_DEMO']")));
    assertThat(esperar("[data-testid='acesso-negado']").getText()).contains("Acesso negado");
    assertThat(driver.findElements(By.cssSelector("[data-testid='grafico-vendas']"))).isEmpty();
    InteracaoNavegador.clicar(driver, driver.findElement(By.cssSelector("[data-perfil='ADMIN_DEMO']")));
    esperar("[data-testid='grafico-vendas']");
  }
}
