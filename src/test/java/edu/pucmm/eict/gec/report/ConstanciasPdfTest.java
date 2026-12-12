package edu.pucmm.eict.gec.report;

import static edu.pucmm.eict.gec.report.PdfPruebas.GENERADO;
import static edu.pucmm.eict.gec.report.PdfPruebas.texto;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.domain.TipoMovimiento;
import edu.pucmm.eict.gec.service.dto.EventoTrazabilidadDto;
import edu.pucmm.eict.gec.service.dto.EventoTrazabilidadDto.Tipo;
import edu.pucmm.eict.gec.service.dto.MovimientoDetalleDto;
import edu.pucmm.eict.gec.service.dto.MovimientoDetalleDto.SerialEntrada;
import edu.pucmm.eict.gec.service.dto.TrazabilidadDto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Constancias (R-63, R-64), ficha (R-65) y la escuela en el encabezado de todos los documentos. */
class ConstanciasPdfTest {

    static final String ESCUELA = "Escuela de Ing. en Computación y Telecomunicaciones";

    private static MovimientoDetalleDto entrada(List<SerialEntrada> seriales, boolean sinLista) {
        return new MovimientoDetalleDto(21L, LocalDateTime.of(2026, 3, 9, 15, 45), TipoMovimiento.ENTRADA, 4L,
                "Laptop Dell", "Computadoras", seriales.size(), "Compra de marzo", "maria.rivera", seriales, sinLista,
                null, null, null, null, null);
    }

    private static MovimientoDetalleDto salida(Long prestamoId) {
        return new MovimientoDetalleDto(22L, LocalDateTime.of(2026, 3, 9, 16, 0), TipoMovimiento.SALIDA, 4L,
                "Laptop Dell", "Computadoras", 1, "Salida por DAÑO: pantalla rota", "juan.perez", List.of(), false,
                "DELL-0002", EstadoEquipo.DANADO, prestamoId, prestamoId == null ? null : "María Núñez",
                prestamoId == null ? null : "2019-0123");
    }

    @Test
    @DisplayName("R-63: constancia de entrada con datos, TODOS los seriales (fabricante o generados) y firmas")
    void constanciaDeEntrada() {
        byte[] pdf = ConstanciaMovimientoPdf.generar(entrada(List.of(new SerialEntrada(1L, "DELL-0001", false),
                new SerialEntrada(2L, "DELL-0002", false), new SerialEntrada(3L, "GEC-4-0003", true)), false), GENERADO);

        String t = texto(pdf);
        assertThat(t).contains("Pontificia Universidad Católica Madre y Maestra", ESCUELA,
                "Gestión de Equipos Controlados", "Constancia de Entrada No. 21", "Generado: 10/03/2026 09:30",
                "09/03/2026 15:45", "maria.rivera", "Laptop Dell", "Computadoras", "Cantidad:", "Compra de marzo",
                "DELL-0001", "DELL-0002", "GEC-4-0003", "Fabricante", "Generado por el sistema",
                "Seriales registrados: 3", "Entregado por", "Recibido por (maria.rivera)");
        assertThat(t).doesNotContain("anterior al registro");
    }

    @Test
    @DisplayName("R-63: una entrada anterior a la migración V2 se imprime sin seriales y con la nota")
    void constanciaDeEntradaAntigua() {
        String t = texto(ConstanciaMovimientoPdf.entrada(entrada(List.of(), true), GENERADO));

        assertThat(t).contains("Constancia de Entrada No. 21", ESCUELA, "anterior al registro de constancias")
                .doesNotContain("Seriales registrados");
    }

    @Test
    @DisplayName("R-64: constancia de salida normal (baja manual) sin datos de préstamo")
    void constanciaDeSalidaNormal() {
        MovimientoDetalleDto m = new MovimientoDetalleDto(30L, LocalDateTime.of(2026, 3, 9, 16, 0),
                TipoMovimiento.SALIDA, 4L, "Laptop Dell", "Computadoras", 1, "Obsoleta", "juan.perez", List.of(), false,
                "DELL-0009", EstadoEquipo.BUENO, null, null, null);

        String t = texto(ConstanciaMovimientoPdf.generar(m, GENERADO));

        assertThat(t).contains(ESCUELA, "Constancia de Salida No. 30", "juan.perez", "Laptop Dell", "Computadoras",
                "DELL-0009", "Bueno", "Obsoleta", "Autorizado por", "Registrado por (juan.perez)");
        assertThat(t).doesNotContain("Préstamo No.", "Estudiante");
    }

