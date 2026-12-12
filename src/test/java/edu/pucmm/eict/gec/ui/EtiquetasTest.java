package edu.pucmm.eict.gec.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;

import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.TipoMovimiento;

import org.junit.jupiter.api.Test;

class EtiquetasTest {

    @Test
    void estadosYResultadosLegibles() {
        assertThat(Etiquetas.estadoEquipo(EstadoEquipo.BUENO)).isEqualTo("Bueno");
        assertThat(Etiquetas.estadoEquipo(EstadoEquipo.DANADO)).isEqualTo("Dañado");
        assertThat(Etiquetas.estadoEquipo(EstadoEquipo.PERDIDO)).isEqualTo("Perdido");
        assertThat(Etiquetas.estadoEquipo(null)).isEmpty();
        assertThat(Etiquetas.resultado(ResultadoDevolucion.DANADO)).isEqualTo("Dañado");
        assertThat(Etiquetas.resultado(ResultadoDevolucion.PERDIDO)).isEqualTo("Perdido");
        assertThat(Etiquetas.resultado(ResultadoDevolucion.BUENO)).isEqualTo("Bueno");
        assertThat(Etiquetas.resultado(null)).isEmpty();
    }

    @Test
    void prestamoYMovimiento() {
        assertThat(Etiquetas.estadoPrestamo(EstadoPrestamo.PRESTADO)).isEqualTo("Prestado");
        assertThat(Etiquetas.estadoPrestamo(EstadoPrestamo.DEVUELTO)).isEqualTo("Devuelto");
        assertThat(Etiquetas.estadoPrestamo(null)).isEqualTo("Todos");
        assertThat(Etiquetas.tipoMovimiento(TipoMovimiento.ENTRADA)).isEqualTo("Entrada");
        assertThat(Etiquetas.tipoMovimiento(TipoMovimiento.SALIDA)).isEqualTo("Salida");
        assertThat(Etiquetas.tipoMovimiento(null)).isEmpty();
    }

    @Test
    void todosLosRolesTienenEtiquetaEnEspanol() {
        for (Rol rol : Rol.values()) {
            assertThat(Etiquetas.rol(rol)).isNotBlank().doesNotContain("_").isNotEqualTo(rol.name());
        }
        assertThat(Etiquetas.rol(Rol.ADMIN)).isEqualTo("Administrador");
        assertThat(Etiquetas.rol(Rol.GESTIONAR_PRESTAMO)).isEqualTo("Gestionar préstamos");
    }

    @Test
    void rolesSeUnenEnOrdenDeclarado() {
        assertThat(Etiquetas.roles(EnumSet.of(Rol.GESTIONAR_PRESTAMO, Rol.ADMIN)))
                .isEqualTo("Administrador, Gestionar préstamos");
    }

    @Test
    void textosVarios() {
        assertThat(Etiquetas.siNo(true)).isEqualTo("Sí");
        assertThat(Etiquetas.siNo(false)).isEqualTo("No");
        assertThat(Etiquetas.habilitado(true)).isEqualTo("Habilitado");
        assertThat(Etiquetas.habilitado(false)).isEqualTo("Deshabilitado");
        assertThat(Etiquetas.vencido(1)).isEqualTo("Vencido (1 día)");
        assertThat(Etiquetas.vencido(12)).isEqualTo("Vencido (12 días)");
        assertThat(Etiquetas.unidades(1)).isEqualTo("1 unidad");
        assertThat(Etiquetas.unidades(3)).isEqualTo("3 unidades");
    }

    @Test
    void fechasConFormatoDiaMesAnio() {
        assertThat(Fechas.formatear(LocalDate.of(2026, 3, 9))).isEqualTo("09/03/2026");
        assertThat(Fechas.formatear((LocalDate) null)).isEmpty();
        assertThat(Fechas.formatear(LocalDateTime.of(2026, 12, 1, 8, 5))).isEqualTo("01/12/2026 08:05");
        assertThat(Fechas.i18n().getDateFormats()).containsExactly("dd/MM/yyyy");
        assertThat(Fechas.i18n().getMonthNames()).hasSize(12).contains("septiembre");
        assertThat(Fechas.i18n().getWeekdays()).hasSize(7);
        assertThat(Fechas.i18n().getToday()).isEqualTo("Hoy");
        assertThat(Fechas.i18n().getCancel()).isEqualTo("Cancelar");
    }
}
