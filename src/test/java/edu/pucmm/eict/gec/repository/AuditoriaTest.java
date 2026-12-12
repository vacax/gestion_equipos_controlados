package edu.pucmm.eict.gec.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.support.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class AuditoriaTest extends AbstractIntegrationTest {

    @Autowired CategoriaEquipoRepository categorias;

    @Test
    @WithMockUser(username = "maria")
    void guardaCreadoPorYFechasDelClock() {
        CategoriaEquipo c = categorias.saveAndFlush(new CategoriaEquipo("Proyectores"));

        assertThat(c.getCreadoPor()).isEqualTo("maria");
        assertThat(c.getModificadoPor()).isEqualTo("maria");
        assertThat(c.getFechaCreacion()).isEqualTo(LocalDateTime.of(2026, 3, 10, 9, 30));
        assertThat(c.getFechaModificacion()).isEqualTo(LocalDateTime.of(2026, 3, 10, 9, 30));
    }

    @Test
    @WithMockUser(username = "maria")
    void alModificarActualizaModificadoYFechaPeroNoLaCreacion() {
        CategoriaEquipo c = categorias.saveAndFlush(new CategoriaEquipo("Sonido"));

        reloj.fijar(LocalDateTime.of(2026, 3, 12, 15, 0));
        c.setNombre("Sonido y video");
        c = categorias.saveAndFlush(c);

        assertThat(c.getCreadoPor()).isEqualTo("maria");
        assertThat(c.getFechaCreacion()).isEqualTo(LocalDateTime.of(2026, 3, 10, 9, 30));
        assertThat(c.getFechaModificacion()).isEqualTo(LocalDateTime.of(2026, 3, 12, 15, 0));
    }

    @Test
    void sinSesionElAuditorEsSistema() {
        CategoriaEquipo c = categorias.saveAndFlush(new CategoriaEquipo("Herramientas"));
        assertThat(c.getCreadoPor()).isEqualTo("sistema");
        assertThat(c.getModificadoPor()).isEqualTo("sistema");
    }
}
