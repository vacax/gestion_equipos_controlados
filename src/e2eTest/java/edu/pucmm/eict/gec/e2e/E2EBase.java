package edu.pucmm.eict.gec.e2e;

import java.nio.file.Path;
import java.util.List;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;

import edu.pucmm.eict.gec.e2e.paginas.LoginPage;

/**
 * Base de las pruebas E2E: un {@link Playwright} y un Chromium headless por clase, y un contexto + página
 * nuevos (sesión limpia) por prueba. Si la prueba falla, {@link Evidencia} guarda traza y capturas en
 * {@code build/e2e-artifacts/<clase>/<prueba>/}.
 *
 * <p>Configuración por propiedades de sistema: {@code gec.baseUrl}, {@code gec.adminUser},
 * {@code gec.adminPassword} (obligatoria, sin valor por defecto) y {@code gec.artifactsDir}.
 */
@Tag("e2e")
@ExtendWith(Evidencia.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class E2EBase {

    public static final String BASE_URL = System.getProperty("gec.baseUrl", "http://localhost:8080")
            .replaceAll("/+$", "");
    public static final String ADMIN_USUARIO = System.getProperty("gec.adminUser", "admin");
    public static final Path ARTEFACTOS = Path.of(System.getProperty("gec.artifactsDir", "build/e2e-artifacts"));

    private Playwright playwright;
    private Browser browser;

    private final List<BrowserContext> contextosExtra = new java.util.concurrent.CopyOnWriteArrayList<>();

    protected BrowserContext context;
    protected Page page;
    protected Vaadin vaadin;
    /** Datos con sufijo único de la prueba en curso. */
    protected Datos datos;

    @BeforeAll
    void abrirNavegador() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true)
                .setArgs(List.of("--disable-dev-shm-usage")));
    }

    @AfterAll
    void cerrarNavegador() {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    @BeforeEach
    void abrirContexto() {
        datos = Datos.nuevos();
        context = nuevoContexto();
        page = context.newPage();
        vaadin = new Vaadin(page);
    }

    @AfterEach
    void cerrarContexto() {
        contextosExtra.forEach(BrowserContext::close);
        contextosExtra.clear();
        if (context != null) {
            context.close();
        }
    }

    /** Contexto con la configuración común; sirve también para abrir una segunda sesión en la misma prueba. */
    protected BrowserContext nuevoContextoExtra() {
        BrowserContext ctx = nuevoContexto();
        contextosExtra.add(ctx);
        return ctx;
    }

    private BrowserContext nuevoContexto() {
        BrowserContext ctx = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(1366, 768)
                .setLocale("es-DO")
                .setTimezoneId("America/Santo_Domingo"));
        ctx.setDefaultTimeout(15_000);
        ctx.setDefaultNavigationTimeout(30_000);
        ctx.tracing().start(new com.microsoft.playwright.Tracing.StartOptions()
                .setScreenshots(true).setSnapshots(true).setSources(false));
        return ctx;
    }

    // ------------------------------------------------------------------ utilidades

    /** Contraseña del administrador: obligatoria, se pasa como {@code -Dgec.adminPassword} (desde GEC_ADMIN_PASSWORD). */
    protected static String adminClave() {
        String clave = System.getProperty("gec.adminPassword");
        if (clave == null || clave.isBlank()) {
            throw new IllegalStateException("Falta la propiedad gec.adminPassword (variable GEC_ADMIN_PASSWORD)");
        }
        return clave;
    }

    /** Abre una ruta de la aplicación (relativa a la base) y espera a que Vaadin quede inactivo. */
    protected void ir(String ruta) {
        page.navigate(BASE_URL + "/" + ruta.replaceAll("^/+", ""));
        Vaadin.esperarInactivo(page);
    }

    protected void entrarComoAdmin() {
        new LoginPage(page).entrar(ADMIN_USUARIO, adminClave());
    }

    /**
     * Limpieza de mejor esfuerzo: recibe por completo un préstamo (p. ej. uno vencido) para que no quede
     * ocupando el dashboard ni el inventario de otras pruebas si la prueba falla a mitad.
     */
    protected void liberarPrestamo(long id) {
        try {
            var recepcion = new edu.pucmm.eict.gec.e2e.paginas.RecibirPrestamoPage(page).abrir(id);
            if ("PRESTADO".equals(recepcion.estado())) {
                recepcion.recibirTodo();
            }
        } catch (RuntimeException | AssertionError e) {
            System.err.println("[e2e] No se pudo liberar el préstamo " + id + ": " + e.getMessage());
        }
    }
}
