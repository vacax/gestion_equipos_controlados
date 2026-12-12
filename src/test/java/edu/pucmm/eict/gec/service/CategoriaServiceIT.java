package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import edu.pucmm.eict.gec.service.dto.CategoriaDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CategoriaServiceIT extends AbstractServicioTest {

    @Autowired CategoriaService servicio;

    @Test
    @DisplayName("R-01: crea y edita; el nombre se guarda con trim")
    void creaYEdita() {
        CategoriaDto creada = servicio.guardar(GuardarCategoriaCmd.nueva("  Laptops  "));
        assertThat(creada.nombre()).isEqualTo("Laptops");
        assertThat(creada.habilitado()).isTrue();

        CategoriaDto editada = servicio.guardar(new GuardarCategoriaCmd(creada.id(), "Portátiles", true));
        assertThat(editada.id()).isEqualTo(creada.id());
        assertThat(servicio.obtener(creada.id()).nombre()).isEqualTo("Portátiles");
        assertThat(servicio.listar()).hasSize(1);
    }

    @Test
    @DisplayName("R-01: nombre vacío o en blanco -> error")
    void nombreVacio() {
        assertThatThrownBy(() -> servicio.guardar(GuardarCategoriaCmd.nueva("   ")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("obligatorio");
        assertThat(servicio.listar()).isEmpty();
    }

    @Test
    @DisplayName("R-01: nombre duplicado sin distinguir mayúsculas ni espacios extremos -> error (alta y edición)")
    void nombreDuplicado() {
        servicio.guardar(GuardarCategoriaCmd.nueva("Cámaras"));
        CategoriaDto otra = servicio.guardar(GuardarCategoriaCmd.nueva("Redes"));

        assertThatThrownBy(() -> servicio.guardar(GuardarCategoriaCmd.nueva("  CÁMARAS ")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Ya existe");
        assertThatThrownBy(() -> servicio.guardar(new GuardarCategoriaCmd(otra.id(), "cámaras", true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Ya existe");
        // Editar conservando el propio nombre (solo cambia mayúsculas) es válido.
        assertThat(servicio.guardar(new GuardarCategoriaCmd(otra.id(), "REDES", true)).nombre()).isEqualTo("REDES");
        assertThat(servicio.listar()).hasSize(2);
        assertThat(servicio.nombreDisponible("redes", otra.id())).isTrue();
        assertThat(servicio.nombreDisponible("redes", null)).isFalse();
        assertThat(servicio.nombreDisponible(" ", null)).isFalse();
    }

    @Test
    @DisplayName("R-03: deshabilitar no borra; deja de ofrecerse en los habilitados")
    void deshabilitar() {
        CategoriaDto a = servicio.guardar(GuardarCategoriaCmd.nueva("A"));
        servicio.guardar(GuardarCategoriaCmd.nueva("B"));

        servicio.guardar(new GuardarCategoriaCmd(a.id(), "A", false));

        assertThat(servicio.listar()).extracting(CategoriaDto::nombre).containsExactly("A", "B");
        assertThat(servicio.listarHabilitadas()).extracting(CategoriaDto::nombre).containsExactly("B");
        assertThat(servicio.obtener(a.id()).habilitado()).isFalse();
    }

    @Test
    void categoriaInexistente() {
        assertThatThrownBy(() -> servicio.obtener(999_999L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no existe");
    }
}
