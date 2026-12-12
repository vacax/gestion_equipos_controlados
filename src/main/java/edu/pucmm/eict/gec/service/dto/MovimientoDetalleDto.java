package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDateTime;
import java.util.List;

import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.TipoMovimiento;

/**
 * Movimiento con el detalle que necesitan las constancias (R-63, R-64).
 *
 * <p>ENTRADA: {@code seriales} lista las unidades que registró (R-16); si la entrada es anterior a la
 * migración V2 no hay vínculo y {@code seriales} viene vacía con {@code sinListaSeriales = true}.
 * SALIDA: {@code serial}, {@code estadoUnidad} y, si vino de un préstamo (daño o pérdida), {@code prestamoId},
 * {@code estudiante} y {@code matricula}.
 */
public record MovimientoDetalleDto(
        Long id,
        LocalDateTime fecha,
        TipoMovimiento tipo,
        Long equipoId,
        String equipo,
        String categoria,
        int cantidad,
        String comentario,
        String usuario,
        List<SerialEntrada> seriales,
        boolean sinListaSeriales,
        String serial,
        EstadoEquipo estadoUnidad,
        Long prestamoId,
        String estudiante,
        String matricula) {

    public MovimientoDetalleDto {
        seriales = List.copyOf(seriales);
    }

    /** Serial registrado por una entrada. */
    public record SerialEntrada(Long unidadId, String serial, boolean generado) {
    }
}
