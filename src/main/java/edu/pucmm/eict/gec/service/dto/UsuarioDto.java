package edu.pucmm.eict.gec.service.dto;

import java.util.Set;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;

/** Usuario sin contraseña. */
public record UsuarioDto(Long id, String username, String nombre, String email, boolean habilitado, Set<Rol> roles) {

    public UsuarioDto {
        roles = Set.copyOf(roles);
    }

    public static UsuarioDto de(Usuario u) {
        return new UsuarioDto(u.getId(), u.getUsername(), u.getNombre(), u.getEmail(), u.isHabilitado(),
                u.getRoles());
    }
}
