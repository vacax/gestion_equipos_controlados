package edu.pucmm.eict.gec.ui;

import java.util.List;

import edu.pucmm.eict.gec.service.EntradaCmd;
import edu.pucmm.eict.gec.service.ReglaNegocioException;

/** Arma el {@link EntradaCmd} del diálogo de entrada según el equipo requiera serial o no. */
public final class EntradaPresenter {

    private EntradaPresenter() {
    }

    /** Un serial por línea; ignora líneas en blanco. */
    public static List<String> parsearSeriales(String texto) {
        return EntradaCmd.separarSeriales(texto);
    }

    public static EntradaCmd armar(Long equipoId, boolean requiereSerial, Integer cantidad, String textoSeriales,
            String comentario) {
        if (equipoId == null) {
            throw new ReglaNegocioException("Debe seleccionar un equipo");
        }
        if (requiereSerial) {
            List<String> seriales = parsearSeriales(textoSeriales);
            if (seriales.isEmpty()) {
                throw new ReglaNegocioException("Debe indicar al menos un serial (uno por línea)");
            }
            return EntradaCmd.conSeriales(equipoId, seriales, comentario);
        }
        if (cantidad == null || cantidad < 1) {
            throw new ReglaNegocioException("La cantidad debe ser mayor que cero");
        }
        return EntradaCmd.sinSeriales(equipoId, cantidad, comentario);
    }
}
