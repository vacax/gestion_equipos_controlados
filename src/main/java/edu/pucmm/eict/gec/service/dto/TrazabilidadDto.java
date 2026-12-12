package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDate;
import java.util.List;

import edu.pucmm.eict.gec.domain.EstadoEquipo;

/**
 * Trazabilidad de una unidad (R-46): sus datos, quién la tiene ahora y su línea de tiempo ordenada.
 * {@code prestamoActualId}, {@code estudiante}, {@code matricula} y {@code fechaLimite} solo vienen si está prestada.
 */
public record TrazabilidadDto(
        Long unidadId,
        String serial,
        Long equipoId,
        String equipo,
        String categoria,
        boolean generado,
        EstadoEquipo estado,
        boolean prestado,
        boolean habilitado,
        Long prestamoActualId,
        String estudiante,
        String matricula,
        LocalDate fechaLimite,
        List<EventoTrazabilidadDto> eventos) {

    public TrazabilidadDto {
        eventos = List.copyOf(eventos);
    }

    /** Texto del estado actual: "Prestada a X (mat), préstamo No. N", "Disponible", "De baja (Dañado)"... */
    public String situacion() {
        if (prestado) {
            return "Prestada a " + estudiante + " (" + matricula + "), préstamo No. " + prestamoActualId;
        }
        if (!habilitado) {
            return switch (estado) {
                case BUENO -> "De baja";
                case DANADO -> "De baja (Dañado)";
                case PERDIDO -> "De baja (Perdido)";
            };
        }
        return estado == EstadoEquipo.BUENO ? "Disponible" : "No disponible (" + (estado == EstadoEquipo.DANADO ? "Dañado" : "Perdido") + ")";
    }
}
