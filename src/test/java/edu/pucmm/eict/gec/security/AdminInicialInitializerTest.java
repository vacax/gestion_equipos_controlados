package edu.pucmm.eict.gec.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;
import edu.pucmm.eict.gec.repository.UsuarioRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminInicialInitializerTest {

    @Mock UsuarioRepository usuarios;
    PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void r55CreaElAdminSiNoHayUsuarios() {
        when(usuarios.count()).thenReturn(0L);
        var init = new AdminInicialInitializer(usuarios, encoder, new AdminInicialProperties("jefe", "Clave-1234"));

        assertThat(init.crearSiNoHayUsuarios()).isTrue();

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(captor.capture());
        Usuario admin = captor.getValue();
        assertThat(admin.getUsername()).isEqualTo("jefe");
        assertThat(admin.getRoles()).containsExactly(Rol.ADMIN);
        assertThat(admin.isHabilitado()).isTrue();
        assertThat(admin.getPassword()).isNotEqualTo("Clave-1234");
        assertThat(encoder.matches("Clave-1234", admin.getPassword())).isTrue();
    }

    @Test
    void r55UsernameVacioUsaAdminPorDefecto() {
        when(usuarios.count()).thenReturn(0L);
        var init = new AdminInicialInitializer(usuarios, encoder, new AdminInicialProperties("  ", "Clave-1234"));
        init.crearSiNoHayUsuarios();

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(captor.capture());
        assertThat(captor.getValue().getUsername()).isEqualTo("admin");
    }

    @Test
    void r55NoHaceNadaSiYaHayUsuarios() {
        when(usuarios.count()).thenReturn(3L);
        var init = new AdminInicialInitializer(usuarios, encoder, new AdminInicialProperties("admin", null));

        assertThat(init.crearSiNoHayUsuarios()).isFalse();
        verify(usuarios, never()).save(any());
    }

    @Test
    void r55FallaConMensajeClaroSiFaltaLaClaveYNoHayUsuarios() {
        when(usuarios.count()).thenReturn(0L);
        var init = new AdminInicialInitializer(usuarios, encoder, new AdminInicialProperties("admin", ""));

        assertThatThrownBy(init::crearSiNoHayUsuarios)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GEC_ADMIN_PASSWORD");
        verify(usuarios, never()).save(any());
    }
}
