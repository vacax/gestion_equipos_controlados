package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.html.Span;

/** Insignias de Lumo ({@code theme="badge error"}, etc.). */
public final class Insignia {

    private Insignia() {
    }

    /** Asigna el tema completo (p. ej. "badge success") como un único atributo. */
    public static void tema(Span span, String tema) {
        span.getElement().setAttribute("theme", tema);
    }
}
