package edu.pucmm.eict.gec.support;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

/** Base de las pruebas de integración de servicios: usuario ADMIN simulado y BD limpia antes y después. */
@WithMockUser(username = "tester", roles = "ADMIN")
public abstract class AbstractServicioTest extends AbstractIntegrationTest {

    @Autowired protected Datos datos;
    @Autowired private LimpiezaBd limpieza;

    @BeforeEach
    void limpiarAntes() {
        limpieza.limpiar();
    }

    @AfterEach
    void limpiarDespues() {
        limpieza.limpiar();
    }
}
