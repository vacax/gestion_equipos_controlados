package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDate;

import edu.pucmm.eict.gec.domain.PrestamoDetalle;

/** Unidad de un equipo que sigue prestada (R-44). */
public record PendienteEquipoDto(
        Long detalleId,
        Long prestamoId,
        String estudiante,
        String matricula,
        String equipo,
        String serial,
        LocalDate fechaLimite,
        boolean vencido) {

    public static PendienteEquipoDto de(PrestamoDetalle d, LocalDate hoy) {
        var p = d.getPrestamo();
        var s = d.getEquipoSerial();
        return new PendienteEquipoDto(d.getId(), p.getId(), p.getNombreEstudiante(), p.getMatriculaEstudiante(),
                s.getEquipo().getNombre(), s.getSerial(), p.getFechaLimite(), p.getFechaLimite().isBefore(hoy));
    }
}
