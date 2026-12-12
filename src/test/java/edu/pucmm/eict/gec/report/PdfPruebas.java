package edu.pucmm.eict.gec.report;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.PrestamoLineaDto;
import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

/** Datos fijos y utilidades de lectura de PDF para las pruebas del paquete. */
final class PdfPruebas {

    static final LocalDateTime GENERADO = LocalDateTime.of(2026, 3, 10, 9, 30);

    private PdfPruebas() {
    }

    static PrestamoLineaDto linea(long n, String equipo, String serial, boolean devuelto,
                                  ResultadoDevolucion res, String recibidoPor, LocalDateTime fecha, String nota) {
        return new PrestamoLineaDto(n, 1L, equipo, n, serial, EstadoEquipo.BUENO, devuelto, res, recibidoPor, fecha,
                nota, "admin");
    }

    static PrestamoDetalleDto detalle(List<PrestamoLineaDto> lineas) {
        return new PrestamoDetalleDto(15L, "María Núñez", "2019-0123", LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 8), "Proyecto de graduación", EstadoPrestamo.PRESTADO, true, 2, "admin",
                lineas);
    }

    static PrestamoDetalleDto detalleMixto() {
        return detalle(List.of(
                linea(1, "Laptop Dell", "LAP-0001", true, ResultadoDevolucion.DANADO, "juan.perez",
                        LocalDateTime.of(2026, 3, 9, 14, 5), "Pantalla rota"),
                linea(2, "Cámara", "CAM-7788", true, ResultadoDevolucion.PERDIDO, "juan.perez",
                        LocalDateTime.of(2026, 3, 9, 14, 6), "No apareció"),
                linea(3, "Cable HDMI", "HDMI-0042", false, null, null, null, null)));
    }

    static PrestamoDetalleDto detalleGrande() {
        List<PrestamoLineaDto> ls = new ArrayList<>();
        for (int i = 1; i <= 80; i++) {
            ls.add(linea(i, "Cable " + i, String.format("CBL-%04d", i), false, null, null, null, null));
        }
        return detalle(ls);
    }

    static List<PrestamoResumenDto> resumenes() {
        return List.of(
                new PrestamoResumenDto(3L, "Ana Pérez", "2020-0001", LocalDate.of(2026, 2, 1),
                        LocalDate.of(2026, 2, 20), EstadoPrestamo.PRESTADO, 3, 2, true, 18),
                new PrestamoResumenDto(9L, "Luis Peña", "2021-0456", LocalDate.of(2026, 3, 1),
                        LocalDate.of(2026, 3, 5), EstadoPrestamo.PRESTADO, 1, 1, true, 5));
    }

    static PDDocument cargar(byte[] pdf) {
        try {
            return Loader.loadPDF(pdf);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String texto(byte[] pdf) {
        try (PDDocument d = cargar(pdf)) {
            return new PDFTextStripper().getText(d);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static int paginas(byte[] pdf) {
        try (PDDocument d = cargar(pdf)) {
            return d.getNumberOfPages();
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static int ocurrencias(String texto, String buscado) {
        int n = 0;
        for (int i = texto.indexOf(buscado); i >= 0; i = texto.indexOf(buscado, i + 1)) {
            n++;
        }
        return n;
    }
}
