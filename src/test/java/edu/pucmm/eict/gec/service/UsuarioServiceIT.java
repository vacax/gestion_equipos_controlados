package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;
import edu.pucmm.eict.gec.repository.UsuarioRepository;
import edu.pucmm.eict.gec.service.dto.UsuarioDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;

/** Usuarios contra MySQL real. El admin inicial de las pruebas es {@code admin-test}. */
class UsuarioServiceIT extends AbstractServicioTest {

    @Autowired UsuarioService servicio;
    @Autowired UsuarioRepository repo;
    @Autowired PasswordEncoder encoder;

    private UsuarioDto crear(String username, Set<Rol> roles) {
        return servicio.guardar(new GuardarUsuarioCmd(null, username, "Nombre " + username, null, "clave-segura-1",
                true, roles));
    }

    @Test
    @DisplayName("R-50/R-51/R-52: crea con roles, normaliza, y guarda la contraseña con BCrypt")
    void crea() {
        UsuarioDto u = servicio.guardar(new GuardarUsuarioCmd(null, " rosa.m ", " Rosa M ", " rosa@pucmm.edu.do ",
                "clave-segura-1", true, Set.of(Rol.GESTIONAR_MOVIMIENTO, Rol.GESTIONAR_PRESTAMO)));

        assertThat(u.username()).isEqualTo("rosa.m");
        assertThat(u.nombre()).isEqualTo("Rosa M");
        assertThat(u.email()).isEqualTo("rosa@pucmm.edu.do");
        assertThat(u.roles()).containsExactlyInAnyOrder(Rol.GESTIONAR_MOVIMIENTO, Rol.GESTIONAR_PRESTAMO);
        Usuario guardado = repo.findByUsernameIgnoreCase("ROSA.M").orElseThrow();
        assertThat(guardado.getPassword()).isNotEqualTo("clave-segura-1").startsWith("$2");
        assertThat(encoder.matches("clave-segura-1", guardado.getPassword())).isTrue();
        assertThat(guardado.isHabilitado()).isTrue();
        assertThat(servicio.obtener(u.id()).username()).isEqualTo("rosa.m");
    }

    @Test
    @DisplayName("R-50: username duplicado sin distinguir mayúsculas -> error (alta y edición)")
    void usernameDuplicado() {
        crear("Rosa", Set.of(Rol.GESTIONAR_PRESTAMO));
        UsuarioDto otro = crear("luis", Set.of(Rol.GESTIONAR_PRESTAMO));

        assertThatThrownBy(() -> crear("rOSA", Set.of(Rol.GESTIONAR_PRESTAMO)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Ya existe");
        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(otro.id(), "ROSA", "x", null, null, true,
                Set.of(Rol.GESTIONAR_PRESTAMO))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Ya existe");
        assertThat(servicio.usernameDisponible("luis", otro.id())).isTrue();
        assertThat(servicio.usernameDisponible("LUIS", null)).isFalse();
        assertThat(servicio.usernameDisponible(null, null)).isFalse();
    }

    @Test
    @DisplayName("R-51: al editar con contraseña vacía se conserva el hash; con contraseña nueva se recodifica")
    void editarPassword() {
        UsuarioDto u = crear("rosa", Set.of(Rol.GESTIONAR_PRESTAMO));
        String hashOriginal = repo.findById(u.id()).orElseThrow().getPassword();

        servicio.guardar(new GuardarUsuarioCmd(u.id(), "rosa", "Rosa Editada", null, "   ", true,
                Set.of(Rol.GESTIONAR_PRESTAMO)));
        Usuario sinCambio = repo.findById(u.id()).orElseThrow();
        assertThat(sinCambio.getPassword()).isEqualTo(hashOriginal);
        assertThat(sinCambio.getNombre()).isEqualTo("Rosa Editada");

        servicio.guardar(new GuardarUsuarioCmd(u.id(), "rosa", "Rosa Editada", null, "otra-clave-2", true,
                Set.of(Rol.GESTIONAR_PRESTAMO)));
        Usuario cambiado = repo.findById(u.id()).orElseThrow();
        assertThat(cambiado.getPassword()).isNotEqualTo(hashOriginal);
        assertThat(encoder.matches("otra-clave-2", cambiado.getPassword())).isTrue();
    }

    @Test
    @DisplayName("R-52: quitar y añadir roles al editar; no se permite dejar al usuario sin roles")
    void roles() {
        UsuarioDto u = crear("rosa", Set.of(Rol.GESTIONAR_PRESTAMO));

        UsuarioDto editado = servicio.guardar(new GuardarUsuarioCmd(u.id(), "rosa", "Rosa", null, null, true,
                Set.of(Rol.GESTIONAR_EQUIPO, Rol.GESTIONAR_CATEGORIA_EQUIPO)));
        assertThat(editado.roles()).containsExactlyInAnyOrder(Rol.GESTIONAR_EQUIPO, Rol.GESTIONAR_CATEGORIA_EQUIPO);
        assertThat(servicio.obtener(u.id()).roles()).doesNotContain(Rol.GESTIONAR_PRESTAMO);

        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(u.id(), "rosa", "Rosa", null, null, true,
                Set.of())))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("rol");
        assertThat(servicio.listar()).extracting(UsuarioDto::username).contains("admin-test", "rosa");
    }

