package edu.pucmm.eict.gec.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.Movimiento;
import edu.pucmm.eict.gec.domain.Prestamo;
import edu.pucmm.eict.gec.domain.PrestamoDetalle;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.domain.TipoMovimiento;
import edu.pucmm.eict.gec.repository.EquipoRepository;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.repository.MovimientoRepository;
import edu.pucmm.eict.gec.repository.PrestamoDetalleRepository;
import edu.pucmm.eict.gec.repository.PrestamoRepository;
import edu.pucmm.eict.gec.security.SecurityUtils;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.LineaPrestamo;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.PorCantidad;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.PorSerial;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;

import jakarta.annotation.security.RolesAllowed;
import jakarta.persistence.OptimisticLockException;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Crear préstamos (R-20…R-26) y recibirlos (R-30…R-35). Rol: gestionar préstamos.
 *
 * <p>Concurrencia (R-26): las unidades llevan {@code @Version}. Primero se vuelcan (UPDATE) las unidades
 * y solo después se inserta el préstamo, así el UPDATE de la unidad es el punto de serialización y el
 * perdedor falla con un conflicto, que se traduce a {@link ReglaNegocioException}.
 *
 * <p>Los métodos públicos manejan la transacción de forma programática ({@link TransactionTemplate}) y no con
 * {@code @Transactional}: el incremento de versión del préstamo ({@code OPTIMISTIC_FORCE_INCREMENT}) ocurre en
 * el commit, y así el conflicto de ese commit también se captura y traduce aquí, en vez de escaparse al llamador.
 * Si el llamador ya tiene una transacción abierta, el servicio se une a ella y el commit lo hace el llamador.
 */
@Service
@RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
public class PrestamoService {

    public static final int MAX_NOTA = 450;

    private static final String MENSAJE_PRESTAMO_MODIFICADO =
            "El préstamo fue modificado por otro usuario, intente de nuevo";

    private final PrestamoRepository prestamos;
    private final PrestamoDetalleRepository detalles;
    private final EquipoRepository equipos;
    private final EquipoSerialRepository seriales;
    private final MovimientoRepository movimientos;
    private final PrestamoMapper mapper;
    private final Clock clock;
    private final TransactionTemplate transaccion;

