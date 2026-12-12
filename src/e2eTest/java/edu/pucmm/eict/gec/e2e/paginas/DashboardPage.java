package edu.pucmm.eict.gec.e2e.paginas;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Vaadin;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Dashboard (/). */
public final class DashboardPage {

    private final Page page;
    private final Vaadin vaadin;

    public DashboardPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public DashboardPage abrir() {
        page.navigate(E2EBase.BASE_URL + "/");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#dash-equipos")).isVisible();
        return this;
    }

    public long equipos() {
        return numero("dash-equipos");
    }

    public long disponibles() {
        return numero("dash-disponibles");
    }

    public long activos() {
        return numero("dash-activos");
    }

    public long vencidos() {
        return numero("dash-vencidos");
    }

    private long numero(String id) {
        return Long.parseLong(vaadin.texto(id));
    }
}
