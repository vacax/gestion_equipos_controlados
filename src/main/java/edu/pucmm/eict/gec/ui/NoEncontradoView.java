package edu.pucmm.eict.gec.ui;

import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletResponse;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.ErrorParameter;
import com.vaadin.flow.router.HasErrorParameter;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.ParentLayout;
import com.vaadin.flow.theme.lumo.LumoUtility;

/** Página 404 en español, dentro del layout principal (solo se alcanza con sesión iniciada). */
@ParentLayout(MainLayout.class)
@PageTitle("Página no encontrada | Gestión de Equipos Controlados")
@PermitAll
public class NoEncontradoView extends VerticalLayout implements HasErrorParameter<NotFoundException> {

    public NoEncontradoView() {
        setId("no-encontrado");
        Button inicio = new Button("Ir al Dashboard", e -> UI.getCurrent().navigate(""));
        inicio.setId("no-encontrado-inicio");
        inicio.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addClassNames(LumoUtility.Padding.LARGE);
        add(new H2("Página no encontrada"), new Paragraph("La dirección que escribió no existe."), inicio);
    }

    @Override
    public int setErrorParameter(BeforeEnterEvent event, ErrorParameter<NotFoundException> parameter) {
        return HttpServletResponse.SC_NOT_FOUND;
    }
}
