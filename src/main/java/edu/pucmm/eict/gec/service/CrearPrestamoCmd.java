package edu.pucmm.eict.gec.service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Solicitud de préstamo (R-20…R-24). {@code fechaSolicitud} null significa "hoy".
 * Las validaciones que dependen de la fecha reciben "hoy" (el servicio lo toma del {@code Clock}).
 */
public record CrearPrestamoCmd(
        String nombreEstudiante,
        String matriculaEstudiante,
        LocalDate fechaSolicitud,
        LocalDate fechaLimite,
        String observacion,
        List<LineaPrestamo> lineas) {

    public static final int MAX_NOMBRE = 150;
    public static final int MAX_MATRICULA = 20;
    public static final int MAX_OBSERVACION = 1000;

    /** Línea por serial o por cantidad. */
    public sealed interface LineaPrestamo permits PorSerial, PorCantidad {

        static LineaPrestamo porSerial(String serial) {
            return new PorSerial(serial);
        }

        static LineaPrestamo porCantidad(Long equipoId, int cantidad) {
            return new PorCantidad(equipoId, cantidad);
        }
    }

    public record PorSerial(String serial) implements LineaPrestamo {
        public PorSerial {
            serial = Textos.normalizar(serial);
        }
    }

    public record PorCantidad(Long equipoId, int cantidad) implements LineaPrestamo {
    }

    public CrearPrestamoCmd {
        nombreEstudiante = Textos.normalizar(nombreEstudiante);
        matriculaEstudiante = Textos.normalizar(matriculaEstudiante);
        observacion = Textos.normalizar(observacion);
        lineas = lineas == null ? List.of() : lineas.stream().filter(Objects::nonNull).toList();
    }

    public LocalDate fechaSolicitudEfectiva(LocalDate hoy) {
        return fechaSolicitud == null ? hoy : fechaSolicitud;
    }

    /** Validaciones que no necesitan la BD (R-20, R-21, R-22 y la forma de cada línea). */
    public void validar(LocalDate hoy) {
        Textos.requerido(nombreEstudiante, "nombre del estudiante", MAX_NOMBRE);
        Textos.requerido(matriculaEstudiante, "matrícula", MAX_MATRICULA);
        Textos.maximo(observacion, "observación", MAX_OBSERVACION);
        if (lineas.isEmpty()) {
            throw new ReglaNegocioException("Debe agregar al menos un equipo al préstamo");
        }
        LocalDate solicitud = fechaSolicitudEfectiva(hoy);
        if (solicitud.isAfter(hoy)) {
            throw new ReglaNegocioException("La fecha de solicitud no puede ser posterior a hoy");
        }
        if (fechaLimite == null) {
            throw new ReglaNegocioException("La fecha límite es obligatoria");
        }
        if (fechaLimite.isBefore(solicitud)) {
            throw new ReglaNegocioException("La fecha límite no puede ser anterior a la fecha de solicitud");
        }
        Set<String> seriales = new HashSet<>();
        for (LineaPrestamo linea : lineas) {
            switch (linea) {
                case PorSerial s -> {
                    if (s.serial() == null) {
                        throw new ReglaNegocioException("El serial no puede estar vacío");
                    }
                    if (!seriales.add(Textos.clave(s.serial()))) {
                        throw new ReglaNegocioException("El serial " + s.serial()
                                + " está repetido en la solicitud");
                    }
                }
                case PorCantidad c -> {
                    if (c.equipoId() == null) {
                        throw new ReglaNegocioException("Debe seleccionar el equipo");
                    }
                    if (c.cantidad() < 1) {
                        throw new ReglaNegocioException("La cantidad debe ser al menos 1");
                    }
                }
            }
        }
    }
}
