package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.Prestamo;
import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** R-41: cálculo de vencimiento y días de atraso con fechas fijas. */
class PrestamoResumenDtoTest {

    static final LocalDate HOY = LocalDate.of(2026, 3, 10);

    @Test
    @DisplayName("R-41: días de atraso solo si está PRESTADO y la fecha límite ya pasó")
    void diasAtraso() {
        assertThat(PrestamoResumenDto.diasAtraso(EstadoPrestamo.PRESTADO, HOY.minusDays(5), HOY)).isEqualTo(5);
        assertThat(PrestamoResumenDto.diasAtraso(EstadoPrestamo.PRESTADO, HOY.minusDays(1), HOY)).isEqualTo(1);
        assertThat(PrestamoResumenDto.diasAtraso(EstadoPrestamo.PRESTADO, HOY, HOY)).isZero();      // vence hoy
        assertThat(PrestamoResumenDto.diasAtraso(EstadoPrestamo.PRESTADO, HOY.plusDays(2), HOY)).isZero();
        assertThat(PrestamoResumenDto.diasAtraso(EstadoPrestamo.DEVUELTO, HOY.minusDays(9), HOY)).isZero();
    }

    @Test
    void resumenMarcaVencidoYCantidades() {
        Prestamo p = new Prestamo("Ana", "1", HOY.minusDays(10), HOY.minusDays(3), null);

        PrestamoResumenDto d = PrestamoResumenDto.de(p, 4, 1, HOY);

        assertThat(d.vencido()).isTrue();
        assertThat(d.diasAtraso()).isEqualTo(3);
        assertThat(d.totalUnidades()).isEqualTo(4);
        assertThat(d.pendientes()).isEqualTo(1);
        assertThat(d.estudiante()).isEqualTo("Ana");

        p.setEstado(EstadoPrestamo.DEVUELTO);
        assertThat(PrestamoResumenDto.de(p, 4, 0, HOY).vencido()).isFalse();
    }
}
