package edu.pucmm.eict.gec.ui;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import edu.pucmm.eict.gec.service.CrearPrestamoCmd;
import edu.pucmm.eict.gec.service.ReglaNegocioException;
import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.service.dto.BusquedaSerialDto;
import edu.pucmm.eict.gec.service.dto.UnidadDto;

/**
 * Líneas acumuladas en la pantalla de nuevo préstamo. Valida lo obvio (cantidad &gt; 0, serial no repetido,
 * unidad disponible, no exceder lo disponible); las reglas definitivas las aplica {@code crearPrestamo}.
 */
public class LineasPrestamo {

    public enum Tipo {
        SERIAL("Serial"), CANTIDAD("Cantidad");

        private final String etiqueta;

        Tipo(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String etiqueta() {
            return etiqueta;
        }
    }

    /** Una línea: por serial (serial, equipo) o por cantidad (equipoId, cantidad). */
    public record Linea(Tipo tipo, Long equipoId, String equipo, String serial, int cantidad) {

        /** "SN123" o "3". */
        public String detalle() {
            return tipo == Tipo.SERIAL ? serial : String.valueOf(cantidad);
        }

        /** Unidades que toma la línea. */
        public int unidades() {
            return tipo == Tipo.SERIAL ? 1 : cantidad;
        }
    }

    private final List<Linea> lineas = new ArrayList<>();

    public List<Linea> lineas() {
        return List.copyOf(lineas);
    }

    public boolean vacio() {
        return lineas.isEmpty();
    }

    /** Agrega la línea por serial si la búsqueda dice que la unidad está disponible y no está repetida. */
    public Linea agregarSerial(BusquedaSerialDto busqueda) {
        if (busqueda == null || !busqueda.encontrado()) {
            String serial = busqueda == null ? null : busqueda.serial();
            throw new ReglaNegocioException("El serial " + (serial == null ? "" : serial + " ") + "no existe");
        }
        if (!busqueda.disponible()) {
            throw new ReglaNegocioException(motivoNoDisponible(busqueda));
        }
        String clave = busqueda.serial().toLowerCase(Locale.ROOT);
        boolean repetido = lineas.stream().anyMatch(l -> l.tipo() == Tipo.SERIAL
                && l.serial().toLowerCase(Locale.ROOT).equals(clave));
        if (repetido) {
            throw new ReglaNegocioException("El serial " + busqueda.serial() + " ya está en la lista");
        }
        Linea linea = new Linea(Tipo.SERIAL, busqueda.equipoId(), busqueda.equipo(), busqueda.serial(), 1);
        lineas.add(linea);
        return linea;
    }

    static String motivoNoDisponible(BusquedaSerialDto b) {
        if (b.prestado()) {
            String donde = b.prestamoId() == null ? "" : " en el préstamo No. " + b.prestamoId()
                    + (b.estudiante() == null ? "" : " (" + b.estudiante() + ")");
            return "El serial " + b.serial() + " ya está prestado" + donde;
        }
        if (!b.habilitado()) {
            return "El serial " + b.serial() + " está dado de baja";
        }
        if (b.estado() != null && b.estado() != edu.pucmm.eict.gec.domain.EstadoEquipo.BUENO) {
            return "El serial " + b.serial() + " no está disponible (" + Etiquetas.estadoEquipo(b.estado()).toLowerCase(Locale.ROOT)
                    + ")";
        }
        return "El serial " + b.serial() + " no está disponible";
    }

    /** Texto del selector de equipos: "Nombre (N disp.)", con "requiere serial" si hay que elegir cada unidad. */
    public static String etiquetaEquipo(EquipoResumen e, long libres) {
        return e.nombre() + " (" + libres + " disp.)" + (e.requiereSerial() ? " - requiere serial" : "");
    }

