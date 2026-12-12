package edu.pucmm.eict.gec.repository;

/** Total de unidades de un préstamo y cuántas siguen pendientes de devolución. */
public record ConteoDetalles(Long prestamoId, long total, long pendientes) {
}
