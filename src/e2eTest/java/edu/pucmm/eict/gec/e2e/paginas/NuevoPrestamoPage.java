package edu.pucmm.eict.gec.e2e.paginas;

import java.time.LocalDate;
import java.util.regex.Pattern;

import com.microsoft.playwright.Page;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Response;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Pdf;
import edu.pucmm.eict.gec.e2e.Vaadin;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Formulario de nuevo préstamo (/prestamos/nuevo). */
public final class NuevoPrestamoPage {

    /**
     * Resultado de guardar con éxito: el número del préstamo y el comprobante que el navegador pidió al abrir la
     * pestaña nueva. En Chromium headless esa pestaña no puede mostrar el PDF (queda con URL vacía), así que se
     * captura la respuesta {@code application/pdf} del servidor a nivel de contexto.
     */
    public record Registrado(long id, Pdf comprobante) {
    }

    private static final Pattern URL_DETALLE = Pattern.compile(".*/prestamos/(\\d+)$");

    private final Page page;
    private final Vaadin vaadin;

    public NuevoPrestamoPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public NuevoPrestamoPage abrir() {
        page.navigate(E2EBase.BASE_URL + "/prestamos/nuevo");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#prestamo-guardar")).isVisible();
        return this;
    }

    /** Rellena los datos del solicitante; la fecha de solicitud se fija primero porque la del límite depende de ella. */
    public NuevoPrestamoPage datos(String estudiante, String matricula, LocalDate solicitud, LocalDate limite) {
        vaadin.rellenar("prestamo-nombre", estudiante);
        vaadin.rellenar("prestamo-matricula", matricula);
        vaadin.elegirFecha("prestamo-fecha-solicitud", solicitud);
        vaadin.elegirFecha("prestamo-fecha-limite", limite);
        return this;
    }

    public NuevoPrestamoPage observacion(String texto) {
        vaadin.rellenar("prestamo-observacion", texto);
        return this;
    }

    /** Agrega una línea por serial (exitosa): espera a verla en la lista de líneas. */
    public NuevoPrestamoPage agregarSerial(String serial) {
        vaadin.rellenar("linea-serial", serial);
        vaadin.clic("linea-serial-agregar");
        vaadin.esperarFila("lineas-grid", "Serial", "~", serial);
        return this;
    }

    /** Intenta agregar un serial que debe ser rechazado; devuelve el mensaje de la notificación de error. */
    public String agregarSerialRechazado(String serial, String fragmentoMensaje) {
        vaadin.rellenar("linea-serial", serial);
        vaadin.clic("linea-serial-agregar");
        return vaadin.esperarNotificacion(fragmentoMensaje);
    }

    /** Agrega una línea por cantidad (exitosa). */
    public NuevoPrestamoPage agregarCantidad(String equipo, int cantidad) {
        vaadin.elegirCombo("linea-equipo", equipo);
        vaadin.rellenar("linea-cantidad", String.valueOf(cantidad));
        vaadin.clic("linea-cantidad-agregar");
        vaadin.esperarFila("lineas-grid", "Cantidad", equipo, "-", String.valueOf(cantidad));
        return this;
    }

    /**
     * Flujo de R-24a: elige el equipo (que requiere serial), comprueba que no se pide cantidad y que aparece el
     * selector de seriales, elige la unidad entre los seriales disponibles de ese equipo y la agrega.
     */
    public NuevoPrestamoPage agregarUnidadDeEquipo(String equipo, String serial) {
        elegirEquipoConSerial(equipo);
        vaadin.elegirCombo("linea-unidad", serial);
        vaadin.clic("linea-unidad-agregar");
        vaadin.esperarFila("lineas-grid", "Serial", equipo, serial, "1");
        return this;
    }

    /** Elige un equipo que requiere serial: la cantidad se oculta y aparece el selector de seriales. */
    public NuevoPrestamoPage elegirEquipoConSerial(String equipo) {
        vaadin.elegirCombo("linea-equipo", equipo);
        assertThat(page.locator("#linea-cantidad")).isHidden();
        assertThat(page.locator("#linea-cantidad-agregar")).isHidden();
        assertThat(page.locator("#linea-unidad")).isVisible();
        assertThat(page.locator("#linea-unidad-agregar")).isVisible();
        return this;
    }