    public PrestamoService(PrestamoRepository prestamos, PrestamoDetalleRepository detalles,
                           EquipoRepository equipos, EquipoSerialRepository seriales,
                           MovimientoRepository movimientos, PrestamoMapper mapper, Clock clock,
                           PlatformTransactionManager transacciones) {
        this.prestamos = prestamos;
        this.detalles = detalles;
        this.equipos = equipos;
        this.seriales = seriales;
        this.movimientos = movimientos;
        this.mapper = mapper;
        this.clock = clock;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    // ------------------------------------------------------------------ crear

    public PrestamoDetalleDto crearPrestamo(CrearPrestamoCmd cmd) {
        return enTransaccion(() -> crear(cmd), "Alguno de los equipos ya no está disponible, intente de nuevo");
    }

    private PrestamoDetalleDto crear(CrearPrestamoCmd cmd) {
        LocalDate hoy = LocalDate.now(clock);
        cmd.validar(hoy);
        String usuario = usuarioActual();

        List<EquipoSerial> unidades = seleccionarUnidades(cmd.lineas());

        Prestamo prestamo = new Prestamo(cmd.nombreEstudiante(), cmd.matriculaEstudiante(),
                cmd.fechaSolicitudEfectiva(hoy), cmd.fechaLimite(), cmd.observacion());
        for (EquipoSerial unidad : unidades) {
            unidad.setPrestado(true);
            prestamo.agregarDetalle(new PrestamoDetalle(unidad, usuario));
        }
        String nombres = String.join(", ", unidades.stream()
                .map(u -> u.getEquipo().getNombre()).collect(Collectors.toCollection(LinkedHashSet::new)));
        String conflicto = "El equipo " + nombres + " ya no está disponible, intente de nuevo";
        // 1) UPDATE de las unidades (aquí se detecta el conflicto), 2) INSERT del préstamo y sus detalles.
        TraduccionErrores.volcar(() -> seriales.saveAllAndFlush(unidades), conflicto, conflicto);
        TraduccionErrores.volcar(() -> prestamos.saveAndFlush(prestamo), conflicto, conflicto);
        return mapper.detalle(prestamo);
    }

    /**
     * Elige las unidades de todas las líneas sin modificar nada. Primero las líneas por serial (así una
     * línea por cantidad no se lleva una unidad que otra línea pidió por serial) y luego las de cantidad,
     * descontando lo ya tomado (R-23, R-24).
     */
    private List<EquipoSerial> seleccionarUnidades(List<LineaPrestamo> lineas) {
        Map<Long, EquipoSerial> tomadas = new LinkedHashMap<>();
        for (LineaPrestamo linea : lineas) {
            if (linea instanceof PorSerial porSerial) {
                EquipoSerial unidad = seriales.findBySerial(porSerial.serial())
                        .orElseThrow(() -> new ReglaNegocioException(
                                "El serial " + porSerial.serial() + " no existe"));
                if (!unidad.estaDisponible() || !unidad.getEquipo().isHabilitado()) {
                    throw new ReglaNegocioException("El serial " + unidad.getSerial() + " no está disponible");
                }
                tomadas.put(unidad.getId(), unidad);
            }
        }
        for (LineaPrestamo linea : lineas) {
            if (linea instanceof PorCantidad porCantidad) {
                Equipo equipo = equipos.findById(porCantidad.equipoId())
                        .orElseThrow(() -> new ReglaNegocioException("El equipo no existe"));
                if (!equipo.isHabilitado()) {
                    throw new ReglaNegocioException("El equipo \"" + equipo.getNombre() + "\" está deshabilitado");
                }
                if (equipo.isRequiereSerial()) {   // R-24a
                    throw new ReglaNegocioException("El equipo \"" + equipo.getNombre()
                            + "\" requiere indicar el serial de cada unidad");
                }
                long yaTomadas = tomadas.values().stream()
                        .filter(u -> u.getEquipo().getId().equals(equipo.getId())).count();
                // Se piden unidades de más para poder descartar las que otras líneas ya tomaron.
                List<EquipoSerial> libres = seriales.disponiblesPorEquipo(equipo.getId(),
                                PageRequest.of(0, (int) (porCantidad.cantidad() + yaTomadas))).stream()
                        .filter(u -> !tomadas.containsKey(u.getId()))
                        .limit(porCantidad.cantidad())
                        .toList();
                if (libres.size() < porCantidad.cantidad()) {
                    long disponibles = seriales.contarDisponiblesPorEquipo(equipo.getId()) - yaTomadas;
                    throw new ReglaNegocioException("No hay suficientes unidades de \"" + equipo.getNombre()
                            + "\": solicitadas " + porCantidad.cantidad() + ", disponibles " + disponibles);
                }
                libres.forEach(u -> tomadas.put(u.getId(), u));
            }
        }
        List<EquipoSerial> resultado = new ArrayList<>(tomadas.values());
        // Orden estable por id: reduce los interbloqueos entre préstamos simultáneos.
        resultado.sort(Comparator.comparing(EquipoSerial::getId));
        return resultado;
    }

    // ----------------------------------------------------------------- recibir

    /** Recibe una unidad (R-30…R-35) y devuelve el préstamo actualizado. La nota es obligatoria si DANADO/PERDIDO. */
    public PrestamoDetalleDto recibirDetalle(Long detalleId, ResultadoDevolucion resultado, String nota) {
        return enTransaccion(() -> recibirUno(detalleId, resultado, nota), MENSAJE_PRESTAMO_MODIFICADO);
    }

    private PrestamoDetalleDto recibirUno(Long detalleId, ResultadoDevolucion resultado, String nota) {
        if (detalleId == null || resultado == null) {
            throw new ReglaNegocioException("Debe indicar la unidad y el resultado de la recepción");
        }
        PrestamoDetalle detalle = detalles.findById(detalleId)
                .orElseThrow(() -> new ReglaNegocioException("La unidad del préstamo no existe"));
        Prestamo prestamo = cargarParaActualizar(detalle.getPrestamo().getId());
        exigirActivo(prestamo);
        recibir(detalle, resultado, Textos.normalizar(nota), usuarioActual(), LocalDateTime.now(clock));
        cerrarSiCompleto(prestamo);
        confirmar(prestamo);
        return mapper.detalle(prestamo);
    }

    /** Recibe como BUENO todas las unidades pendientes (R-33). */
    public PrestamoDetalleDto recibirTodo(Long prestamoId) {
        return enTransaccion(() -> recibirPendientes(prestamoId), MENSAJE_PRESTAMO_MODIFICADO);
    }

    private PrestamoDetalleDto recibirPendientes(Long prestamoId) {
        if (prestamoId == null) {
            throw new ReglaNegocioException("Debe indicar el préstamo");
        }
        Prestamo prestamo = cargarParaActualizar(prestamoId);
        exigirActivo(prestamo);
        String usuario = usuarioActual();
        LocalDateTime ahora = LocalDateTime.now(clock);
        for (PrestamoDetalle d : prestamo.getDetalles()) {
            if (!d.isDevuelto()) {
                recibir(d, ResultadoDevolucion.BUENO, null, usuario, ahora);
            }
        }
        cerrarSiCompleto(prestamo);
        confirmar(prestamo);
        return mapper.detalle(prestamo);
    }

    private Prestamo cargarParaActualizar(Long prestamoId) {
        Prestamo prestamo = prestamos.findParaActualizar(prestamoId)
                .orElseThrow(() -> new ReglaNegocioException("El préstamo no existe"));
        prestamo.getDetalles().size(); // inicializa la colección dentro de la transacción
        return prestamo;
    }

    private static void exigirActivo(Prestamo prestamo) {
        if (prestamo.getEstado() == EstadoPrestamo.DEVUELTO) {
            throw new ReglaNegocioException("El préstamo " + prestamo.getId() + " ya fue devuelto por completo");
        }
    }

    private void recibir(PrestamoDetalle detalle, ResultadoDevolucion resultado, String nota,
                         String usuario, LocalDateTime ahora) {
        if (detalle.isDevuelto()) {
            throw new ReglaNegocioException("La unidad " + detalle.getEquipoSerial().getSerial()
                    + " ya fue recibida");
        }
        Textos.maximo(nota, "nota", MAX_NOTA);
        boolean anomalia = resultado != ResultadoDevolucion.BUENO;
        if (anomalia && nota == null) {
            throw new ReglaNegocioException("La nota es obligatoria cuando la unidad vuelve dañada o perdida");
        }
        EquipoSerial unidad = detalle.getEquipoSerial();
        detalle.setDevuelto(true);
        detalle.setRecibidoPor(usuario);
        detalle.setFechaDevolucion(ahora);
        detalle.setResultado(resultado);
        detalle.setNota(nota);
        unidad.setPrestado(false);
        if (anomalia) {
            unidad.setEstado(resultado == ResultadoDevolucion.DANADO ? EstadoEquipo.DANADO : EstadoEquipo.PERDIDO);
            unidad.setHabilitado(false);
            String motivo = resultado == ResultadoDevolucion.DANADO ? "Salida por DAÑO" : "Salida por PÉRDIDA";
            movimientos.save(new Movimiento(TipoMovimiento.SALIDA, unidad.getEquipo(), unidad, 1,
                    nota == null ? motivo : motivo + ": " + nota, ahora));
        }
    }

    private static void cerrarSiCompleto(Prestamo prestamo) {
        if (prestamo.getDetalles().stream().allMatch(PrestamoDetalle::isDevuelto)) {
            prestamo.setEstado(EstadoPrestamo.DEVUELTO);
        }
    }

    private void confirmar(Prestamo prestamo) {
        TraduccionErrores.volcar(prestamos::flush, MENSAJE_PRESTAMO_MODIFICADO, MENSAJE_PRESTAMO_MODIFICADO);
    }

    /** Ejecuta el trabajo en una transacción y traduce también los conflictos que salten al confirmar. */
    private <T> T enTransaccion(Supplier<T> trabajo, String mensajeConflicto) {
        try {
            return transaccion.execute(estado -> trabajo.get());
        } catch (ConcurrencyFailureException | OptimisticLockException e) {
            throw new ReglaNegocioException(mensajeConflicto, e);
        }
    }

    private static String usuarioActual() {
        return SecurityUtils.usernameActual()
                .orElseThrow(() -> new ReglaNegocioException("No hay un usuario autenticado"));
    }
}
