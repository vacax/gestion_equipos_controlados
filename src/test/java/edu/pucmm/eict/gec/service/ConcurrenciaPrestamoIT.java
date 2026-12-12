package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.repository.PrestamoDetalleRepository;
import edu.pucmm.eict.gec.repository.PrestamoRepository;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.LineaPrestamo;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * R-26: concurrencia real contra MySQL. NO es transaccional: cada hilo abre sus propias transacciones
 * a través del servicio, con su propio {@code SecurityContext}.
 */
class ConcurrenciaPrestamoIT extends AbstractServicioTest {

    static final LocalDate HOY = LocalDate.of(2026, 3, 10);

    @Autowired PrestamoService servicio;
    @Autowired PrestamoRepository prestamos;
    @Autowired PrestamoDetalleRepository detalles;
    @Autowired EquipoSerialRepository seriales;
    @Autowired PlatformTransactionManager tm;

    ExecutorService pool;
    Equipo equipo;

    @BeforeEach
    void preparar() {
        pool = Executors.newFixedThreadPool(8);
        CategoriaEquipo cat = datos.categoria("General");
        equipo = datos.equipo("Proyector", cat, true);
    }

    @AfterEach
    void cerrar() {
        pool.shutdownNow();
    }

    private <T> T comoUsuario(String username, Callable<T> accion) throws Exception {
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(new TestingAuthenticationToken(username, "x", "ROLE_GESTIONAR_PRESTAMO",
                "ROLE_GESTIONAR_EQUIPO"));
        SecurityContextHolder.setContext(ctx);
        try {
            return accion.call();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private CrearPrestamoCmd cmd(String estudiante, LineaPrestamo linea) {
        return new CrearPrestamoCmd(estudiante, "M-" + estudiante, null, HOY.plusDays(3), null, List.of(linea));
    }

    /** Lanza {@code hilos} intentos simultáneos y devuelve, por hilo, el préstamo creado o la excepción. */
    private List<Object> intentarEnParalelo(int hilos, LineaPrestamo linea) throws Exception {
        CountDownLatch listos = new CountDownLatch(hilos);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Object>> futuros = new ArrayList<>();
        for (int i = 1; i <= hilos; i++) {
            String estudiante = "Est" + i;
            futuros.add(pool.submit(() -> comoUsuario("hilo-" + estudiante, () -> {
                listos.countDown();
                salida.await();
                try {
                    return servicio.crearPrestamo(cmd(estudiante, linea));
                } catch (RuntimeException e) {
                    return e;
                }
            })));
        }
        assertThat(listos.await(20, TimeUnit.SECONDS)).isTrue();
        salida.countDown();
        List<Object> resultados = new ArrayList<>();
        for (Future<Object> f : futuros) {
            resultados.add(f.get(60, TimeUnit.SECONDS));
        }
        return resultados;
    }

    private void verificarUnaSolaGanadora(List<Object> resultados, String serial) {
        List<Object> exitos = resultados.stream().filter(r -> r instanceof PrestamoDetalleDto).toList();
        List<Object> fallos = resultados.stream().filter(r -> !(r instanceof PrestamoDetalleDto)).toList();
        assertThat(exitos).as("exitosos: %s / fallos: %s", exitos, fallos).hasSize(1);
        assertThat(fallos).hasSize(resultados.size() - 1)
                .allSatisfy(e -> assertThat(e).isInstanceOf(ReglaNegocioException.class)
                        .extracting(x -> ((Throwable) x).getMessage()).asString().contains("disponible"));
        // La unidad está en exactamente un préstamo activo.
        assertThat(prestamos.count()).isEqualTo(1);
        assertThat(detalles.count()).isEqualTo(1);
        assertThat(detalles.findAll()).allMatch(d -> !d.isDevuelto());
        EquipoSerial u = seriales.findBySerial(serial).orElseThrow();
        assertThat(u.isPrestado()).isTrue();
    }

    @RepeatedTest(5)
    @DisplayName("R-26: dos hilos piden por serial la última unidad -> exactamente uno gana, el otro recibe ReglaNegocioException")
    void dosHilosPorSerial() throws Exception {
        datos.unidad(equipo, "P-1", EstadoEquipo.BUENO, false, true);

        verificarUnaSolaGanadora(intentarEnParalelo(2, LineaPrestamo.porSerial("P-1")), "P-1");
    }

    @RepeatedTest(5)
    @DisplayName("R-26: dos hilos piden por cantidad la última unidad -> exactamente uno gana")
    void dosHilosPorCantidad() throws Exception {
        Equipo sinSerial = datos.equipo("Cable", datos.categoria("Cables"), false);   // R-24a: por cantidad solo sin serial
        datos.unidad(sinSerial, "P-1", true, EstadoEquipo.BUENO, false, true);

        verificarUnaSolaGanadora(intentarEnParalelo(2, LineaPrestamo.porCantidad(sinSerial.getId(), 1)), "P-1");
    }

    @Test
    @DisplayName("R-26: seis hilos compiten por una unidad -> uno gana y los demás reciben ReglaNegocioException")
    void variosHilos() throws Exception {
        datos.unidad(equipo, "P-1", EstadoEquipo.BUENO, false, true);

        verificarUnaSolaGanadora(intentarEnParalelo(6, LineaPrestamo.porSerial("P-1")), "P-1");
    }

    @Test
    @DisplayName("R-26: conflicto optimista forzado (la unidad cambia tras la lectura) -> 'ya no está disponible, intente de nuevo'")
    void conflictoOptimistaTraducido() throws Exception {
        EquipoSerial unidad = datos.unidad(equipo, "P-1", EstadoEquipo.BUENO, false, true);
        Future<Object> perdedor = null;

        // "Ganador": modifica la unidad y mantiene su transacción abierta (bloquea la fila).
        try (Connection root = conexionRoot()) {
            Future<Object> hilo;
            var estado = tm.getTransaction(new org.springframework.transaction.support.DefaultTransactionDefinition());
            try {
                EquipoSerial e = seriales.findById(unidad.getId()).orElseThrow();
                e.setPrestado(true);
                seriales.saveAndFlush(e);
                // "Perdedor": lee la unidad (aún disponible para él) e intenta tomarla; su UPDATE se bloquea.
                hilo = pool.submit(() -> comoUsuario("hilo-perdedor", () -> {
                    try {
                        return servicio.crearPrestamo(cmd("Perdedor", LineaPrestamo.porSerial("P-1")));
                    } catch (RuntimeException ex) {
                        return ex;
                    }
                }));
                esperarBloqueo(root);
            } finally {
                tm.commit(estado);
            }
            perdedor = hilo;
        }

        Object resultado = perdedor.get(30, TimeUnit.SECONDS);
        assertThat(resultado).isInstanceOf(ReglaNegocioException.class);
        assertThat(((ReglaNegocioException) resultado).getMessage())
                .isEqualTo("El equipo Proyector ya no está disponible, intente de nuevo");
        assertThat(((ReglaNegocioException) resultado).getCause()).isNotNull(); // causa técnica conservada
        assertThat(prestamos.count()).isZero(); // el perdedor hizo rollback completo
        assertThat(detalles.count()).isZero();
    }

    /** Espera (hasta 20 s) a que alguna transacción esté esperando un bloqueo de fila (performance_schema). */
    private static void esperarBloqueo(Connection root) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < limite) {
            try (Statement st = root.createStatement();
                 ResultSet rs = st.executeQuery(
                         "select count(*) from performance_schema.data_lock_waits")) {
                rs.next();
                if (rs.getInt(1) > 0) {
                    return;
                }
            }
            Thread.sleep(50);
        }
        throw new AssertionError("La segunda transacción nunca quedó esperando el bloqueo");
    }

