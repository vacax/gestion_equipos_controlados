package edu.pucmm.eict.gec.ui;

import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;

import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.TipoMovimiento;

/** Textos legibles en español para los enums y otros valores mostrados en la interfaz. */
public final class Etiquetas {

    private Etiquetas() {
    }

    public static String estadoEquipo(EstadoEquipo estado) {
        if (estado == null) {
            return "";
        }
        return switch (estado) {
            case BUENO -> "Bueno";
            case DANADO -> "Dañado";
            case PERDIDO -> "Perdido";
        };
    }

    public static String resultado(ResultadoDevolucion resultado) {
        if (resultado == null) {
            return "";
        }
        return switch (resultado) {
            case BUENO -> "Bueno";
            case DANADO -> "Dañado";
            case PERDIDO -> "Perdido";
        };
    }

    public static String estadoPrestamo(EstadoPrestamo estado) {
        if (estado == null) {
            return "Todos";
        }
        return switch (estado) {
            case PRESTADO -> "Prestado";
            case DEVUELTO -> "Devuelto";
        };
    }

    public static String tipoMovimiento(TipoMovimiento tipo) {
        if (tipo == null) {
            return "";
        }
        return switch (tipo) {
            case ENTRADA -> "Entrada";
            case SALIDA -> "Salida";
        };
    }

    public static String rol(Rol rol) {
        return switch (rol) {
            case ADMIN -> "Administrador";
            case GESTIONAR_EQUIPO -> "Gestionar equipos";
            case GESTIONAR_CATEGORIA_EQUIPO -> "Gestionar categorías";
            case GESTIONAR_MOVIMIENTO -> "Gestionar movimientos";
            case GESTIONAR_USUARIO -> "Gestionar usuarios";
            case GESTIONAR_PRESTAMO -> "Gestionar préstamos";
        };
    }

    /** Roles en el orden de declaración, separados por coma. */
    public static String roles(Set<Rol> roles) {
        return roles.stream().sorted(Comparator.comparingInt(Rol::ordinal)).map(Etiquetas::rol)
                .collect(Collectors.joining(", "));
    }

    public static String siNo(boolean valor) {
        return valor ? "Sí" : "No";
    }

    public static String habilitado(boolean valor) {
        return valor ? "Habilitado" : "Deshabilitado";
    }

    /** "Vencido (1 día)" / "Vencido (N días)". */
    public static String vencido(long diasAtraso) {
        return "Vencido (" + diasAtraso + (diasAtraso == 1 ? " día)" : " días)");
    }

    /** "1 unidad" / "N unidades". */
    public static String unidades(long n) {
        return n + (n == 1 ? " unidad" : " unidades");
    }
}
