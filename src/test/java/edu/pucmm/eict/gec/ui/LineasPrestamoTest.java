package edu.pucmm.eict.gec.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.PorCantidad;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.PorSerial;
import edu.pucmm.eict.gec.service.ReglaNegocioException;
import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.service.dto.BusquedaSerialDto;
import edu.pucmm.eict.gec.service.dto.UnidadDto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LineasPrestamoTest {

    private static final LocalDate SOLICITUD = LocalDate.of(2026, 3, 1);
    private static final LocalDate LIMITE = LocalDate.of(2026, 3, 8);

    private LineasPrestamo lineas;

    @BeforeEach
    void crear() {
        lineas = new LineasPrestamo();
    }

    private static BusquedaSerialDto disponible(String serial, long equipoId) {
        return new BusquedaSerialDto(true, serial, 1L, equipoId, "Laptop", EstadoEquipo.BUENO, true, false, true,
                null, null, null, null);
    }

    @Test
    void agregaSerialDisponible() {
        var linea = lineas.agregarSerial(disponible("SN-1", 5L));

        assertThat(linea.tipo()).isEqualTo(LineasPrestamo.Tipo.SERIAL);
        assertThat(linea.detalle()).isEqualTo("SN-1");
        assertThat(linea.unidades()).isEqualTo(1);
        assertThat(lineas.lineas()).hasSize(1);
        assertThat(lineas.tomadas(5L)).isEqualTo(1);
    }

    @Test
    void noAgregaSerialInexistente() {
        assertThatThrownBy(() -> lineas.agregarSerial(BusquedaSerialDto.noEncontrado("X9")))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("X9").hasMessageContaining("no existe");
        assertThatThrownBy(() -> lineas.agregarSerial(null)).isInstanceOf(ReglaNegocioException.class);
        assertThat(lineas.vacio()).isTrue();
    }

    @Test
    void noAgregaSerialPrestadoYDiceEnQuePrestamo() {
        var prestado = new BusquedaSerialDto(true, "SN-2", 2L, 5L, "Laptop", EstadoEquipo.BUENO, true, true, false,
                77L, "Ana Pérez", "20-0001", LIMITE);

        assertThatThrownBy(() -> lineas.agregarSerial(prestado)).isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("prestado").hasMessageContaining("No. 77").hasMessageContaining("Ana Pérez");
        assertThat(lineas.vacio()).isTrue();
    }

    @Test
    void explicaOtrosMotivosDeNoDisponibilidad() {
        var baja = new BusquedaSerialDto(true, "SN-3", 3L, 5L, "Laptop", EstadoEquipo.BUENO, false, false, false,
                null, null, null, null);
        var danada = new BusquedaSerialDto(true, "SN-4", 4L, 5L, "Laptop", EstadoEquipo.DANADO, true, false, false,
                null, null, null, null);
        var raro = new BusquedaSerialDto(true, "SN-5", 5L, 5L, "Laptop", EstadoEquipo.BUENO, true, false, false,
                null, null, null, null);

        assertThatThrownBy(() -> lineas.agregarSerial(baja)).hasMessageContaining("de baja");
        assertThatThrownBy(() -> lineas.agregarSerial(danada)).hasMessageContaining("dañado");
        assertThatThrownBy(() -> lineas.agregarSerial(raro)).hasMessageContaining("no está disponible");
    }

    @Test
    void noPermiteSerialRepetidoSinImportarMayusculas() {
        lineas.agregarSerial(disponible("SN-1", 5L));

        assertThatThrownBy(() -> lineas.agregarSerial(disponible("sn-1", 5L)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("ya está en la lista");
        assertThat(lineas.lineas()).hasSize(1);
    }

    @Test
    void agregaCantidadDentroDeLoDisponible() {
        var linea = lineas.agregarCantidad(9L, "Proyector", 2, 3);

        assertThat(linea.tipo()).isEqualTo(LineasPrestamo.Tipo.CANTIDAD);
        assertThat(linea.detalle()).isEqualTo("2");
        assertThat(linea.unidades()).isEqualTo(2);
        assertThat(lineas.tomadas(9L)).isEqualTo(2);
    }

    @Test
    void cantidadInvalida() {
        assertThatThrownBy(() -> lineas.agregarCantidad(9L, "P", 0, 3)).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> lineas.agregarCantidad(9L, "P", -1, 3)).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> lineas.agregarCantidad(9L, "P", null, 3)).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> lineas.agregarCantidad(null, "P", 1, 3)).hasMessageContaining("equipo");
        assertThat(lineas.vacio()).isTrue();
    }

    @Test
    void cantidadNoExcedeLoDisponibleDescontandoLoYaAgregado() {
        lineas.agregarCantidad(9L, "Proyector", 2, 3);
        lineas.agregarSerial(disponible("SN-P", 9L));

        assertThatThrownBy(() -> lineas.agregarCantidad(9L, "Proyector", 1, 3))
                .hasMessageContaining("Solo quedan 0");
        assertThat(lineas.lineas()).hasSize(2);
    }

    @Test
    void quitarLimpiarYIndicesInvalidos() {
        lineas.agregarSerial(disponible("SN-1", 5L));
        lineas.agregarCantidad(9L, "Proyector", 1, 3);

        lineas.quitar(-1);
        lineas.quitar(7);
        assertThat(lineas.lineas()).hasSize(2);
        lineas.quitar(0);
        assertThat(lineas.lineas()).singleElement().extracting(LineasPrestamo.Linea::equipo).isEqualTo("Proyector");
        lineas.limpiar();
        assertThat(lineas.vacio()).isTrue();
    }

    @Test
    void armaElComandoMixto() {
        lineas.agregarSerial(disponible("SN-1", 5L));
        lineas.agregarCantidad(9L, "Proyector", 2, 3);

        CrearPrestamoCmd cmd = lineas.armar("  Ana  ", "20-0001", SOLICITUD, LIMITE, "  ");

        assertThat(cmd.nombreEstudiante()).isEqualTo("Ana");
        assertThat(cmd.matriculaEstudiante()).isEqualTo("20-0001");
        assertThat(cmd.fechaSolicitud()).isEqualTo(SOLICITUD);
        assertThat(cmd.fechaLimite()).isEqualTo(LIMITE);
        assertThat(cmd.observacion()).isNull();
        assertThat(cmd.lineas()).containsExactly(new PorSerial("SN-1"), new PorCantidad(9L, 2));
    }

    @Test
    void sinLineasElServicioLoRechaza() {
        CrearPrestamoCmd cmd = lineas.armar("Ana", "20-0001", SOLICITUD, LIMITE, null);

        assertThat(cmd.lineas()).isEmpty();
        assertThatThrownBy(() -> cmd.validar(LIMITE)).isInstanceOf(ReglaNegocioException.class);
    }

    private static EquipoResumen equipo(long id, String nombre, boolean requiereSerial, long disponible) {
        return new EquipoResumen(id, nombre, 1L, "General", requiereSerial, true, disponible, disponible, 0);
    }

    private static UnidadDto unidad(long id, String serial, long equipoId, boolean disponible) {
        return new UnidadDto(id, equipoId, "Laptop", serial, disponible ? EstadoEquipo.BUENO : EstadoEquipo.DANADO,
                false, true, false);
    }

    @Test
    void etiquetaIndicaLosEquiposQueRequierenSerial() {
        assertThat(LineasPrestamo.etiquetaEquipo(equipo(1, "Laptop", true, 3), 2))
                .isEqualTo("Laptop (2 disp.) - requiere serial");
        assertThat(LineasPrestamo.etiquetaEquipo(equipo(2, "Cable", false, 9), 9)).isEqualTo("Cable (9 disp.)");
        assertThat(LineasPrestamo.pideSerial(equipo(1, "Laptop", true, 3))).isTrue();
        assertThat(LineasPrestamo.pideSerial(equipo(2, "Cable", false, 3))).isFalse();
        assertThat(LineasPrestamo.pideSerial(null)).isFalse();
    }

    @Test
    void agregaLaUnidadElegidaDelSelectorDeSeriales() {
        var linea = lineas.agregarUnidad(unidad(11, "SN-9", 5L, true));

        assertThat(linea.tipo()).isEqualTo(LineasPrestamo.Tipo.SERIAL);
        assertThat(linea.serial()).isEqualTo("SN-9");
        assertThat(linea.equipoId()).isEqualTo(5L);
        assertThat(linea.unidades()).isEqualTo(1);
        assertThat(lineas.yaAgregado("sn-9")).isTrue();
        assertThat(lineas.yaAgregado("SN-10")).isFalse();
        assertThat(lineas.yaAgregado(null)).isFalse();
        assertThat(lineas.tomadas(5L)).isEqualTo(1);
    }

    @Test
    void unidadNoSeAgregaDosVecesNiSiNoEstaDisponibleNiSinElegir() {
        lineas.agregarUnidad(unidad(11, "SN-9", 5L, true));

        assertThatThrownBy(() -> lineas.agregarUnidad(unidad(11, "sn-9", 5L, true)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("ya está en la lista");
        assertThatThrownBy(() -> lineas.agregarUnidad(unidad(12, "SN-8", 5L, false)))
                .hasMessageContaining("no está disponible");
        assertThatThrownBy(() -> lineas.agregarUnidad(null)).hasMessageContaining("seleccionar un serial");
        assertThat(lineas.lineas()).hasSize(1);
    }

    @Test
    void equipoConSerialNoAdmiteCantidad() {   // R-24a
        assertThatThrownBy(() -> lineas.agregarCantidad(equipo(5, "Laptop", true, 3), 1))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("requiere indicar el serial");
        assertThatThrownBy(() -> lineas.agregarCantidad((EquipoResumen) null, 1))
                .hasMessageContaining("seleccionar un equipo");
        assertThat(lineas.vacio()).isTrue();

        var linea = lineas.agregarCantidad(equipo(9, "Cable", false, 3), 2);
        assertThat(linea.unidades()).isEqualTo(2);
    }

    @Test
    void lasLineasPorUnidadSeArmanComoLineasPorSerial() {
        lineas.agregarUnidad(unidad(11, "SN-9", 5L, true));

        CrearPrestamoCmd cmd = lineas.armar("Ana", "20-0001", SOLICITUD, LIMITE, null);

        assertThat(cmd.lineas()).containsExactly(new PorSerial("SN-9"));
    }
}
