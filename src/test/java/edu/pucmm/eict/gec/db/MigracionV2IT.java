package edu.pucmm.eict.gec.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import edu.pucmm.eict.gec.support.AbstractIntegrationTest;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * R-16: la migración V2 se aplica sobre una base que ya tenía la V1 con datos (como la BD de pruebas del usuario).
 * Se usa una base aparte en el MySQL compartido: primero Flyway hasta la V1, se cargan datos y luego se migra.
 */
class MigracionV2IT extends AbstractIntegrationTest {

    private static final String BD = "gec_migracion_v2";

    private static Flyway flyway(String target) {
        return Flyway.configure().dataSource(jdbcUrlDe(BD), "root", claveRoot())
                .locations("classpath:db/migration").target(target).load();
    }

    @Test
    @DisplayName("R-16: V2 aplica sobre una BD con datos de la V1; las unidades existentes quedan con entrada NULL")
    void v2SobreDatosDeLaV1() throws SQLException {
        try (Connection root = conexionRoot(); Statement st = root.createStatement()) {
            st.execute("DROP DATABASE IF EXISTS " + BD);
            st.execute("CREATE DATABASE " + BD + " CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
        }

        var v1 = flyway("1").migrate();
        assertThat(v1.migrationsExecuted).isEqualTo(1);
        try (Connection c = DriverManager.getConnection(jdbcUrlDe(BD), "root", claveRoot()); Statement st = c.createStatement()) {
            assertThat(existeColumna(c)).as("la V1 no tiene la columna").isFalse();
            String aud = "'sistema','sistema','2026-03-01 09:00:00','2026-03-01 09:00:00'";
            st.execute("INSERT INTO categoria_equipo (nombre, creado_por, modificado_por, fecha_creacion, fecha_modificacion) "
                    + "VALUES ('Computadoras', " + aud + ")");
            st.execute("INSERT INTO equipo (nombre, categoria_id, requiere_serial, creado_por, modificado_por, fecha_creacion, "
                    + "fecha_modificacion) VALUES ('Laptop', 1, TRUE, " + aud + ")");
            st.execute("INSERT INTO equipo_serial (equipo_id, serial, creado_por, modificado_por, fecha_creacion, fecha_modificacion) "
                    + "VALUES (1, 'OLD-1', " + aud + "), (1, 'OLD-2', " + aud + ")");
            st.execute("INSERT INTO movimiento (tipo, equipo_id, cantidad, fecha, creado_por, modificado_por, fecha_creacion, "
                    + "fecha_modificacion) VALUES ('ENTRADA', 1, 2, '2026-03-01 09:00:00', " + aud + ")");
        }

        var v2 = flyway("latest").migrate();

        assertThat(v2.migrationsExecuted).isEqualTo(1);
        assertThat(v2.success).isTrue();
        try (Connection c = DriverManager.getConnection(jdbcUrlDe(BD), "root", claveRoot()); Statement st = c.createStatement()) {
            assertThat(existeColumna(c)).isTrue();
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*), SUM(movimiento_entrada_id IS NULL) FROM equipo_serial")) {
                rs.next();
                assertThat(rs.getInt(1)).isEqualTo(2);
                assertThat(rs.getInt(2)).as("las unidades anteriores quedan con NULL").isEqualTo(2);
            }
            // Las nuevas unidades sí pueden apuntar a un movimiento; a uno inexistente, no (FK).
            st.execute("UPDATE equipo_serial SET movimiento_entrada_id = 1 WHERE serial = 'OLD-1'");
            assertThatThrownBy(() -> st.execute("UPDATE equipo_serial SET movimiento_entrada_id = 999 WHERE serial = 'OLD-2'"))
                    .isInstanceOf(SQLException.class);
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = '"
                    + BD + "' AND table_name = 'equipo_serial' AND index_name = 'idx_equipo_serial_movimiento_entrada'")) {
                rs.next();
                assertThat(rs.getInt(1)).as("índice de la FK").isEqualTo(1);
            }
        }
        assertThat(flyway("latest").migrate().migrationsExecuted).as("idempotente").isZero();
        try (Connection root = conexionRoot(); Statement st = root.createStatement()) {
            st.execute("DROP DATABASE " + BD);
        }
    }

    private static boolean existeColumna(Connection c) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = '" + BD
                     + "' AND table_name = 'equipo_serial' AND column_name = 'movimiento_entrada_id'")) {
            rs.next();
            return rs.getInt(1) == 1;
        }
    }
}
