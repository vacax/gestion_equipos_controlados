package edu.pucmm.eict.gec.service;

import java.util.EnumSet;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Pattern;

import edu.pucmm.eict.gec.domain.Rol;

/**
 * Crear ({@code id == null}) o editar un usuario (R-50…R-52). {@code password} en texto plano:
 * al crear es obligatoria; al editar, vacía significa "conservar la actual". No se le hace trim.
 */
public record GuardarUsuarioCmd(
        Long id,
        String username,
        String nombre,
        String email,
        String password,
        boolean habilitado,
        Set<Rol> roles) {

    public static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    public static final int MIN_PASSWORD = 8;
    /** BCrypt solo admite 72 bytes. */
    public static final int MAX_PASSWORD_BYTES = 72;

    public GuardarUsuarioCmd {
        username = Textos.normalizar(username);
        nombre = Textos.normalizar(nombre);
        email = Textos.normalizar(email);
        password = (password == null || password.isBlank()) ? null : password;
        Set<Rol> copia = EnumSet.noneOf(Rol.class);
        if (roles != null) {
            copia.addAll(roles);
        }
        roles = Set.copyOf(copia);
    }

    public boolean esNuevo() {
        return id == null;
    }

    public void validar() {
        if (username == null || !USERNAME.matcher(username).matches()) {
            throw new ReglaNegocioException(
                    "El usuario debe tener entre 3 y 50 caracteres: letras, números, punto, guion y guion bajo");
        }
        Textos.requerido(nombre, "nombre", 150);
        if (email != null) {
            Textos.maximo(email, "email", 150);
            if (!EMAIL.matcher(email).matches()) {
                throw new ReglaNegocioException("El correo electrónico no tiene un formato válido");
            }
        }
        if (password == null && esNuevo()) {
            throw new ReglaNegocioException("La contraseña es obligatoria");
        }
        if (password != null) {
            if (password.length() < MIN_PASSWORD) {
                throw new ReglaNegocioException("La contraseña debe tener al menos " + MIN_PASSWORD + " caracteres");
            }
            if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
                throw new ReglaNegocioException("La contraseña es demasiado larga (máximo " + MAX_PASSWORD_BYTES
                        + " bytes)");
            }
        }
        if (roles.isEmpty()) {
            throw new ReglaNegocioException("Debe asignar al menos un rol");
        }
    }
}
