package edu.pucmm.eict.gec.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;
import edu.pucmm.eict.gec.repository.UsuarioRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UsuarioDetailsServiceTest {

    @Mock UsuarioRepository usuarios;
    @InjectMocks UsuarioDetailsService servicio;

    @Test
    void r54UsuarioDeshabilitadoNoPuedeIniciarSesion() {
        Usuario u = new Usuario("pedro", "Pedro", null, new BCryptPasswordEncoder().encode("secreta123"),
                Set.of(Rol.GESTIONAR_PRESTAMO));
        u.setHabilitado(false);
        when(usuarios.findByUsernameIgnoreCase("pedro")).thenReturn(Optional.of(u));

        UserDetails detalles = servicio.loadUserByUsername("pedro");
        assertThat(detalles.isEnabled()).isFalse();

        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(servicio);
        proveedor.setPasswordEncoder(new BCryptPasswordEncoder());
        assertThatThrownBy(() -> proveedor.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("pedro", "secreta123")))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    void habilitadoConClaveCorrectaAutentica() {
        Usuario u = new Usuario("ana", "Ana", null, new BCryptPasswordEncoder().encode("secreta123"),
                Set.of(Rol.GESTIONAR_EQUIPO));
        when(usuarios.findByUsernameIgnoreCase("ana")).thenReturn(Optional.of(u));

        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(servicio);
        proveedor.setPasswordEncoder(new BCryptPasswordEncoder());
        var auth = proveedor.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("ana", "secreta123"));
        assertThat(auth.isAuthenticated()).isTrue();
        assertThat(auth.getName()).isEqualTo("ana");
    }

    @Test
    void losRolesLlevanPrefijoRole() {
        Usuario u = new Usuario("luis", "Luis", null, "hash", Set.of(Rol.ADMIN, Rol.GESTIONAR_USUARIO));
        when(usuarios.findByUsernameIgnoreCase("luis")).thenReturn(Optional.of(u));

        UserDetails detalles = servicio.loadUserByUsername("luis");
        assertThat(detalles.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_GESTIONAR_USUARIO");
        assertThat(detalles.isEnabled()).isTrue();
    }

    @Test
    void elUsernameSeBuscaSinDistinguirMayusculasYDevuelveElNombreGuardado() {
        Usuario u = new Usuario("Maria", "María", null, "hash", Set.of(Rol.GESTIONAR_PRESTAMO));
        when(usuarios.findByUsernameIgnoreCase("MARIA")).thenReturn(Optional.of(u));
        when(usuarios.findByUsernameIgnoreCase("maria")).thenReturn(Optional.of(u));

        assertThat(servicio.loadUserByUsername("MARIA").getUsername()).isEqualTo("Maria");
        assertThat(servicio.loadUserByUsername("maria").getUsername()).isEqualTo("Maria");
    }

    @Test
    void usuarioInexistenteLanzaUsernameNotFound() {
        when(usuarios.findByUsernameIgnoreCase("nadie")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.loadUserByUsername("nadie")).isInstanceOf(UsernameNotFoundException.class);
    }
}
