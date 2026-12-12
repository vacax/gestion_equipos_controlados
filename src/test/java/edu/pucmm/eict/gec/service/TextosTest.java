package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TextosTest {

    @Test
    @DisplayName("Normalización: trim; vacío o en blanco -> null (los filtros usan ':texto is null')")
    void normalizar() {
        assertThat(Textos.normalizar("  hola ")).isEqualTo("hola");
        assertThat(Textos.normalizar("   ")).isNull();
        assertThat(Textos.normalizar("")).isNull();
        assertThat(Textos.normalizar(null)).isNull();
        assertThat(Textos.normalizar("\t a b \n")).isEqualTo("a b");
    }

    @Test
    void clave() {
        assertThat(Textos.clave("ABC-Def")).isEqualTo("abc-def");
    }

    @Test
    void requeridoYMaximo() {
        assertThat(Textos.requerido("abc", "x", 3)).isEqualTo("abc");
        assertThatThrownBy(() -> Textos.requerido(null, "nombre", 3))
                .isInstanceOf(ReglaNegocioException.class).hasMessage("El campo nombre es obligatorio");
        assertThatThrownBy(() -> Textos.requerido("abcd", "nombre", 3))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("3 caracteres");
        assertThat(Textos.maximo(null, "x", 3)).isNull();
    }
}
