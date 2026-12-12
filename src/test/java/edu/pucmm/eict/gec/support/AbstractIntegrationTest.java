package edu.pucmm.eict.gec.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Base de las pruebas de integración: un único contenedor MySQL 8.4 compartido por todas las clases
 * (se arranca una vez y lo apaga Ryuk al terminar la JVM) y un único contexto de Spring.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestClockConfig.class)
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4")
            .withDatabaseName("gec")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci");

    static {
        MYSQL.start();
    }

    /** Conexión como root al contenedor: para observar bloqueos (information_schema) en pruebas de concurrencia. */
    protected static java.sql.Connection conexionRoot() throws java.sql.SQLException {
        return java.sql.DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword());
    }

    /** URL JDBC del contenedor compartido apuntando a otra base de datos (para pruebas de migración). */
    protected static String jdbcUrlDe(String baseDeDatos) {
        return "jdbc:mysql://" + MYSQL.getHost() + ":" + MYSQL.getMappedPort(3306) + "/" + baseDeDatos
                + "?allowPublicKeyRetrieval=true&useSSL=false";
    }

    protected static String claveRoot() {
        return MYSQL.getPassword();
    }

    @Autowired
    protected MutableClock reloj;

    @BeforeEach
    void restablecerReloj() {
        reloj.fijar(TestClockConfig.INICIO);
    }
}
