package edu.pucmm.eict.gec.report;

import java.time.LocalDateTime;

import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.TipoMovimiento;
import edu.pucmm.eict.gec.service.dto.MovimientoDetalleDto;

import org.openpdf.text.Element;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.PdfPTable;

/** Generador puro de las constancias de inventario: entrada (R-63) y salida (R-64). */
public final class ConstanciaMovimientoPdf {

    static final String NOTA_ENTRADA_ANTIGUA = "Entrada anterior al registro de constancias: "
            + "no se conserva la lista de seriales de esta entrada.";

    private ConstanciaMovimientoPdf() {
    }

    /** Elige R-63 o R-64 según el tipo del movimiento. */
    public static byte[] generar(MovimientoDetalleDto m, LocalDateTime generado) {
        return m.tipo() == TipoMovimiento.ENTRADA ? entrada(m, generado) : salida(m, generado);
    }

    /** R-63: constancia de entrada de equipos. */
    public static byte[] entrada(MovimientoDetalleDto m, LocalDateTime generado) {
        return PdfComun.generar(false, "Constancia de Entrada No. " + m.id(), generado, doc -> {
            PdfPTable t = PdfComun.tablaDatos();
            PdfComun.par(t, "Fecha y hora:", PdfComun.fechaHora(m.fecha()), "Registrado por:", m.usuario());
            PdfComun.par(t, "Equipo:", m.equipo(), "Categoría:", m.categoria());
            PdfComun.par(t, "Cantidad:", String.valueOf(m.cantidad()), "", "");
            PdfComun.parAncho(t, "Comentario:", m.comentario());
            PdfComun.agregar(doc, t);

            if (m.sinListaSeriales()) {
                Paragraph nota = new Paragraph(NOTA_ENTRADA_ANTIGUA, PdfComun.fuente(10, false));
                nota.setSpacingBefore(4);
                PdfComun.agregar(doc, nota);
            } else {
                PdfPTable seriales = PdfComun.tabla(new float[] {10, 60, 30}, "No.", "Serial", "Origen del serial");
                int n = 1;
                for (var s : m.seriales()) {
                    seriales.addCell(PdfComun.celda(String.valueOf(n++), Element.ALIGN_LEFT));
                    seriales.addCell(PdfComun.celda(s.serial(), Element.ALIGN_LEFT));
                    seriales.addCell(PdfComun.celda(s.generado() ? "Generado por el sistema" : "Fabricante",
                            Element.ALIGN_LEFT));
                }
                PdfComun.agregar(doc, seriales);
                Paragraph total = new Paragraph("Seriales registrados: " + m.seriales().size(),
                        PdfComun.fuente(10, true));
                total.setSpacingBefore(10);
                PdfComun.agregar(doc, total);
            }
            PdfComun.firmas(doc, "Entregado por", "Recibido por (" + PdfComun.texto(m.usuario()) + ")");
        });
    }

    /** R-64: constancia de salida de equipos. */
    public static byte[] salida(MovimientoDetalleDto m, LocalDateTime generado) {
        return PdfComun.generar(false, "Constancia de Salida No. " + m.id(), generado, doc -> {
            PdfPTable t = PdfComun.tablaDatos();
            PdfComun.par(t, "Fecha y hora:", PdfComun.fechaHora(m.fecha()), "Registrado por:", m.usuario());
            PdfComun.par(t, "Equipo:", m.equipo(), "Categoría:", m.categoria());
            PdfComun.par(t, "Serial:", m.serial(), "Estado de la unidad:", estado(m.estadoUnidad()));
            PdfComun.parAncho(t, "Motivo:", m.comentario());
            if (m.prestamoId() != null) {
                PdfComun.par(t, "Préstamo No.:", String.valueOf(m.prestamoId()), "", "");
                PdfComun.par(t, "Estudiante:", m.estudiante(), "Matrícula:", m.matricula());
            }
            PdfComun.agregar(doc, t);
            PdfComun.firmas(doc, "Autorizado por", "Registrado por (" + PdfComun.texto(m.usuario()) + ")");
        });
    }

    static String estado(EstadoEquipo e) {
        if (e == null) {
            return PdfComun.VACIO;
        }
        return switch (e) {
            case BUENO -> "Bueno";
            case DANADO -> "Dañado";
            case PERDIDO -> "Perdido";
        };
    }
}
