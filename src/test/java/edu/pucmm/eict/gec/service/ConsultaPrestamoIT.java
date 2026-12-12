package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.LineaPrestamo;
import edu.pucmm.eict.gec.service.dto.BusquedaSerialDto;
import edu.pucmm.eict.gec.service.dto.DashboardDto;
import edu.pucmm.eict.gec.service.dto.PendienteEquipoDto;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;
import edu.pucmm.eict.gec.support.TestClockConfig;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.test.context.support.WithMockUser;

class ConsultaPrestamoIT extends AbstractServicioTest {

    static final LocalDate HOY = LocalDate.of(2026, 3, 10);

    @Autowired ConsultaPrestamoService consulta;
    @Autowired PrestamoService prestamos;

    Equipo laptop;
    Equipo cable;

    @BeforeEach
    void datosBase() {
        CategoriaEquipo cat = datos.categoria("General");
        laptop = datos.equipo("Laptop", cat, true);
        cable = datos.equipo("Cable", cat, false);
        for (int i = 1; i <= 12; i++) {
            datos.unidad(cable, "C-" + i, true, EstadoEquipo.BUENO, false, true);
        }
        for (int i = 1; i <= 3; i++) {
            datos.unidad(laptop, "L-" + i, EstadoEquipo.BUENO, false, true);
        }
    }

    private PrestamoDetalleDto prestar(String nombre, String matricula, LocalDate limite, int cables) {
        return prestamos.crearPrestamo(new CrearPrestamoCmd(nombre, matricula, HOY.minusDays(30), limite, null,
                List.of(LineaPrestamo.porCantidad(cable.getId(), cables))));
    }

    /** Escenario: A(-5, 2 cables), B(-1), C(hoy), D(+7), E(+8), F(devuelto, -10). */
    private void escenario() {
        prestar("Alba", "A-1", HOY.minusDays(5), 2);
        prestar("Beto", "B-2", HOY.minusDays(1), 1);
        prestar("Carla", "C-3", HOY, 1);
        prestar("Dino", "D-4", HOY.plusDays(7), 1);
        prestar("Eva", "E-5", HOY.plusDays(8), 1);
        PrestamoDetalleDto f = prestar("Fabio", "F-6", HOY.minusDays(10), 1);
        prestamos.recibirTodo(f.id());
    }

    @Test
    @DisplayName("R-40: activos = estado PRESTADO, por fecha límite ascendente, con totales y pendientes")
    void activos() {
        escenario();

        List<PrestamoResumenDto> activos = consulta.listarActivos();

        assertThat(activos).extracting(PrestamoResumenDto::estudiante)
                .containsExactly("Alba", "Beto", "Carla", "Dino", "Eva");
        assertThat(activos).allMatch(p -> p.estado() == EstadoPrestamo.PRESTADO);
        PrestamoResumenDto alba = activos.get(0);
        assertThat(alba.totalUnidades()).isEqualTo(2);
        assertThat(alba.pendientes()).isEqualTo(2);
    }

    @Test
    @DisplayName("R-41: vencidos = activos con fechaLimite < hoy, la más antigua primero, con días de atraso")
    void vencidos() {
        escenario();

        List<PrestamoResumenDto> vencidos = consulta.listarVencidos();

        assertThat(vencidos).extracting(PrestamoResumenDto::estudiante).containsExactly("Alba", "Beto");
        assertThat(vencidos).extracting(PrestamoResumenDto::diasAtraso).containsExactly(5L, 1L);
        assertThat(vencidos).allMatch(PrestamoResumenDto::vencido);
        // El de hoy no está vencido; el devuelto tampoco aunque su límite sea anterior.
        assertThat(consulta.listarActivos().get(2).vencido()).isFalse();
    }

    @Test
    @DisplayName("R-41: con el reloj movido, 'hoy' cambia y la fecha límite igual a hoy pasa a vencida al día siguiente")
    void vencidosConRelojMovido() {
        escenario();
        reloj.fijar(TestClockConfig.INICIO.plusDays(1));

        List<PrestamoResumenDto> vencidos = consulta.listarVencidos();

        assertThat(vencidos).extracting(PrestamoResumenDto::estudiante).containsExactly("Alba", "Beto", "Carla");
        assertThat(vencidos).extracting(PrestamoResumenDto::diasAtraso).containsExactly(6L, 2L, 1L);
    }

    @Test
    @DisplayName("R-42: por vencer = activos con hoy <= límite <= hoy+7 (incluye ambos extremos); excluye vencidos y +8")
    void porVencer() {
        escenario();

        assertThat(consulta.listarPorVencer()).extracting(PrestamoResumenDto::estudiante)
                .containsExactly("Carla", "Dino");
        assertThat(consulta.contarPorVencer()).isEqualTo(2);
    }

