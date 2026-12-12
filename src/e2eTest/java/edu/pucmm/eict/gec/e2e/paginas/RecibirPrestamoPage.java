package edu.pucmm.eict.gec.e2e.paginas;

import java.util.List;
import java.util.regex.Pattern;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Vaadin;
import edu.pucmm.eict.gec.e2e.Vaadin.Fila;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Detalle y recepción de un préstamo (/prestamos/&lt;id&gt;). */
public final class RecibirPrestamoPage {

    private final Page page;
    private final Vaadin vaadin;

    public RecibirPrestamoPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public RecibirPrestamoPage abrir(long id) {
        page.navigate(E2EBase.BASE_URL + "/prestamos/" + id);
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#prestamo-estado")).isVisible();
        return this;
    }

    /** {@code PRESTADO} o {@code DEVUELTO}. */
    public String estado() {
        return vaadin.texto("prestamo-estado");
    }

    public void esperarEstado(String esperado) {
        vaadin.esperarTexto("prestamo-estado", esperado);
    }

    /** Líneas del préstamo. Columnas: Equipo, Serial, Estado, Recibido por, Recepción, Nota, Acciones. */
    public List<Fila> lineas() {
        Vaadin.esperarInactivo(page);
        return vaadin.filasGrid("detalle-grid");
    }

    /** Seriales de todas las unidades del préstamo, en el orden de la lista. */
    public List<String> seriales() {
        return lineas().stream().map(f -> f.celdas().get(1)).toList();
    }

    private Fila linea(String serial) {
        return vaadin.esperarFila("detalle-grid", "~", serial);
    }

    /** Recibe la unidad en buen estado. */
    public void recibirBueno(String serial) {
        Fila f = linea(serial);
        vaadin.clic(f.idCon("detalle-recibir-"));
        vaadin.esperarNotificacion("Unidad recibida (resultado: Bueno)");
        vaadin.esperarFila("detalle-grid", "~", serial, "Bueno");
    }

    /** Intenta recibir como dañada sin escribir la nota: el diálogo marca el campo inválido y no cierra. */
    public String intentarDanadoSinNota(String serial) {
        Fila f = linea(serial);
        vaadin.clic(f.idCon("detalle-danado-"));
        vaadin.clic("anomalia-confirmar");
        assertThat(page.locator("#anomalia-nota")).hasAttribute("invalid", "");
        String mensaje = (String) page.locator("#anomalia-nota").evaluate("e => e.errorMessage");
        // La unidad sigue pendiente
        vaadin.esperarFila("detalle-grid", "~", serial, "Pendiente");
        return mensaje;
    }

    /** Continúa en el diálogo abierto por {@link #intentarDanadoSinNota}: escribe la nota y confirma. */
    public void confirmarAnomaliaConNota(String serial, String nota) {
        vaadin.rellenar("anomalia-nota", nota);
        vaadin.clic("anomalia-confirmar");
        vaadin.esperarNotificacion("Unidad recibida (resultado: Dañado)");
        assertThat(page.locator("#anomalia-nota")).hasCount(0);
        vaadin.esperarFila("detalle-grid", "~", serial, "Dañado");
    }

    public void recibirTodo() {
        vaadin.clic("recibir-todo");
        vaadin.clic("recibir-todo-confirmar");
        vaadin.esperarNotificacion("recibido por completo");
        esperarEstado("DEVUELTO");
    }

    /** Valor del campo del encabezado (p. ej. "Fecha límite") tal como se muestra en la información del préstamo. */
    public String info() {
        return vaadin.texto("prestamo-detalle-info");
    }

    public static Pattern urlDetalle(long id) {
        return Pattern.compile(".*/prestamos/" + id + "$");
    }
}
