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
import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.repository.PrestamoRepository;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.LineaPrestamo;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.PrestamoLineaDto;
import edu.pucmm.eict.gec.support.AbstractServicioTest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PrestamoCrearIT extends AbstractServicioTest {

    static final LocalDate HOY = LocalDate.of(2026, 3, 10);

    @Autowired PrestamoService servicio;
    @Autowired EquipoService equipos;
    @Autowired EquipoSerialRepository seriales;
    @Autowired PrestamoRepository prestamos;

    Equipo laptop;   // con serial
    Equipo cable;    // sin serial (generado)

    @BeforeEach
    void datosBase() {
        CategoriaEquipo cat = datos.categoria("General");
        laptop = datos.equipo("Laptop", cat, true);
        cable = datos.equipo("Cable", cat, false);
    }

    private CrearPrestamoCmd cmd(LineaPrestamo... lineas) {
        return new CrearPrestamoCmd("Ana Pérez", "2020-0001", null, HOY.plusDays(3), "Para clase", List.of(lineas));
    }

    private EquipoSerial unidad(Equipo e, String serial) {
        return datos.unidad(e, serial, EstadoEquipo.BUENO, false, true);
    }

    @Test
    @DisplayName("R-25: por serial -> préstamo PRESTADO, un detalle por unidad con entregadoPor, unidad prestada")
    void porSerial() {
        EquipoSerial s1 = unidad(laptop, "L-1");
        unidad(laptop, "L-2");

        PrestamoDetalleDto p = servicio.crearPrestamo(cmd(LineaPrestamo.porSerial(" L-1 ")));

        assertThat(p.estado()).isEqualTo(EstadoPrestamo.PRESTADO);
        assertThat(p.estudiante()).isEqualTo("Ana Pérez");
        assertThat(p.matricula()).isEqualTo("2020-0001");
        assertThat(p.fechaSolicitud()).isEqualTo(HOY);
        assertThat(p.fechaLimite()).isEqualTo(HOY.plusDays(3));
        assertThat(p.observacion()).isEqualTo("Para clase");
        assertThat(p.registradoPor()).isEqualTo("tester");
        assertThat(p.vencido()).isFalse();
        assertThat(p.lineas()).hasSize(1);
        PrestamoLineaDto l = p.lineas().get(0);
        assertThat(l.serial()).isEqualTo("L-1");
        assertThat(l.equipo()).isEqualTo("Laptop");
        assertThat(l.entregadoPor()).isEqualTo("tester");
        assertThat(l.devuelto()).isFalse();
        assertThat(seriales.findById(s1.getId()).orElseThrow().isPrestado()).isTrue();
        EquipoResumen r = equipos.obtener(laptop.getId());
        assertThat(r.total()).isEqualTo(2);
        assertThat(r.prestado()).isEqualTo(1);
        assertThat(r.disponible()).isEqualTo(1);
        assertThat(prestamos.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("R-24a: un equipo con serial pedido por cantidad se rechaza y no se guarda nada")
    void equipoConSerialPorCantidadSeRechaza() {
        unidad(laptop, "L-1");
        unidad(laptop, "L-2");

        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(LineaPrestamo.porCantidad(laptop.getId(), 1))))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Laptop").hasMessageContaining("requiere indicar el serial de cada unidad");
        assertThat(prestamos.count()).isZero();
        assertThat(equipos.obtener(laptop.getId()).prestado()).isZero();
    }

    @Test
    @DisplayName("R-24a: en un préstamo mixto, la línea por cantidad de un equipo con serial rechaza todo el préstamo")
    void mixtoConCantidadDeEquipoConSerialSeRechaza() {
        unidad(laptop, "L-1");
        unidad(laptop, "L-2");
        datos.unidad(cable, "C-1", true, EstadoEquipo.BUENO, false, true);

        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(LineaPrestamo.porCantidad(cable.getId(), 1),
                LineaPrestamo.porCantidad(laptop.getId(), 1)))).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("requiere indicar el serial");
        assertThat(prestamos.count()).isZero();
        assertThat(equipos.obtener(cable.getId()).prestado()).isZero();
    }

    @Test
    @DisplayName("R-24a: el equipo con serial sí se presta por serial, junto a un equipo sin serial por cantidad")
    void equipoConSerialPorSerialSigueFuncionando() {
        unidad(laptop, "L-1");
        datos.unidad(cable, "C-1", true, EstadoEquipo.BUENO, false, true);

        PrestamoDetalleDto p = servicio.crearPrestamo(cmd(LineaPrestamo.porSerial("L-1"),
                LineaPrestamo.porCantidad(cable.getId(), 1)));

        assertThat(p.lineas()).extracting(PrestamoLineaDto::serial).containsExactlyInAnyOrder("L-1", "C-1");
        assertThat(equipos.obtener(laptop.getId()).prestado()).isEqualTo(1);
    }

    @Test
    @DisplayName("R-24: por cantidad elige las de menor id y nunca las deshabilitadas, dañadas, perdidas ni prestadas")
    void porCantidadEligeLasCorrectas() {
        datos.unidad(cable, "C-baja", true, EstadoEquipo.BUENO, false, false);
        datos.unidad(cable, "C-danada", true, EstadoEquipo.DANADO, false, true);
        datos.unidad(cable, "C-perdida", true, EstadoEquipo.PERDIDO, false, true);
        datos.unidad(cable, "C-prestada", true, EstadoEquipo.BUENO, true, true);
        EquipoSerial b1 = datos.unidad(cable, "C-1", true, EstadoEquipo.BUENO, false, true);
        EquipoSerial b2 = datos.unidad(cable, "C-2", true, EstadoEquipo.BUENO, false, true);
        EquipoSerial b3 = datos.unidad(cable, "C-3", true, EstadoEquipo.BUENO, false, true);

        PrestamoDetalleDto p = servicio.crearPrestamo(cmd(LineaPrestamo.porCantidad(cable.getId(), 2)));

        assertThat(p.lineas()).extracting(PrestamoLineaDto::serial).containsExactly("C-1", "C-2");
        assertThat(seriales.findById(b1.getId()).orElseThrow().isPrestado()).isTrue();
        assertThat(seriales.findById(b2.getId()).orElseThrow().isPrestado()).isTrue();
        assertThat(seriales.findById(b3.getId()).orElseThrow().isPrestado()).isFalse();
        assertThat(equipos.obtener(cable.getId()).disponible()).isEqualTo(1);
    }

    @Test
    @DisplayName("R-24: cantidad mayor a lo disponible -> error y no queda nada guardado")
    void cantidadInsuficiente() {
        unidad(cable, "C-1");
        unidad(cable, "C-2");
        datos.unidad(cable, "C-danada", true, EstadoEquipo.DANADO, false, true);

        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(LineaPrestamo.porCantidad(cable.getId(), 3))))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("solicitadas 3").hasMessageContaining("disponibles 2");
        assertThat(prestamos.count()).isZero();
        assertThat(equipos.obtener(cable.getId()).prestado()).isZero();
    }

    @Test
    @DisplayName("R-24: mixto; la línea por cantidad descuenta lo que otras líneas ya tomaron del mismo equipo")
    void mixtoDescuentaEntreLineas() {
        unidad(laptop, "L-1");
        EquipoSerial c1 = datos.unidad(cable, "C-1", true, EstadoEquipo.BUENO, false, true);
        datos.unidad(cable, "C-2", true, EstadoEquipo.BUENO, false, true);
        datos.unidad(cable, "C-3", true, EstadoEquipo.BUENO, false, true);

        // La línea por cantidad aparece ANTES que la de serial, pero el serial C-1 se reserva primero.
        PrestamoDetalleDto p = servicio.crearPrestamo(cmd(
                LineaPrestamo.porCantidad(cable.getId(), 2),
                LineaPrestamo.porSerial("C-1"),
                LineaPrestamo.porSerial("L-1")));

        assertThat(p.lineas()).extracting(PrestamoLineaDto::serial).containsExactlyInAnyOrder("C-1", "C-2", "C-3", "L-1");
        assertThat(p.totalUnidades()).isEqualTo(4);
        assertThat(seriales.findById(c1.getId()).orElseThrow().isPrestado()).isTrue();
        assertThat(equipos.obtener(cable.getId()).disponible()).isZero();
    }

    @Test
    @DisplayName("R-24: dos líneas por cantidad del mismo equipo no pueden pasar de lo disponible")
    void dosLineasPorCantidadDelMismoEquipo() {
        unidad(cable, "C-1");
        unidad(cable, "C-2");
        unidad(cable, "C-3");

        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(
                LineaPrestamo.porCantidad(cable.getId(), 2), LineaPrestamo.porCantidad(cable.getId(), 2))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("disponibles 1");
        assertThat(prestamos.count()).isZero();

        PrestamoDetalleDto ok = servicio.crearPrestamo(cmd(
                LineaPrestamo.porCantidad(cable.getId(), 2), LineaPrestamo.porCantidad(cable.getId(), 1)));
        assertThat(ok.lineas()).extracting(PrestamoLineaDto::serial).containsExactly("C-1", "C-2", "C-3");
    }

    @Test
    @DisplayName("R-23: serial inexistente, ya prestado, dañado o dado de baja -> error")
    void serialNoDisponible() {
        datos.unidad(laptop, "PRESTADA", EstadoEquipo.BUENO, true, true);
        datos.unidad(laptop, "DANADA", EstadoEquipo.DANADO, false, true);
        datos.unidad(laptop, "BAJA", EstadoEquipo.BUENO, false, false);

        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(LineaPrestamo.porSerial("NOEXISTE"))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no existe");
        for (String s : List.of("PRESTADA", "DANADA", "BAJA")) {
            assertThatThrownBy(() -> servicio.crearPrestamo(cmd(LineaPrestamo.porSerial(s))))
                    .as(s).isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no está disponible");
        }
        assertThat(prestamos.count()).isZero();
    }

    @Test
    @DisplayName("R-23: el mismo serial dos veces en la solicitud -> error")
    void serialDuplicadoEnSolicitud() {
        unidad(laptop, "L-1");
        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(
                LineaPrestamo.porSerial("L-1"), LineaPrestamo.porSerial("l-1"))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("repetido");
        assertThat(seriales.findBySerial("L-1").orElseThrow().isPrestado()).isFalse();
    }

    @Test
    @DisplayName("R-24/R-03: un equipo deshabilitado no se presta (por cantidad ni por serial)")
    void equipoDeshabilitado() {
        unidad(cable, "C-1");
        unidad(laptop, "L-1");
        cable.setHabilitado(false);
        datos.equipoGuardar(cable);
        laptop.setHabilitado(false);
        datos.equipoGuardar(laptop);

        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(LineaPrestamo.porCantidad(cable.getId(), 1))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("deshabilitado");
        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(LineaPrestamo.porSerial("L-1"))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no está disponible");
        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(LineaPrestamo.porCantidad(999_999L, 1))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no existe");
    }

    @Test
    @DisplayName("R-25: atomicidad -- si la 3.ª línea falla no queda préstamo ni unidades marcadas como prestadas")
    void atomicidad() {
        unidad(laptop, "L-1");
        unidad(laptop, "L-2");

        assertThatThrownBy(() -> servicio.crearPrestamo(cmd(
                LineaPrestamo.porSerial("L-1"), LineaPrestamo.porSerial("L-2"), LineaPrestamo.porSerial("NOEXISTE"))))
                .isInstanceOf(ReglaNegocioException.class);

        assertThat(prestamos.count()).isZero();
        assertThat(seriales.findAll()).noneMatch(EquipoSerial::isPrestado);
        assertThat(equipos.obtener(laptop.getId()).disponible()).isEqualTo(2);
    }

    @Test
    @DisplayName("R-20: nombre, matrícula y al menos una línea son obligatorios")
    void obligatorios() {
        unidad(laptop, "L-1");
        assertThatThrownBy(() -> servicio.crearPrestamo(new CrearPrestamoCmd(" ", "1", null, HOY,
                null, List.of(LineaPrestamo.porSerial("L-1")))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("nombre");
        assertThatThrownBy(() -> servicio.crearPrestamo(new CrearPrestamoCmd("A", null, null, HOY,
                null, List.of(LineaPrestamo.porSerial("L-1")))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("matrícula");
        assertThatThrownBy(() -> servicio.crearPrestamo(cmd()))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("al menos un equipo");
        assertThat(prestamos.count()).isZero();
    }

    @Test
    @DisplayName("R-21: fechaSolicitud pasada se acepta (registro manual); futura se rechaza")
    void fechaSolicitud() {
        unidad(laptop, "L-1");
        unidad(laptop, "L-2");

        assertThatThrownBy(() -> servicio.crearPrestamo(new CrearPrestamoCmd("A", "1", HOY.plusDays(1),
                HOY.plusDays(5), null, List.of(LineaPrestamo.porSerial("L-1")))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("posterior a hoy");

        PrestamoDetalleDto p = servicio.crearPrestamo(new CrearPrestamoCmd("A", "1", HOY.minusDays(20),
                HOY.plusDays(5), null, List.of(LineaPrestamo.porSerial("L-1"))));
        assertThat(p.fechaSolicitud()).isEqualTo(HOY.minusDays(20));
    }

    @Test
    @DisplayName("R-22: fechaLimite >= fechaSolicitud; una límite anterior a hoy nace vencida")
    void fechaLimite() {
        unidad(laptop, "L-1");
        unidad(laptop, "L-2");

        assertThatThrownBy(() -> servicio.crearPrestamo(new CrearPrestamoCmd("A", "1", HOY,
                HOY.minusDays(1), null, List.of(LineaPrestamo.porSerial("L-1")))))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("límite");

        PrestamoDetalleDto vencido = servicio.crearPrestamo(new CrearPrestamoCmd("A", "1", HOY.minusDays(10),
                HOY.minusDays(4), null, List.of(LineaPrestamo.porSerial("L-1"))));
        assertThat(vencido.vencido()).isTrue();
        assertThat(vencido.diasAtraso()).isEqualTo(4);
        assertThat(vencido.estado()).isEqualTo(EstadoPrestamo.PRESTADO);
    }
}
