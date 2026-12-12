package edu.pucmm.eict.gec.e2e;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Tracing;

import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Guarda la evidencia de las pruebas que fallan (traza de Playwright y captura de cada pestaña) en
 * {@code build/e2e-artifacts/<clase>/<prueba>/}; si la prueba pasa, descarta la traza.
 *
 * <p>Se ejecuta justo después del método de prueba y antes de los {@code @AfterEach}, cuando el contexto
 * del navegador sigue abierto y {@link ExtensionContext#getExecutionException()} ya conoce el resultado.
 */
public class Evidencia implements AfterTestExecutionCallback {

    @Override
    public void afterTestExecution(ExtensionContext extension) throws Exception {
        E2EBase prueba = (E2EBase) extension.getRequiredTestInstance();
        BrowserContext contexto = prueba.context;
        if (contexto == null) {
            return;
        }
        boolean fallo = extension.getExecutionException().isPresent();
        if (!fallo) {
            contexto.tracing().stop();
            return;
        }
        Path dir = E2EBase.ARTEFACTOS
                .resolve(extension.getRequiredTestClass().getSimpleName())
                .resolve(nombreSeguro(extension.getRequiredTestMethod().getName()));
        Files.createDirectories(dir);
        List<Page> paginas = contexto.pages();
        for (int i = 0; i < paginas.size(); i++) {
            try {
                paginas.get(i).screenshot(new Page.ScreenshotOptions()
                        .setPath(dir.resolve("captura-" + (i + 1) + ".png")).setFullPage(true));
            } catch (RuntimeException e) {
                // pestaña ya cerrada o mostrando un PDF: sin captura, pero se conserva la traza
            }
        }
        contexto.tracing().stop(new Tracing.StopOptions().setPath(dir.resolve("traza.zip")));
        Files.writeString(dir.resolve("error.txt"), String.valueOf(extension.getExecutionException().get()));
        System.err.println("[e2e] Evidencia de la prueba fallida en " + dir);
    }

    private static String nombreSeguro(String nombre) {
        return nombre.replaceAll("[^A-Za-z0-9_.-]", "_");
    }
}
