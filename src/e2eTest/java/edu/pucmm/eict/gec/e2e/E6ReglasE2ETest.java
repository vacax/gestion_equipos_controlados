package edu.pucmm.eict.gec.e2e;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.paginas.EquiposPage;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage.Contadores;
import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage;
import edu.pucmm.eict.gec.e2e.paginas.PrestamosPage;

import static org.assertj.core.api.Assertions.assertThat;

class E6ReglasE2ETest extends E2EBase {

    @Test
    @DisplayName("E6: pedir por cantidad más de lo disponible da error y no se guarda ningún préstamo")
    void cantidadMayorQueLaDisponible() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        String equipo = fixture.equipoSinSerial(fixture.categoria(), "Router", 2);
        String matricula = datos.matricula();
        NuevoPrestamoPage formulario = new NuevoPrestamoPage(page).abrir()
                .datos(datos.nombre("Pedro Sosa"), matricula, Fechas.hoy(), Fechas.dentroDeDias(3));

        String error = formulario.agregarCantidadRechazada(equipo, 3, "Solo quedan 2 unidad(es) disponibles de");
        assertThat(error).contains(equipo);
        // Sin líneas válidas tampoco se puede guardar
        formulario.guardarRechazado("Debe agregar al menos un equipo al préstamo");

        new PrestamosPage(page).afirmarNoActivo(matricula);
        new PrestamosPage(page).afirmarNoEnHistorial(matricula);
        assertThat(new EquiposPage(page).contadores(equipo)).isEqualTo(new Contadores(2, 2, 0));
    }

    @Test
    @DisplayName("E6: un serial ya prestado en otro préstamo no se puede agregar a uno nuevo")
    void serialYaPrestado() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        var laptops = fixture.equipoConSeriales(fixture.categoria(), "Laptop", 2);
        String serial = laptops.seriales().get(0);
        String primeraMatricula = datos.matricula();
        var primero = new NuevoPrestamoPage(page).abrir()
                .datos(datos.nombre("Rosa Diaz"), primeraMatricula, Fechas.hoy(), Fechas.dentroDeDias(3))
                .agregarSerial(serial)
                .guardar();

        NuevoPrestamoPage segundo = new NuevoPrestamoPage(page).abrir()
                .datos(datos.nombre("Juan Mejia"), datos.matricula(), Fechas.hoy(), Fechas.dentroDeDias(3));
        String error = segundo.agregarSerialRechazado(serial, "ya está prestado");

        assertThat(error).contains("El serial " + serial + " ya está prestado en el préstamo No. " + primero.id());
        // La otra unidad sigue libre y el inventario solo refleja el primer préstamo
        assertThat(new EquiposPage(page).contadores(laptops.nombre())).isEqualTo(new Contadores(2, 1, 1));
    }

    @Test
    @DisplayName("E6: una fecha límite anterior a la de solicitud se rechaza y no se guarda el préstamo")
    void fechaLimiteAnteriorALaSolicitud() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        String equipo = fixture.equipoSinSerial(fixture.categoria(), "Cable", 2);
        String matricula = datos.matricula();

        NuevoPrestamoPage formulario = new NuevoPrestamoPage(page).abrir()
                .datos(datos.nombre("Sara Lopez"), matricula, Fechas.haceDias(2), Fechas.haceDias(5))
                .agregarCantidad(equipo, 1);

        assertThat(formulario.errorFechaLimite()).isEqualTo("La fecha límite no puede ser anterior a la fecha de solicitud");
        formulario.guardarRechazado("Revise los datos del formulario");
        new PrestamosPage(page).afirmarNoEnHistorial(matricula);
        assertThat(new EquiposPage(page).contadores(equipo)).isEqualTo(new Contadores(2, 2, 0));
    }
}
