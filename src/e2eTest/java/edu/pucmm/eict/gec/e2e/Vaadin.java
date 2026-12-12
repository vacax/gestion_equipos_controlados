package edu.pucmm.eict.gec.e2e;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.options.WaitForSelectorState;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Ayudas para interactuar con componentes Vaadin 25 desde Playwright.
 *
 * <p><b>Espera</b>: nunca se duerme. Tras cada acción se espera a que todos los clientes Flow
 * ({@code window.Vaadin.Flow.clients}) estén inactivos durante varios ciclos consecutivos.
 *
 * <p><b>Grids</b>: {@code vaadin-grid} virtualiza las filas (solo existen en el DOM las visibles). Se leen
 * recorriendo {@code shadowRoot > tbody > tr > td > slot} y tomando el nodo asignado al slot
 * ({@code vaadin-grid-cell-content}, en el DOM ligero), que es API estándar de Shadow DOM y no depende de
 * propiedades privadas del grid. Cada fila se devuelve con el texto de sus celdas (en orden visual de
 * columnas) y los {@code id} de los componentes que contiene (botones por fila). Si la fila buscada no está
 * renderizada, {@link #esperarFila} desplaza el grid con la API pública {@code scrollToIndex}.
 */
public final class Vaadin {

    /** Una fila renderizada del grid: índice de fila, texto de cada celda e ids de sus componentes internos. */
    public record Fila(int indice, List<String> celdas, List<String> ids) {
        public String texto() {
            return String.join(" | ", celdas);
        }

        /** El id (de un botón de la fila) que empieza por el prefijo dado, p. ej. {@code equipo-unidades-}. */
        public String idCon(String prefijo) {
            return ids.stream().filter(i -> i.startsWith(prefijo)).findFirst()
                    .orElseThrow(() -> new AssertionError("La fila no tiene un id " + prefijo + "*: " + this));
        }

        /** Sufijo numérico del id que empieza por el prefijo (p. ej. el id del equipo en {@code equipo-editar-12}). */
        public long idNumerico(String prefijo) {
            return Long.parseLong(idCon(prefijo).substring(prefijo.length()));
        }
    }

    private static final String ESTADO_INACTIVO = """
            () => {
              const inactivo = () => {
                const f = window.Vaadin && window.Vaadin.Flow;
                const cs = f && f.clients ? Object.values(f.clients) : [];
                return cs.length > 0 && cs.every(c => !c.isActive());
              };
              return new Promise(resolve => {
                let seguidos = 0;
                const paso = () => {
                  seguidos = inactivo() ? seguidos + 1 : 0;
                  if (seguidos >= 3) { resolve(true); } else { setTimeout(paso, 20); }
                };
                paso();
              });
            }""";

    /** Instantánea de las filas renderizadas de un grid; se reutiliza dentro de otras funciones JS. */
    private static final String JS_FILAS = """
            const filasDe = (g) => [...g.shadowRoot.querySelectorAll('tbody tr')]
              .filter(tr => !tr.hidden && tr.querySelector('td'))
              .map(tr => {
                const celdas = [...tr.querySelectorAll('td')].map(td => {
                  const slot = td.querySelector('slot');
                  const nodos = slot ? slot.assignedNodes({flatten: true}) : [];
                  const el = nodos.find(n => n.nodeType === 1);
                  return el ? el.innerText.trim() : '';
                });
                const ids = [...tr.querySelectorAll('td')].flatMap(td => {
                  const slot = td.querySelector('slot');
                  const el = slot ? slot.assignedNodes({flatten: true}).find(n => n.nodeType === 1) : null;
                  return el ? [...el.querySelectorAll('[id]')].map(e => e.id) : [];
                });
                return {indice: Number(tr.index), celdas, ids};
              })
              .filter(f => !Number.isNaN(f.indice))
              .sort((a, b) => a.indice - b.indice);
            """;

    private static final String JS_SNAPSHOT = "id => { " + JS_FILAS + " const g = document.getElementById(id); return g ? filasDe(g) : []; }";

    /** Devuelve true si alguna fila contiene (en orden) las celdas esperadas; se reevalúa solo en el navegador. */
    private static final String JS_COINCIDE = "args => { " + JS_FILAS + """
              const g = document.getElementById(args.id);
              if (!g) return false;
              const igual = (celda, esp) => esp.startsWith('~') ? celda.includes(esp.substring(1)) : celda === esp;
              return filasDe(g).some(f => {
                let i = 0;
                for (const c of f.celdas) { if (i < args.esperadas.length && igual(c, args.esperadas[i])) i++; }
                return i === args.esperadas.length;
              });
            }""";

    private final Page page;

    public Vaadin(Page page) {
        this.page = page;
    }

    // ------------------------------------------------------------------ espera

    /** Espera (sin dormir) a que todos los clientes Flow queden inactivos. */
    public static void esperarInactivo(Page page) {
        page.waitForFunction(ESTADO_INACTIVO, null, new Page.WaitForFunctionOptions().setTimeout(20_000));
    }

    public void esperarInactivo() {
        esperarInactivo(page);
    }

    // ----------------------------------------------------------------- campos

    /** Control interno (input o textarea) de un campo Vaadin identificado por el id de su host. */
    public Locator control(String id) {
        return page.locator("#" + id + " input, #" + id + " textarea").first();
    }

    /** Escribe en un TextField/IntegerField/TextArea/PasswordField y confirma el cambio (blur) en el servidor. */
    public void rellenar(String id, String texto) {
        esperarInactivo();
        Locator c = control(id);
        c.fill(texto);
        c.blur();
        esperarInactivo();
    }

    /**
     * Escribe en un campo de filtro con {@code ValueChangeMode.LAZY} (los filtros de equipos, préstamos e
     * historial). Esos campos envían el valor al servidor tras un retardo propio del cliente que
     * {@code isActive()} no ve, así que se espera la respuesta UIDL del servidor, que es lo que realmente
     * actualiza el grid. El texto debe ser distinto del valor actual.
     */
    public void filtrar(String id, String texto) {
        esperarInactivo();
        Locator c = control(id);
        page.waitForResponse(r -> r.url().contains("v-r=uidl") && "POST".equals(r.request().method()), () -> {
            c.fill(texto);
            c.blur();
        });
        esperarInactivo();
    }

    /**
     * Elige una opción de un ComboBox con la secuencia segura de docs/ids-ui.md: clic, esperar, escribir,
     * esperar, clic en la opción, esperar y comprobar que quedó seleccionada.
     */
    public void elegirCombo(String id, String textoOpcion) {
        esperarInactivo();
        Locator input = control(id);
        input.click();
        esperarInactivo();
        input.fill(textoOpcion);
        esperarInactivo();
        Locator opcion = page.locator("vaadin-combo-box-item:visible").filter(new Locator.FilterOptions().setHasText(textoOpcion)).first();
        opcion.click();
        esperarInactivo();
        assertThat(control(id)).not().hasValue("");
    }

    /** Escribe una fecha dd/MM/yyyy en un DatePicker y confirma con Enter. */
    public void elegirFecha(String id, LocalDate fecha) {
        esperarInactivo();
        Locator input = control(id);
        input.click();
        input.fill(Fechas.formatear(fecha));
        input.press("Enter");
        esperarInactivo();
        assertThat(input).hasValue(Fechas.formatear(fecha));
    }

    /**
     * Clic en el elemento visible con ese id. Se filtra por visibilidad porque el grid conserva, en filas
     * ocultas de su reserva de filas reciclables, copias de botones con el mismo id.
     */
    /** Mensaje de error de un campo marcado como inválido ({@code errorMessage} del componente). */
    public String errorDeCampo(String id) {
        assertThat(page.locator("#" + id)).hasAttribute("invalid", "");
        return (String) page.locator("#" + id).evaluate("e => e.errorMessage");
    }

    public void clic(String id) {
        esperarInactivo();
        page.locator("#" + id + ":visible").click();
        esperarInactivo();
    }

    public Locator elemento(String id) {
        return page.locator("#" + id);
    }

    // --------------------------------------------------------- notificaciones

    /** Textos de las notificaciones actualmente visibles. */
    public List<String> notificaciones() {
        return page.locator("vaadin-notification-card").allInnerTexts().stream()
                .map(String::trim).filter(t -> !t.isEmpty()).toList();
    }

    /** Espera hasta 8 s a que aparezca una notificación con el texto indicado. */
    public boolean notificacionContiene(String texto) {
        try {
            page.locator("vaadin-notification-card").filter(new Locator.FilterOptions().setHasText(texto)).first()
                    .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(8_000));
            return true;
        } catch (PlaywrightException e) {
            return false;
        }
    }

    /** Falla (mostrando las notificaciones vistas) si no aparece una notificación con el texto; devuelve el texto completo. */
    public String esperarNotificacion(String texto) {
        if (!notificacionContiene(texto)) {
            throw new AssertionError("No apareció una notificación con \"" + texto + "\". Visibles: " + notificaciones());
        }
        return notificaciones().stream().filter(t -> t.contains(texto)).findFirst().orElse(texto);
    }

    // ------------------------------------------------------------------ grids

    /** Filas actualmente renderizadas del grid (puede no ser todo el contenido si el grid es largo). */
    @SuppressWarnings("unchecked")
    public List<Fila> filasGrid(String idGrid) {
        List<Object> crudo = (List<Object>) page.evaluate(JS_SNAPSHOT, idGrid);
        List<Fila> filas = new ArrayList<>();
        for (Object o : crudo) {
            java.util.Map<String, Object> m = (java.util.Map<String, Object>) o;
            filas.add(new Fila(((Number) m.get("indice")).intValue(), (List<String>) m.get("celdas"),
                    (List<String>) m.get("ids")));
        }
        return filas;
    }

    /** ¿Alguna celda renderizada del grid contiene el texto? */
    public boolean celdaContiene(String idGrid, String texto) {
        return filasGrid(idGrid).stream().anyMatch(f -> f.celdas().stream().anyMatch(c -> c.contains(texto)));
    }

    /**
     * Espera a que exista una fila cuyas celdas contengan, en ese orden, los textos esperados. Cada texto
     * debe igualar la celda completa; si empieza por {@code ~} basta con que la celda lo contenga.
     * Si no está renderizada, recorre el grid desplazándolo. Falla con un volcado de las filas vistas.
     */
    public Fila esperarFila(String idGrid, String... esperadas) {
        esperarInactivo();
        if (!coincideAhora(idGrid, esperadas, 4_000)) {
            // Puede estar fuera de la ventana renderizada (grids largos o paginados en el servidor).
            Optional<Fila> hallada = recorrer(idGrid, esperadas);
            if (hallada.isPresent()) {
                return hallada.get();
            }
            if (!coincideAhora(idGrid, esperadas, 6_000)) {
                throw new AssertionError("No hay fila con " + List.of(esperadas) + " en #" + idGrid
                        + ". Filas renderizadas: " + filasGrid(idGrid).stream().map(Fila::texto).toList());
            }
        }
        return filasGrid(idGrid).stream().filter(f -> coincide(f, esperadas)).findFirst().orElseThrow();
    }

    /** Espera a que el grid tenga exactamente {@code n} filas renderizadas (para grids cortos que caben sin desplazarse). */
    public List<Fila> esperarFilas(String idGrid, int n) {
        esperarInactivo();
        try {
            page.waitForFunction("args => { " + JS_FILAS + " const g = document.getElementById(args.id);"
                    + " return !!g && filasDe(g).length === args.n; }",
                    java.util.Map.of("id", idGrid, "n", n), new Page.WaitForFunctionOptions().setTimeout(8_000));
        } catch (PlaywrightException e) {
            throw new AssertionError("Se esperaban " + n + " filas en #" + idGrid + " y hay: "
                    + filasGrid(idGrid).stream().map(Fila::texto).toList(), e);
        }
        return filasGrid(idGrid);
    }

    /** Verifica que NO hay una fila con esas celdas (tras dejar que el grid se estabilice). */
    public void afirmarSinFila(String idGrid, String... esperadas) {
        esperarInactivo();
        Optional<Fila> hallada = filasGrid(idGrid).stream().filter(f -> coincide(f, esperadas)).findFirst();
        if (hallada.isEmpty()) {
            hallada = recorrer(idGrid, esperadas);
        }
        if (hallada.isPresent()) {
            throw new AssertionError("No debía haber una fila con " + List.of(esperadas) + " en #" + idGrid
                    + " pero existe: " + hallada.get().texto());
        }
    }

    private boolean coincideAhora(String idGrid, String[] esperadas, double timeoutMs) {
        try {
            page.waitForFunction(JS_COINCIDE, java.util.Map.of("id", idGrid, "esperadas", List.of(esperadas)),
                    new Page.WaitForFunctionOptions().setTimeout(timeoutMs));
            return true;
        } catch (PlaywrightException e) {
            return false;
        }
    }

    private static boolean coincide(Fila f, String[] esperadas) {
        int i = 0;
        for (String c : f.celdas()) {
            if (i < esperadas.length && (esperadas[i].startsWith("~") ? c.contains(esperadas[i].substring(1)) : c.equals(esperadas[i]))) {
                i++;
            }
        }
        return i == esperadas.length;
    }

    /** Desplaza el grid hasta el final buscando la fila; deja el grid de nuevo arriba. */
    private Optional<Fila> recorrer(String idGrid, String[] esperadas) {
        Locator grid = page.locator("#" + idGrid);
        int ultimo = -1;
        try {
            for (int vueltas = 0; vueltas < 200; vueltas++) {
                List<Fila> filas = filasGrid(idGrid);
                Optional<Fila> hallada = filas.stream().filter(f -> coincide(f, esperadas)).findFirst();
                if (hallada.isPresent()) {
                    return hallada;
                }
                int maximo = filas.stream().mapToInt(Fila::indice).max().orElse(-1);
                if (maximo <= ultimo) {
                    return Optional.empty();
                }
                ultimo = maximo;
                grid.evaluate("(g, i) => g.scrollToIndex(i)", maximo);
                esperarInactivo();
                page.evaluate("() => new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r)))");
            }
            return Optional.empty();
        } finally {
            grid.evaluate("g => g.scrollToIndex(0)");
        }
    }

    /** Texto de un elemento (p. ej. {@code prestamo-estado}), sin espacios sobrantes. */
    public String texto(String id) {
        return page.locator("#" + id).innerText().trim();
    }

    /** Espera a que el elemento muestre exactamente ese texto. */
    public void esperarTexto(String id, String esperado) {
        assertThat(page.locator("#" + id)).hasText(esperado);   // texto completo, espacios normalizados
    }
}
