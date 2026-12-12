package edu.pucmm.eict.gec.ui;

import java.util.Locale;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.grid.dataview.GridListDataView;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import edu.pucmm.eict.gec.report.ReporteService;
import edu.pucmm.eict.gec.service.ConsultaPrestamoService;
import edu.pucmm.eict.gec.service.dto.PrestamoResumenDto;

import jakarta.annotation.security.RolesAllowed;

@Route(value = "prestamos", layout = MainLayout.class)
@PageTitle("Préstamos activos | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
public class PrestamosView extends VerticalLayout {

    private final transient ConsultaPrestamoService consultas;
    private final Grid<PrestamoResumenDto> grid = new Grid<>();
    private final TextField filtro = new TextField();
    private GridListDataView<PrestamoResumenDto> vista;

    public PrestamosView(ConsultaPrestamoService consultas, ReporteService reportes) {
        this.consultas = consultas;
        setSizeFull();

        Button nuevo = new Button("Nuevo préstamo", VaadinIcon.PLUS.create(),
                e -> UI.getCurrent().navigate(NuevoPrestamoView.class));
        nuevo.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        nuevo.setId("prestamo-nuevo");

        HorizontalLayout acciones = new HorizontalLayout(
                Descargas.enlaceBoton("imprimir-activos", "Imprimir activos", VaadinIcon.PRINT,
                        "prestamos-activos.pdf", () -> reportes.listadoPrestamos(false)),
                Descargas.enlaceBoton("imprimir-vencidos", "Imprimir vencidos", VaadinIcon.PRINT,
                        "prestamos-vencidos.pdf", () -> reportes.listadoPrestamos(true)),
                nuevo);
        acciones.setWrap(true);

        HorizontalLayout barra = new HorizontalLayout(new H2("Préstamos activos"), acciones);
        barra.setWidthFull();
        barra.setAlignItems(FlexComponent.Alignment.CENTER);
        barra.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        barra.setWrap(true);

        filtro.setId("prestamo-filtro");
        filtro.setPlaceholder("Buscar por estudiante, matrícula o número");
        filtro.setAriaLabel("Buscar préstamos");
        filtro.setPrefixComponent(VaadinIcon.SEARCH.create());
        filtro.setClearButtonVisible(true);
        filtro.setValueChangeMode(ValueChangeMode.LAZY);
        filtro.setWidth("min(26rem, 100%)");
        filtro.addValueChangeListener(e -> aplicarFiltro());

        configurarGrid(reportes);
        add(barra, filtro, grid);
        cargar();
    }

    private void configurarGrid(ReporteService reportes) {
        grid.setId("prestamo-grid");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
        grid.addColumn(PrestamoResumenDto::id).setHeader("No.").setSortable(true).setAutoWidth(true);
        grid.addColumn(PrestamoResumenDto::estudiante).setHeader("Estudiante").setSortable(true).setFlexGrow(2)
                .setAutoWidth(true);
        grid.addColumn(PrestamoResumenDto::matricula).setHeader("Matrícula").setSortable(true).setAutoWidth(true);
        grid.addColumn(p -> Fechas.formatear(p.fechaSolicitud())).setHeader("Solicitud")
                .setComparator(PrestamoResumenDto::fechaSolicitud).setSortable(true).setAutoWidth(true);
        grid.addColumn(p -> Fechas.formatear(p.fechaLimite())).setHeader("Fecha límite")
                .setComparator(PrestamoResumenDto::fechaLimite).setSortable(true).setAutoWidth(true);
        grid.addComponentColumn(p -> {
            Span s;
            if (p.vencido()) {
                s = new Span(Etiquetas.vencido(p.diasAtraso()));
                Insignia.tema(s, "badge error");
            } else {
                s = new Span("Vigente");
                Insignia.tema(s, "badge success");
            }
            return s;
        }).setHeader("Estado").setComparator(PrestamoResumenDto::diasAtraso).setSortable(true).setAutoWidth(true);
        grid.addColumn(p -> p.pendientes() + " de " + p.totalUnidades()).setHeader("Pendientes")
                .setComparator(PrestamoResumenDto::pendientes).setSortable(true).setAutoWidth(true);
        grid.addComponentColumn(p -> {
            Button recibir = new Button("Recibir", VaadinIcon.CHECK.create(),
                    e -> UI.getCurrent().navigate("prestamos/" + p.id()));
            recibir.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);
            recibir.setId("prestamo-recibir-" + p.id());
            HorizontalLayout fila = new HorizontalLayout(recibir,
                    Descargas.enlaceBoton("prestamo-imprimir-" + p.id(), null, VaadinIcon.PRINT,
                            "prestamo-" + p.id() + ".pdf", () -> reportes.comprobantePrestamo(p.id())));
            fila.setSpacing(false);
            fila.setAlignItems(FlexComponent.Alignment.CENTER);
            return fila;
        }).setHeader("Acciones").setFlexGrow(0).setWidth("12rem");
        grid.setEmptyStateText("No hay préstamos activos");
        grid.setHeight("65vh");
        grid.setMinHeight("20rem");
    }

    private void cargar() {
        Notificaciones.ejecutar(() -> vista = grid.setItems(consultas.listarActivos()));
        aplicarFiltro();
    }

    private void aplicarFiltro() {
        if (vista == null) {
            return;
        }
        String texto = filtro.getValue() == null ? "" : filtro.getValue().strip().toLowerCase(Locale.ROOT);
        if (texto.isEmpty()) {
            vista.removeFilters();
        } else {
            vista.setFilter(p -> p.estudiante().toLowerCase(Locale.ROOT).contains(texto)
                    || p.matricula().toLowerCase(Locale.ROOT).contains(texto)
                    || String.valueOf(p.id()).equals(texto));
        }
    }
}
