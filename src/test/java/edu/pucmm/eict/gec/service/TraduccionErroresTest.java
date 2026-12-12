package edu.pucmm.eict.gec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.OptimisticLockException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

/** R-26 / R-12: los fallos técnicos se convierten en ReglaNegocioException conservando la causa. */
class TraduccionErroresTest {

    private static void lanzar(RuntimeException e) {
        TraduccionErrores.volcar(() -> {
            throw e;
        }, "conflicto", "integridad");
    }

    @Test
    @DisplayName("R-26: conflicto optimista (Spring o JPA) y bloqueos -> mensaje de conflicto")
    void conflictos() {
        for (RuntimeException e : new RuntimeException[] {
                new ObjectOptimisticLockingFailureException("Equipo", 1L),
                new CannotAcquireLockException("deadlock"),
                new OptimisticLockException("jpa")}) {
            assertThatThrownBy(() -> lanzar(e)).as(e.getClass().getSimpleName())
                    .isInstanceOf(ReglaNegocioException.class).hasMessage("conflicto").hasCause(e);
        }
    }

    @Test
    @DisplayName("R-12: violación de índice único -> mensaje de integridad")
    void integridad() {
        DataIntegrityViolationException causa = new DataIntegrityViolationException("Duplicate entry");
        assertThatThrownBy(() -> lanzar(causa)).isInstanceOf(ReglaNegocioException.class)
                .hasMessage("integridad").hasCause(causa);
    }

    @Test
    void sinErroresNoHaceNada() {
        int[] llamadas = {0};
        assertThatCode(() -> TraduccionErrores.volcar(() -> llamadas[0]++, "c", "i")).doesNotThrowAnyException();
        assertThat(llamadas[0]).isEqualTo(1);
    }

    @Test
    void otrasExcepcionesNoSeTraducen() {
        IllegalStateException e = new IllegalStateException("bug");
        assertThatThrownBy(() -> lanzar(e)).isSameAs(e);
    }
}
