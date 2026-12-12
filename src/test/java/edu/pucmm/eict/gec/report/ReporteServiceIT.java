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
}
