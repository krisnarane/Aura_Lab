package br.com.auralab;

import static org.assertj.core.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class CargaEntregaTest extends PostgresTest {
  @org.springframework.beans.factory.annotation.Autowired
  br.com.auralab.vendas.service.AnaliseVendasService analise;
  private void carregar(int cliente) throws Exception {
    jdbc.execute("SET aura.entrega_cliente = '" + cliente + "';\n" + Files.readString(Path.of("../tools/entrega/carga.sql")));
  }
  @Test void RF0037_RF0055_cargaRepetidaPreservaCreditoEHistorico() throws Exception {
    carregar(0);
    assertThat(jdbc.queryForObject("select count(*) from cupom where origem='ENTREGA_FINAL_2026_CREDITO_INICIAL'", Integer.class)).isZero();
    carregar(1);
    carregar(1);
    var resultado = analise.consultar(java.time.LocalDate.parse("2025-11-10"), java.time.LocalDate.parse("2026-03-15"), java.util.List.of("FACE", "SKINCARE"));
    assertThat(resultado.series().get(0).valores()).extracting(java.math.BigDecimal::intValueExact).containsExactly(100,150,50,200,100);
    assertThat(resultado.series().get(1).valores()).extracting(java.math.BigDecimal::intValueExact).containsExactly(60,120,240,180,300);
    assertThat(jdbc.queryForObject("select count(*) from produto where marca='Aura Entrega'", Integer.class)).isEqualTo(5);
    assertThat(jdbc.queryForObject("select count(*) from pedido where entrega_apelido='CARGA_ENTREGA_FINAL_2026'", Integer.class)).isEqualTo(10);
    assertThat(jdbc.queryForObject("select count(*) from cupom where origem='ENTREGA_FINAL_2026_CREDITO_INICIAL'", Integer.class)).isEqualTo(1);
    jdbc.update("update cupom set situacao='UTILIZADO' where origem='ENTREGA_FINAL_2026_CREDITO_INICIAL'");
    jdbc.update("update produto set estoque=7 where marca='Aura Entrega'");
    carregar(1);
    assertThat(jdbc.queryForObject("select situacao from cupom where origem='ENTREGA_FINAL_2026_CREDITO_INICIAL'", String.class)).isEqualTo("UTILIZADO");
    assertThat(jdbc.queryForObject("select min(estoque) from produto where marca='Aura Entrega'", Integer.class)).isEqualTo(7);
  }
}
