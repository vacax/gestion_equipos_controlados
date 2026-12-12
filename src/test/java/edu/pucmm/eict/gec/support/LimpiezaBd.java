package edu.pucmm.eict.gec.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Vacía las tablas de negocio (en orden de claves foráneas) y los usuarios, salvo el admin inicial de las pruebas.
 * Las pruebas de servicios no son transaccionales (las transacciones reales son parte de lo que se prueba),
 * así que limpian antes y después para no contaminar a las pruebas de repositorio.
 */
@Component
public class LimpiezaBd {

    private final JdbcTemplate jdbc;

    public LimpiezaBd(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void limpiar() {
        jdbc.execute("update equipo_serial set movimiento_entrada_id = null");
        jdbc.execute("delete from prestamo_detalle");
        jdbc.execute("delete from movimiento");
        jdbc.execute("delete from prestamo");
        jdbc.execute("delete from equipo_serial");
        jdbc.execute("delete from equipo");
        jdbc.execute("delete from categoria_equipo");
        jdbc.execute("delete from usuario where username <> 'admin-test'");
    }
}