    @Test
    @DisplayName("R-64: constancia de salida por daño muestra el préstamo, el estudiante y la matrícula")
    void constanciaDeSalidaPorDano() {
        String t = texto(ConstanciaMovimientoPdf.salida(salida(15L), GENERADO));

        assertThat(t).contains("Constancia de Salida No. 22", "DELL-0002", "Dañado", "Salida por DAÑO: pantalla rota",
                "Préstamo No.:", "15", "María Núñez", "2019-0123");
        assertThat(ConstanciaMovimientoPdf.estado(EstadoEquipo.PERDIDO)).isEqualTo("Perdido");
        assertThat(ConstanciaMovimientoPdf.estado(null)).isEqualTo("-");
    }

    @Test
    @DisplayName("R-65: ficha de trazabilidad con los datos, la situación actual y la línea de tiempo")
    void fichaDeTrazabilidad() {
        TrazabilidadDto t = new TrazabilidadDto(7L, "DELL-0002", 4L, "Laptop Dell", "Computadoras", false,
                EstadoEquipo.DANADO, false, false, null, null, null, null, List.of(
                new EventoTrazabilidadDto(Tipo.ENTRADA, LocalDateTime.of(2026, 3, 1, 9, 0),
                        "Entrada No. 21: Compra", "maria.rivera", null, 21L, null),
                new EventoTrazabilidadDto(Tipo.PRESTAMO, LocalDateTime.of(2026, 3, 2, 10, 0),
                        "Préstamo No. 15 a María Núñez (2019-0123)", "juan.perez", 15L, null, null),
                new EventoTrazabilidadDto(Tipo.DEVOLUCION, LocalDateTime.of(2026, 3, 9, 16, 0),
                        "Devuelta del préstamo No. 15: Dañado", "juan.perez", 15L, 22L, ResultadoDevolucion.DANADO),
                new EventoTrazabilidadDto(Tipo.SALIDA, LocalDateTime.of(2026, 3, 9, 16, 0),
                        "Salida No. 22: Salida por DAÑO", "juan.perez", 15L, 22L, null)));

        String texto = texto(FichaTrazabilidadPdf.generar(t, GENERADO));

        assertThat(texto).contains(ESCUELA, "Ficha de Trazabilidad", "DELL-0002", "Laptop Dell", "Computadoras",
                "Fabricante", "De baja (Dañado)", "Línea de tiempo", "Entrada", "Préstamo", "Devolución", "Salida",
                "01/03/2026 09:00", "Préstamo No. 15 a María Núñez", "maria.rivera", "Eventos: 4");
    }

    @Test
    @DisplayName("La escuela va después del nombre de la Universidad en TODOS los documentos")
    void escuelaEnTodosLosDocumentos() {
        List<byte[]> pdfs = List.of(
                ComprobantePrestamoPdf.prestamo(PdfPruebas.detalleMixto(), GENERADO),
                ComprobantePrestamoPdf.recepcion(PdfPruebas.detalleMixto(), GENERADO),
                ListadoPrestamosPdf.generar(PdfPruebas.resumenes(), true, GENERADO),
                ListadoPrestamosPdf.generar(List.of(), false, GENERADO),
                ConstanciaMovimientoPdf.entrada(entrada(List.of(), true), GENERADO),
                ConstanciaMovimientoPdf.salida(salida(null), GENERADO));

        for (byte[] pdf : pdfs) {
            String t = texto(pdf);
            int universidad = t.indexOf("Pontificia Universidad Católica Madre y Maestra");
            int escuela = t.indexOf(ESCUELA);
            int sistema = t.indexOf("Gestión de Equipos Controlados");
            assertThat(universidad).isGreaterThanOrEqualTo(0);
            assertThat(escuela).isGreaterThan(universidad);
            assertThat(sistema).isGreaterThan(escuela);
        }
    }
}
