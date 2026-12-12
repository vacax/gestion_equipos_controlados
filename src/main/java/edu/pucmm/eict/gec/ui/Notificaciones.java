package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;

import edu.pucmm.eict.gec.service.ReglaNegocioException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;

/** Notificaciones uniformes: éxito (verde) y error (rojo, ~5 s, arriba al centro). */
public final class Notificaciones {

    public static final int DURACION_ERROR_MS = 5000;
    public static final int DURACION_EXITO_MS = 3500;

    private static final Logger log = LoggerFactory.getLogger(Notificaciones.class);

    private Notificaciones() {
    }

    public static void exito(String mensaje) {
        mostrar(mensaje, DURACION_EXITO_MS, NotificationVariant.LUMO_SUCCESS);
    }

    public static void error(String mensaje) {
        mostrar(mensaje, DURACION_ERROR_MS, NotificationVariant.LUMO_ERROR);
    }

    /**
     * Ejecuta una acción de usuario mostrando como error los fallos de negocio y de permisos.
     *
     * @return true si la acción terminó sin error
     */
    public static boolean ejecutar(Runnable accion) {
        try {
            accion.run();
            return true;
        } catch (ReglaNegocioException e) {
            error(e.getMessage());
        } catch (AccessDeniedException e) {
            log.warn("Acción denegada por falta de permisos: {}", e.getMessage());
            error("No tiene permiso para realizar esta acción");
        }
        return false;
    }

    private static void mostrar(String mensaje, int duracion, NotificationVariant variante) {
        Notification n = Notification.show(mensaje, duracion, Notification.Position.TOP_CENTER);
        n.addThemeVariants(variante);
    }
}
