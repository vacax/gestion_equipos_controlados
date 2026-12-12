package edu.pucmm.eict.gec.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Entrada de inventario (R-10…R-13). {@code seriales} solo se usa si el equipo requiere serial.
 * Cada serial se normaliza con trim (null pasa a ""), pero NO se descartan los vacíos: R-11 los rechaza.
 */
public record EntradaCmd(Long equipoId, int cantidad, List<String> seriales, String comentario) {

    public static final int MAX_CANTIDAD = 500;
    public static final int MAX_SERIAL = 100;
    public static final int MAX_COMENTARIO = 500;

    public EntradaCmd {
        List<String> limpios = new ArrayList<>();
        if (seriales != null) {
            for (String s : seriales) {
                limpios.add(s == null ? "" : s.strip());
            }
        }
        seriales = List.copyOf(limpios);
        comentario = Textos.normalizar(comentario);
    }

    /** Equipo que requiere serial: la cantidad es el número de seriales dados. */
    public static EntradaCmd conSeriales(Long equipoId, List<String> seriales, String comentario) {
        return new EntradaCmd(equipoId, seriales == null ? 0 : seriales.size(), seriales, comentario);
    }

    /** Equipo sin serial: el sistema los genera. */
    public static EntradaCmd sinSeriales(Long equipoId, int cantidad, String comentario) {
        return new EntradaCmd(equipoId, cantidad, List.of(), comentario);
    }

    /** Separa el texto pegado en el diálogo (un serial por línea) ignorando las líneas en blanco. */
    public static List<String> separarSeriales(String texto) {
        List<String> resultado = new ArrayList<>();
        if (texto != null) {
            for (String linea : texto.split("\\R")) {
                String s = linea.strip();
                if (!s.isEmpty()) {
                    resultado.add(s);
                }
            }
        }
        return resultado;
    }

    /** R-10: datos básicos (la existencia y habilitación del equipo las comprueba el servicio). */
    public void validar() {
        if (equipoId == null) {
            throw new ReglaNegocioException("Debe seleccionar un equipo");
        }
        if (cantidad < 1 || cantidad > MAX_CANTIDAD) {
            throw new ReglaNegocioException("La cantidad debe estar entre 1 y " + MAX_CANTIDAD);
        }
        Textos.maximo(comentario, "comentario", MAX_COMENTARIO);
    }

    /** R-11: exactamente {@code cantidad} seriales, no vacíos y sin repetir entre sí. */
    public void validarSeriales() {
        if (seriales.size() != cantidad) {
            throw new ReglaNegocioException("Debe indicar exactamente " + cantidad + " serial(es); recibió "
                    + seriales.size());
        }
        Set<String> vistos = new HashSet<>();
        for (String s : seriales) {
            if (s.isEmpty()) {
                throw new ReglaNegocioException("Los seriales no pueden estar vacíos");
            }
            Textos.maximo(s, "serial", MAX_SERIAL);
            if (!vistos.add(Textos.clave(s))) {
                throw new ReglaNegocioException("El serial " + s + " está repetido en la solicitud");
            }
        }
    }

    /** R-12: un equipo sin serial no recibe seriales del usuario. */
    public void validarSinSeriales() {
        if (!seriales.isEmpty()) {
            throw new ReglaNegocioException("Este equipo no requiere serial: el sistema los genera");
        }
    }
}
