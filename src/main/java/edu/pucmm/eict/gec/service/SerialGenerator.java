package edu.pucmm.eict.gec.service;

import java.util.ArrayList;
import java.util.List;

/** Formato de los seriales generados por el sistema (R-12): {@code GEC-<idEquipo>-<n>} con n a 4 dígitos. */
final class SerialGenerator {

    private SerialGenerator() {
    }

    static String formato(long equipoId, long secuencia) {
        return String.format("GEC-%d-%04d", equipoId, secuencia);
    }

    /** {@code cantidad} seriales consecutivos a partir de {@code mayorUsada + 1}. */
    static List<String> generar(long equipoId, long mayorUsada, int cantidad) {
        List<String> seriales = new ArrayList<>(cantidad);
        for (int i = 1; i <= cantidad; i++) {
            seriales.add(formato(equipoId, mayorUsada + i));
        }
        return seriales;
    }
}
