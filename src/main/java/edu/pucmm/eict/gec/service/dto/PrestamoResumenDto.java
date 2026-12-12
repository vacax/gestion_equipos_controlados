package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.Prestamo;

/**
 * Fila de los listados de préstamos (activos, vencidos, historial) y base del reporte R-62.
 *
 * @param totalUnidades unidades del préstamo
 * @param pendientes    unidades aún no devueltas
 * @param vencido       PRESTADO con fecha límite anterior a hoy
 * @param diasAtraso    días desde la fecha límite hasta hoy si está vencido; 0 en otro caso
 */
public record PrestamoResumenDto(
        Long id,
        String estudiante,
        String matricula,
        LocalDate fechaSolicitud,
        LocalDate fechaLimite,
        EstadoPrestamo estado,
        long totalUnidades,
        long pendientes,
        boolean vencido,
        long diasAtraso) {

    public static PrestamoResumenDto de(Prestamo p, long total, long pendientes, LocalDate hoy) {
        long atraso = diasAtraso(p.getEstado(), p.getFechaLimite(), hoy);
        return new PrestamoResumenDto(p.getId(), p.getNombreEstudiante(), p.getMatriculaEstudiante(),
                p.getFechaSolicitud(), p.getFechaLimite(), p.getEstado(), total, pendientes, atraso > 0, atraso);
    }

    /** Días de atraso: solo cuenta si el préstamo sigue PRESTADO y la fecha límite ya pasó. */
    public static long diasAtraso(EstadoPrestamo estado, LocalDate fechaLimite, LocalDate hoy) {
        if (estado != EstadoPrestamo.PRESTADO || !fechaLimite.isBefore(hoy)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(fechaLimite, hoy);
    }
}
