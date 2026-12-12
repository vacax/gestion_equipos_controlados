package edu.pucmm.eict.gec.report;

import static edu.pucmm.eict.gec.report.PdfPruebas.texto;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd;
import edu.pucmm.eict.gec.service.EntradaCmd;
import edu.pucmm.eict.gec.service.MovimientoService;
import edu.pucmm.eict.gec.service.ReglaNegocioException;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.LineaPrestamo;
import edu.pucmm.eict.gec.service.PrestamoService;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

class ReporteServiceIT extends AbstractServicioTest {

    @Autowired ReporteService reportes;
    @Autowired PrestamoService prestamos;
    @Autowired MovimientoService movimientos;
    @Autowired EquipoSerialRepository seriales;

    private PrestamoDetalleDto datosBase() {
        CategoriaEquipo cat = datos.categoria("General");
        Equipo laptop = datos.equipo("Laptop", cat, true);
        datos.unidad(laptop, "LAP-100", EstadoEquipo.BUENO, false, true);
        datos.unidad(laptop, "LAP-101", EstadoEquipo.BUENO, false, true);
        // El reloj de pruebas está fijo en 2026-03-10: la fecha límite ya pasó, por lo que el préstamo está vencido.
        return prestamos.crearPrestamo(new CrearPrestamoCmd("Rosa Núñez", "2018-0777",
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5), "Tesis",
                List.of(LineaPrestamo.porSerial("LAP-100"),
                        LineaPrestamo.porSerial("LAP-101"))));
    }

    @Test
    @DisplayName("R-60/R-61: los comprobantes llevan los datos reales del préstamo")
    void comprobantes() {
        PrestamoDetalleDto prestamo = datosBase();
        String t = texto(reportes.comprobantePrestamo(prestamo.id()));
        assertThat(t).contains("Comprobante de Préstamo", "Rosa Núñez", "2018-0777", "LAP-100", "LAP-101",
                "05/03/2026", "Generado: 10/03/2026 09:30", "Entregado por: tester");

        prestamos.recibirDetalle(prestamo.lineas().get(0).detalleId(),
                edu.pucmm.eict.gec.domain.ResultadoDevolucion.DANADO, "Golpeada");
        String r = texto(reportes.comprobanteRecepcion(prestamo.id()));
        assertThat(r).contains("Comprobante de Recepción", "Dañado", "Golpeada", "tester",
                "Unidades: 2 · Pendientes: 1");
    }

    @Test
    @DisplayName("R-62: listados de vencidos y activos")
    void listados() {
        datosBase();
        String v = texto(reportes.listadoPrestamos(true));
        assertThat(v).contains("Préstamos Vencidos", "Rosa Núñez", "Días de atraso", "Total de préstamos: 1");
        String a = texto(reportes.listadoPrestamos(false));
        assertThat(a).contains("Préstamos Activos", "Rosa Núñez").doesNotContain("Días de atraso");
    }

    @Test
    @DisplayName("Sin el rol GESTIONAR_PRESTAMO se recibe AccessDeniedException")
    @WithMockUser(username = "otro", roles = "GESTIONAR_EQUIPO")
    void sinRol() {
        Long id = 1L;
        assertThatThrownBy(() -> reportes.comprobantePrestamo(id)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> reportes.comprobanteRecepcion(id)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> reportes.listadoPrestamos(true)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("R-63: constancia de una entrada real lista TODOS sus seriales y lleva la escuela")
    void constanciaDeEntrada() {
        Equipo laptop = datos.equipo("Laptop Dell", datos.categoria("Computadoras"), true);
        var e = movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(),
                List.of("DELL-1", "DELL-2", "DELL-3"), "Compra"));
        movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("OTRA-1"), "Otra"));

        String t = texto(reportes.constanciaMovimiento(e.id()));

        assertThat(t).contains("Escuela de Ing. en Computación y Telecomunicaciones",
                "Constancia de Entrada No. " + e.id(), "tester", "Laptop Dell", "Computadoras", "Compra",
                "DELL-1", "DELL-2", "DELL-3", "Seriales registrados: 3", "Recibido por (tester)")
                .doesNotContain("OTRA-1");
    }

    @Test
    @DisplayName("R-64: constancias de la baja manual y de la salida por daño (con su préstamo)")
    void constanciasDeSalida() {
        PrestamoDetalleDto p = datosBase();
        datos.unidad(seriales.findBySerial("LAP-100").orElseThrow().getEquipo(), "LAP-102", EstadoEquipo.BUENO, false, true);
        var baja = movimientos.registrarSalida(new edu.pucmm.eict.gec.service.SalidaCmd(
                seriales.findBySerial("LAP-102").orElseThrow().getId(), "Obsoleta"));
        prestamos.recibirDetalle(p.lineas().get(0).detalleId(),
                edu.pucmm.eict.gec.domain.ResultadoDevolucion.DANADO, "Golpeada");
        Long salidaDano = movimientos.listar(org.springframework.data.domain.PageRequest.of(0, 10)).getContent()
                .get(0).id();

        String manual = texto(reportes.constanciaMovimiento(baja.id()));
        assertThat(manual).contains("Constancia de Salida No. " + baja.id(), "LAP-102", "Obsoleta", "Bueno")
                .doesNotContain("Estudiante");

        String dano = texto(reportes.constanciaMovimiento(salidaDano));
        assertThat(dano).contains("Constancia de Salida No. " + salidaDano, "LAP-100", "Dañado",
                "Salida por DAÑO: Golpeada", "Préstamo No.:", String.valueOf(p.id()), "Rosa Núñez", "2018-0777");
        assertThatThrownBy(() -> reportes.constanciaMovimiento(999_999L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-65: ficha de trazabilidad con la línea de tiempo real de la unidad")
    void fichaDeTrazabilidad() {
        PrestamoDetalleDto p = datosBase();
        prestamos.recibirDetalle(p.lineas().get(0).detalleId(),
                edu.pucmm.eict.gec.domain.ResultadoDevolucion.PERDIDO, "No apareció");
        Long unidad = seriales.findBySerial("LAP-100").orElseThrow().getId();

        String t = texto(reportes.fichaTrazabilidad(unidad));

        assertThat(t).contains("Escuela de Ing. en Computación y Telecomunicaciones", "Ficha de Trazabilidad",
                "LAP-100", "Laptop", "De baja (Perdido)", "Entrada", "anterior al registro de constancias",
                "Préstamo No. " + p.id() + " a Rosa Núñez", "Devolución", "No apareció", "Salida", "Eventos: 4");
        assertThatThrownBy(() -> reportes.fichaTrazabilidad(999_999L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-63/R-64/R-65: roles - constancias solo GESTIONAR_MOVIMIENTO; ficha equipo, préstamo o movimiento")
    @WithMockUser(username = "equipo", roles = "GESTIONAR_EQUIPO")
    void rolesDeLosReportesNuevos() {
        assertThatThrownBy(() -> reportes.constanciaMovimiento(1L)).isInstanceOf(AccessDeniedException.class);
        // La ficha sí está permitida a quien gestiona equipos: falla por datos (no existe), no por permisos.
        assertThatThrownBy(() -> reportes.fichaTrazabilidad(1L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-63/R-65: sin rol alguno de gestión se deniegan la constancia y la ficha")
    @WithMockUser(username = "usuarios", roles = "GESTIONAR_USUARIO")
    void sinRolNuevos() {
        assertThatThrownBy(() -> reportes.constanciaMovimiento(1L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> reportes.fichaTrazabilidad(1L)).isInstanceOf(AccessDeniedException.class);
    }
}
