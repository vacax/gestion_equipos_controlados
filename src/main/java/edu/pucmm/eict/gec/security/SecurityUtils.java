package edu.pucmm.eict.gec.security;

import java.util.Collection;
import java.util.Optional;

import edu.pucmm.eict.gec.domain.Rol;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** Acceso al usuario autenticado y comprobación de roles (ADMIN implica todo). */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static Optional<String> usernameActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        return Optional.ofNullable(auth.getName());
    }

    /** true si el usuario actual tiene alguno de los roles dados o es ADMIN. */
    public static boolean tieneRol(Rol... roles) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return false;
        }
        return tieneRol(auth.getAuthorities(), roles);
    }

    public static boolean tieneRol(Collection<? extends GrantedAuthority> autoridades, Rol... roles) {
        if (contiene(autoridades, Rol.ADMIN)) {
            return true;
        }
        for (Rol rol : roles) {
            if (contiene(autoridades, rol)) {
                return true;
            }
        }
        return false;
    }

    private static boolean contiene(Collection<? extends GrantedAuthority> autoridades, Rol rol) {
        return autoridades.stream().anyMatch(a -> rol.authority().equals(a.getAuthority()));
    }
}
