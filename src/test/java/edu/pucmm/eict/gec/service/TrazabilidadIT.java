package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.LineaPrestamo;
import edu.pucmm.eict.gec.service.dto.EventoTrazabilidadDto;
import edu.pucmm.eict.gec.service.dto.EventoTrazabilidadDto.Tipo;
import edu.pucmm.eict.gec.service.dto.MovimientoDetalleDto;
import edu.pucmm.eict.gec.service.dto.MovimientoDto;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.TrazabilidadDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

/** R-16 (vínculo unidad-entrada), R-46 (trazabilidad) y el detalle de movimientos de las constancias. */
class TrazabilidadIT extends AbstractServicioTest {

    static final LocalDateTime T0 = LocalDateTime.of(2026, 3, 10, 9, 30);

    @Autowired TrazabilidadService trazabilidad;
    @Autowired MovimientoService movimientos;
    @Autowired PrestamoService prestamos;
    @Autowired EquipoSerialRepository seriales;
    @Autowired EntityManagerFactory emf;

    Equipo laptop;

    @BeforeEach
    void datosBase() {
        laptop = datos.equipo("Laptop Dell", datos.categoria("Computadoras"), true);
    }

    private PrestamoDetalleDto prestar(String serial) {
        return prestamos.crearPrestamo(new CrearPrestamoCmd("Ana Gómez", "2020-0001", null,
                LocalDate.of(2026, 3, 20), null, List.of(LineaPrestamo.porSerial(serial))));
    }

