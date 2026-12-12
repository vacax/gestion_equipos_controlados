package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.support.AbstractServicioTest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;

/** R-56: cada servicio exige su rol (y siempre acepta ADMIN, que no tiene jerarquía de roles). */
class SeguridadServiciosIT extends AbstractServicioTest {

    @Autowired CategoriaService categorias;
    @Autowired EquipoService equipos;
    @Autowired MovimientoService movimientos;
    @Autowired PrestamoService prestamos;
    @Autowired ConsultaPrestamoService consulta;
    @Autowired UsuarioService usuarios;

    /** Una operación representativa (de solo lectura o que falla por regla de negocio) por servicio y rol. */
    private Map<Rol, Runnable> operaciones() {
        Map<Rol, Runnable> ops = new LinkedHashMap<>();
        ops.put(Rol.GESTIONAR_CATEGORIA_EQUIPO, () -> categorias.listar());
        ops.put(Rol.GESTIONAR_EQUIPO, () -> equipos.listar(null));
        ops.put(Rol.GESTIONAR_MOVIMIENTO, () -> movimientos.listar(PageRequest.of(0, 5)));
        ops.put(Rol.GESTIONAR_PRESTAMO, () -> consulta.listarActivos());
        ops.put(Rol.GESTIONAR_USUARIO, () -> usuarios.listar());
        return ops;
    }

    private void como(String username, String... roles) {
        String[] autoridades = java.util.Arrays.stream(roles).map(r -> "ROLE_" + r).toArray(String[]::new);
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(username, "x", autoridades));
    }

    @Test
    @DisplayName("R-56: un usuario sin el rol recibe AccessDeniedException en cada servicio protegido")
    @WithMockUser(username = "sin-roles-utiles", roles = "ROL_INEXISTENTE")
    void sinRolSeDeniega() {
        operaciones().forEach((rol, op) -> assertThatThrownBy(op::run).as(rol.name())
                .isInstanceOf(AccessDeniedException.class));
        assertThatThrownBy(() -> prestamos.recibirTodo(1L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> prestamos.recibirDetalle(1L, ResultadoDevolucion.BUENO, null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> prestamos.crearPrestamo(null)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> categorias.guardar(GuardarCategoriaCmd.nueva("X")))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> equipos.listarHabilitados()).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> consulta.buscarPorSerial("x")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("R-56: cada rol puede usar su servicio y NO los de otros roles")
    void cadaRolSoloSuServicio() {
        for (Rol rol : operaciones().keySet()) {
            como("usuario-" + rol, rol.name());
            operaciones().forEach((necesario, op) -> {
                if (necesario == rol) {
                    assertThatCode(op::run).as("%s puede usar el servicio de %s", rol, necesario)
                            .doesNotThrowAnyException();
                } else {
                    assertThatThrownBy(op::run).as("%s NO puede usar el servicio de %s", rol, necesario)
                            .isInstanceOf(AccessDeniedException.class);
                }
            });
        }
    }

    @Test
    @DisplayName("R-56: ADMIN puede usar todos los servicios (no hay jerarquía de roles: se lista explícitamente)")
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminPuedeTodo() {
        operaciones().forEach((rol, op) -> assertThatCode(op::run).as(rol.name()).doesNotThrowAnyException());
        assertThatCode(() -> equipos.listarHabilitados()).doesNotThrowAnyException();
        assertThatCode(() -> categorias.listarHabilitadas()).doesNotThrowAnyException();
        assertThatCode(() -> consulta.dashboard()).doesNotThrowAnyException();
        assertThatCode(() -> consulta.buscarPorSerial("x")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("R-56: selectores compartidos (equipos habilitados, categorías habilitadas, pendientes por equipo)")
    void selectoresCompartidos() {
        for (Rol rol : List.of(Rol.GESTIONAR_EQUIPO, Rol.GESTIONAR_MOVIMIENTO, Rol.GESTIONAR_PRESTAMO)) {
            como("u", rol.name());
            assertThatCode(() -> equipos.listarHabilitados()).as(rol.name()).doesNotThrowAnyException();
        }
        como("u", Rol.GESTIONAR_USUARIO.name());
        assertThatThrownBy(() -> equipos.listarHabilitados()).isInstanceOf(AccessDeniedException.class);

        como("u", Rol.GESTIONAR_EQUIPO.name());
        assertThatCode(() -> categorias.listarHabilitadas()).doesNotThrowAnyException();
        como("u", Rol.GESTIONAR_MOVIMIENTO.name());
        assertThatThrownBy(() -> categorias.listarHabilitadas()).isInstanceOf(AccessDeniedException.class);

        como("u", Rol.GESTIONAR_EQUIPO.name());
        assertThatThrownBy(() -> consulta.pendientesPorEquipo(999_999L)).isInstanceOf(ReglaNegocioException.class);
        como("u", Rol.GESTIONAR_MOVIMIENTO.name());
        assertThatThrownBy(() -> consulta.pendientesPorEquipo(999_999L)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("R-56: dashboard, por vencer y aviso del encabezado: cualquier usuario autenticado, no anónimos")
    void dashboardAutenticados() {
        como("cualquiera", Rol.GESTIONAR_USUARIO.name());
        assertThatCode(() -> consulta.dashboard()).doesNotThrowAnyException();
        assertThat(consulta.contarPorVencer()).isZero();
        assertThat(consulta.listarPorVencer()).isEmpty();

        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> consulta.dashboard()).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        assertThatThrownBy(() -> consulta.contarPorVencer()).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    @DisplayName("R-56: los comandos de usuario no se evalúan si falta el rol (la autorización va primero)")
    @WithMockUser(username = "mov", roles = "GESTIONAR_MOVIMIENTO")
    void autorizacionAntesQueValidacion() {
        GuardarUsuarioCmd invalido = new GuardarUsuarioCmd(null, "", "", null, null, true, Set.of());
        assertThatThrownBy(() -> usuarios.guardar(invalido)).isInstanceOf(AccessDeniedException.class);
    }
}
