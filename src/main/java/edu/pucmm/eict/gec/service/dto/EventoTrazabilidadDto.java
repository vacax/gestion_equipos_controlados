package edu.pucmm.eict.gec.service.dto;

import java.time.LocalDateTime;

import edu.pucmm.eict.gec.domain.ResultadoDevolucion;

/**
 * Un hecho en la vida de una unidad (R-46). {@code prestamoId} enlaza al préstamo (PRESTAMO, DEVOLUCION y la
 * SALIDA automática por daño o pérdida); {@code movimientoId} enlaza a la constancia (ENTRADA, SALIDA y la
 * DEVOLUCION dañada o perdida, que apunta a su salida). Son null cuando no aplican.
 */
public record EventoTrazabilidadDto(
        Tipo tipo,
        LocalDateTime fecha,
        String detalle,
        String usuario,
        Long prestamoId,
        Long movimientoId,
        ResultadoDevolucion resultado) {

    
    public enum Tipo {
        ENTRADA("Entrada"), PRESTAMO("Préstamo"), DEVOLUCION("Devolución"), SALIDA("Salida");

        private final String etiqueta;

        Tipo(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String etiqueta() {
            return etiqueta;
        }
    }
}
