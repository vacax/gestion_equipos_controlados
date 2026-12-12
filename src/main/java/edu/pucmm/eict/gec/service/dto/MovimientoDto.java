package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDateTime;

import edu.pucmm.eict.gec.domain.Movimiento;
import edu.pucmm.eict.gec.domain.TipoMovimiento;

/** Fila del historial de movimientos. {@code serial} es null en las entradas; {@code usuario} = quien lo registró. */
public record MovimientoDto(
        Long id,
        LocalDateTime fecha,
        TipoMovimiento tipo,
        Long equipoId,
        String equipo,
        String serial,
        int cantidad,
        String comentario,
        String usuario) {

    public static MovimientoDto de(Movimiento m) {
        return new MovimientoDto(m.getId(), m.getFecha(), m.getTipo(), m.getEquipo().getId(),
                m.getEquipo().getNombre(),
                m.getEquipoSerial() == null ? null : m.getEquipoSerial().getSerial(),
                m.getCantidad(), m.getComentario(), m.getCreadoPor());
    }
}
