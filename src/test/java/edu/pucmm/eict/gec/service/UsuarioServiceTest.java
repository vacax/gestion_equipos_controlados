package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;
import edu.pucmm.eict.gec.repository.UsuarioRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Reglas de usuario que no necesitan BD (repositorio y codificador simulados). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UsuarioServiceTest {

    @Mock UsuarioRepository repo;
    @Mock PasswordEncoder encoder;
    UsuarioService servicio;

    @BeforeEach
    void preparar() {
        servicio = new UsuarioService(repo, encoder);
        when(encoder.encode(anyString())).thenAnswer(i -> "hash(" + i.getArgument(0) + ")");
        when(repo.saveAndFlush(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        actuarComo("jefe");
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private void actuarComo(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(username, "x", "ROLE_ADMIN"));
    }

    private Usuario existente(Long id, String username, boolean habilitado, Rol... roles) {
        Usuario u = new Usuario(username, "N", null, "hash-viejo", Set.of(roles));
        u.setHabilitado(habilitado);
        when(repo.findById(id)).thenReturn(Optional.of(u));
        return u;
    }

    @Test
    @DisplayName("R-51: al crear se codifica la contraseña con el PasswordEncoder")
    void creaCodificando() {
        var dto = servicio.guardar(new GuardarUsuarioCmd(null, "rosa", "Rosa", null, "clave-segura", true,
                Set.of(Rol.GESTIONAR_PRESTAMO)));

        assertThat(dto.username()).isEqualTo("rosa");
        verify(encoder).encode("clave-segura");
        verify(repo).saveAndFlush(any(Usuario.class));
    }

    @Test
    @DisplayName("R-51: al editar con contraseña vacía no se toca el hash ni se codifica")
    void editaConservandoPassword() {
        Usuario u = existente(1L, "rosa", true, Rol.GESTIONAR_PRESTAMO);

        servicio.guardar(new GuardarUsuarioCmd(1L, "rosa", "Nuevo nombre", null, "", true,
                Set.of(Rol.GESTIONAR_EQUIPO)));

        assertThat(u.getPassword()).isEqualTo("hash-viejo");
        assertThat(u.getNombre()).isEqualTo("Nuevo nombre");
        assertThat(u.getRoles()).containsExactly(Rol.GESTIONAR_EQUIPO);
        verify(encoder, never()).encode(anyString());
    }

    @Test
    @DisplayName("R-51: al editar con contraseña nueva se vuelve a codificar")
    void editaRecodificando() {
        Usuario u = existente(1L, "rosa", true, Rol.GESTIONAR_PRESTAMO);

        servicio.guardar(new GuardarUsuarioCmd(1L, "rosa", "N", null, "otra-clave-9", true,
                Set.of(Rol.GESTIONAR_PRESTAMO)));

        assertThat(u.getPassword()).isEqualTo("hash(otra-clave-9)");
    }

    @Test
    @DisplayName("R-50: username duplicado -> error y no se guarda")
    void duplicado() {
        when(repo.existsByUsernameIgnoreCase("rosa")).thenReturn(true);

        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(null, "rosa", "R", null, "clave-segura",
                true, Set.of(Rol.ADMIN)))).isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Ya existe");
        verify(repo, never()).saveAndFlush(any(Usuario.class));
    }

    @Test
    @DisplayName("R-53: nadie se deshabilita a sí mismo (sin distinguir mayúsculas)")
    void noSeDeshabilita() {
        actuarComo("JEFE");
        existente(1L, "jefe", true, Rol.ADMIN, Rol.GESTIONAR_USUARIO);

        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(1L, "jefe", "J", null, null, false,
                Set.of(Rol.ADMIN, Rol.GESTIONAR_USUARIO)))).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("propio usuario");
    }

    @Test
    @DisplayName("R-53: nadie se quita a sí mismo el rol ADMIN")
    void noSeQuitaAdmin() {
        existente(1L, "jefe", true, Rol.ADMIN);

        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(1L, "jefe", "J", null, null, true,
                Set.of(Rol.GESTIONAR_USUARIO)))).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("rol ADMIN");
    }

    @Test
    @DisplayName("R-53: no se puede degradar ni deshabilitar al último ADMIN habilitado")
    void ultimoAdmin() {
        existente(2L, "otro", true, Rol.ADMIN);
        when(repo.contarHabilitadosConRol(Rol.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(2L, "otro", "O", null, null, true,
                Set.of(Rol.GESTIONAR_PRESTAMO)))).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("al menos un administrador");
        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(2L, "otro", "O", null, null, false,
                Set.of(Rol.ADMIN)))).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-53: con otro ADMIN habilitado se puede degradar a este; un deshabilitado no cuenta como ADMIN activo")
    void hayOtroAdmin() {
        Usuario u = existente(2L, "otro", true, Rol.ADMIN);
        when(repo.contarHabilitadosConRol(Rol.ADMIN)).thenReturn(2L);

        servicio.guardar(new GuardarUsuarioCmd(2L, "otro", "O", null, null, true, Set.of(Rol.GESTIONAR_PRESTAMO)));
        assertThat(u.getRoles()).containsExactly(Rol.GESTIONAR_PRESTAMO);

        // Un ADMIN ya deshabilitado puede editarse aunque solo quede un ADMIN activo.
        Usuario inactivo = existente(3L, "viejo", false, Rol.ADMIN);
        when(repo.contarHabilitadosConRol(Rol.ADMIN)).thenReturn(1L);
        servicio.guardar(new GuardarUsuarioCmd(3L, "viejo", "V", null, null, false, Set.of(Rol.ADMIN)));
        assertThat(inactivo.isHabilitado()).isFalse();
    }

    @Test
    void inexistente() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.obtener(99L)).isInstanceOf(ReglaNegocioException.class);
    }
}
