package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDate;
import java.util.List;

import edu.pucmm.eict.gec.domain.EstadoPrestamo;

/**
 * Préstamo completo con sus líneas. Alimenta la vista de recepción y los comprobantes PDF
 * (R-60 préstamo, R-61 recepción).
 */
public record PrestamoDetalleDto(
        Long id,
        String estudiante,
        String matricula,
        LocalDate fechaSolicitud,
        LocalDate fechaLimite,
        String observacion,
        EstadoPrestamo estado,
        boolean vencido,
        long diasAtraso,
        String registradoPor,
        List<PrestamoLineaDto> lineas) {

    public PrestamoDetalleDto {
        lineas = List.copyOf(lineas);
    }

    public long totalUnidades() {
        return lineas.size();
    }

    public long pendientes() {
        return lineas.stream().filter(l -> !l.devuelto()).count();
    }
}
