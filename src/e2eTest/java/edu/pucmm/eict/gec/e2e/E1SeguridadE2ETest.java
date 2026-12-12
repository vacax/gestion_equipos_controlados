package edu.pucmm.eict.gec.e2e;

import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.paginas.DashboardPage;
import edu.pucmm.eict.gec.e2e.paginas.LoginPage;
import edu.pucmm.eict.gec.e2e.paginas.Menu;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

class E1SeguridadE2ETest extends E2EBase {

    @Test
    @DisplayName("E1: login del admin lleva al dashboard con sus tarjetas numéricas y el menú completo")
    void loginAdminMuestraDashboard() {
        entrarComoAdmin();

        for (String tarjeta : List.of("dash-equipos", "dash-disponibles", "dash-activos", "dash-vencidos")) {
            assertThat(page.locator("#" + tarjeta)).isVisible();
            assertThat(page.locator("#" + tarjeta)).hasText(Pattern.compile("^\\d+$"));
        }
        assertThat(page.locator("#dash-grid-vencidos")).isVisible();
        assertThat(page.locator("#aviso-por-vencer")).hasText(Pattern.compile("^Por vencer: \\d+$"));
        assertThat(new Menu(page).entradas()).containsExactly("Dashboard", "Préstamos", "Historial",
                "Movimientos", "Equipos", "Trazabilidad", "Categorías", "Usuarios");
        assertThat(new Menu(page).nombreUsuarioMostrado()).isNotBlank();
        DashboardPage dash = new DashboardPage(page);
        assertThat(dash.activos()).isGreaterThanOrEqualTo(dash.vencidos());
    }

    @Test
    @DisplayName("E1: contraseña errónea muestra 'Usuario o contraseña incorrectos' y no concede acceso")
    void passwordErroneaMuestraError() {
        String texto = new LoginPage(page).intentarEntrar(ADMIN_USUARIO, "clave-equivocada-" + datos.sufijo());

        assertThat(texto).contains("Usuario o contraseña incorrectos").contains("Verifique sus credenciales");
        assertThat(page).hasURL(Pattern.compile(".*/login\\?error$"));
        ir("prestamos");
        assertThat(page).hasURL(Pattern.compile(".*/login.*"));
    }

    @Test
    @DisplayName("E1: un anónimo que abre /prestamos es redirigido al login")
    void anonimoEsRedirigidoAlLogin() {
        page.navigate(BASE_URL + "/prestamos");

        assertThat(page).hasURL(Pattern.compile(".*/login$"));
        assertThat(page.locator("input[name=username]")).isVisible();
        assertThat(page.locator("input[name=password]")).isVisible();
    }

    @Test
    @DisplayName("E1: cerrar sesión vuelve al login y la raíz exige autenticarse de nuevo")
    void logoutExigeLoginDeNuevo() {
        entrarComoAdmin();
        new Menu(page).cerrarSesion();

        assertThat(page).hasURL(Pattern.compile(".*/login.*"));
        page.navigate(BASE_URL + "/");
        assertThat(page).hasURL(Pattern.compile(".*/login$"));
        assertThat(page.locator("#dash-equipos")).hasCount(0);
        // El botón atrás tampoco recupera una página protegida sin sesión
        page.navigate(BASE_URL + "/usuarios");
        assertThat(page).hasURL(Pattern.compile(".*/login$"));
    }
}
