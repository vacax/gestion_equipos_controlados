package edu.pucmm.eict.gec.e2e.paginas;

import java.util.regex.Pattern;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Vaadin;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Pantalla de inicio de sesión (/login). */
public final class LoginPage {

    private final Page page;

    public LoginPage(Page page) {
        this.page = page;
    }

    public LoginPage abrir() {
        page.navigate(E2EBase.BASE_URL + "/login");
        esperarFormulario();
        return this;
    }

    public void esperarFormulario() {
        assertThat(page.locator("input[name=username]")).isVisible();
        Vaadin.esperarInactivo(page);
    }

    private void enviar(String usuario, String clave) {
        page.locator("input[name=username]").fill(usuario);
        page.locator("input[name=password]").fill(clave);
        page.locator("vaadin-button[slot=submit]").click();
    }

    /** Inicia sesión y espera a llegar al dashboard. */
    public void entrar(String usuario, String clave) {
        abrir();
        enviar(usuario, clave);
        page.waitForURL(Pattern.compile(".*/(\\?.*)?$"));
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#dash-equipos")).isVisible();
    }

    /** Envía credenciales y espera el mensaje de error (la página sigue en el login). */
    public String intentarEntrar(String usuario, String clave) {
        abrir();
        enviar(usuario, clave);
        assertThat(page.locator("vaadin-login-form [part=error-message]").first()).isVisible();
        Vaadin.esperarInactivo(page);
        return page.locator("vaadin-login-form [part=error-message]").first().innerText();
    }
}
