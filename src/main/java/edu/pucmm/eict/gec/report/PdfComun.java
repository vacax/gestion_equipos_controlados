package edu.pucmm.eict.gec.report;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;

/** Piezas comunes de los PDF: fuentes, encabezado institucional, pie con "Página X de Y" y utilidades de celdas. */
final class PdfComun {

    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    static final String UNIVERSIDAD = "Pontificia Universidad Católica Madre y Maestra";
    static final String SISTEMA = "Gestión de Equipos Controlados";
    static final String VACIO = "-";

    private static final String LOGO = "/logopucmm.png";
    private static final java.awt.Color GRIS = new java.awt.Color(0xE6, 0xE6, 0xE6);
    private static final java.awt.Color AZUL = new java.awt.Color(0x1F, 0x3A, 0x6B);

    private PdfComun() {
    }

    static BaseFont base(boolean negrita) {
        try {
            return BaseFont.createFont(negrita ? BaseFont.HELVETICA_BOLD : BaseFont.HELVETICA,
                    BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("No se pudo crear la fuente base", e);
        }
    }

    static Font fuente(float tam, boolean negrita) {
        return new Font(base(negrita), tam);
    }

    static String fecha(LocalDate f) {
        return f == null ? VACIO : FECHA.format(f);
    }

    static String fechaHora(LocalDateTime f) {
        return f == null ? VACIO : FECHA_HORA.format(f);
    }

    static String texto(String t) {
        return t == null || t.isBlank() ? VACIO : t;
    }

    /**
     * Crea el documento, ejecuta {@code cuerpo} y devuelve los bytes. El encabezado institucional se escribe
     * al inicio del cuerpo y el pie con paginación en cada página.
     */
    static byte[] generar(boolean horizontal, String titulo, LocalDateTime generado, Consumer<Document> cuerpo) {
        Rectangle tam = horizontal ? PageSize.A4.rotate() : PageSize.A4;
        Document doc = new Document(tam, 36, 36, 36, 48);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, salida);
            writer.setPageEvent(new Pie());
            doc.addTitle(titulo);
            doc.addAuthor(UNIVERSIDAD);
            doc.addCreator(SISTEMA);
            doc.open();
            doc.add(encabezado(titulo, generado, tam.getWidth() - 72));
            cuerpo.accept(doc);
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF", e);
        }
        return salida.toByteArray();
    }

    static void agregar(Document doc, Element e) {
        try {
            doc.add(e);
        } catch (DocumentException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static PdfPTable encabezado(String titulo, LocalDateTime generado, float ancho) {
        PdfPTable t = new PdfPTable(new float[] {9, 63, 28});
        t.setTotalWidth(ancho);
        t.setLockedWidth(true);

        Image logo = cargarLogo();
        logo.scaleToFit(46, 46);
        PdfPCell cLogo = new PdfPCell(logo, false);
        cLogo.setBorder(Rectangle.NO_BORDER);
        cLogo.setVerticalAlignment(Element.ALIGN_MIDDLE);
        t.addCell(cLogo);

        PdfPCell textos = new PdfPCell();
        textos.setBorder(Rectangle.NO_BORDER);
        textos.setVerticalAlignment(Element.ALIGN_MIDDLE);
        textos.addElement(new Paragraph(UNIVERSIDAD, fuente(13, true)));
        textos.addElement(new Paragraph(SISTEMA, fuente(10, false)));
        t.addCell(textos);

        PdfPCell der = new PdfPCell(new Phrase("Generado: " + fechaHora(generado), fuente(8, false)));
        der.setBorder(Rectangle.NO_BORDER);
        der.setHorizontalAlignment(Element.ALIGN_RIGHT);
        der.setVerticalAlignment(Element.ALIGN_MIDDLE);
        t.addCell(der);

        PdfPCell tit = new PdfPCell(new Phrase(titulo, fuente(16, true)));
        tit.setColspan(3);
        tit.setBorder(Rectangle.TOP);
        tit.setBorderColor(AZUL);
        tit.setBorderWidth(1.5f);
        tit.setPaddingTop(8);
        tit.setPaddingBottom(10);
        t.addCell(tit);
        return t;
    }

    private static Image cargarLogo() {
        try (InputStream in = PdfComun.class.getResourceAsStream(LOGO)) {
            if (in == null) {
                throw new IllegalStateException("No se encontró el recurso " + LOGO);
            }
            return Image.getInstance(in.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static PdfPCell celdaCabecera(String texto, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto, fuente(8.5f, true)));
        c.setBackgroundColor(GRIS);
        c.setHorizontalAlignment(alineacion);
        c.setPadding(4);
        return c;
    }

    static PdfPCell celda(String texto, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto, fuente(8.5f, false)));
        c.setHorizontalAlignment(alineacion);
        c.setPadding(3.5f);
        return c;
    }

    /** Pie de página: "Página X de Y", con el total resuelto al cerrar el documento. */
    private static final class Pie extends PdfPageEventHelper {
        private PdfTemplate total;
        private final BaseFont fuente = base(false);

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            total = writer.getDirectContent().createTemplate(40, 12);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            String txt = "Página " + writer.getPageNumber() + " de ";
            float ancho = fuente.getWidthPoint(txt, 8);
            float x = (document.right() + document.left()) / 2 - (ancho + 10) / 2;
            float y = document.bottom() - 22;
            cb.beginText();
            cb.setFontAndSize(fuente, 8);
            cb.setTextMatrix(x, y);
            cb.showText(txt);
            cb.endText();
            cb.addTemplate(total, x + ancho, y);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            total.beginText();
            total.setFontAndSize(fuente, 8);
            total.setTextMatrix(0, 0);
            total.showText(String.valueOf(writer.getPageNumber() - 1));
            total.endText();
        }
    }
}
