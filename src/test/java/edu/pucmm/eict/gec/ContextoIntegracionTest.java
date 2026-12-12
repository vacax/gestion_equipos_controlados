package edu.pucmm.eict.gec;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import edu.pucmm.eict.gec.support.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** El contexto arranca, Flyway aplica V1 y {@code ddl-auto=validate} pasa (si no, el contexto no levanta). */
class ContextoIntegracionTest extends AbstractIntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayAplicaV1() {
        List<String> versiones = jdbc.queryForList(
                "select version from flyway_schema_history where success = 1 order by installed_rank", String.class);
        assertThat(versiones).contains("1");
    }

    @Test
    void creaTodasLasTablasDelModelo() {
        List<String> tablas = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = database()", String.class);
        assertThat(tablas).contains("categoria_equipo", "equipo", "equipo_serial", "movimiento",
                "prestamo", "prestamo_detalle", "usuario", "usuario_rol");
    }

    @Test
    void tablasUsanInnoDbYCollationSinDistinguirMayusculas() {
        List<String> motores = jdbc.queryForList(
                "select distinct engine from information_schema.tables where table_schema = database() "
                        + "and table_name <> 'flyway_schema_history'", String.class);
        assertThat(motores).containsExactly("InnoDB");
        List<String> collations = jdbc.queryForList(
                "select distinct table_collation from information_schema.tables where table_schema = database() "
                        + "and table_name <> 'flyway_schema_history'", String.class);
        assertThat(collations).containsExactly("utf8mb4_0900_ai_ci");
    }
}
