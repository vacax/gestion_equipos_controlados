package edu.pucmm.eict.gec.service;

import java.util.Locale;

/** Normalización y validación de textos de entrada (trim; vacío = null). */
final class Textos {

    private Textos() {
    }

    /** Quita espacios extremos; un texto vacío o en blanco pasa a {@code null}. */
    static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.strip();
        return limpio.isEmpty() ? null : limpio;
    }

    /** Clave para comparar sin distinguir mayúsculas (coherente con la collation de la BD). */
    static String clave(String texto) {
        return texto.toLowerCase(Locale.ROOT);
    }

    static String requerido(String texto, String campo, int maximo) {
        if (texto == null) {
            throw new ReglaNegocioException("El campo " + campo + " es obligatorio");
        }
        return maximo(texto, campo, maximo);
    }

    static String maximo(String texto, String campo, int maximo) {
        if (texto != null && texto.length() > maximo) {
            throw new ReglaNegocioException("El campo " + campo + " no puede exceder " + maximo + " caracteres");
        }
        return texto;
    }
}
