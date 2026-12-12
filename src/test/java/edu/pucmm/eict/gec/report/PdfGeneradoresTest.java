package edu.pucmm.eict.gec.report;

import static edu.pucmm.eict.gec.report.PdfPruebas.GENERADO;
import static edu.pucmm.eict.gec.report.PdfPruebas.ocurrencias;
import static edu.pucmm.eict.gec.report.PdfPruebas.paginas;
import static edu.pucmm.eict.gec.report.PdfPruebas.texto;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PdfGeneradoresTest {

    @Test
    @DisplayName("R-60: comprobante de préstamo con encabezado, datos, tabla, firmas y paginación")
    void comprobantePrestamo() {
        byte[] pdf = ComprobantePrestamoPdf.prestamo(PdfPruebas.detalleMixto(), GENERADO);

        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        String t = texto(pdf);
        assertThat(t).contains("Pontificia Universidad Católica Madre y Maestra", "Gestión de Equipos Controlados",
                "Comprobante de Préstamo", "Generado: 10/03/2026 09:30", "Préstamo No.:", "15", "María Núñez",
                "2019-0123", "01/03/2026", "08/03/2026", "Prestado", "Proyecto de graduación",
                "Equipo", "Serial", "Estado", "LAP-0001", "CAM-7788", "HDMI-0042", "Pendiente", "Devuelto",
                "Entregado por: admin", "Recibido por (estudiante)", "Página 1 de 1");
    }

    @Test
    @DisplayName("R-61: recepción muestra resultado, nota, quién recibió, fecha y resumen")
    void comprobanteRecepcion() {
        byte[] pdf = ComprobantePrestamoPdf.recepcion(PdfPruebas.detalleMixto(), GENERADO);

        String t = texto(pdf);
        assertThat(t).contains("Comprobante de Recepción", "Devuelto", "Resultado", "Recibido por",
                "Fecha de devolución", "Nota", "Dañado", "Perdido", "Pantalla rota", "No apareció", "juan.perez",
                "09/03/2026 14:05", "LAP-0001", "Unidades: 3 · Pendientes: 1", "Entregado por: admin",
                "Recibido por (estudiante)");
    }

    @Test
    @DisplayName("Un préstamo devuelto en buen estado y sin datos opcionales se imprime con guiones")
    void sinDatosOpcionales() {
        var lineas = List.of(PdfPruebas.linea(1, "Mouse", "M-1", true, edu.pucmm.eict.gec.domain.ResultadoDevolucion.BUENO,
                null, null, " "));
        var p = new edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto(1L, "Pedro", "1", null, null, null,
                edu.pucmm.eict.gec.domain.EstadoPrestamo.DEVUELTO, false, 0, null, lineas);

        String t = texto(ComprobantePrestamoPdf.recepcion(p, GENERADO));

        assertThat(t).contains("Devuelto", "Bueno", "Unidades: 1 · Pendientes: 0", "Entregado por: -");
    }

    @Test
    @DisplayName("R-62: vencidos muestra días de atraso y total")
    void listadoVencidos() {
        String t = texto(ListadoPrestamosPdf.generar(PdfPruebas.resumenes(), true, GENERADO));

        assertThat(t).contains("Préstamos Vencidos", "Generado: 10/03/2026 09:30", "Matrícula", "Fecha límite",
                "Días de atraso", "Unidades pendientes", "Ana Pérez", "2020-0001", "01/02/2026", "20/02/2026", "18",
                "Luis Peña", "Total de préstamos: 2");
    }

    @Test
    @DisplayName("R-62: activos no muestra la columna de días de atraso")
    void listadoActivos() {
        String t = texto(ListadoPrestamosPdf.generar(PdfPruebas.resumenes(), false, GENERADO));

        assertThat(t).contains("Préstamos Activos", "Ana Pérez", "Total de préstamos: 2")
                .doesNotContain("Días de atraso");
    }

    @Test
    @DisplayName("R-62: listado vacío muestra el mensaje")
    void listadoVacio() {
        String t = texto(ListadoPrestamosPdf.generar(List.of(), true, GENERADO));

        assertThat(t).contains("Préstamos Vencidos", "No hay préstamos para mostrar.")
                .doesNotContain("Total de préstamos");
    }

    @Test
    @DisplayName("80 líneas ocupan varias páginas y la cabecera de la tabla se repite en cada una")
    void variasPaginas() {
        byte[] pdf = ComprobantePrestamoPdf.prestamo(PdfPruebas.detalleGrande(), GENERADO);

        int paginas = paginas(pdf);
        String t = texto(pdf);
        assertThat(paginas).isGreaterThan(1);
        assertThat(t).contains("CBL-0001", "CBL-0080", "Página " + paginas + " de " + paginas);
        // Cada página con filas repite la cabecera (la última puede contener solo las firmas).
        assertThat(ocurrencias(t, "Serial")).isGreaterThanOrEqualTo(paginas - 1).isGreaterThanOrEqualTo(2);
        assertThat(ocurrencias(t, "Equipo Serial Estado")).isEqualTo(ocurrencias(t, "Serial"));
    }

    @Test
    @DisplayName("El logo está presente como imagen en la primera página")
    void logo() throws IOException {
        byte[] pdf = ComprobantePrestamoPdf.prestamo(PdfPruebas.detalleMixto(), GENERADO);

        try (PDDocument doc = PdfPruebas.cargar(pdf)) {
            PDResources recursos = doc.getPage(0).getResources();
            int imagenes = 0;
            for (COSName n : recursos.getXObjectNames()) {
                PDXObject x = recursos.getXObject(n);
                if (x instanceof PDImageXObject img) {
                    imagenes++;
                    assertThat(img.getWidth()).isEqualTo(800);
                }
            }
            assertThat(imagenes).isGreaterThanOrEqualTo(1);
        }
    }

    @Test
    @DisplayName("Genera muestras en build/reportes-muestra para revisión visual")
    void muestras() throws IOException {
        Path dir = Path.of("build", "reportes-muestra");
        Files.createDirectories(dir);
        Files.write(dir.resolve("comprobante-prestamo.pdf"),
                ComprobantePrestamoPdf.prestamo(PdfPruebas.detalleMixto(), GENERADO));
        Files.write(dir.resolve("comprobante-recepcion.pdf"),
                ComprobantePrestamoPdf.recepcion(PdfPruebas.detalleMixto(), GENERADO));
        Files.write(dir.resolve("listado-vencidos.pdf"),
                ListadoPrestamosPdf.generar(PdfPruebas.resumenes(), true, GENERADO));
        Files.write(dir.resolve("listado-activos.pdf"),
                ListadoPrestamosPdf.generar(PdfPruebas.resumenes(), false, GENERADO));
        Files.write(dir.resolve("comprobante-80-lineas.pdf"),
                ComprobantePrestamoPdf.recepcion(PdfPruebas.detalleGrande(), GENERADO));
        assertThat(dir.resolve("listado-vencidos.pdf")).isNotEmptyFile();
    }
}
