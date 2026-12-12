package edu.pucmm.eict.gec.e2e;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.Vaadin.Fila;
import edu.pucmm.eict.gec.e2e.paginas.DashboardPage;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage.Contadores;
import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage;
import edu.pucmm.eict.gec.e2e.paginas.NuevoPrestamoPage.Registrado;
import edu.pucmm.eict.gec.e2e.paginas.PrestamosPage;
import edu.pucmm.eict.gec.e2e.paginas.RecibirPrestamoPage;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

class E4NuevoPrestamoE2ETest extends E2EBase {

    @Test
    @DisplayName("E4: préstamo mixto (1 por serial + 2 por cantidad) se registra, abre el comprobante y baja la disponibilidad")
    void prestamoMixto() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        String categoria = fixture.categoria();
        var laptops = fixture.equipoConSeriales(categoria, "Laptop", 3);
        String proyector = fixture.equipoSinSerial(categoria, "Proyector", 5);
        String estudiante = datos.nombre("Maria Gomez");
        String matricula = datos.matricula();
        var solicitud = Fechas.haceDias(3);
        var limite = Fechas.dentroDeDias(1);

        Registrado registrado = new NuevoPrestamoPage(page).abrir()
                .datos(estudiante, matricula, solicitud, limite)
                .observacion("Practica de laboratorio " + datos.sufijo())
                .agregarSerial(laptops.seriales().get(0))
                .agregarCantidad(proyector, 2)
                .guardar();

        // Se abrió la pestaña del comprobante y la app navegó al detalle del préstamo
        assertThat(registrado.comprobante().estado()).isEqualTo(200);
        assertThat(registrado.comprobante().tipo()).startsWith("application/pdf");
        assertThat(registrado.comprobante().esPdf()).isTrue();
        assertThat(registrado.comprobante().texto()).contains("Préstamo No.: " + registrado.id())
                .contains("Estudiante: " + estudiante).contains("Matrícula: " + matricula)
                .contains(laptops.seriales().get(0)).contains(proyector);
        assertThat(page.url()).endsWith("/prestamos/" + registrado.id());
        RecibirPrestamoPage detalle = new RecibirPrestamoPage(page);
        detalle.esperarEstado("PRESTADO");
        assertThat(detalle.info()).contains(estudiante).contains(matricula)
                .contains(Fechas.formatear(solicitud)).contains(Fechas.formatear(limite))
                .contains("3 de 3").contains("Practica de laboratorio " + datos.sufijo());
        List<Fila> lineas = detalle.lineas();
        assertThat(lineas).hasSize(3);
        assertThat(lineas.stream().filter(l -> l.celdas().get(0).equals(laptops.nombre()))).hasSize(1)
                .allSatisfy(l -> assertThat(l.celdas().get(1)).isEqualTo(laptops.seriales().get(0)));
        assertThat(lineas.stream().filter(l -> l.celdas().get(0).equals(proyector))).hasSize(2)
                .allSatisfy(l -> assertThat(l.celdas().get(1)).startsWith("GEC-"));
        assertThat(lineas).allSatisfy(l -> assertThat(l.celdas().get(2)).isEqualTo("Pendiente"));

        // Disponibilidad en el catálogo: laptops 3 -> 2 disponibles; proyectores 5 -> 3 disponibles
        EquiposPage equipos = new EquiposPage(page);
        assertThat(equipos.contadores(laptops.nombre())).isEqualTo(new Contadores(3, 2, 1));
        assertThat(equipos.contadores(proyector)).isEqualTo(new Contadores(5, 3, 2));