    @Test
    @DisplayName("R-43: historial paginado en servidor con filtro por texto (nombre o matrícula) y por estado")
    void historial() {
        escenario();

        Page<PrestamoResumenDto> todos = consulta.historial(null, null, PageRequest.of(0, 4));
        assertThat(todos.getTotalElements()).isEqualTo(6);
        assertThat(todos.getContent()).hasSize(4);
        assertThat(todos.getContent()).extracting(PrestamoResumenDto::estudiante)
                .containsExactly("Fabio", "Eva", "Dino", "Carla"); // id descendente por defecto
        assertThat(consulta.historial("", null, PageRequest.of(1, 4)).getContent()).hasSize(2);

        assertThat(consulta.historial("  ALB ", null, PageRequest.of(0, 10)).getContent())
                .extracting(PrestamoResumenDto::estudiante).containsExactly("Alba");
        assertThat(consulta.historial("d-4", null, PageRequest.of(0, 10)).getContent())
                .extracting(PrestamoResumenDto::estudiante).containsExactly("Dino");
        Page<PrestamoResumenDto> devueltos = consulta.historial(null, EstadoPrestamo.DEVUELTO, PageRequest.of(0, 10));
        assertThat(devueltos.getContent()).extracting(PrestamoResumenDto::estudiante).containsExactly("Fabio");
        assertThat(devueltos.getContent().get(0).pendientes()).isZero();
        assertThat(devueltos.getContent().get(0).vencido()).isFalse();
        assertThat(consulta.historial(null, EstadoPrestamo.PRESTADO, PageRequest.of(0, 2,
                Sort.by("fechaLimite"))).getContent())
                .extracting(PrestamoResumenDto::estudiante).containsExactly("Alba", "Beto");
        assertThat(consulta.historial("zzz", null, PageRequest.of(0, 10)).getTotalElements()).isZero();
    }

