package edu.pucmm.eict.gec.service;

import java.time.LocalDate;
import java.util.List;

import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.Prestamo;
import edu.pucmm.eict.gec.domain.PrestamoDetalle;
import edu.pucmm.eict.gec.repository.EquipoRepository;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.repository.PrestamoDetalleRepository;
import edu.pucmm.eict.gec.repository.PrestamoRepository;
import edu.pucmm.eict.gec.service.dto.BusquedaSerialDto;
import edu.pucmm.eict.gec.service.dto.DashboardDto;
import edu.pucmm.eict.gec.service.dto.PendienteEquipoDto;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;
import edu.pucmm.eict.gec.service.dto.UnidadDto;

import jakarta.annotation.security.RolesAllowed;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas de préstamos (R-40…R-45) y datos del dashboard. Solo lectura.
 * Roles: gestionar préstamos; el dashboard y el aviso de "por vencer" del encabezado, cualquier usuario
 * autenticado (@PreAuthorize); "pendientes por equipo" también para quien gestiona equipos (vive en la vista de Equipos).
 */
@Service
@Transactional(readOnly = true)
public class ConsultaPrestamoService {

    public static final int DIAS_POR_VENCER = 7;
    public static final int TOP_VENCIDOS = 5;

    private final PrestamoRepository prestamos;
    private final PrestamoDetalleRepository detalles;
    private final EquipoRepository equipos;
    private final EquipoSerialRepository seriales;
    private final PrestamoMapper mapper;

    public ConsultaPrestamoService(PrestamoRepository prestamos, PrestamoDetalleRepository detalles,
                                   EquipoRepository equipos, EquipoSerialRepository seriales,
                                   PrestamoMapper mapper) {
        this.prestamos = prestamos;
        this.detalles = detalles;
        this.equipos = equipos;
        this.seriales = seriales;
        this.mapper = mapper;
    }

    /** R-40: todos los activos, por fecha límite ascendente (reporte "Préstamos Activos"). */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public List<PrestamoResumenDto> listarActivos() {
        return mapper.resumenes(prestamos.findByEstadoOrderByFechaLimiteAscIdAsc(EstadoPrestamo.PRESTADO));
    }

    /** R-41: todos los vencidos, el más atrasado primero (reporte "Préstamos Vencidos"). */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public List<PrestamoResumenDto> listarVencidos() {
        return mapper.resumenes(prestamos.vencidos(mapper.hoy()));
    }

    /** R-42: activos con {@code hoy <= fechaLimite <= hoy + 7}. */
    @PreAuthorize("isAuthenticated()")
    public List<PrestamoResumenDto> listarPorVencer() {
        LocalDate hoy = mapper.hoy();
        return mapper.resumenes(prestamos.porVencer(hoy, hoy.plusDays(DIAS_POR_VENCER)));
    }

    /** R-42: cantidad de préstamos por vencer (aviso del encabezado). */
    @PreAuthorize("isAuthenticated()")
    public long contarPorVencer() {
        LocalDate hoy = mapper.hoy();
        return prestamos.contarPorVencer(hoy, hoy.plusDays(DIAS_POR_VENCER));
    }

    /**
     * R-43: historial paginado en servidor. {@code texto} (nombre o matrícula) y {@code estado} son opcionales.
     * Si el {@code Pageable} no trae orden, se ordena por id descendente; si lo trae, usar propiedades de
     * {@code Prestamo} (p. ej. {@code fechaLimite}). Para la vista de activos, pasar {@code PRESTADO}.
     */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public Page<PrestamoResumenDto> historial(String texto, EstadoPrestamo estado, Pageable pageable) {
        Pageable pagina = pageable.getSort().isSorted() ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
        Page<Prestamo> pag = prestamos.historial(Textos.normalizar(texto), estado, pagina);
        return new PageImpl<>(mapper.resumenes(pag.getContent()), pagina,
                pag.getTotalElements());
    }

    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public PrestamoDetalleDto obtenerDetalle(Long prestamoId) {
        Prestamo prestamo = prestamos.findConDetallesById(prestamoId)
                .orElseThrow(() -> new ReglaNegocioException("El préstamo no existe"));
        return mapper.detalle(prestamo);
    }

    /** R-44: unidades de un equipo que siguen prestadas. */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO", "GESTIONAR_EQUIPO"})
    public List<PendienteEquipoDto> pendientesPorEquipo(Long equipoId) {
        if (!equipos.existsById(equipoId)) {
            throw new ReglaNegocioException("El equipo no existe");
        }
        LocalDate hoy = mapper.hoy();
        return detalles.pendientesPorEquipo(equipoId).stream().map(d -> PendienteEquipoDto.de(d, hoy)).toList();
    }

    /** R-45: ¿está disponible el serial? Si está prestado, en qué préstamo. Nunca falla por "no existe". */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public BusquedaSerialDto buscarPorSerial(String serial) {
        String buscado = Textos.normalizar(serial);
        if (buscado == null) {
            return BusquedaSerialDto.noEncontrado(null);
        }
        EquipoSerial unidad = seriales.findBySerial(buscado).orElse(null);
        if (unidad == null) {
            return BusquedaSerialDto.noEncontrado(buscado);
        }
        PrestamoDetalle pendiente = unidad.isPrestado() ? detalles.pendientePorSerial(unidad.getId()).orElse(null) : null;
        Prestamo p = pendiente == null ? null : pendiente.getPrestamo();
        return new BusquedaSerialDto(true, unidad.getSerial(), unidad.getId(), unidad.getEquipo().getId(),
                unidad.getEquipo().getNombre(), unidad.getEstado(), unidad.isHabilitado(), unidad.isPrestado(),
                unidad.estaDisponible() && unidad.getEquipo().isHabilitado(),
                p == null ? null : p.getId(), p == null ? null : p.getNombreEstudiante(),
                p == null ? null : p.getMatriculaEstudiante(), p == null ? null : p.getFechaLimite());
    }

    /**
     * Seriales disponibles de un equipo (selector del préstamo, R-24a): búsqueda parcial sin distinguir
     * mayúsculas, ordenados por serial y limitados a {@code limite}. Un equipo deshabilitado no ofrece ninguno.
     */
    @RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
    public List<UnidadDto> serialesDisponibles(Long equipoId, String texto, int limite) {
        if (equipoId == null || limite < 1 || !equipos.findById(equipoId).map(e -> e.isHabilitado()).orElse(false)) {
            return List.of();
        }
        String filtro = Textos.normalizar(texto);
        return seriales.buscarDisponiblesPorEquipo(equipoId, filtro == null ? "" : filtro, PageRequest.of(0, limite))
                .stream().map(UnidadDto::de).toList();
    }

    @PreAuthorize("isAuthenticated()")
    public DashboardDto dashboard() {
        LocalDate hoy = mapper.hoy();
        List<PrestamoResumenDto> top = mapper.resumenes(prestamos.vencidos(hoy, PageRequest.of(0, TOP_VENCIDOS)));
        return new DashboardDto(equipos.countByHabilitadoTrue(), seriales.contarDisponiblesDeEquiposHabilitados(),
                prestamos.countByEstado(EstadoPrestamo.PRESTADO), prestamos.contarVencidos(hoy), top);
    }
}
