package edu.pucmm.eict.gec.service;

import java.util.List;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;
import edu.pucmm.eict.gec.repository.UsuarioRepository;
import edu.pucmm.eict.gec.security.SecurityUtils;
import edu.pucmm.eict.gec.service.dto.UsuarioDto;

import jakarta.annotation.security.RolesAllowed;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Usuarios y roles (R-50…R-53). Rol: gestionar usuarios. */
@Service
@RolesAllowed({"ADMIN", "GESTIONAR_USUARIO"})
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto> listar() {
        return usuarios.findAllByOrderByUsernameAsc().stream().map(UsuarioDto::de).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioDto obtener(Long id) {
        return UsuarioDto.de(buscar(id));
    }

    /** Para validadores del formulario: true si el username no lo usa otro usuario (idActual puede ser null). */
    @Transactional(readOnly = true)
    public boolean usernameDisponible(String username, Long idActual) {
        String limpio = Textos.normalizar(username);
        if (limpio == null) {
            return false;
        }
        return idActual == null
                ? !usuarios.existsByUsernameIgnoreCase(limpio)
                : !usuarios.existsByUsernameIgnoreCaseAndIdNot(limpio, idActual);
    }

    @Transactional
    public UsuarioDto guardar(GuardarUsuarioCmd cmd) {
        cmd.validar();
        if (!usernameDisponible(cmd.username(), cmd.id())) {
            throw new ReglaNegocioException("Ya existe un usuario con el nombre \"" + cmd.username() + "\"");
        }
        Usuario usuario;
        if (cmd.esNuevo()) {
            usuario = new Usuario(cmd.username(), cmd.nombre(), cmd.email(), encoder.encode(cmd.password()),
                    cmd.roles());
            usuario.setHabilitado(cmd.habilitado());
        } else {
            usuario = buscar(cmd.id());
            protegerAdministradores(usuario, cmd);
            usuario.setUsername(cmd.username());
            usuario.setNombre(cmd.nombre());
            usuario.setEmail(cmd.email());
            usuario.setHabilitado(cmd.habilitado());
            usuario.setRoles(cmd.roles());
            if (cmd.password() != null) {
                usuario.setPassword(encoder.encode(cmd.password()));
            }
        }
        TraduccionErrores.volcar(() -> usuarios.saveAndFlush(usuario),
                "El usuario fue modificado por otro usuario, intente de nuevo",
                "Ya existe un usuario con el nombre \"" + cmd.username() + "\"");
        return UsuarioDto.de(usuario);
    }

    /**
     * R-53: nadie se deshabilita a sí mismo ni se quita el rol ADMIN, y siempre queda al menos un ADMIN
     * habilitado. Se evalúa contra el estado actual de la BD, antes de aplicar el cambio.
     */
    private void protegerAdministradores(Usuario actual, GuardarUsuarioCmd cmd) {
        boolean esYoMismo = SecurityUtils.usernameActual().map(actual.getUsername()::equalsIgnoreCase).orElse(false);
        boolean seraAdminActivo = cmd.habilitado() && cmd.roles().contains(Rol.ADMIN);
        if (esYoMismo && !cmd.habilitado()) {
            throw new ReglaNegocioException("No puede deshabilitar su propio usuario");
        }
        if (esYoMismo && actual.getRoles().contains(Rol.ADMIN) && !cmd.roles().contains(Rol.ADMIN)) {
            throw new ReglaNegocioException("No puede quitarse a sí mismo el rol ADMIN");
        }
        boolean eraAdminActivo = actual.isHabilitado() && actual.getRoles().contains(Rol.ADMIN);
        if (eraAdminActivo && !seraAdminActivo && usuarios.contarHabilitadosConRol(Rol.ADMIN) <= 1) {
            throw new ReglaNegocioException("Debe quedar al menos un administrador habilitado");
        }
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new ReglaNegocioException("El usuario no existe"));
    }
}
