package edu.pucmm.eict.gec.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Administrador inicial (R-55): {@code gec.admin.username} / {@code gec.admin.password}. */
@ConfigurationProperties(prefix = "gec.admin")
public record AdminInicialProperties(String username, String password) {

    public static final String USERNAME_POR_DEFECTO = "admin";

    public String usernameEfectivo() {
        return username == null || username.isBlank() ? USERNAME_POR_DEFECTO : username.trim();
    }

    public boolean tienePassword() {
        return password != null && !password.isBlank();
    }
}
