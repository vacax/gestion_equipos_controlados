package edu.pucmm.eict.gec.e2e.paginas;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Vaadin;
import edu.pucmm.eict.gec.e2e.Vaadin.Fila;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Préstamos activos (/prestamos) e historial (/prestamos/historial). */
public final class PrestamosPage {

    private final Page page;
    private final Vaadin vaadin;

    public PrestamosPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public PrestamosPage abrirActivos() {
        page.navigate(E2EBase.BASE_URL + "/prestamos");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#prestamo-nuevo")).isVisible();
        return this;
    }

    public PrestamosPage abrirHistorial() {
        page.navigate(E2EBase.BASE_URL + "/prestamos/historial");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#historial-filtro")).isVisible();
        return this;
    }

    /**
     * Fila de {@code prestamo-grid} (activos) del solicitante, buscada por matrícula. Columnas: No., Estudiante,
     * Matrícula, Solicitud, Fecha límite, Estado, Pendientes, Acciones.
     */
    public Fila filaActiva(String matricula) {
        abrirActivos();
        vaadin.filtrar("prestamo-filtro", matricula);
        return vaadin.esperarFila("prestamo-grid", "~", "~", matricula);
    }

    /** No hay un préstamo activo con esa matrícula. */
    public void afirmarNoActivo(String matricula) {
        abrirActivos();
        vaadin.filtrar("prestamo-filtro", matricula);
        vaadin.afirmarSinFila("prestamo-grid", "~", "~", matricula);
        assertThat(page.locator("#prestamo-grid")).not().containsText(matricula);
    }

    /** Fila del historial filtrada por matrícula. Mismas columnas que los activos. */
    public Fila filaHistorial(String matricula) {
        abrirHistorial();
        vaadin.filtrar("historial-filtro", matricula);
        return vaadin.esperarFila("historial-grid", "~", "~", matricula);
    }

    public void afirmarNoEnHistorial(String matricula) {
        abrirHistorial();
        vaadin.filtrar("historial-filtro", matricula);
        vaadin.esperarInactivo();
        assertThat(page.locator("#historial-grid")).containsText("No hay préstamos que coincidan");
        vaadin.afirmarSinFila("historial-grid", "~", "~", matricula);
    }
}