    /** Elige un equipo sin serial: se ve la cantidad y no el selector de seriales. */
    public NuevoPrestamoPage elegirEquipoSinSerial(String equipo) {
        vaadin.elegirCombo("linea-equipo", equipo);
        assertThat(page.locator("#linea-cantidad")).isVisible();
        assertThat(page.locator("#linea-cantidad-agregar")).isVisible();
        assertThat(page.locator("#linea-unidad")).isHidden();
        assertThat(page.locator("#linea-unidad-agregar")).isHidden();
        return this;
    }

    /** Seriales que ofrece el selector de unidades del equipo elegido (abre la lista y lee las opciones). */
    public java.util.List<String> serialesOfrecidos() {
        vaadin.esperarInactivo();
        vaadin.control("linea-unidad").click();
        vaadin.esperarInactivo();
        page.locator("vaadin-combo-box-item:visible").first().waitFor();
        java.util.List<String> opciones = page.locator("vaadin-combo-box-item:visible").allInnerTexts().stream()
                .map(String::trim).toList();
        vaadin.control("linea-unidad").press("Escape");
        vaadin.esperarInactivo();
        return opciones;
    }

    /** Intenta agregar una cantidad que debe ser rechazada; devuelve el mensaje de error. */
    public String agregarCantidadRechazada(String equipo, int cantidad, String fragmentoMensaje) {
        vaadin.elegirCombo("linea-equipo", equipo);
        vaadin.rellenar("linea-cantidad", String.valueOf(cantidad));
        vaadin.clic("linea-cantidad-agregar");
        return vaadin.esperarNotificacion(fragmentoMensaje);
    }

    /** Mensaje de error del campo de fecha límite (debe estar marcado como inválido). */
    public String errorFechaLimite() {
        return vaadin.errorDeCampo("prestamo-fecha-limite");
    }

    /**
     * Guarda el préstamo: espera la pestaña nueva con el comprobante, la notificación "Préstamo No. X registrado"
     * y la navegación a {@code prestamos/<id>}. La pestaña del comprobante se cierra.
     */
    public Registrado guardar() {
        vaadin.esperarInactivo();
        // La pestaña nueva pide el PDF; el manejador de respuestas se registra antes del clic.
        Response[] pdfRespuesta = new Response[1];
        java.util.function.Consumer<Response> alRecibir = r -> {
            if (r.headers().getOrDefault("content-type", "").startsWith("application/pdf")) {
                pdfRespuesta[0] = r;
            }
        };
        page.context().onResponse(alRecibir);
        Page comprobante;
        try {
            comprobante = page.context().waitForPage(() -> page.locator("#prestamo-guardar").click());
            page.waitForCondition(() -> pdfRespuesta[0] != null);
        } finally {
            page.context().offResponse(alRecibir);
        }
        String notificacion = vaadin.esperarNotificacion("registrado");
        page.waitForURL(URL_DETALLE);
        Vaadin.esperarInactivo(page);
        var m = URL_DETALLE.matcher(page.url());
        if (!m.matches()) {
            throw new AssertionError("URL inesperada tras guardar: " + page.url());
        }
        long id = Long.parseLong(m.group(1));
        if (!notificacion.contains("Préstamo No. " + id + " registrado")) {
            throw new AssertionError("La notificación \"" + notificacion + "\" no corresponde al préstamo " + id);
        }
        // El navegador no deja leer el cuerpo de esa respuesta (la pestaña la trata como descarga): se pide de nuevo la
        // misma URL con la sesión de la página.
        APIResponse repetida = page.request().get(pdfRespuesta[0].url());
        Registrado resultado = new Registrado(id, new Pdf(repetida.status(), repetida.headers().get("content-type"),
                repetida.headers().getOrDefault("content-disposition", ""), repetida.body()));
        comprobante.close();
        return resultado;
    }

    /** Guarda esperando un error de negocio (el préstamo no se crea y la página no cambia). */
    public String guardarRechazado(String fragmentoMensaje) {
        vaadin.clic("prestamo-guardar");
        String mensaje = vaadin.esperarNotificacion(fragmentoMensaje);
        assertThat(page).hasURL(Pattern.compile(".*/prestamos/nuevo$"));
        return mensaje;
    }
}
