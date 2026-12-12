package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.theme.lumo.LumoUtility;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.security.SecurityUtils;
import edu.pucmm.eict.gec.service.ConsultaPrestamoService;
import edu.pucmm.eict.gec.service.dto.DashboardDto;
import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;

import jakarta.annotation.security.PermitAll;

/** R-41: cuatro conteos y los 5 préstamos vencidos con más atraso. */
@Route(value = "", layout = MainLayout.class)
@PageTitle("Dashboard | Gestión de Equipos Controlados")
@PermitAll
public class DashboardView extends VerticalLayout {

    public DashboardView(ConsultaPrestamoService consultas) {
        setPadding(true);
        DashboardDto datos = consultas.dashboard();

        FlexLayout tarjetas = new FlexLayout(
                tarjeta("dash-equipos", "Equipos habilitados", datos.equiposHabilitados(), null),
                tarjeta("dash-disponibles", "Unidades disponibles", datos.unidadesDisponibles(), "success"),
                tarjeta("dash-activos", "Préstamos activos", datos.prestamosActivos(), null),
                tarjeta("dash-vencidos", "Préstamos vencidos", datos.prestamosVencidos(),
                        datos.prestamosVencidos() > 0 ? "error" : null));
        tarjetas.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        tarjetas.addClassNames(LumoUtility.Gap.MEDIUM);
        tarjetas.setWidthFull();

        boolean puedeVer = SecurityUtils.tieneRol(Rol.GESTIONAR_PRESTAMO);
        Grid<PrestamoResumenDto> grid = new Grid<>();
        grid.setId("dash-grid-vencidos");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
        if (puedeVer) {
            grid.addComponentColumn(p -> {
                RouterLink enlace = new RouterLink("No. " + p.id(), RecibirPrestamoView.class,
                        new RouteParameters("id", String.valueOf(p.id())));
                enlace.setId("dash-ver-" + p.id());
                return enlace;
            }).setHeader("Préstamo").setAutoWidth(true);
        } else {
            grid.addColumn(p -> "No. " + p.id()).setHeader("Préstamo").setAutoWidth(true);
        }
        grid.addColumn(PrestamoResumenDto::estudiante).setHeader("Estudiante").setFlexGrow(2).setAutoWidth(true);
        grid.addColumn(PrestamoResumenDto::matricula).setHeader("Matrícula").setAutoWidth(true);
        grid.addColumn(p -> Fechas.formatear(p.fechaLimite())).setHeader("Fecha límite").setAutoWidth(true);
        grid.addComponentColumn(p -> {
            Span s = new Span(Etiquetas.vencido(p.diasAtraso()));
            Insignia.tema(s, "badge error");
            return s;
        }).setHeader("Atraso").setAutoWidth(true);
        grid.addColumn(p -> Etiquetas.unidades(p.pendientes())).setHeader("Pendientes").setAutoWidth(true);
        grid.setItems(datos.topVencidos());
        grid.setEmptyStateText("No hay préstamos vencidos");
        grid.setAllRowsVisible(true);

        H3 subtitulo = new H3("Préstamos vencidos (los " + ConsultaPrestamoService.TOP_VENCIDOS + " con más atraso)");
        add(new H2("Dashboard"), tarjetas, subtitulo, grid);
    }

    private static Component tarjeta(String id, String titulo, long valor, String color) {
        Span numero = new Span(String.valueOf(valor));
        numero.setId(id);
        numero.addClassNames(LumoUtility.FontSize.XXXLARGE, LumoUtility.FontWeight.BOLD);
        if (color != null) {
            numero.addClassNames("error".equals(color) ? LumoUtility.TextColor.ERROR : LumoUtility.TextColor.SUCCESS);
        }
        Span etiqueta = new Span(titulo);
        etiqueta.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.FontSize.SMALL);
        Div tarjeta = new Div(etiqueta, numero);
        tarjeta.addClassNames(LumoUtility.Display.FLEX, LumoUtility.FlexDirection.COLUMN, LumoUtility.Padding.LARGE,
                LumoUtility.Border.ALL, LumoUtility.BorderColor.CONTRAST_10, LumoUtility.BorderRadius.LARGE,
                LumoUtility.Background.BASE, LumoUtility.BoxShadow.SMALL);
        tarjeta.setMinWidth("12rem");
        tarjeta.getStyle().set("flex", "1 1 12rem");
        return tarjeta;
    }
}
