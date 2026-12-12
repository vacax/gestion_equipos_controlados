package edu.pucmm.eict.gec.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import edu.pucmm.eict.gec.domain.Prestamo;
import edu.pucmm.eict.gec.repository.ConteoDetalles;
import edu.pucmm.eict.gec.repository.PrestamoDetalleRepository;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.PrestamoLineaDto;
import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;

import org.springframework.stereotype.Component;

/** Convierte préstamos en DTOs (debe usarse dentro de una transacción: navega relaciones lazy). */
@Component
class PrestamoMapper {

    private final Clock clock;
    private final PrestamoDetalleRepository detalles;

    PrestamoMapper(Clock clock, PrestamoDetalleRepository detalles) {
        this.clock = clock;
        this.detalles = detalles;
    }

    LocalDate hoy() {
        return LocalDate.now(clock);
    }

    /** Resúmenes con total/pendientes calculados en una sola consulta para todos los préstamos. */
    List<PrestamoResumenDto> resumenes(Collection<Prestamo> prestamos) {
        if (prestamos.isEmpty()) {
            return List.of();
        }
        Map<Long, ConteoDetalles> conteos = new HashMap<>();
        detalles.conteosPorPrestamo(prestamos.stream().map(Prestamo::getId).toList())
                .forEach(c -> conteos.put(c.prestamoId(), c));
        LocalDate hoy = hoy();
        return prestamos.stream().map(p -> {
            ConteoDetalles c = conteos.get(p.getId());
            return PrestamoResumenDto.de(p, c == null ? 0 : c.total(), c == null ? 0 : c.pendientes(), hoy);
        }).toList();
    }

    PrestamoDetalleDto detalle(Prestamo p) {
        LocalDate hoy = hoy();
        long atraso = PrestamoResumenDto.diasAtraso(p.getEstado(), p.getFechaLimite(), hoy);
        List<PrestamoLineaDto> lineas = p.getDetalles().stream().map(PrestamoLineaDto::de).toList();
        return new PrestamoDetalleDto(p.getId(), p.getNombreEstudiante(), p.getMatriculaEstudiante(),
                p.getFechaSolicitud(), p.getFechaLimite(), p.getObservacion(), p.getEstado(), atraso > 0, atraso,
                p.getCreadoPor(), lineas);
    }
}