        // Aparece en la lista de préstamos activos
        Fila activo = new PrestamosPage(page).filaActiva(matricula);
        assertThat(activo.celdas().subList(0, 7)).containsExactly(String.valueOf(registrado.id()), estudiante,
                matricula, Fechas.formatear(solicitud), Fechas.formatear(limite), "Vigente", "3 de 3");
    }

    @Test
    @DisplayName("E4: registro manual de un préstamo ya vencido aparece 'Vencido (5 días)' en la lista y en el dashboard")
    void prestamoVencidoManual() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        String proyector = fixture.equipoSinSerial(fixture.categoria(), "Proyector", 2);
        String estudiante = datos.nombre("Luis Pena");
        String matricula = datos.matricula();
        var limite = Fechas.haceDias(5);

        Registrado registrado = new NuevoPrestamoPage(page).abrir()
                .datos(estudiante, matricula, Fechas.haceDias(20), limite)
                .agregarCantidad(proyector, 1)
                .guardar();

        // El dashboard solo muestra los 5 más atrasados: los demás escenarios con vencidos usan menos días de atraso.
        try {
            Fila activo = new PrestamosPage(page).filaActiva(matricula);
            assertThat(activo.celdas().subList(0, 7)).containsExactly(String.valueOf(registrado.id()), estudiante,
                    matricula, Fechas.formatear(Fechas.haceDias(20)), Fechas.formatear(limite), "Vencido (5 días)", "1 de 1");

            DashboardPage dashboard = new DashboardPage(page).abrir();
            assertThat(dashboard.vencidos()).isGreaterThanOrEqualTo(1);
            Fila enDashboard = vaadin.esperarFila("dash-grid-vencidos", "No. " + registrado.id(), estudiante, matricula,
                    Fechas.formatear(limite), "Vencido (5 días)", "1 unidad");
            assertThat(enDashboard.ids()).contains("dash-ver-" + registrado.id());

            // Al recibirlo deja de estar vencido y desaparece del dashboard (además sirve de limpieza)
            vaadin.clic("dash-ver-" + registrado.id());
            page.waitForURL(RecibirPrestamoPage.urlDetalle(registrado.id()));
            assertThat(new RecibirPrestamoPage(page).info()).contains("Vencido (5 días)");
            new RecibirPrestamoPage(page).recibirTodo();
            new DashboardPage(page).abrir();
            vaadin.afirmarSinFila("dash-grid-vencidos", "No. " + registrado.id());
        } finally {
            liberarPrestamo(registrado.id());
        }
    }

    @Test
    @DisplayName("E4: equipo con serial -> se elige el equipo y luego el serial (sin cantidad); sin serial -> cantidad (R-24a)")
    void equipoConSerialSeEligeSerial() {
        entrarComoAdmin();
        Fixture fixture = new Fixture(page, datos);
        String categoria = fixture.categoria();
        var laptops = fixture.equipoConSeriales(categoria, "Laptop", 3);
        var otras = fixture.equipoConSeriales(categoria, "Monitor", 1);
        String proyector = fixture.equipoSinSerial(categoria, "Proyector", 3);
        String estudiante = datos.nombre("Elena Cruz");
        String matricula = datos.matricula();
        String elegido = laptops.seriales().get(1);

        NuevoPrestamoPage formulario = new NuevoPrestamoPage(page).abrir()
                .datos(estudiante, matricula, Fechas.hoy(), Fechas.dentroDeDias(4));

        // El equipo con serial no pide cantidad y ofrece SOLO sus seriales disponibles
        formulario.elegirEquipoConSerial(laptops.nombre());
        assertThat(formulario.serialesOfrecidos()).containsExactlyInAnyOrderElementsOf(laptops.seriales())
                .doesNotContainAnyElementsOf(otras.seriales());
        formulario.agregarUnidadDeEquipo(laptops.nombre(), elegido);
        // El serial ya agregado no se vuelve a ofrecer
        formulario.elegirEquipoConSerial(laptops.nombre());
        assertThat(formulario.serialesOfrecidos()).hasSize(2).doesNotContain(elegido);

        // El equipo sin serial vuelve a mostrar la cantidad
        formulario.elegirEquipoSinSerial(proyector).agregarCantidad(proyector, 2);
        // El campo directo de serial se mantiene
        formulario.agregarSerial(otras.seriales().get(0));
        Registrado registrado = formulario.guardar();

        assertThat(registrado.comprobante().texto()).contains("Escuela de Ing. en Computación y Telecomunicaciones")
                .contains("Estudiante: " + estudiante);
        assertThat(registrado.comprobante().textoSinEspacios()).contains(elegido, otras.seriales().get(0));
        List<Fila> lineas = new RecibirPrestamoPage(page).lineas();
        assertThat(lineas).hasSize(4);
        assertThat(lineas.stream().filter(l -> l.celdas().get(0).equals(laptops.nombre())))
                .singleElement().satisfies(l -> assertThat(l.celdas().get(1)).isEqualTo(elegido));
        EquiposPage equipos = new EquiposPage(page);
        assertThat(equipos.contadores(laptops.nombre())).isEqualTo(new Contadores(3, 2, 1));
        assertThat(equipos.contadores(proyector)).isEqualTo(new Contadores(3, 1, 2));
        liberarPrestamo(registrado.id());
    }
}
