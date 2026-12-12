package edu.pucmm.eict.gec.e2e;

import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.Vaadin.Fila;
import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage;
import edu.pucmm.eict.gec.e2e.paginas.RecibirPrestamoPage;
import edu.pucmm.eict.gec.e2e.paginas.TrazabilidadPage;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

class E9TrazabilidadE2ETest extends E2EBase {

    @Test
    @DisplayName("E9: equipo con serial -> entrada, préstamo, devolución dañada: la trazabilidad muestra los 4 eventos, 'De baja' y la ficha PDF")
    void trazabilidadCompleta() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        var laptops = fixture.equipoConSeriales(fixture.categoria(), "Laptop", 1);
        String serial = laptops.seriales().get(0);
        String estudiante = datos.nombre("Rosa Almonte");
        String matricula = datos.matricula();
        TrazabilidadPage traza = new TrazabilidadPage(page);

        // Recién ingresada: disponible, con un único evento (la entrada) y su constancia
        traza.abrir().buscar(serial);
        traza.esperarEstado("Disponible");
        assertThat(traza.info()).contains(serial).contains(laptops.nombre());
        List<Fila> inicial = traza.eventos(1);
        assertThat(inicial.get(0).celdas()).contains("Entrada").contains(ADMIN_USUARIO);
        Pdf constanciaEntrada = Pdf.descargar(page, inicial.get(0).idCon("traza-constancia-"));
        assertThat(constanciaEntrada.esPdf()).isTrue();
        assertThat(constanciaEntrada.texto()).contains("Constancia de Entrada No.").contains(laptops.nombre());
        assertThat(constanciaEntrada.textoSinEspacios()).contains(serial);

        // Préstamo por el nuevo flujo (equipo y luego serial): ahora "Prestada a ..."
        var registrado = new NuevoPrestamoPage(page).abrir()
                .datos(estudiante, matricula, Fechas.hoy(), Fechas.dentroDeDias(5))
                .agregarUnidadDeEquipo(laptops.nombre(), serial)
                .guardar();
        traza.abrir().buscar(serial);
        traza.esperarEstado("Prestada a " + estudiante + " (" + matricula + "), préstamo No. " + registrado.id());
        assertThat(traza.eventos(2)).extracting(f -> f.celdas().get(1)).containsExactly("Entrada", "Préstamo");

        // Desde el detalle del préstamo, el serial enlaza a la trazabilidad
        RecibirPrestamoPage detalle = new RecibirPrestamoPage(page).abrir(registrado.id());
        vaadin.clic(detalle.lineas().get(0).idCon("detalle-serial-"));
        page.waitForURL(Pattern.compile(".*/trazabilidad/" + Pattern.quote(serial) + "$"));
        Vaadin.esperarInactivo(page);
        assertThat(page.locator("#traza-estado")).containsText("Prestada a " + estudiante);

        // Se recibe dañada: sale del inventario
        String nota = "Pantalla rota " + datos.sufijo();
        detalle.abrir(registrado.id());
        detalle.intentarDanadoSinNota(serial);
        detalle.confirmarAnomaliaConNota(serial, nota);

        // Trazabilidad: los 4 eventos en orden, la unidad "De baja" y los enlaces
        traza.abrir().buscar(serial);
        traza.esperarEstado("De baja");
        assertThat(traza.estado()).isEqualTo("De baja (Dañado)");
        List<Fila> eventos = traza.eventos(4);
        assertThat(eventos).extracting(f -> f.celdas().get(1)).containsExactly("Entrada", "Préstamo", "Devolución", "Salida");
        assertThat(eventos.get(1).celdas().get(2)).contains("Préstamo No. " + registrado.id()).contains(estudiante)
                .contains(matricula);
        assertThat(eventos.get(2).celdas().get(2)).contains("Dañado").contains(nota);
        assertThat(eventos.get(3).celdas().get(2)).contains("Salida por DAÑO");
        assertThat(eventos.get(1).ids()).contains("traza-prestamo-1");
        assertThat(eventos.get(3).ids()).contains("traza-prestamo-3", "traza-constancia-3");
        Pdf constanciaSalida = Pdf.descargar(page, "traza-constancia-3");
        assertThat(constanciaSalida.texto()).contains("Constancia de Salida No.")
                .contains("Préstamo No.: " + registrado.id()).contains(estudiante).contains("Dañado");

        // Ficha PDF (R-65)
        Pdf ficha = traza.ficha();
        assertThat(ficha.estado()).isEqualTo(200);
        assertThat(ficha.tipo()).startsWith("application/pdf");
        assertThat(ficha.esPdf()).isTrue();
        assertThat(ficha.texto()).contains("Escuela de Ing. en Computación y Telecomunicaciones")
                .contains("Ficha de Trazabilidad").contains(laptops.nombre()).contains("De baja (Dañado)")
                .contains("Eventos: 4").contains("Préstamo No. " + registrado.id()).contains(nota);
        assertThat(ficha.textoSinEspacios()).contains(serial);
    }

    @Test
    @DisplayName("E9: la ruta trazabilidad/<serial> abre directo la unidad; un serial inexistente da error")
    void rutaDirectaYSerialInexistente() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        var laptops = fixture.equipoConSeriales(fixture.categoria(), "Laptop", 1);
        String serial = laptops.seriales().get(0);

        ir("trazabilidad/" + serial);
        assertThat(page.locator("#traza-estado")).containsText("Disponible");
        assertThat(page.locator("#traza-serial input")).hasValue(serial);

        String error = new TrazabilidadPage(page).abrir().buscarRechazado("NO-EXISTE-" + datos.sufijo(), "no existe");
        assertThat(error).contains("NO-EXISTE-" + datos.sufijo());
        assertThat(page.locator("#traza-eventos")).isHidden();
    }
}
