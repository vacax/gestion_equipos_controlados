package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.domain.TipoMovimiento;
import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.LineaPrestamo;
import edu.pucmm.eict.gec.service.dto.MovimientoDto;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.PrestamoLineaDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;
import edu.pucmm.eict.gec.support.TestClockConfig;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class PrestamoRecibirIT extends AbstractServicioTest {

    static final LocalDate HOY = LocalDate.of(2026, 3, 10);

    @Autowired PrestamoService servicio;
    @Autowired MovimientoService movimientos;
    @Autowired EquipoService equipos;
    @Autowired EquipoSerialRepository seriales;

    Equipo laptop;
    PrestamoDetalleDto prestamo; // 3 unidades: L-1, L-2, L-3

    @BeforeEach
    void datosBase() {
        CategoriaEquipo cat = datos.categoria("General");
        laptop = datos.equipo("Laptop", cat, true);
        for (String s : List.of("L-1", "L-2", "L-3", "L-4")) {
            datos.unidad(laptop, s, EstadoEquipo.BUENO, false, true);
        }
        prestamo = servicio.crearPrestamo(new CrearPrestamoCmd("Ana", "100", null, HOY.plusDays(2), null,
                List.of(LineaPrestamo.porSerial("L-1"), LineaPrestamo.porSerial("L-2"),
                        LineaPrestamo.porSerial("L-3"))));
    }

    private Long detalleDe(String serial) {
        return prestamo.lineas().stream().filter(l -> l.serial().equals(serial)).findFirst().orElseThrow()
                .detalleId();
    }

    private PrestamoLineaDto linea(PrestamoDetalleDto p, String serial) {
        return p.lineas().stream().filter(l -> l.serial().equals(serial)).findFirst().orElseThrow();
    }

    private EquipoResumen resumen() {
        return equipos.obtener(laptop.getId());
    }

    @Test
    @DisplayName("R-30/R-31: recibir BUENO registra quién, cuándo y resultado; la unidad vuelve a estar disponible")
    void recibirBueno() {
        assertThat(resumen().disponible()).isEqualTo(1);
        reloj.fijar(TestClockConfig.INICIO.plusDays(1));
        // Quien recibe es otro usuario distinto de quien entregó.
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(
                "recepcion", "x", "ROLE_GESTIONAR_PRESTAMO", "ROLE_GESTIONAR_EQUIPO", "ROLE_GESTIONAR_MOVIMIENTO"));

        PrestamoDetalleDto p = servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.BUENO, "  todo bien ");

        PrestamoLineaDto l = linea(p, "L-1");
        assertThat(l.devuelto()).isTrue();
        assertThat(l.resultado()).isEqualTo(ResultadoDevolucion.BUENO);
        assertThat(l.recibidoPor()).isEqualTo("recepcion");
        assertThat(l.entregadoPor()).isEqualTo("tester");
        assertThat(l.fechaDevolucion()).isEqualTo(TestClockConfig.INICIO.plusDays(1));
        assertThat(l.nota()).isEqualTo("todo bien");
        EquipoSerial u = seriales.findBySerial("L-1").orElseThrow();
        assertThat(u.isPrestado()).isFalse();
        assertThat(u.isHabilitado()).isTrue();
        assertThat(u.getEstado()).isEqualTo(EstadoEquipo.BUENO);
        assertThat(resumen().disponible()).isEqualTo(2);
        assertThat(resumen().total()).isEqualTo(4);
        assertThat(movimientos.listar(PageRequest.of(0, 10)).getTotalElements()).isZero();
    }

    @Test
    @DisplayName("R-30: recibir una unidad ya recibida -> error (no es idempotente silenciosa)")
    void recibirDosVeces() {
        servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.BUENO, null);

        assertThatThrownBy(() -> servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.BUENO, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("ya fue recibida");
        assertThatThrownBy(() -> servicio.recibirDetalle(999_999L, ResultadoDevolucion.BUENO, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no existe");
        assertThatThrownBy(() -> servicio.recibirDetalle(detalleDe("L-2"), null, null))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-32: dañado no cambia disponible, baja total y deshabilita; SALIDA con comentario 'Salida por DAÑO'")
    void recibirDanado() {
        EquipoResumen antes = resumen();
        assertThat(antes.disponible()).isEqualTo(1);
        assertThat(antes.total()).isEqualTo(4);
        assertThat(antes.prestado()).isEqualTo(3);

        PrestamoDetalleDto p = servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.DANADO, "pantalla rota");

        EquipoSerial u = seriales.findBySerial("L-1").orElseThrow();
        assertThat(u.getEstado()).isEqualTo(EstadoEquipo.DANADO);
        assertThat(u.isHabilitado()).isFalse();
        assertThat(u.isPrestado()).isFalse();
        EquipoResumen despues = resumen();
        assertThat(despues.disponible()).isEqualTo(antes.disponible());
        assertThat(despues.total()).isEqualTo(antes.total() - 1);
        assertThat(despues.prestado()).isEqualTo(2);
        List<MovimientoDto> movs = movimientos.listar(PageRequest.of(0, 10)).getContent();
        assertThat(movs).hasSize(1);
        assertThat(movs.get(0).tipo()).isEqualTo(TipoMovimiento.SALIDA);
        assertThat(movs.get(0).cantidad()).isEqualTo(1);
        assertThat(movs.get(0).serial()).isEqualTo("L-1");
        assertThat(movs.get(0).comentario()).isEqualTo("Salida por DAÑO: pantalla rota");
        assertThat(linea(p, "L-1").resultado()).isEqualTo(ResultadoDevolucion.DANADO);
        assertThat(linea(p, "L-1").estadoUnidad()).isEqualTo(EstadoEquipo.DANADO);
    }

    @Test
    @DisplayName("R-32: perdido -> estado PERDIDO, deshabilitada, SALIDA 'Salida por PÉRDIDA'")
    void recibirPerdido() {
        servicio.recibirDetalle(detalleDe("L-2"), ResultadoDevolucion.PERDIDO, "no apareció");

        EquipoSerial u = seriales.findBySerial("L-2").orElseThrow();
        assertThat(u.getEstado()).isEqualTo(EstadoEquipo.PERDIDO);
        assertThat(u.isHabilitado()).isFalse();
        assertThat(u.isPrestado()).isFalse();
        assertThat(resumen().disponible()).isEqualTo(1);
        assertThat(resumen().total()).isEqualTo(3);
        assertThat(movimientos.listar(PageRequest.of(0, 10)).getContent().get(0).comentario())
                .isEqualTo("Salida por PÉRDIDA: no apareció");
    }

    @Test
    @DisplayName("R-32: la nota es obligatoria para dañado/perdido y no se guarda nada si falta")
    void notaObligatoria() {
        assertThatThrownBy(() -> servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.DANADO, "  "))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("nota");
        assertThatThrownBy(() -> servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.PERDIDO, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("nota");
        assertThatThrownBy(() -> servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.BUENO, "x".repeat(451)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("450");

        assertThat(seriales.findBySerial("L-1").orElseThrow().isPrestado()).isTrue();
        assertThat(movimientos.listar(PageRequest.of(0, 10)).getTotalElements()).isZero();
    }

    @Test
    @DisplayName("R-34: parcial sigue PRESTADO; al quedar todas devueltas -> DEVUELTO")
    void parcialYUltimo() {
        PrestamoDetalleDto p1 = servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.BUENO, null);
        assertThat(p1.estado()).isEqualTo(EstadoPrestamo.PRESTADO);
        assertThat(p1.pendientes()).isEqualTo(2);
        PrestamoDetalleDto p2 = servicio.recibirDetalle(detalleDe("L-2"), ResultadoDevolucion.DANADO, "golpe");
        assertThat(p2.estado()).isEqualTo(EstadoPrestamo.PRESTADO);
        PrestamoDetalleDto p3 = servicio.recibirDetalle(detalleDe("L-3"), ResultadoDevolucion.BUENO, null);

        assertThat(p3.estado()).isEqualTo(EstadoPrestamo.DEVUELTO);
        assertThat(p3.pendientes()).isZero();
        assertThat(p3.vencido()).isFalse();
    }

    @Test
    @DisplayName("R-33: recibirTodo recibe como BUENO todas las pendientes y cierra el préstamo")
    void recibirTodo() {
        servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.DANADO, "roto");

        PrestamoDetalleDto p = servicio.recibirTodo(prestamo.id());

        assertThat(p.estado()).isEqualTo(EstadoPrestamo.DEVUELTO);
        assertThat(linea(p, "L-1").resultado()).isEqualTo(ResultadoDevolucion.DANADO); // no se pisa
        assertThat(linea(p, "L-2").resultado()).isEqualTo(ResultadoDevolucion.BUENO);
        assertThat(linea(p, "L-3").resultado()).isEqualTo(ResultadoDevolucion.BUENO);
        assertThat(p.lineas()).allMatch(l -> l.recibidoPor().equals("tester"));
        assertThat(resumen().prestado()).isZero();
        assertThat(resumen().disponible()).isEqualTo(3); // L-2, L-3, L-4
        assertThat(seriales.findBySerial("L-2").orElseThrow().isPrestado()).isFalse();
    }

    @Test
    @DisplayName("R-35: no se puede recibir nada de un préstamo DEVUELTO")
    void prestamoDevuelto() {
        servicio.recibirTodo(prestamo.id());

        assertThatThrownBy(() -> servicio.recibirTodo(prestamo.id()))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("ya fue devuelto");
        assertThatThrownBy(() -> servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.BUENO, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("ya fue devuelto");
        assertThatThrownBy(() -> servicio.recibirTodo(999_999L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no existe");
        assertThatThrownBy(() -> servicio.recibirTodo(null)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("R-32/R-24: una unidad devuelta dañada ya no se vuelve a prestar")
    void unidadDanadaNoSePresta() {
        servicio.recibirDetalle(detalleDe("L-1"), ResultadoDevolucion.DANADO, "roto");

        assertThatThrownBy(() -> servicio.crearPrestamo(new CrearPrestamoCmd("B", "2", null, HOY,
                null, List.of(LineaPrestamo.porSerial("L-1")))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no está disponible");
    }
}
