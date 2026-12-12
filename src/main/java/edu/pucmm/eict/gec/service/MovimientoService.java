package edu.pucmm.eict.gec.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.Movimiento;
import edu.pucmm.eict.gec.domain.Prestamo;
import edu.pucmm.eict.gec.domain.PrestamoDetalle;
import edu.pucmm.eict.gec.domain.TipoMovimiento;
import edu.pucmm.eict.gec.repository.EquipoRepository;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.repository.MovimientoRepository;
import edu.pucmm.eict.gec.repository.PrestamoDetalleRepository;
import edu.pucmm.eict.gec.service.dto.MovimientoDetalleDto;
import edu.pucmm.eict.gec.service.dto.MovimientoDto;
import edu.pucmm.eict.gec.service.dto.UnidadDto;

import jakarta.annotation.security.RolesAllowed;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Inventario: entradas, bajas y su historial (R-10…R-15). Rol: gestionar movimientos. */
@Service
@RolesAllowed({"ADMIN", "GESTIONAR_MOVIMIENTO"})
public class MovimientoService {

    /** Tope de intentos al saltar seriales generados que choquen con seriales de fabricante ya existentes. */
    private static final int MAX_INTENTOS_GENERACION = 20;

    private final EquipoRepository equipos;
    private final EquipoSerialRepository seriales;
    private final MovimientoRepository movimientos;
    private final PrestamoDetalleRepository detalles;
    private final Clock clock;

    public MovimientoService(EquipoRepository equipos, EquipoSerialRepository seriales,
                             MovimientoRepository movimientos, PrestamoDetalleRepository detalles, Clock clock) {
        this.equipos = equipos;
        this.seriales = seriales;
        this.movimientos = movimientos;
        this.detalles = detalles;
        this.clock = clock;
    }

    /** Registra las unidades nuevas y UN movimiento ENTRADA con la cantidad total (R-13). */
    @Transactional
    public MovimientoDto registrarEntrada(EntradaCmd cmd) {
        cmd.validar();
        Equipo equipo = equipos.findById(cmd.equipoId())
                .orElseThrow(() -> new ReglaNegocioException("El equipo no existe"));
        if (!equipo.isHabilitado()) {
            throw new ReglaNegocioException("El equipo \"" + equipo.getNombre() + "\" está deshabilitado");
        }
        List<String> nuevos;
        boolean generado = !equipo.isRequiereSerial();
        if (equipo.isRequiereSerial()) {
            cmd.validarSeriales();
            List<String> existentes = seriales.serialesExistentes(cmd.seriales());
            if (!existentes.isEmpty()) {
                throw new ReglaNegocioException("Ya existen en el sistema los seriales: "
                        + String.join(", ", existentes));
            }
            nuevos = cmd.seriales();
        } else {
            cmd.validarSinSeriales();
            nuevos = generarSeriales(equipo.getId(), cmd.cantidad());
        }

        List<EquipoSerial> unidades = new ArrayList<>(nuevos.size());
        for (String serial : nuevos) {
            unidades.add(new EquipoSerial(equipo, serial, generado));
        }
        Movimiento movimiento = new Movimiento(TipoMovimiento.ENTRADA, equipo, null, cmd.cantidad(),
                cmd.comentario(), LocalDateTime.now(clock));
        // R-16: primero el movimiento (para tener su id) y luego las unidades, cada una vinculada a él.
        TraduccionErrores.volcar(() -> {
            movimientos.saveAndFlush(movimiento);
            unidades.forEach(u -> u.setMovimientoEntrada(movimiento));
            seriales.saveAllAndFlush(unidades);
        }, "No se pudo registrar la entrada por un conflicto simultáneo, intente de nuevo",
                "Algún serial ya existe o fue generado al mismo tiempo por otra entrada. Intente de nuevo");
        return MovimientoDto.de(movimiento);
    }

    /** Da de baja una unidad no prestada y registra el movimiento SALIDA (R-14, R-15). */
    @Transactional
    public MovimientoDto registrarSalida(SalidaCmd cmd) {
        cmd.validar();
        EquipoSerial unidad = seriales.findById(cmd.equipoSerialId())
                .orElseThrow(() -> new ReglaNegocioException("La unidad no existe"));
        if (!unidad.isHabilitado()) {
            throw new ReglaNegocioException("La unidad " + unidad.getSerial() + " ya fue dada de baja");
        }
        if (unidad.isPrestado()) {
            throw new ReglaNegocioException("La unidad " + unidad.getSerial()
                    + " está prestada: debe recibirse antes de darla de baja");
        }
        unidad.setHabilitado(false);
        Movimiento movimiento = new Movimiento(TipoMovimiento.SALIDA, unidad.getEquipo(), unidad, 1,
                cmd.comentario(), LocalDateTime.now(clock));
        TraduccionErrores.volcar(() -> {
            seriales.saveAndFlush(unidad);
            movimientos.saveAndFlush(movimiento);
        }, "La unidad " + unidad.getSerial() + " ya no está disponible, intente de nuevo",
                "No se pudo registrar la salida, intente de nuevo");
        return MovimientoDto.de(movimiento);
    }

