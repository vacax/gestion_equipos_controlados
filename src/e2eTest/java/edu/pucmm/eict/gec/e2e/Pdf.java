package edu.pucmm.eict.gec.e2e;

import java.io.IOException;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.APIResponse;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

/** Descarga de PDF con la sesión de la página (cookies incluidas) y extracción de su texto con PDFBox. */
public record Pdf(int estado, String tipo, String disposicion, byte[] bytes) {

    /** Pide el {@code href} del enlace identificado por {@code idEnlace} usando la sesión de la página. */
    public static Pdf descargar(Page page, String idEnlace) {
        Locator enlace = page.locator("#" + idEnlace);
        String url = (String) enlace.evaluate("a => a.href");
        APIResponse r = page.request().get(url);
        return new Pdf(r.status(), r.headers().getOrDefault("content-type", ""),
                r.headers().getOrDefault("content-disposition", ""), r.body());
    }

    public boolean esPdf() {
        return bytes.length > 4 && new String(bytes, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1).equals("%PDF");
    }

    /** Texto completo del PDF (todas las páginas), con los saltos de línea normalizados a espacios simples. */
    public String texto() {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(doc).replaceAll("\\s+", " ").trim();
        } catch (IOException e) {
            throw new AssertionError("El contenido no es un PDF legible", e);
        }
    }

    /** Igual que {@link #texto()} pero sin ningún espacio: tolera que el PDF parta un serial al final de línea. */
    public String textoSinEspacios() {
        return texto().replaceAll("\\s", "");
    }

    /** Lee un PDF ya guardado en disco (p. ej. una descarga de Playwright). */
    public static Pdf deArchivo(java.nio.file.Path ruta, String nombre) {
        try {
            return new Pdf(200, "application/pdf", nombre, java.nio.file.Files.readAllBytes(ruta));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    public int paginas() {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            return doc.getNumberOfPages();
        } catch (IOException e) {
            throw new AssertionError("El contenido no es un PDF legible", e);
        }
    }
}
