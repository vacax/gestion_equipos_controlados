package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SerialGeneratorTest {

    @Test
    @DisplayName("R-12: formato GEC-<idEquipo>-<n> con n a 4 dígitos")
    void formato() {
        assertThat(SerialGenerator.formato(12, 7)).isEqualTo("GEC-12-0007");
        assertThat(SerialGenerator.formato(1, 1)).isEqualTo("GEC-1-0001");
        assertThat(SerialGenerator.formato(3, 9999)).isEqualTo("GEC-3-9999");
        assertThat(SerialGenerator.formato(3, 10000)).isEqualTo("GEC-3-10000"); // desborda sin truncar
    }

    @Test
    @DisplayName("R-12: genera 'cantidad' seriales consecutivos tras la mayor secuencia usada")
    void generar() {
        assertThat(SerialGenerator.generar(12, 0, 3)).containsExactly("GEC-12-0001", "GEC-12-0002", "GEC-12-0003");
        assertThat(SerialGenerator.generar(12, 7, 2)).containsExactly("GEC-12-0008", "GEC-12-0009");
        assertThat(SerialGenerator.generar(12, 7, 500)).doesNotHaveDuplicates().hasSize(500);
    }
}
