-- Mejora 2026-12-12 (R-16): cada unidad guarda el movimiento de ENTRADA que la registró.
-- Es nullable: las unidades registradas antes de esta migración quedan en NULL
-- ("entrada anterior al registro de constancias").
ALTER TABLE equipo_serial
    ADD COLUMN movimiento_entrada_id BIGINT NULL AFTER generado,
    ADD CONSTRAINT fk_equipo_serial_movimiento_entrada FOREIGN KEY (movimiento_entrada_id) REFERENCES movimiento (id),
    ADD INDEX idx_equipo_serial_movimiento_entrada (movimiento_entrada_id);
