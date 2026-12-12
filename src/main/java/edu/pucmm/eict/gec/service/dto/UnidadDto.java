package edu.pucmm.eict.gec.service.dto;

import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoEquipo;

/** Una unidad física de un equipo. {@code disponible()} = habilitada, BUENO y no prestada. */
public record UnidadDto(
        Long id,
        Long equipoId,
        String equipoNombre,
        String serial,
        EstadoEquipo estado,
        boolean prestado,
        boolean habilitado,
        boolean generado) {

    public static UnidadDto de(EquipoSerial s) {
        return new UnidadDto(s.getId(), s.getEquipo().getId(), s.getEquipo().getNombre(), s.getSerial(),
                s.getEstado(), s.isPrestado(), s.isHabilitado(), s.isGenerado());
    }

    public boolean disponible() {
        return habilitado && estado == EstadoEquipo.BUENO && !prestado;
    }
}
