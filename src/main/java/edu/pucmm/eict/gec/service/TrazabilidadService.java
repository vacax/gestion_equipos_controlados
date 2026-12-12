package edu.pucmm.eict.gec.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.Movimiento;
import edu.pucmm.eict.gec.domain.Prestamo;
import edu.pucmm.eict.gec.domain.PrestamoDetalle;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.domain.TipoMovimiento;
import edu.pucmm.eict.gec.repository.MovimientoRepository;
import edu.pucmm.eict.gec.repository.PrestamoDetalleRepository;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.service.dto.EventoTrazabilidadDto;
import edu.pucmm.eict.gec.service.dto.EventoTrazabilidadDto.Tipo;
import edu.pucmm.eict.gec.service.dto.TrazabilidadDto;

import jakarta.annotation.security.RolesAllowed;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Trazabilidad completa de una unidad (R-46): entrada, préstamos, devoluciones y salida, en orden.
 * Cuatro consultas fijas por unidad (unidad+entrada, préstamos, salidas), sin importar cuántos eventos tenga.
 */
@Service
@Transactional(readOnly = true)
@RolesAllowed({"ADMIN", "GESTIONAR_EQUIPO", "GESTIONAR_PRESTAMO", "GESTIONAR_MOVIMIENTO"})
public class TrazabilidadService {

    static final String ENTRADA_ANTIGUA = "Entrada anterior al registro de constancias";

    private final EquipoSerialRepository seriales;
    private final PrestamoDetalleRepository detalles;
    private final MovimientoRepository movimientos;

    public TrazabilidadService(EquipoSerialRepository seriales, PrestamoDetalleRepository detalles,
                               MovimientoRepository movimientos) {
        this.seriales = seriales;
        this.detalles = detalles;
        this.movimientos = movimientos;
    }

    /** Trazabilidad por serial. Si no existe, {@link ReglaNegocioException}. */
    public TrazabilidadDto porSerial(String serial) {
        String buscado = Textos.normalizar(serial);
        if (buscado == null) {
            throw new ReglaNegocioException("Escriba el serial de la unidad");
        }
        EquipoSerial unidad = seriales.trazabilidadPorSerial(buscado)
                .orElseThrow(() -> new ReglaNegocioException("El serial " + buscado + " no existe"));
        return armar(unidad);
    }

    /** Trazabilidad por id de la unidad. */
    public TrazabilidadDto porUnidad(Long unidadId) {
        EquipoSerial unidad = seriales.trazabilidadPorId(unidadId)
                .orElseThrow(() -> new ReglaNegocioException("La unidad no existe"));
        return armar(unidad);
    }

    private TrazabilidadDto armar(EquipoSerial u) {
        List<PrestamoDetalle> prestamos = detalles.historialPorUnidad(u.getId());
        List<Movimiento> salidas = movimientos.findByEquipoSerialIdAndTipoOrderByIdAsc(u.getId(), TipoMovimiento.SALIDA);

        List<EventoTrazabilidadDto> eventos = new ArrayList<>();
        eventos.add(eventoEntrada(u));
        PrestamoDetalle actual = null;
        for (PrestamoDetalle d : prestamos) {
            Prestamo p = d.getPrestamo();
            eventos.add(new EventoTrazabilidadDto(Tipo.PRESTAMO, d.getFechaCreacion(),
                    "Préstamo No. " + p.getId() + " a " + p.getNombreEstudiante() + " (" + p.getMatriculaEstudiante()
                            + "). Solicitud " + Textos.fecha(p.getFechaSolicitud()) + ", límite "
                            + Textos.fecha(p.getFechaLimite()),
                    d.getEntregadoPor(), p.getId(), null, null));
            if (d.isDevuelto()) {
                eventos.add(eventoDevolucion(d, salidas));
            } else {
                actual = d;
            }
        }
        for (Movimiento s : salidas) {
            Long prestamoId = prestamoDeSalida(s, prestamos);
            eventos.add(new EventoTrazabilidadDto(Tipo.SALIDA, s.getFecha(),
                    "Salida No. " + s.getId() + (s.getComentario() == null ? "" : ": " + s.getComentario()),
                    s.getCreadoPor(), prestamoId, s.getId(), null));
        }
        // Orden estable: ante fechas iguales se conserva la secuencia natural (entrada, préstamo, devolución, salida).
        eventos.sort(Comparator.comparing(EventoTrazabilidadDto::fecha));

        Prestamo p = u.isPrestado() && actual != null ? actual.getPrestamo() : null;
        return new TrazabilidadDto(u.getId(), u.getSerial(), u.getEquipo().getId(), u.getEquipo().getNombre(),
                u.getEquipo().getCategoria().getNombre(), u.isGenerado(), u.getEstado(), u.isPrestado(),
                u.isHabilitado(), p == null ? null : p.getId(), p == null ? null : p.getNombreEstudiante(),
                p == null ? null : p.getMatriculaEstudiante(), p == null ? null : p.getFechaLimite(), eventos);
    }

    /** Sin entrada vinculada (unidades anteriores a la V2) se usa el alta de la unidad como fecha. */
    private static EventoTrazabilidadDto eventoEntrada(EquipoSerial u) {
        Movimiento e = u.getMovimientoEntrada();
        if (e == null) {
            return new EventoTrazabilidadDto(Tipo.ENTRADA, u.getFechaCreacion(), ENTRADA_ANTIGUA,
                    u.getCreadoPor(), null, null, null);
        }
        return new EventoTrazabilidadDto(Tipo.ENTRADA, e.getFecha(),
                "Entrada No. " + e.getId() + (e.getComentario() == null ? "" : ": " + e.getComentario()),
                e.getCreadoPor(), null, e.getId(), null);
    }

    private static EventoTrazabilidadDto eventoDevolucion(PrestamoDetalle d, List<Movimiento> salidas) {
        ResultadoDevolucion r = d.getResultado();
        StringBuilder txt = new StringBuilder("Devuelta del préstamo No. " + d.getPrestamo().getId()
                + ": " + resultado(r));
        if (d.getNota() != null) {
            txt.append(". ").append(d.getNota());
        }
        Long salidaId = null;
        if (r != ResultadoDevolucion.BUENO) {
            salidaId = salidas.stream().filter(s -> s.getFecha().equals(d.getFechaDevolucion()))
                    .findFirst().or(() -> salidas.stream().findFirst()).map(Movimiento::getId).orElse(null);
        }
        return new EventoTrazabilidadDto(Tipo.DEVOLUCION, d.getFechaDevolucion(), txt.toString(),
                d.getRecibidoPor(), d.getPrestamo().getId(), salidaId, r);
    }

    /** La salida automática por daño o pérdida (R-32) pertenece al préstamo cuya devolución la causó. */
    private static Long prestamoDeSalida(Movimiento salida, List<PrestamoDetalle> prestamos) {
        return prestamos.stream()
                .filter(d -> d.isDevuelto() && d.getResultado() != ResultadoDevolucion.BUENO)
                .filter(d -> salida.getFecha().equals(d.getFechaDevolucion()))
                .findFirst().map(d -> d.getPrestamo().getId()).orElse(null);
    }

    static String resultado(ResultadoDevolucion r) {
        return switch (r) {
            case BUENO -> "Bueno";
            case DANADO -> "Dañado";
            case PERDIDO -> "Perdido";
        };
    }
}
