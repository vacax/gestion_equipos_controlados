package edu.pucmm.eict.gec.e2e.paginas;

import java.util.List;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Pdf;
import edu.pucmm.eict.gec.e2e.Vaadin;
import edu.pucmm.eict.gec.e2e.Vaadin.Fila;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Movimientos de inventario (/movimientos): entradas, salidas e historial. */
public final class MovimientosPage {

    private final Page page;
    private final Vaadin vaadin;

    public MovimientosPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public MovimientosPage abrir() {
        page.navigate(E2EBase.BASE_URL + "/movimientos");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#entrada-abrir")).isVisible();
        return this;
    }

    /** Registra la entrada y devuelve la constancia que la aplicación abre sola en una pestaña nueva (R-17). */
    public Pdf entradaSinSerial(String equipo, int cantidad, String comentario) {
        vaadin.clic("entrada-abrir");
        vaadin.elegirCombo("entrada-equipo", equipo);
        assertThat(page.locator("#entrada-seriales")).isHidden();
        vaadin.rellenar("entrada-cantidad", String.valueOf(cantidad));
        vaadin.rellenar("entrada-comentario", comentario);
        return guardarConConstancia("entrada-guardar", "Entrada registrada");
    }

    /** Registra la entrada con seriales y devuelve la constancia abierta automáticamente. */
    public Pdf entradaConSeriales(String equipo, List<String> seriales, String comentario) {
        completarEntradaConSeriales(equipo, seriales, comentario, false);
        return guardarConConstancia("entrada-guardar", "Entrada registrada");
    }

    /** Pulsa guardar esperando la pestaña con la constancia y la notificación de éxito. */
    private Pdf guardarConConstancia(String idBoton, String notificacion) {
        vaadin.esperarInactivo();
        Pdf constancia = Pdf.alAbrirPestana(page, () -> page.locator("#" + idBoton).click());
        vaadin.esperarNotificacion(notificacion);
        assertThat(page.locator("#" + idBoton)).hasCount(0);
        return constancia;
    }

    /** Descarga la constancia de una fila del historial con su acción "Constancia" (R-17). */
    public Pdf constanciaDe(Fila fila) {
        return Pdf.descargar(page, fila.idCon("movimiento-constancia-"));
    }

    /** Entrada con seriales que debe fallar: devuelve el mensaje de error y cierra el diálogo. */
    public String entradaConSerialesRechazada(String equipo, List<String> seriales) {
        completarEntradaConSeriales(equipo, seriales, "debe fallar", true);
        String mensaje = vaadin.esperarNotificacion("Ya existen en el sistema los seriales");
        vaadin.clic("entrada-cancelar");
        return mensaje;
    }

    private void completarEntradaConSeriales(String equipo, List<String> seriales, String comentario, boolean guardar) {
        vaadin.clic("entrada-abrir");
        vaadin.elegirCombo("entrada-equipo", equipo);
        assertThat(page.locator("#entrada-cantidad")).isHidden();
        vaadin.rellenar("entrada-seriales", String.join("\n", seriales));
        vaadin.rellenar("entrada-comentario", comentario);
        if (guardar) {
            vaadin.clic("entrada-guardar");
        }
    }

    /** Da de baja la unidad con ese serial indicando el motivo; devuelve la constancia abierta automáticamente. */
    public Pdf salida(String serial, String motivo) {
        vaadin.clic("salida-abrir");
        vaadin.elegirCombo("salida-unidad", serial);
        vaadin.rellenar("salida-comentario", motivo);
        return guardarConConstancia("salida-guardar", "Salida registrada");
    }

    /**
     * Espera una fila del historial de movimientos (más recientes primero). Los textos se comparan en orden con
     * las columnas Fecha, Tipo, Equipo, Serial, Cantidad, Comentario, Usuario (ver {@link Vaadin#esperarFila}).
     */
    public Fila esperarMovimiento(String... celdas) {
        return vaadin.esperarFila("movimiento-grid", celdas);
    }
}
