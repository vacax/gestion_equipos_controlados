package edu.pucmm.eict.gec.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import edu.pucmm.eict.gec.domain.Rol;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

class SecurityUtilsTest {

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar(String usuario, String... roles) {
        var autoridades = java.util.Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(usuario, "x", autoridades));
    }

    @Test
    void sinSesionNoHayUsernameNiRoles() {
        assertThat(SecurityUtils.usernameActual()).isEmpty();
        assertThat(SecurityUtils.tieneRol(Rol.GESTIONAR_PRESTAMO)).isFalse();
    }

    @Test
    void adminImplicaTodosLosRoles() {
        autenticar("jefe", "ROLE_ADMIN");
        assertThat(SecurityUtils.usernameActual()).contains("jefe");
        assertThat(SecurityUtils.tieneRol(Rol.GESTIONAR_USUARIO)).isTrue();
        assertThat(SecurityUtils.tieneRol(Rol.GESTIONAR_EQUIPO, Rol.GESTIONAR_PRESTAMO)).isTrue();
    }

    @Test
    void usuarioNormalSoloTieneSusRoles() {
        autenticar("ana", "ROLE_GESTIONAR_PRESTAMO");
        assertThat(SecurityUtils.tieneRol(Rol.GESTIONAR_PRESTAMO)).isTrue();
        assertThat(SecurityUtils.tieneRol(Rol.GESTIONAR_EQUIPO, Rol.GESTIONAR_PRESTAMO)).isTrue();
        assertThat(SecurityUtils.tieneRol(Rol.GESTIONAR_EQUIPO)).isFalse();
        assertThat(SecurityUtils.tieneRol(List.of(new SimpleGrantedAuthority("ROLE_GESTIONAR_USUARIO")),
                Rol.GESTIONAR_USUARIO)).isTrue();
    }
}
