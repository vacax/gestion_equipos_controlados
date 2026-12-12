-- Esquema inicial de Gestión de Equipos Controlados (instalación nueva).
-- MySQL 8.4, InnoDB, utf8mb4. La collation utf8mb4_0900_ai_ci hace que las
-- comparaciones y los índices únicos no distingan mayúsculas ni acentos.

CREATE TABLE categoria_equipo (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    nombre             VARCHAR(100) NOT NULL,
    habilitado         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_por         VARCHAR(100) NOT NULL,
    modificado_por     VARCHAR(100) NOT NULL,
    fecha_creacion     DATETIME     NOT NULL,
    fecha_modificacion DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_categoria_equipo_nombre UNIQUE (nombre)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE equipo (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    nombre             VARCHAR(150) NOT NULL,
    categoria_id       BIGINT       NOT NULL,
    requiere_serial    BOOLEAN      NOT NULL,
    habilitado         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_por         VARCHAR(100) NOT NULL,
    modificado_por     VARCHAR(100) NOT NULL,
    fecha_creacion     DATETIME     NOT NULL,
    fecha_modificacion DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_equipo_nombre UNIQUE (nombre),
    CONSTRAINT fk_equipo_categoria FOREIGN KEY (categoria_id) REFERENCES categoria_equipo (id),
    INDEX idx_equipo_categoria (categoria_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE equipo_serial (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    equipo_id          BIGINT       NOT NULL,
    serial             VARCHAR(100) NOT NULL,
    generado           BOOLEAN      NOT NULL DEFAULT FALSE,
    estado             VARCHAR(20)  NOT NULL DEFAULT 'BUENO',
    prestado           BOOLEAN      NOT NULL DEFAULT FALSE,
    habilitado         BOOLEAN      NOT NULL DEFAULT TRUE,
    version            BIGINT       NOT NULL DEFAULT 0,
    creado_por         VARCHAR(100) NOT NULL,
    modificado_por     VARCHAR(100) NOT NULL,
    fecha_creacion     DATETIME     NOT NULL,
    fecha_modificacion DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_equipo_serial_serial UNIQUE (serial),
    CONSTRAINT fk_equipo_serial_equipo FOREIGN KEY (equipo_id) REFERENCES equipo (id),
    INDEX idx_equipo_serial_conteo (equipo_id, habilitado, estado, prestado)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE movimiento (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    tipo               VARCHAR(20)  NOT NULL,
    equipo_id          BIGINT       NOT NULL,
    equipo_serial_id   BIGINT       NULL,
    cantidad           INT          NOT NULL,
    comentario         VARCHAR(500) NULL,
    fecha              DATETIME     NOT NULL,
    creado_por         VARCHAR(100) NOT NULL,
    modificado_por     VARCHAR(100) NOT NULL,
    fecha_creacion     DATETIME     NOT NULL,
    fecha_modificacion DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_movimiento_cantidad CHECK (cantidad > 0),
    CONSTRAINT fk_movimiento_equipo FOREIGN KEY (equipo_id) REFERENCES equipo (id),
    CONSTRAINT fk_movimiento_equipo_serial FOREIGN KEY (equipo_serial_id) REFERENCES equipo_serial (id),
    INDEX idx_movimiento_fecha (fecha),
    INDEX idx_movimiento_equipo (equipo_id),
    INDEX idx_movimiento_equipo_serial (equipo_serial_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE prestamo (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    nombre_estudiante    VARCHAR(150)  NOT NULL,
    matricula_estudiante VARCHAR(20)   NOT NULL,
    fecha_solicitud      DATE          NOT NULL,
    fecha_limite         DATE          NOT NULL,
    observacion          VARCHAR(1000) NULL,
    estado               VARCHAR(20)   NOT NULL,
    version              BIGINT        NOT NULL DEFAULT 0,
    creado_por           VARCHAR(100)  NOT NULL,
    modificado_por       VARCHAR(100)  NOT NULL,
    fecha_creacion       DATETIME      NOT NULL,
    fecha_modificacion   DATETIME      NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_prestamo_estado_limite (estado, fecha_limite),
    INDEX idx_prestamo_matricula (matricula_estudiante)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE prestamo_detalle (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    prestamo_id        BIGINT       NOT NULL,
    equipo_serial_id   BIGINT       NOT NULL,
    entregado_por      VARCHAR(100) NOT NULL,
    devuelto           BOOLEAN      NOT NULL DEFAULT FALSE,
    recibido_por       VARCHAR(100) NULL,
    fecha_devolucion   DATETIME     NULL,
    resultado          VARCHAR(20)  NULL,
    nota               VARCHAR(500) NULL,
    creado_por         VARCHAR(100) NOT NULL,
    modificado_por     VARCHAR(100) NOT NULL,
    fecha_creacion     DATETIME     NOT NULL,
    fecha_modificacion DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_prestamo_detalle_prestamo FOREIGN KEY (prestamo_id) REFERENCES prestamo (id),
    CONSTRAINT fk_prestamo_detalle_serial FOREIGN KEY (equipo_serial_id) REFERENCES equipo_serial (id),
    INDEX idx_prestamo_detalle_prestamo (prestamo_id),
    INDEX idx_prestamo_detalle_serial_devuelto (equipo_serial_id, devuelto)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE usuario (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    username           VARCHAR(50)  NOT NULL,
    nombre             VARCHAR(150) NOT NULL,
    email              VARCHAR(150) NULL,
    password           VARCHAR(100) NOT NULL,
    habilitado         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_por         VARCHAR(100) NOT NULL,
    modificado_por     VARCHAR(100) NOT NULL,
    fecha_creacion     DATETIME     NOT NULL,
    fecha_modificacion DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_usuario_username UNIQUE (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE usuario_rol (
    usuario_id BIGINT      NOT NULL,
    rol        VARCHAR(50) NOT NULL,
    PRIMARY KEY (usuario_id, rol),
    CONSTRAINT fk_usuario_rol_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
