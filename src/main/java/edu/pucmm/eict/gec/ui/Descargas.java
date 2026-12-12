package edu.pucmm.eict.gec.ui;

import java.io.ByteArrayInputStream;
import java.util.function.Supplier;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

import edu.pucmm.eict.gec.service.ReglaNegocioException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;

/** PDF servidos con {@link DownloadHandler}: en línea, en una pestaña nueva, generados al hacer clic. */
public final class Descargas {

    public static final String PDF = "application/pdf";

    private static final Logger log = LoggerFactory.getLogger(Descargas.class);

    private Descargas() {
    }

    /** Manejador que genera el PDF en cada petición y lo muestra en línea con el nombre dado. */
    public static DownloadHandler pdf(String nombreArchivo, Supplier<byte[]> generador) {
        return DownloadHandler.fromInputStream(evento -> {
            try {
                byte[] bytes = generador.get();
                return new DownloadResponse(new ByteArrayInputStream(bytes), nombreArchivo, PDF, bytes.length);
            } catch (ReglaNegocioException e) {
                return DownloadResponse.error(404, e.getMessage());
            } catch (AccessDeniedException e) {
                log.warn("Descarga denegada: {}", e.getMessage());
                return DownloadResponse.error(403, "Sin permiso");
            }
        }).inline();
    }

    /** Enlace (con aspecto de botón) que abre el PDF en una pestaña nueva. */
    public static Anchor enlaceBoton(String id, String texto, VaadinIcon icono, String nombreArchivo,
            Supplier<byte[]> generador) {
        Button boton = texto == null ? new Button(icono.create()) : new Button(texto, icono.create());
        boton.setTabIndex(-1);
        if (texto == null) {
            boton.setAriaLabel("Imprimir comprobante");
            boton.setTooltipText("Imprimir comprobante");
            boton.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ICON);
        }
        Anchor enlace = new Anchor(pdf(nombreArchivo, generador), "");
        enlace.setTarget("_blank");
        enlace.add(boton);
        enlace.setId(id);
        if (texto == null) {
            enlace.setTitle("Imprimir comprobante");
            enlace.getElement().setAttribute("aria-label", "Imprimir comprobante");
        }
        return enlace;
    }

    /** Abre el PDF en una pestaña nueva desde el servidor (enlace oculto al que se le hace clic). */
    public static void abrirEnPestana(Component dueno, String nombreArchivo, Supplier<byte[]> generador) {
        Anchor oculto = new Anchor(pdf(nombreArchivo, generador), "");
        oculto.setTarget("_blank");
        oculto.setVisible(true);
        oculto.getStyle().set("display", "none");
        UI ui = dueno.getUI().orElseGet(UI::getCurrent);
        ui.add(oculto);
        oculto.getElement().executeJs("this.click(); setTimeout(() => this.remove(), 3000)");
    }
}
