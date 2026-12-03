package br.com.auralab.e2e;

import static org.assertj.core.api.Assertions.*;

import br.com.auralab.PostgresTest;
import br.com.auralab.e2e.pages.*;
import java.nio.file.*;
import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.*;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.time.Duration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ProdutosCrudIT extends PostgresTest {
  @LocalServerPort int port;
  WebDriver driver;
  ProdutosAdminPage page;

  @BeforeEach
  void navegador() {
    if (driver != null) {
      driver.get("http://localhost:" + port + "/admin/produtos");
      ((JavascriptExecutor) driver).executeScript("localStorage.clear();sessionStorage.clear();");
      driver.manage().deleteAllCookies();
      driver.get("about:blank");
      driver.manage().window().setSize(new Dimension(1440, 1200));
      return;
    }
    var options = new ChromeOptions();
    if (Boolean.parseBoolean(System.getProperty("selenium.headless", "true")))
      options.addArguments("--headless=new");
    options.addArguments("--window-size=1440,1200", "--lang=pt-BR");
    driver = new ChromeDriver(options);
    page = new ProdutosAdminPage(driver, "http://localhost:" + port);
  }

  @AfterEach
  void capturar(TestInfo info) throws Exception {
    if (driver != null)
      try {
        Files.createDirectories(Path.of("target/screenshots"));
        String nome =
            (info.getTestMethod().orElseThrow().getName() + "-" + info.getDisplayName())
                .replaceAll("[^a-zA-Z0-9_-]", "_");
        Files.write(
            Path.of("target/screenshots", nome + ".png"),
            ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES));
      } finally {
        // The next scenario reloads the page and resets storage and database.
      }
  }

  private void preencherMotivo(String descricaoCategoria, String justificativa) {
    var f = page.formulario("form-motivo");
    f.selecionar("categoria", descricaoCategoria);
    f.campo("justificativa", justificativa);
    f.enviar();
  }

  @AfterAll
  void encerrarNavegador() {
    if (driver != null) driver.quit();
  }

  @Test
  void RN0014_RNF0012_confirmacaoDeMargemCancelaInvalidaEAutoriza() {
    jdbc.update("update produto set valor_custo=100,preco=150 where id=1");
    page.abrir("?editar=1", "form-produto");
    page.formulario("form-produto").campo("preco", "120");
    page.clicar("[data-testid='salvar-produto']");
    page.esperar("confirmacao-margem");
    page.clicar("[data-testid='cancelar-margem']");
    assertThat(jdbc.queryForObject("select preco from produto where id=1", java.math.BigDecimal.class)).isEqualByComparingTo("150");
    page.clicar("[data-testid='salvar-produto']");
    page.esperar("confirmacao-margem");
    page.formulario("form-produto").campo("preco", "125");
    assertThat(driver.findElements(By.cssSelector("[data-testid='confirmacao-margem']"))).isEmpty();
    page.clicar("[data-testid='salvar-produto']");
    page.esperar("confirmacao-margem");
    page.clicar("[data-testid='autorizar-margem']");
    new WebDriverWait(driver, Duration.ofSeconds(15)).until(d -> !d.getCurrentUrl().contains("editar="));
    assertThat(jdbc.queryForObject("select preco from produto where id=1", java.math.BigDecimal.class)).isEqualByComparingTo("125");
    assertThat(jdbc.queryForObject("select dados_novos->>'autorizacaoAbaixoMargem' from auditoria_produto where operacao='EDITAR_PRODUTO'", String.class)).isEqualTo("true");
  }

  @Test
  @DisplayName("CT026 - Recusar justificativa vazia na inativação")
  void RF0012_RN0015_CT026_justificativaVaziaNaoInativa() {
    page.abrir("", "tabela-produtos");
    assertThat(page.linha(2)).contains("ATIVO", "VISÍVEL");
    var produtoAntes = jdbc.queryForMap("select * from produto where id=2");
    int auditoriasAntes =
        jdbc.queryForObject("select count(*) from auditoria_produto", Integer.class);

    page.clicar("[data-inativar-produto='2']");
    page.esperar("form-motivo");
    var formulario = page.formulario("form-motivo");
    formulario.selecionar("categoria", "Produto descontinuado sem previsão de reposição");
    formulario.campo("justificativa", "").enviar();
    formulario.erro();
    assertThat(driver.findElement(By.name("justificativa")).getDomAttribute("aria-invalid"))
        .isEqualTo("true");
    assertThat(page.texto()).containsIgnoringCase("justificativa");
    assertThat(jdbc.queryForMap("select * from produto where id=2")).isEqualTo(produtoAntes);
    assertThat(jdbc.queryForObject("select count(*) from auditoria_produto", Integer.class))
        .isEqualTo(auditoriasAntes);
    page.abrir("", "tabela-produtos");
    assertThat(page.linha(2)).contains("ATIVO", "VISÍVEL");
  }

  @Test
  void RF0012_RN0015_RNF0012_inativacaoRegistraMotivoEAuditoria() {
    page.abrir("", "tabela-produtos");
    assertThat(page.linha(2)).contains("PRD-000002").contains("ATIVO").contains("VISÍVEL");
    page.clicar("[data-inativar-produto='2']");
    page.esperar("form-motivo");
    preencherMotivo(
        "Produto descontinuado sem previsão de reposição", "Linha sai do catálogo este mês.");
    page.esperar("tabela-produtos");
    assertThat(page.linha(2)).contains("INATIVO").contains("OCULTO");
    assertThat(jdbc.queryForObject("select ativo from produto where id=2", Boolean.class))
        .isFalse();
    assertThat(jdbc.queryForObject("select visivel from produto where id=2", Boolean.class))
        .isFalse();
    assertThat(
            jdbc.queryForObject(
                "select count(*) from auditoria_produto where operacao='INATIVAR_PRODUTO'",
                Integer.class))
        .isEqualTo(1);
    String depois =
        jdbc.queryForObject(
            "select dados_novos::text from auditoria_produto where operacao='INATIVAR_PRODUTO'",
            String.class);
    assertThat(depois).contains("DESCONTINUADO", "Linha sai do catálogo");
  }

  @Test
  void RF0016_RN0017_RNF0012_ativacaoCancelarConfirmarRepetir() {
    page.abrir("", "tabela-produtos");
    assertThat(page.linha(3)).contains("INATIVO").contains("OCULTO");
    page.clicar("[data-ativar-produto='3']");
    page.esperar("form-motivo");
    page.clicar("[data-testid='cancelar-motivo']");
    page.esperar("tabela-produtos");
    assertThat(jdbc.queryForObject("select ativo from produto where id=3", Boolean.class))
        .isFalse();
    page.clicar("[data-ativar-produto='3']");
    page.esperar("form-motivo");
    preencherMotivo(
        "Produto retorna ao mercado após período indisponível",
        "Novo lote chegou ao centro de distribuição.");
    page.esperar("tabela-produtos");
    assertThat(page.linha(3)).contains("ATIVO").contains("OCULTO");
    assertThat(jdbc.queryForObject("select ativo from produto where id=3", Boolean.class)).isTrue();
    assertThat(jdbc.queryForObject("select visivel from produto where id=3", Boolean.class))
        .isFalse();
    assertThat(
            jdbc.queryForObject("select categoria_ativacao from produto where id=3", String.class))
        .isEqualTo("RETORNO_AO_MERCADO");
    page.abrir("?motivo=3&acao=ativar", "form-motivo");
    preencherMotivo("Produto retorna ao mercado após período indisponível", "Tentativa repetida.");
    page.aguardarTexto("já está ativo");
    assertThat(
            jdbc.queryForObject(
                "select count(*) from auditoria_produto where operacao='ATIVAR_PRODUTO'",
                Integer.class))
        .isEqualTo(1);
    String depois =
        jdbc.queryForObject(
            "select dados_novos::text from auditoria_produto where operacao='ATIVAR_PRODUTO'",
            String.class);
    assertThat(depois).contains("RETORNO_AO_MERCADO", "Novo lote chegou");
  }

  @Test
  void RN0017_justificativaObrigatoriaNaoAtiva() {
    page.abrir("?motivo=3&acao=ativar", "form-motivo");
    var f = page.formulario("form-motivo");
    f.selecionar("categoria", "Produto retorna ao mercado após período indisponível");
    f.enviar();
    f.erro();
    assertThat(jdbc.queryForObject("select ativo from produto where id=3", Boolean.class))
        .isFalse();
    assertThat(jdbc.queryForObject("select count(*) from auditoria_produto", Integer.class))
        .isZero();
  }

  @Test
  void RF0011_RNF0021_cadastroGeraCodigoEApareceNaLista() {
    page.abrir("?new=1", "form-produto");
    var f = page.formulario("form-produto");
    f.campo("nome", "Sabonete Líquido Lavanda")
        .campo("marca", "Aura Body")
        .campo("descricao", "Limpeza suave para o corpo.")
        .campo("imagemUrl", "https://example.com/sabonete.png")
        .marcarCaixa("categorias", "Limpeza Facial")
        .campo("preco", "39.9")
        .campo("estoque", "50");
    new org.openqa.selenium.support.ui.Select(driver.findElement(By.name("grupoPrecificacao")))
        .selectByValue("PADRAO");
    f.enviar();
    page.esperar("tabela-produtos");
    assertThat(page.texto()).contains("Sabonete Líquido Lavanda", "PRD-000004");
    assertThat(
            jdbc.queryForObject(
                "select codigo from produto where nome='Sabonete Líquido Lavanda'", String.class))
        .isEqualTo("PRD-000004");
  }

  @Test
  void RF0051_RF0052_RF0015_entradaEstoqueEConsultaPelaTela() {
    page.abrir("?entradas=1", "form-entrada");
    var f = page.formulario("form-entrada");
    f.campo("quantidade", "5").campo("valorCusto", "33.33")
        .campo("dataEntrada", "2026-10-12").enviar();
    page.esperar("historico-entradas");
    assertThat(jdbc.queryForObject("select estoque from produto where id=1", Integer.class)).isEqualTo(30);
    assertThat(jdbc.queryForObject("select preco from produto where id=1", java.math.BigDecimal.class))
        .isEqualByComparingTo("50.00");
    page.abrir("?grupoPrecificacao=PADRAO&precoMin=50&precoMax=50", "tabela-produtos");
    assertThat(page.linha(1)).contains("Creme Facial Vitamina C", "Padrão");
  }

  @Test
  void RF0014_RF0015_editarFiltrarEPersistirAposRecarga() {
    page.abrir("", "tabela-produtos");
    page.clicar("[data-editar-produto='1']");
    page.esperar("form-produto");
    var f = page.formulario("form-produto");
    f.campo("nome", "Creme Facial Renovado").campo("descricao", "Nova descrição do creme.")
        .marcarCaixa("categorias", "Face").enviar();
    page.abrir("?marca=Aura%20Derma&categoria=FACE", "tabela-produtos");
    assertThat(page.linha(1)).contains("Creme Facial Renovado", "Face");
    assertThat(jdbc.queryForObject("select descricao from produto where id=1", String.class))
        .isEqualTo("Nova descrição do creme.");
  }

  @Test
  void RF0014_catalogoEDetalheExibemDadosEditadosComArteAlternativa() {
    page.abrir("", "tabela-produtos");
    page.clicar("[data-editar-produto='1']");
    page.esperar("form-produto");
    var f = page.formulario("form-produto");
    f.campo("descricao", "Descrição publicada na loja.")
        .campo("imagemUrl", "https://example.invalid/imagem-quebrada.png")
        .marcarCaixa("categorias", "Face")
        .marcarCaixa("categorias", "Skincare")
        .enviar();
    driver.get("http://localhost:" + port + "/");
    var espera = new WebDriverWait(driver, Duration.ofSeconds(20));
    espera.until(d -> !d.findElements(By.cssSelector("[data-entrar-cliente='1'],[data-testid='produto-1']")).isEmpty());
    var selecao = driver.findElements(By.cssSelector("[data-entrar-cliente='1']"));
    if (!selecao.isEmpty()) InteracaoNavegador.clicar(driver, selecao.getFirst());
    espera.until(d -> !d.findElements(By.cssSelector("[data-testid='produto-1']")).isEmpty());
    assertThat(driver.findElement(By.cssSelector("[data-testid='produto-1']")).getText())
        .contains("Descrição publicada na loja.", "Face", "Skincare");
    espera.until(d -> Boolean.parseBoolean(d.findElement(By.cssSelector("[data-testid='produto-1'] img")).getDomProperty("hidden")));
    driver.get("http://localhost:" + port + "/produto/1");
    espera.until(d -> d.findElement(By.tagName("body")).getText().contains("Descrição publicada na loja."));
    assertThat(driver.findElement(By.tagName("body")).getText()).contains("Face", "Skincare");
    espera.until(d -> Boolean.parseBoolean(d.findElement(By.cssSelector(".detail-art img")).getDomProperty("hidden")));
    assertThat(driver.findElement(By.cssSelector(".detail-art .product-mark")).isDisplayed()).isTrue();
  }
}
