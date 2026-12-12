package edu.pucmm.eict.gec.report;

import java.time.LocalDateTime;
import java.util.List;

import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;

import org.openpdf.text.Element;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.PdfPTable;

/** Generador puro del listado de préstamos activos o vencidos (R-62). */
public final class ListadoPrestamosPdf {

    private ListadoPrestamosPdf() {
    }

    public static byte[] generar(List<PrestamoResumenDto> prestamos, boolean vencidos, LocalDateTime generado) {
        String titulo = vencidos ? "Préstamos Vencidos" : "Préstamos Activos";
        return PdfComun.generar(true, titulo, generado, doc -> {
            if (prestamos.isEmpty()) {
                PdfComun.agregar(doc, new Paragraph("No hay préstamos para mostrar.", PdfComun.fuente(11, false)));
                return;
            }
            PdfPTable t = vencidos
                    ? new PdfPTable(new float[] {7, 27, 13, 12, 12, 13, 16})
                    : new PdfPTable(new float[] {8, 32, 15, 14, 14, 17});
            t.setWidthPercentage(100);
            t.setHeaderRows(1);
            t.addCell(PdfComun.celdaCabecera("No.", Element.ALIGN_LEFT));
            t.addCell(PdfComun.celdaCabecera("Estudiante", Element.ALIGN_LEFT));
            t.addCell(PdfComun.celdaCabecera("Matrícula", Element.ALIGN_LEFT));
            t.addCell(PdfComun.celdaCabecera("Solicitud", Element.ALIGN_LEFT));
            t.addCell(PdfComun.celdaCabecera("Fecha límite", Element.ALIGN_LEFT));
            if (vencidos) {
                t.addCell(PdfComun.celdaCabecera("Días de atraso", Element.ALIGN_RIGHT));
            }
            t.addCell(PdfComun.celdaCabecera("Unidades pendientes", Element.ALIGN_RIGHT));
            for (PrestamoResumenDto p : prestamos) {
                t.addCell(PdfComun.celda(String.valueOf(p.id()), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(p.estudiante(), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(p.matricula(), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(PdfComun.fecha(p.fechaSolicitud()), Element.ALIGN_LEFT));
                t.addCell(PdfComun.celda(PdfComun.fecha(p.fechaLimite()), Element.ALIGN_LEFT));
                if (vencidos) {
                    t.addCell(PdfComun.celda(String.valueOf(p.diasAtraso()), Element.ALIGN_RIGHT));
                }
                t.addCell(PdfComun.celda(String.valueOf(p.pendientes()), Element.ALIGN_RIGHT));
            }
            PdfComun.agregar(doc, t);
            Paragraph total = new Paragraph("Total de préstamos: " + prestamos.size(), PdfComun.fuente(10, true));
            total.setSpacingBefore(10);
            PdfComun.agregar(doc, total);
        });
    }
}
