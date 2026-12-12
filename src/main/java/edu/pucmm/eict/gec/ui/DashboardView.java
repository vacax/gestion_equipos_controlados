package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import jakarta.annotation.security.PermitAll;

/** Provisional: la fase 5 la completa con las tarjetas y la tabla de vencidos. */
@Route(value = "", layout = MainLayout.class)
@PageTitle("Dashboard | Gestión de Equipos Controlados")
@PermitAll
public class DashboardView extends VerticalLayout {

    public DashboardView() {
        add(new H2("Dashboard"), new Paragraph("En construcción"));
    }
}
