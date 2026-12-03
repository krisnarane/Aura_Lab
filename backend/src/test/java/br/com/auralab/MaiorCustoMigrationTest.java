package br.com.auralab;

import static org.assertj.core.api.Assertions.*;
import java.sql.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;

class MaiorCustoMigrationTest {
  @Test void RN0051_RNF0012_reconciliaCustoPreservandoPrecosEHistoricos() throws Exception {
    try (var pg = new PostgreSQLContainer<>("postgres:17-alpine")) {
      pg.start();
      Flyway.configure().dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword()).target("17").load().migrate();
      try (var con = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword()); var st = con.createStatement()) {
        st.execute("update produto set valor_custo=80, preco=89.90 where id=1");
        st.execute("insert into entrada_estoque(produto_id,quantidade,valor_custo,data_entrada,preco_calculado,registrada_em) values (1,1,100,'2026-11-01',150,current_timestamp),(1,1,80,'2026-11-02',120,current_timestamp)");
        String pedidosAntes;
        try (var rs = st.executeQuery("select coalesce(jsonb_agg(to_jsonb(p) order by id)::text,'[]') from pedido p")) { rs.next(); pedidosAntes = rs.getString(1); }
        Flyway.configure().dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword()).load().migrate();
        try (var rs = st.executeQuery("select valor_custo, preco from produto where id=1")) {
          rs.next(); assertThat(rs.getBigDecimal(1)).isEqualByComparingTo("100"); assertThat(rs.getBigDecimal(2)).isEqualByComparingTo("89.90");
        }
        try (var rs = st.executeQuery("select valor_custo, preco_calculado from entrada_estoque where produto_id=1 order by id")) {
          rs.next(); assertThat(rs.getBigDecimal(1)).isEqualByComparingTo("100"); assertThat(rs.getBigDecimal(2)).isEqualByComparingTo("150");
          rs.next(); assertThat(rs.getBigDecimal(1)).isEqualByComparingTo("80"); assertThat(rs.getBigDecimal(2)).isEqualByComparingTo("120");
        }
        try (var rs = st.executeQuery("select dados_anteriores->>'valorCusto', dados_novos->>'valorCusto', ator from auditoria_produto where produto_id=1 and operacao='RECONCILIAR_MAIOR_CUSTO'")) {
          assertThat(rs.next()).isTrue(); assertThat(rs.getString(1)).isEqualTo("80.00"); assertThat(rs.getString(2)).isEqualTo("100.00"); assertThat(rs.getString(3)).isEqualTo("SISTEMA"); assertThat(rs.next()).isFalse();
        }
        try (var rs = st.executeQuery("select coalesce(jsonb_agg(to_jsonb(p) order by id)::text,'[]') from pedido p")) { rs.next(); assertThat(rs.getString(1)).isEqualTo(pedidosAntes); }
      }
    }
  }
}
