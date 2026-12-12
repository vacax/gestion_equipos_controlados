package edu.pucmm.eict.gec.report;

import java.time.Clock;
import java.time.LocalDateTime;

import edu.pucmm.eict.gec.service.ConsultaPrestamoService;

import jakarta.annotation.security.RolesAllowed;

import org.springframework.stereotype.Service;

/** Reportes PDF (R-60, R-61, R-62). Los datos salen de {@link ConsultaPrestamoService}, nunca de repositorios. */
@Service
public class ReporteService {

    private final ConsultaPrestamoService consulta;
    private final Clock clock;

    public ReporteService(ConsultaPrestamoService consulta, Clock clock) {
        this.consulta = consulta;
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

    private LocalDateTime ahora() {
        return LocalDateTime.now(clock);
    }
}
