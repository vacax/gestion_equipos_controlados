package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.service.dto.UnidadDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class EquipoServiceIT extends AbstractServicioTest {

    @Autowired EquipoService servicio;

    @Test
    @DisplayName("R-02: crea un equipo con categoría habilitada y lo devuelve con cantidades en cero")
    void crea() {
        CategoriaEquipo cat = datos.categoria("Laptops");

        EquipoResumen e = servicio.guardar(GuardarEquipoCmd.nuevo("  Dell XPS ", cat.getId(), true));

        assertThat(e.nombre()).isEqualTo("Dell XPS");
        assertThat(e.categoriaNombre()).isEqualTo("Laptops");
        assertThat(e.requiereSerial()).isTrue();
        assertThat(e.habilitado()).isTrue();
        assertThat(e.total()).isZero();
    }

    @Test
    @DisplayName("R-02: nombre vacío, duplicado (sin distinguir mayúsculas) o sin categoría -> error")
    void validaciones() {
        CategoriaEquipo cat = datos.categoria("Laptops");
        Equipo existente = datos.equipo("Dell XPS", cat, true);
        Equipo otro = datos.equipo("HP", cat, true);

        assertThatThrownBy(() -> servicio.guardar(GuardarEquipoCmd.nuevo(" ", cat.getId(), true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("obligatorio");
        assertThatThrownBy(() -> servicio.guardar(GuardarEquipoCmd.nuevo("dell xps", cat.getId(), true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Ya existe");
        assertThatThrownBy(() -> servicio.guardar(
                new GuardarEquipoCmd(otro.getId(), " DELL XPS ", cat.getId(), true, true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Ya existe");
        assertThatThrownBy(() -> servicio.guardar(GuardarEquipoCmd.nuevo("Nuevo", null, true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("categoría");
        assertThatThrownBy(() -> servicio.guardar(GuardarEquipoCmd.nuevo("Nuevo", 999_999L, true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no existe");
        assertThat(servicio.listar(null)).hasSize(2);
        assertThat(servicio.nombreDisponible("Dell XPS", existente.getId())).isTrue();
    }

    @Test
    @DisplayName("R-02: solo se puede elegir una categoría habilitada (alta, o al cambiar de categoría)")
    void categoriaDeshabilitada() {
        CategoriaEquipo activa = datos.categoria("Activa");
        CategoriaEquipo inactiva = datos.categoria("Inactiva");
        inactiva.setHabilitado(false);
        inactiva = datos.categoriaGuardar(inactiva);
        Long idInactiva = inactiva.getId();
        Equipo equipo = datos.equipo("Cámara", activa, false);

        assertThatThrownBy(() -> servicio.guardar(GuardarEquipoCmd.nuevo("Otro", idInactiva, false)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("deshabilitada");
        assertThatThrownBy(() -> servicio.guardar(
                new GuardarEquipoCmd(equipo.getId(), "Cámara", idInactiva, false, true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("deshabilitada");

        // Si conserva su categoría y luego la deshabilitan, puede seguir editándose.
        CategoriaEquipo activaDeshabilitada = datos.categoria("Se apagará");
        Equipo e2 = datos.equipo("Router", activaDeshabilitada, false);
        activaDeshabilitada.setHabilitado(false);
        datos.categoriaGuardar(activaDeshabilitada);
        EquipoResumen editado = servicio.guardar(
                new GuardarEquipoCmd(e2.getId(), "Router 2", activaDeshabilitada.getId(), false, true));
        assertThat(editado.nombre()).isEqualTo("Router 2");
    }

    @Test
    @DisplayName("R-03: deshabilitar un equipo no borra nada y deja de ofrecerse en los habilitados")
    void deshabilitar() {
        CategoriaEquipo cat = datos.categoria("C");
        Equipo a = datos.equipo("A", cat, false);
        datos.equipo("B", cat, false);
        datos.unidad(a, "S1", EstadoEquipo.BUENO, false, true);

        servicio.guardar(new GuardarEquipoCmd(a.getId(), "A", cat.getId(), false, false));

        assertThat(servicio.listar(null)).extracting(EquipoResumen::nombre).containsExactly("A", "B");
        assertThat(servicio.listarHabilitados()).extracting(EquipoResumen::nombre).containsExactly("B");
        assertThat(servicio.obtener(a.getId()).total()).isEqualTo(1);
    }

    @Test
    @DisplayName("R-04: requiereSerial no puede cambiar si el equipo ya tiene unidades")
    void requiereSerialInmutable() {
        CategoriaEquipo cat = datos.categoria("C");
        Equipo conUnidades = datos.equipo("Con unidades", cat, true);
        Equipo sinUnidades = datos.equipo("Sin unidades", cat, true);
        datos.unidad(conUnidades, "S1", EstadoEquipo.BUENO, false, false); // incluso dada de baja

        assertThatThrownBy(() -> servicio.guardar(
                new GuardarEquipoCmd(conUnidades.getId(), "Con unidades", cat.getId(), false, true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("serial");

        EquipoResumen cambiado = servicio.guardar(
                new GuardarEquipoCmd(sinUnidades.getId(), "Sin unidades", cat.getId(), false, true));
        assertThat(cambiado.requiereSerial()).isFalse();
    }

    @Test
    void listadoConCantidadesFiltroYUnidades() {
        CategoriaEquipo cat = datos.categoria("Laptops");
        Equipo e = datos.equipo("Dell", cat, true);
        datos.equipo("Mouse", datos.categoria("Periféricos"), false);
        datos.unidad(e, "S1", EstadoEquipo.BUENO, false, true);
        datos.unidad(e, "S2", EstadoEquipo.BUENO, true, true);
        datos.unidad(e, "S3", EstadoEquipo.DANADO, false, false);

        assertThat(servicio.listar("laptop")).extracting(EquipoResumen::nombre).containsExactly("Dell");
        assertThat(servicio.listar("MOUSE")).hasSize(1);
        assertThat(servicio.listar("  ")).hasSize(2);
        EquipoResumen r = servicio.obtener(e.getId());
        assertThat(r.total()).isEqualTo(2);
        assertThat(r.disponible()).isEqualTo(1);
        assertThat(r.prestado()).isEqualTo(1);

        assertThat(servicio.unidades(e.getId())).extracting(UnidadDto::serial).containsExactly("S1", "S2", "S3");
        assertThat(servicio.unidades(e.getId())).extracting(UnidadDto::disponible)
                .containsExactly(true, false, false);
        assertThatThrownBy(() -> servicio.unidades(999_999L)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> servicio.obtener(999_999L)).isInstanceOf(ReglaNegocioException.class);
    }
}
