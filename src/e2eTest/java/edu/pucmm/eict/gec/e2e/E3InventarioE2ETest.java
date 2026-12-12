package edu.pucmm.eict.gec.e2e;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.Vaadin.Fila;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage.Contadores;
import edu.pucmm.eict.gec.e2e.paginas.MovimientosPage;

import static org.assertj.core.api.Assertions.assertThat;

class E3InventarioE2ETest extends E2EBase {

    private String categoria;

    private void prepararCategoria() {
        entrarComoAdmin();
        categoria = new Fixture(page, datos).categoria();
    }

    @Test
    @DisplayName("E3: entrada de 5 unidades sin serial -> total 5, disponible 5 y seriales GEC-<id>-0001..0005")
    void entradaSinSerialGeneraSeriales() {
        prepararCategoria();
        String nombre = datos.nombre("Proyector");
        EquiposPage equipos = new EquiposPage(page).abrir();
        equipos.crear(nombre, categoria, false);
        long id = equipos.fila(nombre).idNumerico("equipo-editar-");

        Pdf automatica = new MovimientosPage(page).abrir().entradaSinSerial(nombre, 5, "Compra " + datos.sufijo());

        assertThat(equipos.contadores(nombre)).isEqualTo(new Contadores(5, 5, 0));
        assertThat(equipos.seriales(nombre, 5)).containsExactlyInAnyOrder(
                "GEC-" + id + "-0001", "GEC-" + id + "-0002", "GEC-" + id + "-0003",
                "GEC-" + id + "-0004", "GEC-" + id + "-0005");
        Fila fila = new MovimientosPage(page).abrir().esperarMovimiento("Entrada", nombre, "5",
                "Compra " + datos.sufijo());
        // R-17/R-63: la constancia se abre sola al registrar y se puede reimprimir desde la fila del historial
        for (Pdf constancia : List.of(automatica, new MovimientosPage(page).constanciaDe(fila))) {
            assertThat(constancia.estado()).isEqualTo(200);
            assertThat(constancia.tipo()).startsWith("application/pdf");
            assertThat(constancia.esPdf()).isTrue();
            assertThat(constancia.texto()).contains("Constancia de Entrada No. " + fila.idNumerico("movimiento-constancia-"))
                    .contains("Escuela de Ing. en Computación y Telecomunicaciones").contains(nombre)
                    .contains("Compra " + datos.sufijo()).contains("Generado por el sistema")
                    .contains("Seriales registrados: 5").contains("Recibido por (" + ADMIN_USUARIO + ")");
            assertThat(constancia.textoSinEspacios()).contains("GEC-" + id + "-0001", "GEC-" + id + "-0005");
        }
    }

    @Test
    @DisplayName("E3: entrada con 2 seriales de fabricante -> total 2; un serial repetido se rechaza")
    void entradaConSerialesYSerialRepetido() {
        prepararCategoria();
        String nombre = datos.nombre("Laptop");
        EquiposPage equipos = new EquiposPage(page).abrir();
        equipos.crear(nombre, categoria, true);
        String s1 = datos.serial("DELL", 1);
        String s2 = datos.serial("DELL", 2);
        MovimientosPage movimientos = new MovimientosPage(page).abrir();

        Pdf constancia = movimientos.entradaConSeriales(nombre, List.of(s1, s2), "Lote " + datos.sufijo());

        assertThat(equipos.contadores(nombre)).isEqualTo(new Contadores(2, 2, 0));
        assertThat(equipos.seriales(nombre, 2)).containsExactlyInAnyOrder(s1, s2);
        // R-63: la constancia de la entrada lista sus seriales y lleva la escuela
        assertThat(constancia.estado()).isEqualTo(200);
        assertThat(constancia.esPdf()).isTrue();
        assertThat(constancia.texto()).contains("Constancia de Entrada No.")
                .contains("Escuela de Ing. en Computación y Telecomunicaciones").contains(nombre)
                .contains("Seriales registrados: 2").contains("Fabricante");
        assertThat(constancia.textoSinEspacios()).contains(s1, s2);

        String error = movimientos.abrir().entradaConSerialesRechazada(nombre, List.of(s1));
        assertThat(error).contains("Ya existen en el sistema los seriales").contains(s1);
        assertThat(equipos.contadores(nombre)).isEqualTo(new Contadores(2, 2, 0));
    }

    @Test
    @DisplayName("E3: la salida de una unidad con motivo baja total y disponible en 1 y queda en movimientos")
    void salidaDeUnaUnidad() {
        prepararCategoria();
        Fixture.ConSeriales lote = new Fixture(page, datos).equipoConSeriales(categoria, "Monitor", 3);
        EquiposPage equipos = new EquiposPage(page);
        assertThat(equipos.contadores(lote.nombre())).isEqualTo(new Contadores(3, 3, 0));
        String baja = lote.seriales().get(1);
        String motivo = "Pantalla rota de fabrica " + datos.sufijo();

        MovimientosPage movimientos = new MovimientosPage(page).abrir();
        Pdf automatica = movimientos.salida(baja, motivo);

        assertThat(equipos.contadores(lote.nombre())).isEqualTo(new Contadores(2, 2, 0));
        // La unidad dada de baja sigue listada pero marcada "De baja"; las otras dos, "Activa"
        var unidades = equipos.unidades(lote.nombre(), 3);
        assertThat(unidades).extracting(u -> u.celdas().get(0) + "/" + u.celdas().get(3)).containsExactlyInAnyOrder(
                lote.seriales().get(0) + "/Activa", baja + "/De baja", lote.seriales().get(2) + "/Activa");
        Fila fila = movimientos.abrir().esperarMovimiento("Salida", lote.nombre(), baja, "1", motivo);
        // R-17/R-64: constancia de salida, abierta sola y reimprimible desde el historial
        for (Pdf constancia : List.of(automatica, movimientos.constanciaDe(fila))) {
            assertThat(constancia.estado()).isEqualTo(200);
            assertThat(constancia.esPdf()).isTrue();
            assertThat(constancia.texto()).contains("Constancia de Salida No. " + fila.idNumerico("movimiento-constancia-"))
                    .contains("Escuela de Ing. en Computación y Telecomunicaciones").contains(lote.nombre())
                    .contains(motivo).contains("Bueno").contains("Registrado por (" + ADMIN_USUARIO + ")")
                    .doesNotContain("Estudiante");
            assertThat(constancia.textoSinEspacios()).contains(baja);
        }
    }
}
