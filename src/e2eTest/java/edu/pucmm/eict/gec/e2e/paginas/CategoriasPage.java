package edu.pucmm.eict.gec.e2e.paginas;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Vaadin;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Catálogo de categorías (/categorias). */
public final class CategoriasPage {

    private final Page page;
    private final Vaadin vaadin;

    public CategoriasPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public CategoriasPage abrir() {
        page.navigate(E2EBase.BASE_URL + "/categorias");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#categoria-nueva")).isVisible();
        return this;
    }

    /** Crea una categoría y espera la confirmación. */
    public void crear(String nombre) {
        vaadin.clic("categoria-nueva");
        vaadin.rellenar("categoria-nombre", nombre);
        vaadin.clic("categoria-guardar");
        vaadin.esperarNotificacion("Categoría guardada");
        assertThat(page.locator("#categoria-nombre")).hasCount(0);
    }

    public boolean listada(String nombre) {
        abrir();
        return vaadin.celdaContiene("categoria-grid", nombre) || buscarEnGrid(nombre);
    }

    private boolean buscarEnGrid(String nombre) {
        try {
            vaadin.esperarFila("categoria-grid", nombre);
            return true;
        } catch (AssertionError e) {
            return false;
        }
    }
}
