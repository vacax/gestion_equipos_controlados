package edu.pucmm.eict.gec.e2e.paginas;

import java.util.List;
import java.util.regex.Pattern;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.Vaadin;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Encabezado y navegación lateral comunes a todas las pantallas autenticadas. */
public final class Menu {

    private final Page page;

    public Menu(Page page) {
        this.page = page;
    }

    /** Textos de las entradas del menú lateral. */
    public List<String> entradas() {
        assertThat(page.locator("#navegacion")).isVisible();
        return page.locator("#navegacion vaadin-side-nav-item").allInnerTexts().stream().map(String::trim).toList();
    }

    public void cerrarSesion() {
        Vaadin.esperarInactivo(page);
        page.locator("#menu-usuario").click();
        page.locator("#cerrar-sesion").click();
        page.waitForURL(Pattern.compile(".*/login.*"));
        assertThat(page.locator("input[name=username]")).isVisible();
    }

    public String nombreUsuarioMostrado() {
        return page.locator("#menu-usuario").innerText().trim();
    }
}
