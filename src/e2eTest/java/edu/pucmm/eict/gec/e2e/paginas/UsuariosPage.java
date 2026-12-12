package edu.pucmm.eict.gec.e2e.paginas;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Vaadin;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Administración de usuarios (/usuarios). */
public final class UsuariosPage {

    private final Page page;
    private final Vaadin vaadin;

    public UsuariosPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public UsuariosPage abrir() {
        page.navigate(E2EBase.BASE_URL + "/usuarios");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#usuario-nuevo")).isVisible();
        return this;
    }

    /** Crea un usuario con los roles (etiquetas en español, p. ej. "Gestionar préstamos"). */
    public void crear(String username, String nombre, String email, String clave, String... roles) {
        vaadin.clic("usuario-nuevo");
        vaadin.rellenar("usuario-username", username);
        vaadin.rellenar("usuario-nombre", nombre);
        vaadin.rellenar("usuario-email", email);
        vaadin.rellenar("usuario-password", clave);
        for (String rol : roles) {
            page.locator("#usuario-roles vaadin-checkbox").filter(new Locator.FilterOptions().setHasText(rol)).click();
            Vaadin.esperarInactivo(page);
        }
        vaadin.clic("usuario-guardar");
        vaadin.esperarNotificacion("Usuario guardado");
        assertThat(page.locator("#usuario-guardar")).hasCount(0);
    }

    /** Verifica que el usuario aparece en la lista con exactamente esos roles. Columnas: Usuario, Nombre, Correo, Roles. */
    public void esperarUsuario(String username, String nombre, String rolesMostrados) {
        vaadin.esperarFila("usuario-grid", username, nombre, "~", rolesMostrados);
    }
}
