package edu.pucmm.eict.gec.ui;


import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.service.ConsultaPrestamoService;
import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;

import jakarta.annotation.security.RolesAllowed;

/** R-43: todos los préstamos, con filtro por texto y estado, paginado en el servidor. */
@Route(value = "prestamos/historial", layout = MainLayout.class)
@PageTitle("Historial de préstamos | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
public class HistorialView extends VerticalLayout {

    private final transient ConsultaPrestamoService consultas;
    private final Grid<PrestamoResumenDto> grid = new Grid<>();
    private final TextField filtro = new TextField();
    private final Select<EstadoPrestamo> estado = new Select<>();

    public HistorialView(ConsultaPrestamoService consultas) {
        this.consultas = consultas;
        setSizeFull();

        filtro.setId("historial-filtro");
        filtro.setPlaceholder("Buscar por estudiante o matrícula");
        filtro.setAriaLabel("Buscar en el historial");
        filtro.setPrefixComponent(VaadinIcon.SEARCH.create());
        filtro.setClearButtonVisible(true);
        filtro.setValueChangeMode(ValueChangeMode.LAZY);
        filtro.setWidth("24rem");
        filtro.addValueChangeListener(e -> grid.getDataProvider().refreshAll());

        estado.setId("historial-estado");
        estado.setLabel("Estado");
        estado.setEmptySelectionAllowed(true);
        estado.setEmptySelectionCaption("Todos");
        estado.setItems(EstadoPrestamo.values());
        estado.setItemLabelGenerator(Etiquetas::estadoPrestamo);
        estado.addValueChangeListener(e -> grid.getDataProvider().refreshAll());

        HorizontalLayout filtros = new HorizontalLayout(filtro, estado);
        filtros.setAlignItems(FlexComponent.Alignment.END);
        filtros.setWrap(true);

        configurarGrid();
        add(new H2("Historial de préstamos"), filtros, grid);
    }

    private void configurarGrid() {
        grid.setId("historial-grid");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
        grid.addColumn(PrestamoResumenDto::id).setHeader("No.").setSortProperty("id").setAutoWidth(true);
        grid.addColumn(PrestamoResumenDto::estudiante).setHeader("Estudiante").setSortProperty("nombreEstudiante")
                .setFlexGrow(2).setAutoWidth(true);
        grid.addColumn(PrestamoResumenDto::matricula).setHeader("Matrícula").setSortProperty("matriculaEstudiante")
                .setAutoWidth(true);
        grid.addColumn(p -> Fechas.formatear(p.fechaSolicitud())).setHeader("Solicitud")
                .setSortProperty("fechaSolicitud").setAutoWidth(true);
        grid.addColumn(p -> Fechas.formatear(p.fechaLimite())).setHeader("Fecha límite")
                .setSortProperty("fechaLimite").setAutoWidth(true);
        grid.addComponentColumn(p -> {
            Span s = new Span(Etiquetas.estadoPrestamo(p.estado()));
            Insignia.tema(s, p.estado() == EstadoPrestamo.DEVUELTO ? "badge success"
                    : (p.vencido() ? "badge error" : "badge"));
            return s;
        }).setHeader("Estado").setSortProperty("estado").setAutoWidth(true);
        grid.addColumn(p -> p.pendientes() + " de " + p.totalUnidades()).setHeader("Pendientes").setAutoWidth(true);
        grid.addComponentColumn(p -> {
            Button ver = new Button("Ver", VaadinIcon.EYE.create(), e -> UI.getCurrent().navigate("prestamos/" + p.id()));
            ver.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
            ver.setId("historial-ver-" + p.id());
            return ver;
        }).setHeader("Acciones").setFlexGrow(0).setWidth("8rem");
        grid.setEmptyStateText("No hay préstamos que coincidan");
        grid.setHeight("65vh");
        grid.setMinHeight("20rem");
        grid.setPageSize(25);

        grid.setItemsPageable(
                pageable -> consultas.historial(filtro.getValue(), estado.getValue(), pageable).getContent(),
                pageable -> consultas.historial(filtro.getValue(), estado.getValue(), pageable).getTotalElements());
    }
}
