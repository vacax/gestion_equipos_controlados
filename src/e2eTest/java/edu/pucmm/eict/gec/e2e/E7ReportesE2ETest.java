package edu.pucmm.eict.gec.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage;
import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage.Registrado;
import edu.pucmm.eict.gec.e2e.paginas.PrestamosPage;
import edu.pucmm.eict.gec.e2e.paginas.RecibirPrestamoPage;

import static org.assertj.core.api.Assertions.assertThat;

class E7ReportesE2ETest extends E2EBase {

    @Test
    @DisplayName("E7: los PDF de comprobante, recepción, activos y vencidos son válidos y contienen los datos del préstamo")
    void descargaDeReportes() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        String categoria = fixture.categoria();
        var laptops = fixture.equipoConSeriales(categoria, "Laptop", 2);
        String proyector = fixture.equipoSinSerial(categoria, "Proyector", 2);
        String estudiante = datos.nombre("Carla Reyes");
        String matricula = datos.matricula();
        var solicitud = Fechas.haceDias(20);
        var limite = Fechas.haceDias(2);   // vencido, pero menos que el de E4 (5 días) para no desplazarlo del dashboard
        String serialLaptop = laptops.seriales().get(0);
        Registrado registrado = new NuevoPrestamoPage(page).abrir()
                .datos(estudiante, matricula, solicitud, limite)
                .agregarSerial(serialLaptop)
                .agregarCantidad(proyector, 1)
                .guardar();

        try {
            String id = String.valueOf(registrado.id());
            String fila = id + " " + estudiante + " " + matricula + " " + Fechas.formatear(solicitud) + " "
                    + Fechas.formatear(limite);

            // Comprobante de préstamo: el de la pestaña que se abre al guardar y el del enlace de la lista de activos
            for (Pdf comprobante : new Pdf[] {registrado.comprobante(), descargarDeLista(matricula, id)}) {
                assertThat(comprobante.estado()).isEqualTo(200);
                assertThat(comprobante.tipo()).startsWith("application/pdf");
                assertThat(comprobante.esPdf()).isTrue();
                assertThat(comprobante.paginas()).isEqualTo(1);
                assertThat(comprobante.texto()).contains("Escuela de Ing. en Computación y Telecomunicaciones")
                        .contains("Comprobante de Préstamo")
                        .contains("Préstamo No.: " + id).contains("Estado: Prestado")
                        .contains("Estudiante: " + estudiante).contains("Matrícula: " + matricula)
                        .contains("Fecha de solicitud: " + Fechas.formatear(solicitud))
                        .contains("Fecha límite: " + Fechas.formatear(limite))
                        .contains(laptops.nombre()).contains(serialLaptop).contains(proyector)
                        .contains("Entregado por: " + ADMIN_USUARIO);
            }

            // Listado de activos y de vencidos (con la fila de este préstamo: 2 unidades pendientes y 2 días de atraso)
            Pdf activos = Pdf.descargar(page, "imprimir-activos");
            assertThat(activos.estado()).isEqualTo(200);
            assertThat(activos.tipo()).startsWith("application/pdf");
            assertThat(activos.texto()).contains("Escuela de Ing. en Computación y Telecomunicaciones")
                    .contains("Préstamos Activos").contains("Total de préstamos:")
                    .contains(fila + " 2");
            Pdf vencidos = Pdf.descargar(page, "imprimir-vencidos");
            assertThat(vencidos.estado()).isEqualTo(200);
            assertThat(vencidos.tipo()).startsWith("application/pdf");
            assertThat(vencidos.texto()).contains("Préstamos Vencidos").contains("Días de atraso")
                    .contains(fila + " 2 2");

            // Comprobante de recepción: parcial (una unidad recibida) y luego completo
            RecibirPrestamoPage recepcion = new RecibirPrestamoPage(page).abrir(registrado.id());
            recepcion.recibirBueno(serialLaptop);
            Pdf parcial = Pdf.descargar(page, "imprimir-comprobante");
            assertThat(parcial.estado()).isEqualTo(200);
            assertThat(parcial.tipo()).startsWith("application/pdf");
            assertThat(parcial.esPdf()).isTrue();
            assertThat(parcial.texto()).contains("Escuela de Ing. en Computación y Telecomunicaciones")
                    .contains("Comprobante de Recepción").contains("Préstamo No.: " + id)
                    .contains("Estado: Prestado").contains("Unidades: 2 · Pendientes: 1")
                    .contains("Estudiante: " + estudiante).contains("Matrícula: " + matricula);
            // Sin espacios para tolerar que el PDF parta el serial al final de la línea
            assertThat(parcial.textoSinEspacios()).contains(laptops.nombre().replace(" ", "") + serialLaptop + "SíBueno" + ADMIN_USUARIO)
                    .contains(proyector.replace(" ", ""));

            recepcion.recibirTodo();
            Pdf completo = Pdf.descargar(page, "imprimir-comprobante");
            assertThat(completo.texto()).contains("Estado: Devuelto").contains("Unidades: 2 · Pendientes: 0");

            // Un préstamo devuelto ya no figura en los listados de activos ni de vencidos
            new PrestamosPage(page).abrirActivos();
            assertThat(Pdf.descargar(page, "imprimir-activos").texto()).doesNotContain(matricula);
            assertThat(Pdf.descargar(page, "imprimir-vencidos").texto()).doesNotContain(matricula);
        } finally {
            liberarPrestamo(registrado.id());
        }
    }

    private Pdf descargarDeLista(String matricula, String id) {
        new PrestamosPage(page).filaActiva(matricula);
        return Pdf.descargar(page, "prestamo-imprimir-" + id);
    }
}
