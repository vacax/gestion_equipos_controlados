package edu.pucmm.eict.gec.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.pucmm.eict.gec.support.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** R-57: solo el login, lo estático y /actuator/health son públicos. */
@AutoConfigureMockMvc
class AccesoWebTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;

    @Test
    void healthEsPublico() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void otrosEndpointsDeActuatorNoSeExponen() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().is3xxRedirection());
    }

    @Test
    void laRaizSinSesionRedirigeAlLogin() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void consolaDeBdYOtrasRutasNoSonPublicas() throws Exception {
        mvc.perform(get("/dbconsole")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/h2-console")).andExpect(status().is3xxRedirection());
    }

    @Test
    void rutaInexistenteSinSesionVaAlLogin() throws Exception {
        mvc.perform(get("/no-existe")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/usuarios")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void rutaInexistenteConSesionNoEsUn403VacioDeSpringSecurity() throws Exception {
        // Con MockMvc no existe el servlet de Vaadin: llegar al reenvío hacia él (ServletException) prueba que
        // Spring Security dejó pasar la petición; si no falla, el estado no puede ser 403 ni redirección.
        try {
            int estado = mvc.perform(get("/no-existe").with(user("alguien").roles("GESTIONAR_PRESTAMO")))
                    .andReturn().getResponse().getStatus();
            assertThat(estado).isNotEqualTo(403).isNotEqualTo(302);
        } catch (jakarta.servlet.ServletException e) {
            assertThat(e.getMessage()).contains("springServlet");
        }
    }
}
