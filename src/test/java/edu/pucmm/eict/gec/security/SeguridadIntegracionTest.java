package edu.pucmm.eict.gec.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;
import edu.pucmm.eict.gec.repository.UsuarioRepository;
import edu.pucmm.eict.gec.support.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/** R-54 / R-55 contra la BD real. */
class SeguridadIntegracionTest extends AbstractIntegrationTest {

    @Autowired UsuarioRepository usuarios;
    @Autowired UsuarioDetailsService detalles;
    @Autowired AdminInicialInitializer inicializador;
    @Autowired PasswordEncoder encoder;

    private DaoAuthenticationProvider proveedor() {
        DaoAuthenticationProvider p = new DaoAuthenticationProvider(detalles);
        p.setPasswordEncoder(encoder);
        return p;
    }

    @Test
    void elAdminInicialSeCreoAlArrancarUnaSolaVezYAutentica() {
        assertThat(usuarios.findByUsernameIgnoreCase("admin-test")).isPresent();
        long antes = usuarios.count();

        assertThat(inicializador.crearSiNoHayUsuarios()).isFalse();
        assertThat(usuarios.count()).isEqualTo(antes);
        assertThat(usuarios.findAll().stream().filter(u -> u.getRoles().contains(Rol.ADMIN)).count())
                .isGreaterThanOrEqualTo(1);

        var auth = proveedor().authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("ADMIN-TEST", "Clave-de-prueba-123"));
        assertThat(auth.isAuthenticated()).isTrue();
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).contains("ROLE_ADMIN");
    }

    @Test
    @Transactional
    void usernameSinDistinguirMayusculasYUsuarioDeshabilitadoContraLaBd() {
        Usuario u = new Usuario("Rosa", "Rosa", null, encoder.encode("clave-rosa-1"), Set.of(Rol.GESTIONAR_MOVIMIENTO));
        usuarios.saveAndFlush(u);

        assertThat(detalles.loadUserByUsername("rOSA").getUsername()).isEqualTo("Rosa");
        assertThat(detalles.loadUserByUsername("ROSA").getAuthorities())
                .extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_GESTIONAR_MOVIMIENTO");

        u.setHabilitado(false);
        usuarios.saveAndFlush(u);
        assertThatThrownBy(() -> proveedor().authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("rosa", "clave-rosa-1")))
                .isInstanceOf(DisabledException.class);
    }
}
