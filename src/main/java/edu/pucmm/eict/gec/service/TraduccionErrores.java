package edu.pucmm.eict.gec.service;

import jakarta.persistence.OptimisticLockException;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Convierte los fallos técnicos de concurrencia e integridad en {@link ReglaNegocioException}
 * para que la UI nunca reciba una excepción de JPA/JDBC (R-26, R-12).
 *
 * <p>Los servicios llaman a {@code flush} dentro del método transaccional a través de este
 * traductor, de modo que el conflicto salta aquí y no al confirmar la transacción.
 */
final class TraduccionErrores {

    private TraduccionErrores() {
    }

    /**
     * @param flush              el {@code flush} (o {@code saveAndFlush}) a ejecutar
     * @param mensajeConflicto   mensaje si otra transacción modificó/bloqueó los mismos datos
     * @param mensajeIntegridad  mensaje si se viola un índice único u otra restricción
     */
    static void volcar(Runnable flush, String mensajeConflicto, String mensajeIntegridad) {
        try {
            flush.run();
        } catch (ConcurrencyFailureException | OptimisticLockException e) {
            // ObjectOptimisticLockingFailureException, deadlock y timeouts de bloqueo caen aquí.
            throw new ReglaNegocioException(mensajeConflicto, e);
        } catch (DataIntegrityViolationException e) {
            throw new ReglaNegocioException(mensajeIntegridad, e);
        }
    }
}
