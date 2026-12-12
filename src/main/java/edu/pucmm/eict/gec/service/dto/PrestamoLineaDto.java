package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDateTime;

import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.PrestamoDetalle;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;

/** Una unidad dentro de un préstamo. {@code estadoUnidad} es el estado actual de la unidad (R-60 "estado"). */
public record PrestamoLineaDto(
        Long detalleId,
        Long equipoId,
        String equipo,
        Long unidadId,
        String serial,
        EstadoEquipo estadoUnidad,
        boolean devuelto,
        ResultadoDevolucion resultado,
        String recibidoPor,
        LocalDateTime fechaDevolucion,
        String nota,
        String entregadoPor) {

    public static PrestamoLineaDto de(PrestamoDetalle d) {
        var unidad = d.getEquipoSerial();
        return new PrestamoLineaDto(d.getId(), unidad.getEquipo().getId(), unidad.getEquipo().getNombre(),
                unidad.getId(), unidad.getSerial(), unidad.getEstado(), d.isDevuelto(), d.getResultado(),
                d.getRecibidoPor(), d.getFechaDevolucion(), d.getNota(), d.getEntregadoPor());
    }
}
