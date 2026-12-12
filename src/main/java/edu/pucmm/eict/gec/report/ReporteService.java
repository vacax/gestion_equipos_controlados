package edu.pucmm.eict.gec.report;

import java.time.Clock;
import java.time.LocalDateTime;

import edu.pucmm.eict.gec.service.ConsultaPrestamoService;
import edu.pucmm.eict.gec.service.MovimientoService;
import edu.pucmm.eict.gec.service.TrazabilidadService;

import jakarta.annotation.security.RolesAllowed;

import org.springframework.stereotype.Service;

/** Reportes PDF (R-60 a R-65). Los datos salen de {@link ConsultaPrestamoService}, nunca de repositorios. */
@Service
public class ReporteService {

    private final ConsultaPrestamoService consulta;
    private final MovimientoService movimientos;
    private final TrazabilidadService trazabilidad;
    private final Clock clock;

    public ReporteService(ConsultaPrestamoService consulta, MovimientoService movimientos,
                          TrazabilidadService trazabilidad, Clock clock) {
        this.consulta = consulta;
        this.movimientos = movimientos;
        this.trazabilidad = trazabilidad;
        this.clock = clock;
    }

    /** R-60: comprobante de préstamo. */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public byte[] comprobantePrestamo(Long prestamoId) {
        return ComprobantePrestamoPdf.prestamo(consulta.obtenerDetalle(prestamoId), ahora());
    }

    /** R-61: comprobante de recepción. */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public byte[] comprobanteRecepcion(Long prestamoId) {
        return ComprobantePrestamoPdf.recepcion(consulta.obtenerDetalle(prestamoId), ahora());
    }

    /** R-62: listado de préstamos vencidos (o activos). */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public byte[] listadoPrestamos(boolean vencidos) {
        var datos = vencidos ? consulta.listarVencidos() : consulta.listarActivos();
        return ListadoPrestamosPdf.generar(datos, vencidos, ahora());
    }

    /** R-63 (entrada) o R-64 (salida), según el tipo del movimiento. */
    @RolesAllowed({"ADMIN", "GESTIONAR_MOVIMIENTO"})
    public byte[] constanciaMovimiento(Long movimientoId) {
        return ConstanciaMovimientoPdf.generar(movimientos.obtenerDetalle(movimientoId), ahora());
    }

    /** R-65: ficha de trazabilidad de una unidad. */
    @RolesAllowed({"ADMIN", "GESTIONAR_EQUIPO", "GESTIONAR_PRESTAMO", "GESTIONAR_MOVIMIENTO"})
    public byte[] fichaTrazabilidad(Long unidadId) {
        return FichaTrazabilidadPdf.generar(trazabilidad.porUnidad(unidadId), ahora());
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(clock);
    }
}