    @Test
    @DisplayName("R-44: pendientes por equipo = detalles no devueltos de ese equipo, con estudiante, matrícula, serial y límite")
    void pendientesPorEquipo() {
        PrestamoDetalleDto a = prestar("Alba", "A-1", HOY.minusDays(2), 2);
        prestamos.crearPrestamo(new CrearPrestamoCmd("Beto", "B-2", null, HOY.plusDays(4), null,
                List.of(LineaPrestamo.porSerial("L-1"))));
        prestamos.recibirDetalle(a.lineas().get(0).detalleId(), ResultadoDevolucion.BUENO, null);

        List<PendienteEquipoDto> cables = consulta.pendientesPorEquipo(cable.getId());
        assertThat(cables).hasSize(1);
        PendienteEquipoDto c = cables.get(0);
        assertThat(c.estudiante()).isEqualTo("Alba");
        assertThat(c.matricula()).isEqualTo("A-1");
        assertThat(c.serial()).isEqualTo(a.lineas().get(1).serial());
        assertThat(c.fechaLimite()).isEqualTo(HOY.minusDays(2));
        assertThat(c.vencido()).isTrue();
        assertThat(c.prestamoId()).isEqualTo(a.id());
        assertThat(consulta.pendientesPorEquipo(laptop.getId())).extracting(PendienteEquipoDto::serial)
                .containsExactly("L-1");
        assertThatThrownBy(() -> consulta.pendientesPorEquipo(999_999L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-45: buscar por serial dice si está disponible y, si está prestado, en qué préstamo y de quién")
    void buscarPorSerial() {
        PrestamoDetalleDto p = prestamos.crearPrestamo(new CrearPrestamoCmd("Beto", "B-2", null, HOY.plusDays(4),
                null, List.of(LineaPrestamo.porSerial("L-1"))));
        datos.unidad(laptop, "L-DANADA", EstadoEquipo.DANADO, false, true);

        BusquedaSerialDto disponible = consulta.buscarPorSerial(" l-2 ");
        assertThat(disponible.encontrado()).isTrue();
        assertThat(disponible.disponible()).isTrue();
        assertThat(disponible.prestado()).isFalse();
        assertThat(disponible.equipo()).isEqualTo("Laptop");
        assertThat(disponible.prestamoId()).isNull();

        BusquedaSerialDto prestado = consulta.buscarPorSerial("L-1");
        assertThat(prestado.disponible()).isFalse();
        assertThat(prestado.prestado()).isTrue();
        assertThat(prestado.prestamoId()).isEqualTo(p.id());
        assertThat(prestado.estudiante()).isEqualTo("Beto");
        assertThat(prestado.matricula()).isEqualTo("B-2");
        assertThat(prestado.fechaLimite()).isEqualTo(HOY.plusDays(4));

        BusquedaSerialDto danada = consulta.buscarPorSerial("L-DANADA");
        assertThat(danada.encontrado()).isTrue();
        assertThat(danada.disponible()).isFalse();
        assertThat(danada.estado()).isEqualTo(EstadoEquipo.DANADO);

        assertThat(consulta.buscarPorSerial("NOEXISTE").encontrado()).isFalse();
        assertThat(consulta.buscarPorSerial("   ").encontrado()).isFalse();
        assertThat(consulta.buscarPorSerial(null).encontrado()).isFalse();
    }

    @Test
    @DisplayName("Detalle de préstamo: líneas con equipo, serial y quién entregó")
    void detalle() {
        PrestamoDetalleDto p = prestar("Alba", "A-1", HOY.plusDays(3), 2);

        PrestamoDetalleDto d = consulta.obtenerDetalle(p.id());

        assertThat(d.id()).isEqualTo(p.id());
        assertThat(d.lineas()).hasSize(2);
        assertThat(d.lineas()).allMatch(l -> l.equipo().equals("Cable") && l.entregadoPor().equals("tester"));
        assertThat(d.totalUnidades()).isEqualTo(2);
        assertThatThrownBy(() -> consulta.obtenerDetalle(999_999L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("Dashboard: tarjetas y top 5 de vencidos (R-41)")
    void dashboard() {
        for (int i = 1; i <= 6; i++) {
            prestar("Est" + i, "M-" + i, HOY.minusDays(i), 1);
        }
        prestar("Al día", "M-9", HOY.plusDays(3), 1);

        DashboardDto d = consulta.dashboard();

        assertThat(d.equiposHabilitados()).isEqualTo(2);
        assertThat(d.prestamosActivos()).isEqualTo(7);
        assertThat(d.prestamosVencidos()).isEqualTo(6);
        assertThat(d.unidadesDisponibles()).isEqualTo(12 - 7 + 3);
        assertThat(d.topVencidos()).hasSize(5);
        assertThat(d.topVencidos()).extracting(PrestamoResumenDto::estudiante)
                .containsExactly("Est6", "Est5", "Est4", "Est3", "Est2");
        assertThat(consulta.listarVencidos()).hasSize(6); // el reporte los lista todos
    }

    @Test
    @DisplayName("R-56: el dashboard y el aviso de por vencer los ve cualquier usuario autenticado")
    @WithMockUser(username = "solo-usuarios", roles = "GESTIONAR_USUARIO")
    void dashboardParaCualquierAutenticado() {
        assertThat(consulta.dashboard().prestamosActivos()).isZero();
        assertThat(consulta.contarPorVencer()).isZero();
        assertThat(consulta.listarPorVencer()).isEmpty();
    }

    @Test
    @DisplayName("R-24a: serialesDisponibles lista solo las unidades disponibles del equipo, con búsqueda parcial y límite")
    void serialesDisponiblesDeUnEquipo() {
        Equipo monitor = datos.equipo("Monitor", cable.getCategoria(), true);
        datos.unidad(monitor, "DELL-B2", EstadoEquipo.BUENO, false, true);
        datos.unidad(monitor, "DELL-A1", EstadoEquipo.BUENO, false, true);
        datos.unidad(monitor, "DELL-C3", EstadoEquipo.BUENO, false, true);
        datos.unidad(monitor, "HP-1", EstadoEquipo.BUENO, false, true);
        datos.unidad(monitor, "DELL-PRESTADA", EstadoEquipo.BUENO, true, true);
        datos.unidad(monitor, "DELL-BAJA", EstadoEquipo.BUENO, false, false);
        datos.unidad(monitor, "DELL-ROTA", EstadoEquipo.DANADO, false, true);
        datos.unidad(cable, "DELL-OTRO-EQUIPO", true, EstadoEquipo.BUENO, false, true);

        assertThat(consulta.serialesDisponibles(monitor.getId(), "", 10)).extracting(u -> u.serial())
                .containsExactly("DELL-A1", "DELL-B2", "DELL-C3", "HP-1");
        assertThat(consulta.serialesDisponibles(monitor.getId(), " dell ", 10)).extracting(u -> u.serial())
                .containsExactly("DELL-A1", "DELL-B2", "DELL-C3");
        assertThat(consulta.serialesDisponibles(monitor.getId(), "dell", 2)).hasSize(2);
        assertThat(consulta.serialesDisponibles(monitor.getId(), null, 1)).hasSize(1);
        assertThat(consulta.serialesDisponibles(monitor.getId(), "zzz", 10)).isEmpty();
        assertThat(consulta.serialesDisponibles(monitor.getId(), "", 0)).isEmpty();
        assertThat(consulta.serialesDisponibles(null, "", 5)).isEmpty();
        assertThat(consulta.serialesDisponibles(999_999L, "", 5)).isEmpty();
        assertThat(consulta.serialesDisponibles(monitor.getId(), "A1", 5)).singleElement()
                .satisfies(u -> assertThat(u.disponible()).isTrue());
    }

    @Test
    @DisplayName("R-24a: un equipo deshabilitado no ofrece seriales y el servicio exige GESTIONAR_PRESTAMO")
    void serialesDisponiblesDeEquipoDeshabilitado() {
        Equipo monitor = datos.equipo("Monitor", cable.getCategoria(), true);
        datos.unidad(monitor, "DELL-A1", EstadoEquipo.BUENO, false, true);
        monitor.setHabilitado(false);
        datos.equipoGuardar(monitor);

        assertThat(consulta.serialesDisponibles(monitor.getId(), "", 5)).isEmpty();
    }

    @Test
    @DisplayName("R-24a: serialesDisponibles se deniega sin GESTIONAR_PRESTAMO")
    @WithMockUser(username = "mov", roles = "GESTIONAR_MOVIMIENTO")
    void serialesDisponiblesSinRol() {
        assertThatThrownBy(() -> consulta.serialesDisponibles(laptop.getId(), "", 5))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }
}
