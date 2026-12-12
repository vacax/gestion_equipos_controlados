package edu.pucmm.eict.gec.e2e.paginas;

import java.util.List;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Pdf;
import edu.pucmm.eict.gec.e2e.Vaadin;
import edu.pucmm.eict.gec.e2e.Vaadin.Fila;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Trazabilidad de una unidad (/trazabilidad y /trazabilidad/&lt;serial&gt;). */
public final class TrazabilidadPage {

    private final Page page;
    private final Vaadin vaadin;

    public TrazabilidadPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public TrazabilidadPage abrir() {
        page.navigate(E2EBase.BASE_URL + "/trazabilidad");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#traza-serial")).isVisible();
        return this;
    }

    /** Escribe el serial y pulsa Buscar. */
    public TrazabilidadPage buscar(String serial) {
        vaadin.rellenar("traza-serial", serial);
        vaadin.clic("traza-buscar");
        assertThat(page.locator("#traza-eventos")).isVisible();
        return this;
    }

    /** Búsqueda que debe fallar: devuelve el mensaje de error. */
    public String buscarRechazado(String serial, String fragmento) {
        vaadin.rellenar("traza-serial", serial);
        vaadin.clic("traza-buscar");
        return vaadin.esperarNotificacion(fragmento);
    }

    /** Texto de la tarjeta del estado actual (p. ej. "Prestada a ..." o "De baja (Dañado)"). */
    public String estado() {
        Vaadin.esperarInactivo(page);
        return vaadin.texto("traza-estado");
    }

    public void esperarEstado(String fragmento) {
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#traza-estado")).containsText(fragmento);
    }

    /** Texto de la tarjeta de datos de la unidad. */
    public String info() {
        return vaadin.texto("traza-info");
    }

    /** Eventos de la línea de tiempo. Columnas: Fecha, Evento, Detalle, Usuario, Enlaces. */
    public List<Fila> eventos(int cantidad) {
        return vaadin.esperarFilas("traza-eventos", cantidad);
    }

    /** Descarga la ficha PDF (R-65) con el botón "Imprimir ficha". */
    public Pdf ficha() {
        return Pdf.descargar(page, "traza-imprimir");
    }
}