    @RepeatedTest(3)
    @DisplayName("R-30/R-34: recibir a la vez dos unidades distintas del mismo préstamo nunca lo deja PRESTADO con todo devuelto")
    void recibirSimultaneoCierraElPrestamo() throws Exception {
        Equipo sinSerial = datos.equipo("Cable", datos.categoria("Cables"), false);   // R-24a: por cantidad solo sin serial
        datos.unidad(sinSerial, "P-1", true, EstadoEquipo.BUENO, false, true);
        datos.unidad(sinSerial, "P-2", true, EstadoEquipo.BUENO, false, true);
        PrestamoDetalleDto p = comoUsuario("ana", () -> servicio.crearPrestamo(
                cmd("Ana", LineaPrestamo.porCantidad(sinSerial.getId(), 2))));
        List<Long> ids = p.lineas().stream().map(l -> l.detalleId()).toList();

        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Object>> futuros = new ArrayList<>();
        for (Long id : ids) {
            futuros.add(pool.submit(() -> comoUsuario("recepcion", () -> {
                salida.await();
                try {
                    return servicio.recibirDetalle(id, ResultadoDevolucion.BUENO, null);
                } catch (RuntimeException e) {
                    return e;
                }
            })));
        }
        salida.countDown();
        List<Long> reintentar = new ArrayList<>();
        for (int i = 0; i < futuros.size(); i++) {
            Object r = futuros.get(i).get(60, TimeUnit.SECONDS);
            if (r instanceof RuntimeException e) {
                assertThat(e).isInstanceOf(ReglaNegocioException.class); // jamás una excepción técnica
                reintentar.add(ids.get(i));
            }
        }
        for (Long id : reintentar) { // la UI reintenta tras el mensaje "intente de nuevo"
            comoUsuario("recepcion", () -> servicio.recibirDetalle(id, ResultadoDevolucion.BUENO, null));
        }

        assertThat(detalles.findAll()).hasSize(2).allMatch(d -> d.isDevuelto());
        assertThat(prestamos.findAll()).singleElement().extracting(x -> x.getEstado())
                .isEqualTo(EstadoPrestamo.DEVUELTO);
        assertThat(seriales.findAll()).noneMatch(EquipoSerial::isPrestado);
    }

    @Test
    @DisplayName("R-30: dos hilos reciben la MISMA unidad -> uno gana, el otro ReglaNegocioException")
    void recibirLaMismaUnidadDosVeces() throws Exception {
        datos.unidad(equipo, "P-1", EstadoEquipo.BUENO, false, true);
        PrestamoDetalleDto p = comoUsuario("ana", () -> servicio.crearPrestamo(
                cmd("Ana", LineaPrestamo.porSerial("P-1"))));
        Long id = p.lineas().get(0).detalleId();

        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Object>> futuros = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futuros.add(pool.submit(() -> comoUsuario("recepcion", () -> {
                salida.await();
                try {
                    return servicio.recibirDetalle(id, ResultadoDevolucion.PERDIDO, "perdida");
                } catch (RuntimeException e) {
                    return e;
                }
            })));
        }
        salida.countDown();
        long exitos = 0;
        for (Future<Object> f : futuros) {
            Object r = get(f);
            if (r instanceof PrestamoDetalleDto) {
                exitos++;
            } else {
                assertThat(r).isInstanceOf(ReglaNegocioException.class);
            }
        }
        assertThat(exitos).isEqualTo(1);
        assertThat(detalles.findAll()).singleElement().extracting(d -> d.getResultado())
                .isEqualTo(ResultadoDevolucion.PERDIDO);
    }

    private static Object get(Future<Object> f) throws InterruptedException, ExecutionException,
            java.util.concurrent.TimeoutException {
        return f.get(60, TimeUnit.SECONDS);
    }
}
