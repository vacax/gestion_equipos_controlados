package edu.pucmm.eict.gec.report;

import java.time.LocalDateTime;

import edu.pucmm.eict.gec.service.dto.EventoTrazabilidadDto;
import edu.pucmm.eict.gec.service.dto.TrazabilidadDto;

import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.PdfPTable;

/** Generador puro de la ficha de trazabilidad de una unidad (R-65). */
public final class FichaTrazabilidadPdf {

    private FichaTrazabilidadPdf() {
    }

    public static byte[] generar(TrazabilidadDto t, LocalDateTime generado) {
        return PdfComun.generar(false, "Ficha de Trazabilidad", generado, doc -> {
            PdfPTable datos = PdfComun.tablaDatos();
            PdfComun.par(datos, "Serial:", t.serial(), "Equipo:", t.equipo());
            PdfComun.par(datos, "Categoría:", t.categoria(), "Origen del serial:",
                    t.generado() ? "Generado por el sistema" : "Fabricante");
            PdfComun.parAncho(datos, "Situación actual:", t.situacion());
            PdfComun.agregar(doc, datos);

            Paragraph titulo = new Paragraph("Línea de tiempo", PdfComun.fuente(11, true));
            titulo.setSpacingAfter(4);
            PdfComun.agregar(doc, titulo);
            PdfPTable tabla = PdfComun.tabla(new float[] {17, 13, 50, 20}, "Fecha y hora", "Evento", "Detalle", "Usuario");
            for (EventoTrazabilidadDto e : t.eventos()) {
                tabla.addCell(PdfComun.celda(PdfComun.fechaHora(e.fecha()), org.openpdf.text.Element.ALIGN_LEFT));
                tabla.addCell(PdfComun.celda(e.tipo().etiqueta(), org.openpdf.text.Element.ALIGN_LEFT));
                tabla.addCell(PdfComun.celda(e.detalle(), org.openpdf.text.Element.ALIGN_LEFT));
                tabla.addCell(PdfComun.celda(PdfComun.texto(e.usuario()), org.openpdf.text.Element.ALIGN_LEFT));
            }
            PdfComun.agregar(doc, tabla);
            Paragraph total = new Paragraph("Eventos: " + t.eventos().size(), PdfComun.fuente(10, true));
            total.setSpacingBefore(10);
            PdfComun.agregar(doc, total);
        });
    }
}
