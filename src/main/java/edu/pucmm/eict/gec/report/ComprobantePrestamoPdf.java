package edu.pucmm.eict.gec.report;

import java.time.LocalDateTime;

import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.PrestamoLineaDto;

import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;

/** Generador puro de los comprobantes de un préstamo: entrega (R-60) y recepción (R-61). */
public final class ComprobantePrestamoPdf {

    private ComprobantePrestamoPdf() {
    }

    /** R-60: comprobante de préstamo. */
    public static byte[] prestamo(PrestamoDetalleDto p, LocalDateTime generado) {
        return PdfComun.generar(false, "Comprobante de Préstamo", generado, doc -> {
            datos(doc, p);
            PdfPTable t = tabla(new float[] {45, 35, 20}, "Equipo", "Serial", "Estado");
            for (PrestamoLineaDto l : p.lineas()) {
                t.addCell(PdfComun.celda(l.equipo(), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(l.serial(), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(l.devuelto() ? "Devuelto" : "Pendiente", Element.ALIGN_LEFT));
            }
            PdfComun.agregar(doc, t);
            firmas(doc, p);
        });
    }

    /** R-61: comprobante de recepción. */
    public static byte[] recepcion(PrestamoDetalleDto p, LocalDateTime generado) {
        return PdfComun.generar(false, "Comprobante de Recepción", generado, doc -> {
            datos(doc, p);
            PdfPTable t = tabla(new float[] {15, 12, 10, 10, 13, 18, 22},
                    "Equipo", "Serial", "Devuelto", "Resultado", "Recibido por", "Fecha de devolución", "Nota");
            for (PrestamoLineaDto l : p.lineas()) {
                t.addCell(PdfComun.celda(l.equipo(), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(l.serial(), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(l.devuelto() ? "Sí" : "No", Element.ALIGN_CENTER));
                t.addCell(PdfComun.celda(resultado(l.resultado()), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(PdfComun.texto(l.recibidoPor()), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(PdfComun.fechaHora(l.fechaDevolucion()), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(PdfComun.texto(l.nota()), Element.ALIGN_LEFT));
            }
            PdfComun.agregar(doc, t);
            Paragraph resumen = new Paragraph("Unidades: " + p.totalUnidades() + " · Pendientes: " + p.pendientes(),
                    PdfComun.fuente(10, true));
            resumen.setSpacingBefore(10);
            PdfComun.agregar(doc, resumen);
            firmas(doc, p);
        });
    }

    static String resultado(ResultadoDevolucion r) {
        if (r == null) {
            return PdfComun.VACIO;
        }
        return switch (r) {
            case BUENO -> "Bueno";
            case DANADO -> "Dañado";
            case PERDIDO -> "Perdido";
        };
    }

    static String estado(EstadoPrestamo e) {
        return e == EstadoPrestamo.DEVUELTO ? "Devuelto" : "Prestado";
    }

    private static void datos(Document doc, PrestamoDetalleDto p) {
        PdfPTable t = new PdfPTable(new float[] {18, 32, 18, 32});
        t.setWidthPercentage(100);
        t.setSpacingAfter(12);
        par(t, "Préstamo No.:", String.valueOf(p.id()), "Estado:", estado(p.estado()));
        par(t, "Estudiante:", p.estudiante(), "Matrícula:", p.matricula());
        par(t, "Fecha de solicitud:", PdfComun.fecha(p.fechaSolicitud()), "Fecha límite:",
                PdfComun.fecha(p.fechaLimite()));
        PdfPCell etq = etiqueta("Observación:");
        t.addCell(etq);
        PdfPCell obs = valor(PdfComun.texto(p.observacion()));
        obs.setColspan(3);
        t.addCell(obs);
        PdfComun.agregar(doc, t);
    }

    private static void par(PdfPTable t, String e1, String v1, String e2, String v2) {
        t.addCell(etiqueta(e1));
        t.addCell(valor(v1));
        t.addCell(etiqueta(e2));
        t.addCell(valor(v2));
    }

    private static PdfPCell etiqueta(String s) {
        PdfPCell c = new PdfPCell(new Phrase(s, PdfComun.fuente(9.5f, true)));
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingBottom(4);
        return c;
    }

    private static PdfPCell valor(String s) {
        PdfPCell c = new PdfPCell(new Phrase(PdfComun.texto(s), PdfComun.fuente(9.5f, false)));
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingBottom(4);
        return c;
    }

    private static PdfPTable tabla(float[] anchos, String... cabeceras) {
        PdfPTable t = new PdfPTable(anchos);
        t.setWidthPercentage(100);
        t.setHeaderRows(1);
        for (String h : cabeceras) {
            t.addCell(PdfComun.celdaCabecera(h, Element.ALIGN_LEFT));
        }
        return t;
    }

    private static void firmas(Document doc, PrestamoDetalleDto p) {
        PdfPTable t = new PdfPTable(new float[] {45, 10, 45});
        t.setWidthPercentage(100);
        t.setSpacingBefore(60);
        t.setKeepTogether(true);
        t.addCell(firma("Entregado por: " + PdfComun.texto(p.registradoPor())));
        PdfPCell sep = new PdfPCell(new Phrase(""));
        sep.setBorder(Rectangle.NO_BORDER);
        t.addCell(sep);
        t.addCell(firma("Recibido por (estudiante)"));
        PdfComun.agregar(doc, t);
    }

    private static PdfPCell firma(String texto) {
        PdfPCell c = new PdfPCell(new Phrase(new Chunk(texto, PdfComun.fuente(9.5f, false))));
        c.setBorder(Rectangle.TOP);
        c.setPaddingTop(4);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        return c;
    }
}
