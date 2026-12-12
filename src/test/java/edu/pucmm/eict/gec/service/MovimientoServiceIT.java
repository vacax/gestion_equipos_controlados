package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.TipoMovimiento;
import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.service.dto.MovimientoDto;
import edu.pucmm.eict.gec.service.dto.UnidadDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;
import edu.pucmm.eict.gec.support.TestClockConfig;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;

class MovimientoServiceIT extends AbstractServicioTest {

    @Autowired MovimientoService servicio;
    @Autowired EquipoService equipos;
    @Autowired EquipoSerialRepository seriales;

    private Equipo conSerial;
    private Equipo sinSerial;

    @BeforeEach
    void datosBase() {
        CategoriaEquipo cat = datos.categoria("Laptops");
        conSerial = datos.equipo("Dell", cat, true);
        sinSerial = datos.equipo("Cable HDMI", cat, false);
    }

    private EquipoResumen resumen(Equipo e) {
        return equipos.obtener(e.getId());
    }

    @Test
    @DisplayName("R-10/R-11/R-13: entrada con seriales crea unidades BUENO/no prestadas/habilitadas y UN movimiento")
    void entradaConSeriales() {
        MovimientoDto m = servicio.registrarEntrada(EntradaCmd.conSeriales(conSerial.getId(),
                List.of("  SN-1 ", "SN-2", "SN-3"), "  Compra marzo "));

        assertThat(m.tipo()).isEqualTo(TipoMovimiento.ENTRADA);
        assertThat(m.cantidad()).isEqualTo(3);
        assertThat(m.comentario()).isEqualTo("Compra marzo");
        assertThat(m.serial()).isNull();
        assertThat(m.usuario()).isEqualTo("tester");
        assertThat(m.fecha()).isEqualTo(TestClockConfig.INICIO);
        assertThat(m.equipo()).isEqualTo("Dell");

        EquipoResumen r = resumen(conSerial);
        assertThat(r.total()).isEqualTo(3);
        assertThat(r.disponible()).isEqualTo(3);
        assertThat(r.prestado()).isZero();
        EquipoSerial u = seriales.findBySerial("SN-1").orElseThrow();
        assertThat(u.getEstado()).isEqualTo(EstadoEquipo.BUENO);
        assertThat(u.isPrestado()).isFalse();
        assertThat(u.isHabilitado()).isTrue();
        assertThat(u.isGenerado()).isFalse();
        assertThat(servicio.listar(PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("R-10: equipo inexistente o deshabilitado, cantidad fuera de 1..500 -> error y no se guarda nada")
    void entradaInvalida() {
        Equipo deshabilitado = datos.equipo("Viejo", datos.categoria("X"), false);
        deshabilitado.setHabilitado(false);
        datos.equipoGuardar(deshabilitado);

        assertThatThrownBy(() -> servicio.registrarEntrada(EntradaCmd.sinSeriales(999_999L, 1, null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no existe");
        assertThatThrownBy(() -> servicio.registrarEntrada(EntradaCmd.sinSeriales(deshabilitado.getId(), 1, null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("deshabilitado");
        assertThatThrownBy(() -> servicio.registrarEntrada(EntradaCmd.sinSeriales(sinSerial.getId(), 0, null)))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> servicio.registrarEntrada(EntradaCmd.sinSeriales(sinSerial.getId(), 501, null)))
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(seriales.count()).isZero();
        assertThat(servicio.listar(PageRequest.of(0, 10)).getTotalElements()).isZero();
    }

    @Test
    @DisplayName("R-10: el máximo de 500 unidades se acepta")
    void entradaMaxima() {
        servicio.registrarEntrada(EntradaCmd.sinSeriales(sinSerial.getId(), 500, null));
        assertThat(resumen(sinSerial).total()).isEqualTo(500);
    }

    @Test
    @DisplayName("R-11: seriales faltantes, vacíos, repetidos o ya existentes (incluso dados de baja) -> error sin guardar nada")
    void entradaSerialesInvalidos() {
        datos.unidad(conSerial, "EXISTE", EstadoEquipo.BUENO, false, false); // dada de baja: igual cuenta
        long antes = seriales.count();

        assertThatThrownBy(() -> servicio.registrarEntrada(
                new EntradaCmd(conSerial.getId(), 3, List.of("A", "B"), null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("exactamente");
        assertThatThrownBy(() -> servicio.registrarEntrada(
                EntradaCmd.conSeriales(conSerial.getId(), List.of("A", "  "), null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("vacíos");
        assertThatThrownBy(() -> servicio.registrarEntrada(
                EntradaCmd.conSeriales(conSerial.getId(), List.of("A", "a"), null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("repetido");
        assertThatThrownBy(() -> servicio.registrarEntrada(
                EntradaCmd.conSeriales(conSerial.getId(), List.of("NUEVO", "existe"), null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("EXISTE");

        assertThat(seriales.count()).isEqualTo(antes);
        assertThat(servicio.listar(PageRequest.of(0, 10)).getTotalElements()).isZero();
    }

    @Test
    @DisplayName("R-12: sin serial se generan GEC-<id>-<n> a 4 dígitos, continuando tras el mayor usado (incluye bajas)")
    void entradaGenerada() {
        servicio.registrarEntrada(EntradaCmd.sinSeriales(sinSerial.getId(), 2, "Lote 1"));
        assertThat(seriales.findByEquipoIdOrderByIdAsc(sinSerial.getId())).extracting(EquipoSerial::getSerial)
                .containsExactly(serial(sinSerial, 1), serial(sinSerial, 2));

        // Se da de baja la última y se vuelve a entrar: la secuencia NO reutiliza el 0002.
        UnidadDto ultima = equipos.unidades(sinSerial.getId()).get(1);
        servicio.registrarSalida(new SalidaCmd(ultima.id(), "Se rompió"));
        servicio.registrarEntrada(EntradaCmd.sinSeriales(sinSerial.getId(), 3, null));

        List<EquipoSerial> todas = seriales.findByEquipoIdOrderByIdAsc(sinSerial.getId());
        assertThat(todas).extracting(EquipoSerial::getSerial).containsExactly(
                serial(sinSerial, 1), serial(sinSerial, 2), serial(sinSerial, 3), serial(sinSerial, 4),
                serial(sinSerial, 5));
        assertThat(todas).allMatch(EquipoSerial::isGenerado);
        assertThat(todas.get(0).getSerial()).matches("GEC-" + sinSerial.getId() + "-0001");
        assertThat(resumen(sinSerial).total()).isEqualTo(4);
    }

    @Test
    @DisplayName("R-12: si un serial de fabricante ya ocupa el número siguiente, salta al siguiente bloque")
    void entradaGeneradaSaltaColisiones() {
        datos.unidad(sinSerial, serial(sinSerial, 1), false, EstadoEquipo.BUENO, false, true);

        servicio.registrarEntrada(EntradaCmd.sinSeriales(sinSerial.getId(), 2, null));

        assertThat(seriales.findByEquipoIdOrderByIdAsc(sinSerial.getId())).extracting(EquipoSerial::getSerial)
                .containsExactly(serial(sinSerial, 1), serial(sinSerial, 3), serial(sinSerial, 4));
    }

    @Test
    @DisplayName("R-12: entrar seriales a un equipo sin serial, o seriales vacíos a uno con serial, se rechaza")
    void entradaIncoherente() {
        assertThatThrownBy(() -> servicio.registrarEntrada(
                new EntradaCmd(sinSerial.getId(), 1, List.of("X"), null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no requiere serial");
        assertThatThrownBy(() -> servicio.registrarEntrada(EntradaCmd.sinSeriales(conSerial.getId(), 2, null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("exactamente");
    }

    @Test
    @DisplayName("R-14/R-15: la salida deshabilita la unidad (total -1) y registra SALIDA con cantidad 1, serial y motivo")
    void salida() {
        EquipoSerial u1 = datos.unidad(conSerial, "S1", EstadoEquipo.BUENO, false, true);
        datos.unidad(conSerial, "S2", EstadoEquipo.BUENO, false, true);

        MovimientoDto m = servicio.registrarSalida(new SalidaCmd(u1.getId(), "  Obsoleta "));

        assertThat(m.tipo()).isEqualTo(TipoMovimiento.SALIDA);
        assertThat(m.cantidad()).isEqualTo(1);
        assertThat(m.serial()).isEqualTo("S1");
        assertThat(m.comentario()).isEqualTo("Obsoleta");
        assertThat(m.usuario()).isEqualTo("tester");
        EquipoSerial despues = seriales.findById(u1.getId()).orElseThrow();
        assertThat(despues.isHabilitado()).isFalse();
        assertThat(despues.isPrestado()).isFalse();
        EquipoResumen r = resumen(conSerial);
        assertThat(r.total()).isEqualTo(1);
        assertThat(r.disponible()).isEqualTo(1);
    }

    @Test
    @DisplayName("R-14: salida de unidad prestada, ya dada de baja o inexistente -> error; R-15: motivo obligatorio")
    void salidaInvalida() {
        EquipoSerial prestada = datos.unidad(conSerial, "P", EstadoEquipo.BUENO, true, true);
        EquipoSerial baja = datos.unidad(conSerial, "B", EstadoEquipo.BUENO, false, false);
        EquipoSerial buena = datos.unidad(conSerial, "OK", EstadoEquipo.BUENO, false, true);

        assertThatThrownBy(() -> servicio.registrarSalida(new SalidaCmd(prestada.getId(), "x")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("prestada");
        assertThatThrownBy(() -> servicio.registrarSalida(new SalidaCmd(baja.getId(), "x")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("baja");
        assertThatThrownBy(() -> servicio.registrarSalida(new SalidaCmd(999_999L, "x")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no existe");
        assertThatThrownBy(() -> servicio.registrarSalida(new SalidaCmd(buena.getId(), "   ")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("motivo");

        assertThat(seriales.findById(buena.getId()).orElseThrow().isHabilitado()).isTrue();
        assertThat(seriales.findById(prestada.getId()).orElseThrow().isHabilitado()).isTrue();
        assertThat(servicio.listar(PageRequest.of(0, 10)).getTotalElements()).isZero();
    }

    @Test
    @DisplayName("Listado de movimientos: más recientes primero y paginado")
    void listadoPaginado() {
        for (int i = 1; i <= 5; i++) {
            reloj.fijar(TestClockConfig.INICIO.plusMinutes(i));
            servicio.registrarEntrada(EntradaCmd.sinSeriales(sinSerial.getId(), i, "mov " + i));
        }
        Page<MovimientoDto> p1 = servicio.listar(PageRequest.of(0, 2));
        Page<MovimientoDto> p3 = servicio.listar(PageRequest.of(2, 2));

        assertThat(p1.getTotalElements()).isEqualTo(5);
        assertThat(p1.getContent()).extracting(MovimientoDto::comentario).containsExactly("mov 5", "mov 4");
        assertThat(p3.getContent()).extracting(MovimientoDto::comentario).containsExactly("mov 1");
        assertThat(p1.getContent().get(0).fecha()).isEqualTo(LocalDateTime.of(2026, 3, 10, 9, 35));
    }

    @Test
    void unidadesYBusquedaParaSalida() {
        datos.unidad(conSerial, "ABC-1", EstadoEquipo.BUENO, false, true);
        datos.unidad(conSerial, "ABC-2", EstadoEquipo.BUENO, true, true);   // prestada: no es candidata
        datos.unidad(conSerial, "ABC-3", EstadoEquipo.BUENO, false, false); // baja: no es candidata
        datos.unidad(conSerial, "XYZ-9", EstadoEquipo.BUENO, false, true);

        assertThat(servicio.unidadesParaSalida(conSerial.getId())).extracting(UnidadDto::serial)
                .containsExactly("ABC-1", "XYZ-9");
        assertThat(servicio.buscarUnidadesParaSalida("abc", 10)).extracting(UnidadDto::serial)
                .containsExactly("ABC-1");
        assertThat(servicio.buscarUnidadesParaSalida("abc", 10).get(0).equipoNombre()).isEqualTo("Dell");
        assertThat(servicio.buscarUnidadesParaSalida("  ", 10)).isEmpty();
    }

    @Test
    @DisplayName("R-56: sin el rol GESTIONAR_MOVIMIENTO se deniega; con él se permite")
    @WithMockUser(username = "otro", roles = "GESTIONAR_PRESTAMO")
    void sinRol() {
        assertThatThrownBy(() -> servicio.registrarEntrada(EntradaCmd.sinSeriales(sinSerial.getId(), 1, null)))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    private static String serial(Equipo e, int n) {
        return "GEC-" + e.getId() + "-" + String.format("%04d", n);
    }
}
