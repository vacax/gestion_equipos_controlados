package edu.pucmm.eict.gec.service.dto;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;

public record CategoriaDto(Long id, String nombre, boolean habilitado) {

    public static CategoriaDto de(CategoriaEquipo c) {
        return new CategoriaDto(c.getId(), c.getNombre(), c.isHabilitado());
    }
}
