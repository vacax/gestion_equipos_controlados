package edu.pucmm.eict.gec.ui;

import jakarta.servlet.http.HttpServletResponse;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.AccessDeniedException;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.HasErrorParameter;
import com.vaadin.flow.router.ErrorParameter;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.ParentLayout;
import com.vaadin.flow.theme.lumo.LumoUtility;

/** Página amigable cuando el usuario autenticado escribe la URL de una vista que su rol no permite. */
@ParentLayout(MainLayout.class)
@PageTitle("Acceso denegado | Gestión de Equipos Controlados")
public class AccesoDenegadoView extends VerticalLayout implements HasErrorParameter<AccessDeniedException> {

    public AccesoDenegadoView() {
        setId("acceso-denegado");
        H2 titulo = new H2("Acceso denegado");
        titulo.setId("acceso-denegado-titulo");
        Paragraph texto = new Paragraph("No tiene permiso para ver esta página. "
                + "Si cree que es un error, solicite el acceso a un administrador.");
        Button inicio = new Button("Ir al Dashboard", e -> UI.getCurrent().navigate(""));
        inicio.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        inicio.setId("acceso-denegado-inicio");
        addClassNames(LumoUtility.Padding.LARGE);
        add(titulo, texto, inicio);
    }

    @Override
    public int setErrorParameter(BeforeEnterEvent event, ErrorParameter<AccessDeniedException> parameter) {
        return HttpServletResponse.SC_FORBIDDEN;
    }
}