    @Test
    @DisplayName("R-16: cada unidad queda vinculada al movimiento de la entrada que la registró")
    void unidadesVinculadasASuEntrada() {
        MovimientoDto e1 = movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("A-1", "A-2"), "Lote 1"));
        MovimientoDto e2 = movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("B-1"), "Lote 2"));
        Equipo cable = datos.equipo("Cable", laptop.getCategoria(), false);
        MovimientoDto e3 = movimientos.registrarEntrada(EntradaCmd.sinSeriales(cable.getId(), 3, null));

        assertThat(seriales.findByMovimientoEntradaIdOrderByIdAsc(e1.id())).extracting(u -> u.getSerial())
                .containsExactly("A-1", "A-2");
        assertThat(seriales.findByMovimientoEntradaIdOrderByIdAsc(e2.id())).extracting(u -> u.getSerial())
                .containsExactly("B-1");
        assertThat(seriales.findByMovimientoEntradaIdOrderByIdAsc(e3.id())).hasSize(3)
                .allMatch(u -> u.isGenerado());
        assertThat(movimientos.obtenerDetalle(e1.id()).seriales())
                .extracting(MovimientoDetalleDto.SerialEntrada::serial).containsExactly("A-1", "A-2");
    }

    @Test
    @DisplayName("R-46: línea de tiempo completa en orden: entrada, préstamo, devolución dañada y salida")
    void lineaDeTiempoCompleta() {
        reloj.fijar(T0);
        MovimientoDto entrada = movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("L-1"), "Compra"));
        reloj.fijar(T0.plusDays(1));
        PrestamoDetalleDto p = prestar("L-1");
        reloj.fijar(T0.plusDays(5));
        prestamos.recibirDetalle(p.lineas().get(0).detalleId(), ResultadoDevolucion.DANADO, "Pantalla rota");

        TrazabilidadDto t = trazabilidad.porSerial(" L-1 ");

        assertThat(t.eventos()).extracting(EventoTrazabilidadDto::tipo)
                .containsExactly(Tipo.ENTRADA, Tipo.PRESTAMO, Tipo.DEVOLUCION, Tipo.SALIDA);
        assertThat(t.eventos()).extracting(EventoTrazabilidadDto::fecha).isSorted();
        EventoTrazabilidadDto e = t.eventos().get(0);
        assertThat(e.movimientoId()).isEqualTo(entrada.id());
        assertThat(e.usuario()).isEqualTo("tester");
        assertThat(e.detalle()).contains("Compra");
        EventoTrazabilidadDto prestamo = t.eventos().get(1);
        assertThat(prestamo.prestamoId()).isEqualTo(p.id());
        assertThat(prestamo.detalle()).contains("Ana Gómez", "2020-0001", "11/03/2026", "20/03/2026");
        EventoTrazabilidadDto devolucion = t.eventos().get(2);
        EventoTrazabilidadDto salida = t.eventos().get(3);
        assertThat(devolucion.resultado()).isEqualTo(ResultadoDevolucion.DANADO);
        assertThat(devolucion.detalle()).contains("Dañado", "Pantalla rota");
        assertThat(devolucion.movimientoId()).isEqualTo(salida.movimientoId()).isNotNull();   // enlaza con su salida
        assertThat(salida.prestamoId()).isEqualTo(p.id());                                    // y la salida con el préstamo
        assertThat(salida.detalle()).contains("Salida por DAÑO");
        assertThat(t.situacion()).isEqualTo("De baja (Dañado)");
        assertThat(t.habilitado()).isFalse();
        assertThat(t.equipo()).isEqualTo("Laptop Dell");
        assertThat(t.categoria()).isEqualTo("Computadoras");
        assertThat(trazabilidad.porUnidad(t.unidadId()).eventos()).hasSize(4);
    }

    @Test
    @DisplayName("R-46: si está prestada indica quién la tiene ahora; devuelta en BUENO vuelve a Disponible")
    void quienLaTieneAhora() {
        reloj.fijar(T0);
        movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("L-1"), null));
        reloj.fijar(T0.plusHours(1));
        PrestamoDetalleDto p = prestar("L-1");

        TrazabilidadDto prestada = trazabilidad.porSerial("L-1");
        assertThat(prestada.prestado()).isTrue();
        assertThat(prestada.prestamoActualId()).isEqualTo(p.id());
        assertThat(prestada.estudiante()).isEqualTo("Ana Gómez");
        assertThat(prestada.matricula()).isEqualTo("2020-0001");
        assertThat(prestada.fechaLimite()).isEqualTo(LocalDate.of(2026, 3, 20));
        assertThat(prestada.situacion()).isEqualTo("Prestada a Ana Gómez (2020-0001), préstamo No. " + p.id());
        assertThat(prestada.eventos()).extracting(EventoTrazabilidadDto::tipo).containsExactly(Tipo.ENTRADA, Tipo.PRESTAMO);

        reloj.fijar(T0.plusDays(2));
        prestamos.recibirDetalle(p.lineas().get(0).detalleId(), ResultadoDevolucion.BUENO, null);
        TrazabilidadDto devuelta = trazabilidad.porSerial("L-1");
        assertThat(devuelta.prestado()).isFalse();
        assertThat(devuelta.prestamoActualId()).isNull();
        assertThat(devuelta.situacion()).isEqualTo("Disponible");
        assertThat(devuelta.eventos()).extracting(EventoTrazabilidadDto::tipo)
                .containsExactly(Tipo.ENTRADA, Tipo.PRESTAMO, Tipo.DEVOLUCION);
        assertThat(devuelta.eventos().get(2).movimientoId()).isNull();   // una devolución buena no genera salida
    }

    @Test
    @DisplayName("R-46: una baja manual aparece como salida sin préstamo y deja la unidad 'De baja'")
    void bajaManual() {
        movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("L-1"), null));
        Long id = seriales.findBySerial("L-1").orElseThrow().getId();
        reloj.fijar(T0.plusHours(3));
        movimientos.registrarSalida(new SalidaCmd(id, "Obsoleta"));

        TrazabilidadDto t = trazabilidad.porSerial("L-1");

        assertThat(t.eventos()).extracting(EventoTrazabilidadDto::tipo).containsExactly(Tipo.ENTRADA, Tipo.SALIDA);
        assertThat(t.eventos().get(1).prestamoId()).isNull();
        assertThat(t.eventos().get(1).detalle()).contains("Obsoleta");
        assertThat(t.situacion()).isEqualTo("De baja");
    }

    @Test
    @DisplayName("R-46: una unidad anterior a las constancias (sin entrada vinculada) se muestra como entrada antigua")
    void unidadSinEntradaVinculada() {
        datos.unidad(laptop, "VIEJO-1", EstadoEquipo.BUENO, false, true);

        TrazabilidadDto t = trazabilidad.porSerial("VIEJO-1");

        assertThat(t.eventos()).singleElement().satisfies(e -> {
            assertThat(e.tipo()).isEqualTo(Tipo.ENTRADA);
            assertThat(e.detalle()).isEqualTo("Entrada anterior al registro de constancias");
            assertThat(e.movimientoId()).isNull();
        });
        assertThat(t.situacion()).isEqualTo("Disponible");
    }

    @Test
    @DisplayName("R-46: serial vacío o inexistente y unidad inexistente -> ReglaNegocioException")
    void noEncontrada() {
        assertThatThrownBy(() -> trazabilidad.porSerial("NO-EXISTE")).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("NO-EXISTE");
        assertThatThrownBy(() -> trazabilidad.porSerial("  ")).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> trazabilidad.porUnidad(999_999L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-46: la consulta no es N+1 (mismo número de sentencias con 1 o con 4 préstamos de la unidad)")
    void sinNMasUno() {
        movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("L-1"), null));
        SessionFactory sf = emf.unwrap(SessionFactory.class);
        sf.getStatistics().setStatisticsEnabled(true);
        sf.getStatistics().clear();
        trazabilidad.porSerial("L-1");
        long base = sf.getStatistics().getPrepareStatementCount();

        for (int i = 0; i < 4; i++) {
            PrestamoDetalleDto p = prestar("L-1");
            prestamos.recibirDetalle(p.lineas().get(0).detalleId(), ResultadoDevolucion.BUENO, null);
        }
        sf.getStatistics().clear();
        TrazabilidadDto t = trazabilidad.porSerial("L-1");
        long con4 = sf.getStatistics().getPrepareStatementCount();

        assertThat(t.eventos()).hasSize(9);
        assertThat(con4).isEqualTo(base).isLessThanOrEqualTo(4);
    }

    @Test
    @DisplayName("R-46: detalle de la salida automática por daño: unidad, estado y préstamo asociado (R-64)")
    void detalleDeSalidaPorDano() {
        movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("L-1"), null));
        PrestamoDetalleDto p = prestar("L-1");
        prestamos.recibirDetalle(p.lineas().get(0).detalleId(), ResultadoDevolucion.PERDIDO, "No apareció");
        Long salidaId = trazabilidad.porSerial("L-1").eventos().get(3).movimientoId();

        MovimientoDetalleDto d = movimientos.obtenerDetalle(salidaId);

        assertThat(d.serial()).isEqualTo("L-1");
        assertThat(d.estadoUnidad()).isEqualTo(EstadoEquipo.PERDIDO);
        assertThat(d.prestamoId()).isEqualTo(p.id());
        assertThat(d.estudiante()).isEqualTo("Ana Gómez");
        assertThat(d.matricula()).isEqualTo("2020-0001");
        assertThat(d.categoria()).isEqualTo("Computadoras");
        assertThat(movimientos.obtenerDetalle(salidaId).comentario()).contains("Salida por PÉRDIDA");
        assertThatThrownBy(() -> movimientos.obtenerDetalle(999_999L)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> movimientos.obtenerDetalle(null)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-46: la entrada anterior a la V2 no tiene lista de seriales y lo indica")
    void entradaAntiguaSinSeriales() {
        MovimientoDto e = movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("L-1"), null));
        // Se simula una entrada anterior a la V2: la unidad pierde su vínculo.
        var u = seriales.findBySerial("L-1").orElseThrow();
        u.setMovimientoEntrada(null);
        seriales.saveAndFlush(u);

        MovimientoDetalleDto d = movimientos.obtenerDetalle(e.id());

        assertThat(d.sinListaSeriales()).isTrue();
        assertThat(d.seriales()).isEmpty();
        assertThat(trazabilidad.porSerial("L-1").eventos().get(0).movimientoId()).isNull();
    }

    @Test
    @DisplayName("R-46: acceso por GESTIONAR_EQUIPO, GESTIONAR_PRESTAMO y GESTIONAR_MOVIMIENTO; otros roles, denegado")
    @WithMockUser(username = "usuarios", roles = "GESTIONAR_USUARIO")
    void sinRolUtil() {
        assertThatThrownBy(() -> trazabilidad.porSerial("x")).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> trazabilidad.porUnidad(1L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> movimientos.obtenerDetalle(1L)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("R-46: los tres roles de gestión pueden consultar la trazabilidad")
    void rolesPermitidos() {
        movimientos.registrarEntrada(EntradaCmd.conSeriales(laptop.getId(), List.of("L-1"), null));
        for (String rol : List.of("GESTIONAR_EQUIPO", "GESTIONAR_PRESTAMO", "GESTIONAR_MOVIMIENTO")) {
            var anterior = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.TestingAuthenticationToken("u", "x", "ROLE_" + rol));
            try {
                assertThat(trazabilidad.porSerial("L-1").eventos()).hasSize(1);
            } finally {
                org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(anterior);
            }
        }
    }
}
