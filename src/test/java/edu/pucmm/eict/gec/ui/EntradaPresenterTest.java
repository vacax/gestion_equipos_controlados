package edu.pucmm.eict.gec.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import edu.pucmm.eict.gec.service.EntradaCmd;
import edu.pucmm.eict.gec.service.ReglaNegocioException;

import org.junit.jupiter.api.Test;

class EntradaPresenterTest {

    @Test
    void separaUnSerialPorLineaIgnorandoBlancosYEspacios() {
        assertThat(EntradaPresenter.parsearSeriales(" A1 \r\n\r\nB2\n   \nC3"))
                .containsExactly("A1", "B2", "C3");
        assertThat(EntradaPresenter.parsearSeriales(null)).isEmpty();
        assertThat(EntradaPresenter.parsearSeriales("")).isEmpty();
    }

    @Test
    void equipoConSerialUsaLosSerialesYSuCantidad() {
        EntradaCmd cmd = EntradaPresenter.armar(4L, true, 99, "A1\nA2", "compra");

        assertThat(cmd.equipoId()).isEqualTo(4L);
        assertThat(cmd.cantidad()).isEqualTo(2);
        assertThat(cmd.seriales()).containsExactly("A1", "A2");
        assertThat(cmd.comentario()).isEqualTo("compra");
    }

    @Test
    void equipoSinSerialUsaLaCantidad() {
        EntradaCmd cmd = EntradaPresenter.armar(4L, false, 3, "ignorado", null);

        assertThat(cmd.cantidad()).isEqualTo(3);
        assertThat(cmd.seriales()).isEmpty();
        assertThat(cmd.comentario()).isNull();
    }

    @Test
    void validaLoObvio() {
        assertThatThrownBy(() -> EntradaPresenter.armar(null, false, 1, null, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("equipo");
        assertThatThrownBy(() -> EntradaPresenter.armar(4L, true, 1, "  \n ", null))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("serial");
        assertThatThrownBy(() -> EntradaPresenter.armar(4L, false, 0, null, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("cantidad");
        assertThatThrownBy(() -> EntradaPresenter.armar(4L, false, null, null, null))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
