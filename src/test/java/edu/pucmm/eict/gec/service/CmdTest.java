package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.LineaPrestamo;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.PorCantidad;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd.PorSerial;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Pruebas unitarias puras (sin Spring ni BD) de la validación y normalización de los comandos. */
class CmdTest {

    /** Reloj fijo: hoy = 2026-03-10 en Santo Domingo. */
    static final Clock RELOJ = Clock.fixed(Instant.parse("2026-03-10T14:00:00Z"), ZoneId.of("America/Santo_Domingo"));
    static final LocalDate HOY = LocalDate.now(RELOJ);

    @Test
    void relojFijoDaLaFechaEsperada() {
        assertThat(HOY).isEqualTo(LocalDate.of(2026, 3, 10));
    }

    @Nested
    class Categoria {
        @Test
        @DisplayName("R-01: el nombre se normaliza con trim y vacío/blanco es inválido")
        void nombre() {
            assertThat(new GuardarCategoriaCmd(null, "  Cámaras ", true).nombre()).isEqualTo("Cámaras");
            assertThat(new GuardarCategoriaCmd(null, "   ", true).nombre()).isNull();
            assertThatThrownBy(() -> new GuardarCategoriaCmd(null, "   ", true).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("nombre");
            assertThatThrownBy(() -> new GuardarCategoriaCmd(null, null, true).validar())
                    .isInstanceOf(ReglaNegocioException.class);
            assertThatThrownBy(() -> GuardarCategoriaCmd.nueva("x".repeat(101)).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("100");
            assertThatCode(() -> GuardarCategoriaCmd.nueva("x".repeat(100)).validar()).doesNotThrowAnyException();
        }
    }

    @Nested
    class Equipo {
        @Test
        @DisplayName("R-02: nombre obligatorio y categoría obligatoria")
        void validacion() {
            assertThatThrownBy(() -> GuardarEquipoCmd.nuevo(" ", 1L, true).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("nombre");
            assertThatThrownBy(() -> GuardarEquipoCmd.nuevo("Dell", null, true).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("categoría");
            assertThatThrownBy(() -> GuardarEquipoCmd.nuevo("x".repeat(151), 1L, true).validar())
                    .isInstanceOf(ReglaNegocioException.class);
            GuardarEquipoCmd ok = GuardarEquipoCmd.nuevo("  Dell ", 1L, false);
            assertThatCode(ok::validar).doesNotThrowAnyException();
            assertThat(ok.nombre()).isEqualTo("Dell");
            assertThat(ok.habilitado()).isTrue();
        }
    }

    @Nested
    class Entrada {
        @Test
        @DisplayName("R-10: cantidad entre 1 y 500, equipo obligatorio")
        void cantidad() {
            assertThatCode(() -> EntradaCmd.sinSeriales(1L, 1, null).validar()).doesNotThrowAnyException();
            assertThatCode(() -> EntradaCmd.sinSeriales(1L, 500, null).validar()).doesNotThrowAnyException();
            assertThatThrownBy(() -> EntradaCmd.sinSeriales(1L, 0, null).validar())
                    .isInstanceOf(ReglaNegocioException.class);
            assertThatThrownBy(() -> EntradaCmd.sinSeriales(1L, 501, null).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("500");
            assertThatThrownBy(() -> EntradaCmd.sinSeriales(null, 1, null).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("equipo");
            assertThatThrownBy(() -> EntradaCmd.sinSeriales(1L, 1, "x".repeat(501)).validar())
                    .isInstanceOf(ReglaNegocioException.class);
        }

        @Test
        @DisplayName("R-11: exactamente 'cantidad' seriales, sin vacíos ni repetidos (sin distinguir mayúsculas)")
        void seriales() {
            assertThatCode(() -> EntradaCmd.conSeriales(1L, List.of("A", "B"), null).validarSeriales())
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> new EntradaCmd(1L, 3, List.of("A", "B"), null).validarSeriales())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("exactamente 3");
            assertThatThrownBy(() -> EntradaCmd.conSeriales(1L, List.of("A", " "), null).validarSeriales())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("vacíos");
            assertThatThrownBy(() -> EntradaCmd.conSeriales(1L, Arrays.asList("A", null), null).validarSeriales())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("vacíos");
            assertThatThrownBy(() -> EntradaCmd.conSeriales(1L, List.of("ab-1", "AB-1"), null).validarSeriales())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("repetido");
            assertThatThrownBy(() -> EntradaCmd.conSeriales(1L, List.of("x".repeat(101)), null).validarSeriales())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("100");
        }

        @Test
        @DisplayName("Normalización: trim de seriales y comentario; vacío -> null; separar texto pegado")
        void normalizacion() {
            EntradaCmd cmd = EntradaCmd.conSeriales(1L, List.of(" A ", "B"), "   ");
            assertThat(cmd.seriales()).containsExactly("A", "B");
            assertThat(cmd.comentario()).isNull();
            assertThat(cmd.cantidad()).isEqualTo(2);
            assertThat(EntradaCmd.conSeriales(1L, null, null).cantidad()).isZero();
            assertThat(EntradaCmd.separarSeriales(" A1 \r\n\n B2\nC3 \n   \n")).containsExactly("A1", "B2", "C3");
            assertThat(EntradaCmd.separarSeriales(null)).isEmpty();
            assertThatCode(() -> EntradaCmd.sinSeriales(1L, 2, null).validarSinSeriales()).doesNotThrowAnyException();
            assertThatThrownBy(() -> new EntradaCmd(1L, 1, List.of("A"), null).validarSinSeriales())
                    .isInstanceOf(ReglaNegocioException.class);
        }
    }

    @Nested
    class Salida {
        @Test
        @DisplayName("R-15: el motivo es obligatorio y la unidad también")
        void validacion() {
            assertThatThrownBy(() -> new SalidaCmd(1L, "  ").validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("motivo");
            assertThatThrownBy(() -> new SalidaCmd(null, "x").validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("unidad");
            assertThatThrownBy(() -> new SalidaCmd(1L, "x".repeat(501)).validar())
                    .isInstanceOf(ReglaNegocioException.class);
            SalidaCmd ok = new SalidaCmd(1L, " Obsoleta ");
            assertThatCode(ok::validar).doesNotThrowAnyException();
            assertThat(ok.comentario()).isEqualTo("Obsoleta");
        }
    }

    @Nested
    class Prestamo {

        private CrearPrestamoCmd cmd(LocalDate solicitud, LocalDate limite, LineaPrestamo... lineas) {
            return new CrearPrestamoCmd("Ana", "2020-1", solicitud, limite, null, List.of(lineas));
        }

        @Test
        @DisplayName("R-20: nombre, matrícula y al menos una línea son obligatorios")
        void obligatorios() {
            LineaPrestamo l = LineaPrestamo.porSerial("S1");
            assertThatThrownBy(() -> new CrearPrestamoCmd("  ", "1", null, HOY, null, List.of(l)).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("nombre");
            assertThatThrownBy(() -> new CrearPrestamoCmd("A", " ", null, HOY, null, List.of(l)).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("matrícula");
            assertThatThrownBy(() -> new CrearPrestamoCmd("A", "1", null, HOY, null, null).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("al menos un equipo");
            assertThatThrownBy(() -> new CrearPrestamoCmd("A", "1", null, HOY, "x".repeat(1001), List.of(l))
                    .validar(HOY)).isInstanceOf(ReglaNegocioException.class);
            assertThatThrownBy(() -> new CrearPrestamoCmd("A", "x".repeat(21), null, HOY, null, List.of(l))
                    .validar(HOY)).isInstanceOf(ReglaNegocioException.class);
        }

        @Test
        @DisplayName("R-21: fechaSolicitud <= hoy (reloj fijo); por defecto, hoy")
        void fechaSolicitud() {
            LineaPrestamo l = LineaPrestamo.porSerial("S1");
            assertThatCode(() -> cmd(HOY, HOY, l).validar(HOY)).doesNotThrowAnyException();
            assertThatCode(() -> cmd(HOY.minusDays(40), HOY, l).validar(HOY)).doesNotThrowAnyException();
            assertThatCode(() -> cmd(null, HOY, l).validar(HOY)).doesNotThrowAnyException();
            assertThat(cmd(null, HOY, l).fechaSolicitudEfectiva(HOY)).isEqualTo(HOY);
            assertThatThrownBy(() -> cmd(HOY.plusDays(1), HOY.plusDays(5), l).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("posterior a hoy");
        }

        @Test
        @DisplayName("R-22: fechaLimite >= fechaSolicitud; puede ser anterior a hoy")
        void fechaLimite() {
            LineaPrestamo l = LineaPrestamo.porSerial("S1");
            assertThatCode(() -> cmd(HOY, HOY, l).validar(HOY)).doesNotThrowAnyException(); // mismo día
            assertThatCode(() -> cmd(HOY.minusDays(10), HOY.minusDays(3), l).validar(HOY)) // nace vencido
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> cmd(HOY, HOY.minusDays(1), l).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("anterior");
            assertThatThrownBy(() -> cmd(null, null, l).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("límite");
            // Con fecha de solicitud por defecto (hoy), una límite de ayer es inválida.
            assertThatThrownBy(() -> cmd(null, HOY.minusDays(1), l).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class);
        }

        @Test
        @DisplayName("R-23/R-24: forma de las líneas; serial repetido (sin distinguir mayúsculas) en la solicitud")
        void lineas() {
            assertThatThrownBy(() -> cmd(null, HOY, LineaPrestamo.porSerial("  ")).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("serial");
            assertThatThrownBy(() -> cmd(null, HOY, LineaPrestamo.porSerial("S1"), LineaPrestamo.porSerial(" s1 "))
                    .validar(HOY)).isInstanceOf(ReglaNegocioException.class).hasMessageContaining("repetido");
            assertThatThrownBy(() -> cmd(null, HOY, LineaPrestamo.porCantidad(null, 1)).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("equipo");
            assertThatThrownBy(() -> cmd(null, HOY, LineaPrestamo.porCantidad(1L, 0)).validar(HOY))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("cantidad");
            assertThatCode(() -> cmd(null, HOY, LineaPrestamo.porSerial("S1"), LineaPrestamo.porCantidad(1L, 2),
                    LineaPrestamo.porCantidad(1L, 1)).validar(HOY)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Las factorías crean los tipos correctos y se normalizan los textos")
        void factorias() {
            assertThat(LineaPrestamo.porSerial(" S1 ")).isEqualTo(new PorSerial("S1"));
            assertThat(LineaPrestamo.porCantidad(7L, 3)).isEqualTo(new PorCantidad(7L, 3));
            CrearPrestamoCmd c = new CrearPrestamoCmd("  Ana ", " 1 ", null, HOY, "   ", Arrays.asList(null,
                    LineaPrestamo.porSerial("S1")));
            assertThat(c.nombreEstudiante()).isEqualTo("Ana");
            assertThat(c.matriculaEstudiante()).isEqualTo("1");
            assertThat(c.observacion()).isNull();
            assertThat(c.lineas()).hasSize(1);
        }
    }

    @Nested
    class Usuario {

        private GuardarUsuarioCmd nuevo(String username, String email, String password, Set<Rol> roles) {
            return new GuardarUsuarioCmd(null, username, "Nombre", email, password, true, roles);
        }

        @ParameterizedTest
        @ValueSource(strings = {"ab", "con espacio", "ñandú", "a@b", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx", ""})
        @DisplayName("R-50: username inválido (3-50 caracteres: letras, números, . _ -)")
        void usernameInvalido(String username) {
            assertThatThrownBy(() -> nuevo(username, null, "clave1234", Set.of(Rol.ADMIN)).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("usuario");
        }

        @ParameterizedTest
        @ValueSource(strings = {"abc", "Rosa.M", "r_o-s4", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"})
        @DisplayName("R-50: username válido")
        void usernameValido(String username) {
            assertThatCode(() -> nuevo(username, null, "clave1234", Set.of(Rol.ADMIN)).validar())
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("R-50: nombre obligatorio; email con formato válido si se indica")
        void nombreYEmail() {
            assertThatThrownBy(() -> new GuardarUsuarioCmd(null, "rosa", " ", null, "clave1234", true,
                    Set.of(Rol.ADMIN)).validar()).isInstanceOf(ReglaNegocioException.class).hasMessageContaining("nombre");
            assertThatThrownBy(() -> nuevo("rosa", "no-es-correo", "clave1234", Set.of(Rol.ADMIN)).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("correo");
            assertThatThrownBy(() -> nuevo("rosa", "a@b", "clave1234", Set.of(Rol.ADMIN)).validar())
                    .isInstanceOf(ReglaNegocioException.class);
            assertThatCode(() -> nuevo("rosa", " rosa@pucmm.edu.do ", "clave1234", Set.of(Rol.ADMIN)).validar())
                    .doesNotThrowAnyException();
            assertThatCode(() -> nuevo("rosa", "  ", "clave1234", Set.of(Rol.ADMIN)).validar())
                    .doesNotThrowAnyException();
            assertThat(nuevo("rosa", "  ", "clave1234", Set.of(Rol.ADMIN)).email()).isNull();
        }

        @Test
        @DisplayName("R-51: contraseña obligatoria al crear (mín. 8); al editar, vacía = conservar; si viene, mín. 8")
        void password() {
            assertThatThrownBy(() -> nuevo("rosa", null, null, Set.of(Rol.ADMIN)).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("obligatoria");
            assertThatThrownBy(() -> nuevo("rosa", null, "       ", Set.of(Rol.ADMIN)).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("obligatoria");
            assertThatThrownBy(() -> nuevo("rosa", null, "1234567", Set.of(Rol.ADMIN)).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("8");
            assertThatCode(() -> nuevo("rosa", null, "12345678", Set.of(Rol.ADMIN)).validar())
                    .doesNotThrowAnyException();
            GuardarUsuarioCmd edicion = new GuardarUsuarioCmd(5L, "rosa", "R", null, "  ", true, Set.of(Rol.ADMIN));
            assertThatCode(edicion::validar).doesNotThrowAnyException();
            assertThat(edicion.password()).isNull();
            assertThat(edicion.esNuevo()).isFalse();
            assertThatThrownBy(() -> new GuardarUsuarioCmd(5L, "rosa", "R", null, "corta", true, Set.of(Rol.ADMIN))
                    .validar()).isInstanceOf(ReglaNegocioException.class);
            assertThatThrownBy(() -> nuevo("rosa", null, "ñ".repeat(37), Set.of(Rol.ADMIN)).validar()) // 74 bytes
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("larga");
            assertThat(nuevo("rosa", null, " con espacios ", Set.of(Rol.ADMIN)).password())
                    .isEqualTo(" con espacios "); // no se recorta
        }

        @Test
        @DisplayName("R-52: al menos un rol")
        void roles() {
            assertThatThrownBy(() -> nuevo("rosa", null, "clave1234", Set.of()).validar())
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("rol");
            assertThatThrownBy(() -> nuevo("rosa", null, "clave1234", null).validar())
                    .isInstanceOf(ReglaNegocioException.class);
            assertThat(nuevo("rosa", null, "clave1234", Set.of(Rol.GESTIONAR_EQUIPO)).roles())
                    .containsExactly(Rol.GESTIONAR_EQUIPO);
        }
    }
}
