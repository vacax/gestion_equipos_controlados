package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;

import org.springframework.stereotype.Component;

/** Toda sesión de interfaz arranca con la configuración regional es-DO. */
@Component
public class ConfiguracionUi implements VaadinServiceInitListener {

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.getSource().addUIInitListener(ui -> ui.getUI().setLocale(Fechas.LOCALE));
    }
}
