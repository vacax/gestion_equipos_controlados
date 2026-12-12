package edu.pucmm.eict.gec.repository;

/**
 * Fila del listado de equipos con sus cantidades derivadas (una sola consulta agregada).
 *
 * @param total      unidades habilitadas
 * @param disponible unidades habilitadas, en estado BUENO y no prestadas
 * @param prestado   unidades prestadas
 */
public record EquipoResumen(
        Long id,
        String nombre,
        Long categoriaId,
        String categoriaNombre,
        boolean requiereSerial,
        boolean habilitado,
        long total,
        long disponible,
        long prestado) {
}
