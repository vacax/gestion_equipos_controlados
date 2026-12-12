package edu.pucmm.eict.gec.e2e;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.Vaadin.Fila;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage.Contadores;
import edu.pucmm.eict.gec.e2e.paginas.MovimientosPage;
import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage;
import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage.Registrado;
import edu.pucmm.eict.gec.e2e.paginas.PrestamosPage;
import edu.pucmm.eict.gec.e2e.paginas.RecibirPrestamoPage;

import static org.assertj.core.api.Assertions.assertThat;

class E5RecepcionE2ETest extends E2EBase {

    @Test
    @DisplayName("E5: recibir una unidad buena, otra dañada con nota y el resto con 'Recibir todo' deja el préstamo DEVUELTO")
    void recepcionParcialConAnomalia() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        String equipo = fixture.equipoSinSerial(fixture.categoria(), "Tablet", 3);
        String estudiante = datos.nombre("Ana Perez");
        String matricula = datos.matricula();
        var solicitud = Fechas.haceDias(2);
        var limite = Fechas.dentroDeDias(5);
        Registrado registrado = new NuevoPrestamoPage(page).abrir()
                .datos(estudiante, matricula, solicitud, limite)
                .agregarCantidad(equipo, 3)
                .guardar();
        EquiposPage equipos = new EquiposPage(page);
        assertThat(equipos.contadores(equipo)).isEqualTo(new Contadores(3, 0, 3));

        RecibirPrestamoPage recepcion = new RecibirPrestamoPage(page).abrir(registrado.id());
        List<String> seriales = recepcion.seriales();
        assertThat(seriales).hasSize(3).allSatisfy(s -> assertThat(s).startsWith("GEC-"));

        // 1) una unidad en buen estado
        recepcion.recibirBueno(seriales.get(0));
        recepcion.esperarEstado("PRESTADO");
        assertThat(recepcion.info()).contains("2 de 3");

        // 2) una dañada: sin nota no deja confirmar; con nota sí
        String nota = "Pantalla quebrada " + datos.sufijo();
        assertThat(recepcion.intentarDanadoSinNota(seriales.get(1))).isEqualTo("La nota es obligatoria");
        recepcion.confirmarAnomaliaConNota(seriales.get(1), nota);
        recepcion.esperarEstado("PRESTADO");
        assertThat(recepcion.info()).contains("1 de 3");

        // 3) el resto con "Recibir todo"
        recepcion.recibirTodo();
        assertThat(recepcion.estado()).isEqualTo("DEVUELTO");
        List<Fila> lineas = recepcion.lineas();
        assertThat(lineas).extracting(l -> l.celdas().get(1) + "/" + l.celdas().get(2)).containsExactlyInAnyOrder(
                seriales.get(0) + "/Bueno", seriales.get(1) + "/Dañado", seriales.get(2) + "/Bueno");
        assertThat(lineas.stream().filter(l -> l.celdas().get(1).equals(seriales.get(1))).findFirst().orElseThrow()
                .celdas()).contains(nota);

        // Inventario: la unidad dañada salió; las otras dos volvieron a estar disponibles
        assertThat(equipos.contadores(equipo)).isEqualTo(new Contadores(2, 2, 0));
        assertThat(equipos.unidades(equipo, 3)).extracting(u -> u.celdas().get(0) + "/" + u.celdas().get(1) + "/" + u.celdas().get(3))
                .containsExactlyInAnyOrder(seriales.get(0) + "/Bueno/Activa", seriales.get(1) + "/Dañado/De baja",
                        seriales.get(2) + "/Bueno/Activa");

        // Movimientos: SALIDA automática por daño con la nota
        MovimientosPage movimientos = new MovimientosPage(page).abrir();
        Fila salida = movimientos.esperarMovimiento("Salida", equipo, seriales.get(1), "1", "Salida por DAÑO: " + nota);
        // R-64: la constancia de esa salida automática muestra el préstamo y el estudiante
        Pdf constancia = movimientos.constanciaDe(salida);
        assertThat(constancia.estado()).isEqualTo(200);
        assertThat(constancia.esPdf()).isTrue();
        assertThat(constancia.texto()).contains("Constancia de Salida No.").contains("Dañado")
                .contains("Préstamo No.: " + registrado.id()).contains(estudiante).contains(matricula)
                .contains("Salida por DAÑO: " + nota);

        // Ya no está activo y el historial lo muestra Devuelto
        new PrestamosPage(page).afirmarNoActivo(matricula);
        Fila historial = new PrestamosPage(page).filaHistorial(matricula);
        assertThat(historial.celdas().subList(0, 7)).containsExactly(String.valueOf(registrado.id()), estudiante,
                matricula, Fechas.formatear(solicitud), Fechas.formatear(limite), "Devuelto", "0 de 3");
    }
}
