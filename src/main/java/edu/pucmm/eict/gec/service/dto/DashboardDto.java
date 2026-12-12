package edu.pucmm.eict.gec.service.dto;

import java.util.List;

/**
 * Tarjetas del dashboard y los 5 préstamos más vencidos (R-41).
 *
 * @param unidadesDisponibles disponibles de equipos habilitados
 */
public record DashboardDto(
        long equiposHabilitados,
        long unidadesDisponibles,
        long prestamosActivos,
        long prestamosVencidos,
        List<PrestamoResumenDto> topVencidos) {

    public DashboardDto {
        topVencidos = List.copyOf(topVencidos);
    }
}