    @Test
    @DisplayName("R-53: un usuario no puede deshabilitarse a sí mismo ni quitarse el rol ADMIN")
    @WithMockUser(username = "jefe", roles = "ADMIN")
    void noSeAutoDegrada() {
        UsuarioDto jefe = crear("jefe", Set.of(Rol.ADMIN, Rol.GESTIONAR_USUARIO)); // hay 2 admins: admin-test y jefe

        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(jefe.id(), "jefe", "J", null, null, false,
                Set.of(Rol.ADMIN))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("deshabilitar su propio");
        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(jefe.id(), "JEFE", "J", null, null, true,
                Set.of(Rol.GESTIONAR_USUARIO))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("rol ADMIN");
        assertThat(repo.findById(jefe.id()).orElseThrow().getRoles()).contains(Rol.ADMIN);
    }

    @Test
    @DisplayName("R-53: siempre queda al menos un ADMIN habilitado (no se puede degradar ni deshabilitar al último)")
    void ultimoAdmin() {
        UsuarioDto adminTest = servicio.listar().stream().filter(u -> u.username().equals("admin-test"))
                .findFirst().orElseThrow();
        // Quien actúa es "tester" (ADMIN simulado, sin fila en BD): admin-test es el único ADMIN real.
        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(adminTest.id(), "admin-test", "A", null,
                null, false, Set.of(Rol.ADMIN))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("al menos un administrador");
        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(adminTest.id(), "admin-test", "A", null,
                null, true, Set.of(Rol.GESTIONAR_USUARIO))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("al menos un administrador");

        // Con un segundo ADMIN habilitado ya se puede degradar al primero; el segundo pasa a ser el último.
        UsuarioDto segundo = crear("segundo", Set.of(Rol.ADMIN));
        servicio.guardar(new GuardarUsuarioCmd(adminTest.id(), "admin-test", "A", null, null, true,
                Set.of(Rol.GESTIONAR_USUARIO)));
        assertThatThrownBy(() -> servicio.guardar(new GuardarUsuarioCmd(segundo.id(), "segundo", "S", null, null,
                false, Set.of(Rol.ADMIN))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("al menos un administrador");
        // Restaurar para no afectar a otras pruebas (el admin inicial debe seguir siendo ADMIN).
        servicio.guardar(new GuardarUsuarioCmd(adminTest.id(), "admin-test", "A", null, null, true,
                Set.of(Rol.ADMIN)));
        assertThat(repo.contarHabilitadosConRol(Rol.ADMIN)).isEqualTo(2);
    }

    @Test
    @DisplayName("R-53: un ADMIN que no es el último sí puede ser deshabilitado por otro; un usuario no-admin, también")
    void deshabilitarOtros() {
        UsuarioDto otroAdmin = crear("otroadmin", Set.of(Rol.ADMIN));
        UsuarioDto comun = crear("comun", Set.of(Rol.GESTIONAR_PRESTAMO));

        assertThat(servicio.guardar(new GuardarUsuarioCmd(otroAdmin.id(), "otroadmin", "O", null, null, false,
                Set.of(Rol.ADMIN))).habilitado()).isFalse();
        assertThat(servicio.guardar(new GuardarUsuarioCmd(comun.id(), "comun", "C", null, null, false,
                Set.of(Rol.GESTIONAR_PRESTAMO))).habilitado()).isFalse();
        assertThat(repo.contarHabilitadosConRol(Rol.ADMIN)).isEqualTo(1);
    }

    @Test
    void inexistente() {
        assertThatThrownBy(() -> servicio.obtener(999_999L)).isInstanceOf(ReglaNegocioException.class);
    }
}
