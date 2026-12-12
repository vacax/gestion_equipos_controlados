package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDate;

import edu.pucmm.eict.gec.domain.EstadoEquipo;

/**
 * Resultado de buscar un serial (R-45). Si {@code encontrado} es false el resto viene en null/false.
 * Los datos de préstamo ({@code prestamoId}, estudiante, matrícula, fecha límite) solo vienen si está prestada.
 */
public record BusquedaSerialDto(
        boolean encontrado,
        String serial,
        Long unidadId,
        Long equipoId,
        String equipo,
        EstadoEquipo estado,
        boolean habilitado,
        boolean prestado,
        boolean disponible,
        Long prestamoId,
        String estudiante,
        String matricula,
        LocalDate fechaLimite) {

    public static BusquedaSerialDto noEncontrado(String serial) {
        return new BusquedaSerialDto(false, serial, null, null, null, null, false, false, false,
                null, null, null, null);
    }
}
