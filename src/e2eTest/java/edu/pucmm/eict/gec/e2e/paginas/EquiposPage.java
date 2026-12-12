package edu.pucmm.eict.gec.e2e.paginas;

import java.util.List;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.E2EBase;
import edu.pucmm.eict.gec.e2e.Vaadin;
import edu.pucmm.eict.gec.e2e.Vaadin.Fila;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Catálogo de equipos (/equipos) con sus contadores de inventario. */
public final class EquiposPage {

    /** Contadores mostrados en el grid para un equipo. */
    public record Contadores(long total, long disponible, long prestado) {
    }

    private final Page page;
    private final Vaadin vaadin;

    public EquiposPage(Page page) {
        this.page = page;
        this.vaadin = new Vaadin(page);
    }

    public EquiposPage abrir() {
        page.navigate(E2EBase.BASE_URL + "/equipos");
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#equipo-nuevo")).isVisible();
        return this;
    }

    private void abrirFormulario(String nombre, String categoria, boolean requiereSerial) {
        vaadin.clic("equipo-nuevo");
        vaadin.rellenar("equipo-nombre", nombre);
        vaadin.elegirCombo("equipo-categoria", categoria);
        if (requiereSerial) {
            vaadin.clic("equipo-requiere-serial");
        }
    }

    /** Crea un equipo y espera la confirmación. */
    public void crear(String nombre, String categoria, boolean requiereSerial) {
        abrirFormulario(nombre, categoria, requiereSerial);
        vaadin.clic("equipo-guardar");
        vaadin.esperarNotificacion("Equipo guardado");
        assertThat(page.locator("#equipo-nombre")).hasCount(0);
    }

    /**
     * Intenta crear un equipo cuyo nombre ya existe: devuelve el mensaje de error del campo y cierra el diálogo.
     */
    public String intentarCrearDuplicado(String nombre, String categoria) {
        abrirFormulario(nombre, categoria, false);
        vaadin.clic("equipo-guardar");
        assertThat(page.locator("#equipo-nombre")).hasAttribute("invalid", "");
        String mensaje = (String) page.locator("#equipo-nombre").evaluate("e => e.errorMessage");
        vaadin.clic("equipo-cancelar");
        return mensaje;
    }

    /** Filtra por texto (nombre o categoría). */
    public void filtrar(String texto) {
        vaadin.filtrar("equipo-filtro", texto);
    }

    /** Recarga la pantalla, filtra por el nombre y devuelve la fila del equipo. */
    public Fila fila(String nombre) {
        abrir();
        filtrar(nombre);
        return vaadin.esperarFila("equipo-grid", nombre);
    }

    /** Filas cuyo nombre contiene el texto (tras recargar y filtrar). */
    public List<Fila> filasQueContienen(String texto) {
        abrir();
        filtrar(texto);
        vaadin.esperarFila("equipo-grid", "~" + texto);
        return vaadin.filasGrid("equipo-grid").stream().filter(f -> f.celdas().get(0).contains(texto)).toList();
    }

    /** Total / disponible / prestado actuales del equipo (columnas 3, 4 y 5 del grid). */
    public Contadores contadores(String nombre) {
        List<String> c = fila(nombre).celdas();
        return new Contadores(Long.parseLong(c.get(3)), Long.parseLong(c.get(4)), Long.parseLong(c.get(5)));
    }

    /**
     * Unidades del equipo (diálogo "Unidades", incluye las dadas de baja); espera a que se muestren {@code cantidad}.
     * Columnas: Serial, Estado, Situación, Baja, Generado.
     */
    public List<Fila> unidades(String nombre, int cantidad) {
        Fila f = fila(nombre);
        vaadin.clic(f.idCon("equipo-unidades-"));
        assertThat(page.locator("#unidades-grid")).isVisible();
        List<Fila> filas = vaadin.esperarFilas("unidades-grid", cantidad);
        vaadin.clic("unidades-cerrar");
        return filas;
    }

    /** Seriales de las unidades del equipo (ver {@link #unidades}). */
    public List<String> seriales(String nombre, int cantidad) {
        return unidades(nombre, cantidad).stream().map(x -> x.celdas().get(0)).toList();
    }
}
