package edu.pucmm.eict.gec.e2e;

import java.util.List;
import java.util.regex.Pattern;

import com.microsoft.playwright.Page;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.paginas.LoginPage;
import edu.pucmm.eict.gec.e2e.paginas.Menu;
import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage;
import edu.pucmm.eict.gec.e2e.paginas.PrestamosPage;
import edu.pucmm.eict.gec.e2e.paginas.UsuariosPage;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

class E8RolesE2ETest extends E2EBase {

    private static final String CLAVE = "ClaveSegura-123";

    @Test
    @DisplayName("E8: un usuario solo con GESTIONAR_PRESTAMO ve únicamente Dashboard/Préstamos/Historial/Trazabilidad, recibe acceso denegado en el resto y puede crear un préstamo")
    void usuarioSoloPrestamos() {
        // El admin prepara el inventario y crea al usuario con un único rol
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        String equipo = fixture.equipoSinSerial(fixture.categoria(), "Proyector", 3);
        String username = "prest" + datos.sufijo().toLowerCase();
        String nombreUsuario = datos.nombre("Pedro Prestamos");
        UsuariosPage usuarios = new UsuariosPage(page).abrir();
        usuarios.crear(username, nombreUsuario, username + "@pucmm.edu.do", CLAVE, "Gestionar préstamos");
        usuarios.esperarUsuario(username, nombreUsuario, "Gestionar préstamos");

        // El nuevo usuario entra con su propia sesión (otro contexto del navegador)
        Page paginaUsuario = nuevoContextoExtra().newPage();
        Vaadin v = new Vaadin(paginaUsuario);
        new LoginPage(paginaUsuario).entrar(username, CLAVE);
        assertThat(new Menu(paginaUsuario).entradas()).containsExactly("Dashboard", "Préstamos", "Historial", "Trazabilidad");
        assertThat(new Menu(paginaUsuario).nombreUsuarioMostrado()).isEqualTo(username);
        assertThat(paginaUsuario.locator("#aviso-por-vencer")).hasText(Pattern.compile("^Por vencer: \\d+$"));

        // Vistas sin permiso: página de acceso denegado
        for (String ruta : List.of("usuarios", "equipos", "categorias", "movimientos")) {
            paginaUsuario.navigate(BASE_URL + "/" + ruta);
            Vaadin.esperarInactivo(paginaUsuario);
            assertThat(paginaUsuario.locator("#acceso-denegado")).isVisible();
            assertThat(paginaUsuario.locator("#acceso-denegado-titulo")).containsText("Acceso denegado");
            assertThat(paginaUsuario).hasURL(Pattern.compile(".*/" + ruta + "$"));
            assertThat(paginaUsuario.locator("#usuario-nuevo")).hasCount(0);
        }

        // Sí puede registrar un préstamo
        String estudiante = datos.nombre("Marta Nunez");
        String matricula = datos.matricula();
        var registrado = new NuevoPrestamoPage(paginaUsuario).abrir()
                .datos(estudiante, matricula, Fechas.hoy(), Fechas.dentroDeDias(3))
                .agregarCantidad(equipo, 2)
                .guardar();
        assertThat(registrado.comprobante().esPdf()).isTrue();
        assertThat(registrado.comprobante().texto()).contains("Entregado por: " + username).contains("Matrícula: " + matricula);
        var activo = new PrestamosPage(paginaUsuario).filaActiva(matricula);
        assertThat(activo.celdas().subList(0, 7)).containsExactly(String.valueOf(registrado.id()), estudiante, matricula,
                Fechas.formatear(Fechas.hoy()), Fechas.formatear(Fechas.dentroDeDias(3)), "Vigente", "2 de 2");

        // El admin ve el mismo préstamo y el inventario descontado (la sesión del usuario no afectó la del admin)
        assertThat(new edu.pucmm.eict.gec.e2e.paginas.EquiposPage(page).contadores(equipo))
                .isEqualTo(new edu.pucmm.eict.gec.e2e.paginas.EquiposPage.Contadores(3, 1, 2));
        v.esperarInactivo();
    }

    @Test
    @DisplayName("E8: una URL inexistente con sesión muestra la página 'no encontrado' y, sin sesión, pide login")
    void urlInexistente() {
        entrarComoAdmin();
        page.navigate(BASE_URL + "/no-existe-" + datos.sufijo());
        Vaadin.esperarInactivo(page);

        assertThat(page.locator("#no-encontrado")).isVisible();
        assertThat(page.locator("#no-encontrado")).containsText("Página no encontrada");
        assertThat(page).hasURL(Pattern.compile(".*/no-existe-" + datos.sufijo() + "$"));
        page.locator("#no-encontrado-inicio").click();
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#dash-equipos")).isVisible();

        Page anonima = nuevoContextoExtra().newPage();
        anonima.navigate(BASE_URL + "/no-existe-" + datos.sufijo());
        assertThat(anonima.locator("input[name=username]")).isVisible();
        assertThat(anonima).hasURL(Pattern.compile(".*/login$"));
    }
}