    /** Historial, más recientes primero. Solo se usan página y tamaño del {@code Pageable}. */
    @Transactional(readOnly = true)
    public Page<MovimientoDto> listar(Pageable pageable) {
        Pageable pagina = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return movimientos.findAllByOrderByFechaDescIdDesc(pagina).map(MovimientoDto::de);
    }

    /**
     * Movimiento con el detalle de su constancia (R-63, R-64). ENTRADA: sus seriales (R-16). SALIDA: la unidad,
     * su estado y, si vino de una devolución dañada o perdida (R-32), el préstamo asociado.
     */
    @Transactional(readOnly = true)
    public MovimientoDetalleDto obtenerDetalle(Long movimientoId) {
        Movimiento m = movimientoId == null ? null : movimientos.findConDetalleById(movimientoId).orElse(null);
        if (m == null) {
            throw new ReglaNegocioException("El movimiento no existe");
        }
        String categoria = m.getEquipo().getCategoria().getNombre();
        if (m.getTipo() == TipoMovimiento.ENTRADA) {
            List<MovimientoDetalleDto.SerialEntrada> lista = seriales.findByMovimientoEntradaIdOrderByIdAsc(m.getId())
                    .stream().map(u -> new MovimientoDetalleDto.SerialEntrada(u.getId(), u.getSerial(), u.isGenerado()))
                    .toList();
            return new MovimientoDetalleDto(m.getId(), m.getFecha(), m.getTipo(), m.getEquipo().getId(),
                    m.getEquipo().getNombre(), categoria, m.getCantidad(), m.getComentario(), m.getCreadoPor(),
                    lista, lista.isEmpty(), null, null, null, null, null);
        }
        EquipoSerial unidad = m.getEquipoSerial();
        Prestamo prestamo = unidad == null ? null : detalles.anomaliasPorUnidad(unidad.getId()).stream()
                .findFirst().map(PrestamoDetalle::getPrestamo).orElse(null);
        return new MovimientoDetalleDto(m.getId(), m.getFecha(), m.getTipo(), m.getEquipo().getId(),
                m.getEquipo().getNombre(), categoria, m.getCantidad(), m.getComentario(), m.getCreadoPor(),
                List.of(), false, unidad == null ? null : unidad.getSerial(),
                unidad == null ? null : unidad.getEstado(),
                prestamo == null ? null : prestamo.getId(),
                prestamo == null ? null : prestamo.getNombreEstudiante(),
                prestamo == null ? null : prestamo.getMatriculaEstudiante());
    }

    /** Unidades no prestadas y habilitadas de un equipo: candidatas a baja. */
    @Transactional(readOnly = true)
    public List<UnidadDto> unidadesParaSalida(Long equipoId) {
        return seriales.findByEquipoIdOrderByIdAsc(equipoId).stream()
                .filter(u -> u.isHabilitado() && !u.isPrestado())
                .map(UnidadDto::de)
                .toList();
    }

    /** Búsqueda parcial por serial de unidades candidatas a baja (máximo {@code limite} resultados). */
    @Transactional(readOnly = true)
    public List<UnidadDto> buscarUnidadesParaSalida(String texto, int limite) {
        String filtro = Textos.normalizar(texto);
        if (filtro == null) {
            return List.of();
        }
        return seriales.buscarSerialesNoPrestados(filtro, PageRequest.of(0, Math.max(1, limite))).stream()
                .map(UnidadDto::de)
                .toList();
    }

    /**
     * R-12. Parte de la mayor secuencia generada del equipo (incluye bajas). Si algún serial candidato
     * ya existe como serial de fabricante, salta al siguiente bloque.
     */
    private List<String> generarSeriales(Long equipoId, int cantidad) {
        long base = seriales.mayorSecuenciaGenerada(equipoId);
        for (int intento = 0; intento < MAX_INTENTOS_GENERACION; intento++) {
            List<String> candidatos = SerialGenerator.generar(equipoId, base, cantidad);
            if (seriales.serialesExistentes(Set.copyOf(candidatos)).isEmpty()) {
                return candidatos;
            }
            base += cantidad;
        }
        throw new ReglaNegocioException("No se pudieron generar seriales únicos, intente de nuevo");
    }
}