    /** true si no hay otra opción que elegir la unidad (R-24a): se pide el serial en vez de la cantidad. */
    public static boolean pideSerial(EquipoResumen e) {
        return e != null && e.requiereSerial();
    }

    /** true si ese serial ya está en la lista (para no ofrecerlo otra vez en el selector de seriales). */
    public boolean yaAgregado(String serial) {
        if (serial == null) {
            return false;
        }
        return lineas.stream().anyMatch(l -> l.tipo() == Tipo.SERIAL && l.serial().equalsIgnoreCase(serial));
    }

    /** Agrega la unidad elegida en el selector de seriales del equipo; debe estar disponible y no repetida. */
    public Linea agregarUnidad(UnidadDto unidad) {
        if (unidad == null) {
            throw new ReglaNegocioException("Debe seleccionar un serial");
        }
        if (!unidad.disponible()) {
            throw new ReglaNegocioException("El serial " + unidad.serial() + " no está disponible");
        }
        if (yaAgregado(unidad.serial())) {
            throw new ReglaNegocioException("El serial " + unidad.serial() + " ya está en la lista");
        }
        Linea linea = new Linea(Tipo.SERIAL, unidad.equipoId(), unidad.equipoNombre(), unidad.serial(), 1);
        lineas.add(linea);
        return linea;
    }

    /** Agrega una línea por cantidad de un equipo; si requiere serial (R-24a) se rechaza. */
    public Linea agregarCantidad(EquipoResumen e, Integer cantidad) {
        if (e == null) {
            throw new ReglaNegocioException("Debe seleccionar un equipo");
        }
        if (e.requiereSerial()) {
            throw new ReglaNegocioException("El equipo " + e.nombre() + " requiere indicar el serial de cada unidad");
        }
        return agregarCantidad(e.id(), e.nombre(), cantidad, e.disponible());
    }

    /** Agrega una línea por cantidad; {@code disponible} es lo que el equipo tiene libre antes de esta solicitud. */
    public Linea agregarCantidad(Long equipoId, String equipo, Integer cantidad, long disponible) {
        if (equipoId == null) {
            throw new ReglaNegocioException("Debe seleccionar un equipo");
        }
        if (cantidad == null || cantidad < 1) {
            throw new ReglaNegocioException("La cantidad debe ser mayor que cero");
        }
        long libres = disponible - tomadas(equipoId);
        if (cantidad > libres) {
            throw new ReglaNegocioException("Solo quedan " + Math.max(0, libres) + " unidad(es) disponibles de " + equipo);
        }
        Linea linea = new Linea(Tipo.CANTIDAD, equipoId, equipo, null, cantidad);
        lineas.add(linea);
        return linea;
    }

    public void quitar(int indice) {
        if (indice >= 0 && indice < lineas.size()) {
            lineas.remove(indice);
        }
    }

    public void limpiar() {
        lineas.clear();
    }

    /** Unidades del equipo ya tomadas por las líneas acumuladas (por serial o por cantidad). */
    public long tomadas(Long equipoId) {
        return lineas.stream().filter(l -> equipoId.equals(l.equipoId())).mapToLong(Linea::unidades).sum();
    }

    /** Arma el comando para {@code crearPrestamo} (la validación definitiva la hace el servicio). */
    public CrearPrestamoCmd armar(String nombre, String matricula, LocalDate fechaSolicitud, LocalDate fechaLimite,
            String observacion) {
        List<CrearPrestamoCmd.LineaPrestamo> convertidas = lineas.stream()
                .<CrearPrestamoCmd.LineaPrestamo>map(l -> l.tipo() == Tipo.SERIAL
                        ? CrearPrestamoCmd.LineaPrestamo.porSerial(l.serial())
                        : CrearPrestamoCmd.LineaPrestamo.porCantidad(l.equipoId(), l.cantidad()))
                .toList();
        return new CrearPrestamoCmd(nombre, matricula, fechaSolicitud, fechaLimite, observacion, convertidas);
    }
}
