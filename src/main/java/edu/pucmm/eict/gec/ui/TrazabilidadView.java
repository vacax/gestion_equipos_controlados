package edu.pucmm.eict.gec.ui;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.theme.lumo.LumoUtility;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.report.ReporteService;
import edu.pucmm.eict.gec.security.SecurityUtils;
import edu.pucmm.eict.gec.service.TrazabilidadService;
import edu.pucmm.eict.gec.service.dto.EventoTrazabilidadDto;
import edu.pucmm.eict.gec.service.dto.TrazabilidadDto;

import jakarta.annotation.security.RolesAllowed;

/** Trazabilidad completa de una unidad por su serial (R-46) y ficha PDF (R-65). */
@Route(value = "trazabilidad", layout = MainLayout.class)
@RouteAlias(value = "trazabilidad/:serial", layout = MainLayout.class)
@PageTitle("Trazabilidad | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_EQUIPO", "GESTIONAR_PRESTAMO", "GESTIONAR_MOVIMIENTO"})
public class TrazabilidadView extends VerticalLayout implements BeforeEnterObserver {

    private final transient TrazabilidadService trazabilidad;
    private final transient ReporteService reportes;

    private final TextField serial = new TextField("Serial de la unidad");
    private final Div info = new Div();
    private final Span estado = new Span();
    private final Grid<EventoTrazabilidadDto> grid = new Grid<>();
    private java.util.List<EventoTrazabilidadDto> eventos = java.util.List.of();
    private final VerticalLayout detalle = new VerticalLayout();
    private final HorizontalLayout barraResultado = new HorizontalLayout();
    private Anchor imprimir;

    public TrazabilidadView(TrazabilidadService trazabilidad, ReporteService reportes) {
        this.trazabilidad = trazabilidad;
        this.reportes = reportes;

        serial.setId("traza-serial");
        serial.setPlaceholder("Escriba o escanee el serial y pulse Enter");
        serial.setClearButtonVisible(true);
        serial.setWidth("26rem");
        serial.addKeyPressListener(Key.ENTER, e -> buscar());
        Button buscar = new Button("Buscar", VaadinIcon.SEARCH.create(), e -> buscar());
        buscar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        buscar.setId("traza-buscar");
        HorizontalLayout busqueda = new HorizontalLayout(serial, buscar);
        busqueda.setAlignItems(FlexComponent.Alignment.BASELINE);
        busqueda.setWrap(true);

        info.setId("traza-info");
        info.getStyle().set("display", "grid").set("grid-template-columns", "repeat(auto-fit, minmax(14rem, 1fr))");
        info.addClassNames(LumoUtility.Gap.Column.LARGE, LumoUtility.Gap.Row.SMALL, LumoUtility.Padding.MEDIUM,
                LumoUtility.Border.ALL, LumoUtility.BorderRadius.MEDIUM);
        info.getStyle().set("border-color", "var(--lumo-contrast-20pct)");
        info.getStyle().set("box-sizing", "border-box");
        info.setWidthFull();
        estado.setId("traza-estado");

        configurarGrid();
        H3 titulo = new H3("Línea de tiempo");
        barraResultado.setAlignItems(FlexComponent.Alignment.CENTER);
        barraResultado.setWidthFull();
        barraResultado.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        detalle.setPadding(false);
        detalle.add(info, barraResultado, grid);
        detalle.setVisible(false);
        barraResultado.add(titulo);

        add(new H2("Trazabilidad de una unidad"), busqueda, detalle);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        event.getRouteParameters().get("serial").ifPresent(valor -> {
            serial.setValue(valor);
            buscar();
        });
    }

    private void configurarGrid() {
        grid.setId("traza-eventos");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_WRAP_CELL_CONTENT);
        grid.addColumn(e -> Fechas.formatear(e.fecha())).setHeader("Fecha").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(e -> {
            Span s = new Span(e.tipo().etiqueta());
            Insignia.tema(s, switch (e.tipo()) {
                case ENTRADA -> "badge success";
                case PRESTAMO -> "badge";
                case DEVOLUCION -> e.resultado() == null || e.resultado() == edu.pucmm.eict.gec.domain.ResultadoDevolucion.BUENO
                        ? "badge contrast" : "badge warning";
                case SALIDA -> "badge error";
            });
            return s;
        }).setHeader("Evento").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(EventoTrazabilidadDto::detalle).setHeader("Detalle").setFlexGrow(4);
        grid.addColumn(EventoTrazabilidadDto::usuario).setHeader("Usuario").setAutoWidth(true);
        grid.addComponentColumn(this::enlaces).setHeader("Enlaces").setAutoWidth(true).setFlexGrow(0);
        grid.setAllRowsVisible(true);
        grid.setEmptyStateText("Sin eventos");
    }

    /** Enlace al préstamo y a la constancia (cuando aplican y el rol lo permite). Ids por posición en la lista. */
    private HorizontalLayout enlaces(EventoTrazabilidadDto e) {
        HorizontalLayout fila = new HorizontalLayout();
        fila.setSpacing(true);
        int indice = eventos.indexOf(e);
        if (e.prestamoId() != null && SecurityUtils.tieneRol(Rol.GESTIONAR_PRESTAMO)) {
            RouterLink enlace = new RouterLink("Préstamo No. " + e.prestamoId(), RecibirPrestamoView.class,
                    new RouteParameters("id", String.valueOf(e.prestamoId())));
            enlace.setId("traza-prestamo-" + indice);
            fila.add(enlace);
        }
        boolean constancia = e.movimientoId() != null
                && (e.tipo() == EventoTrazabilidadDto.Tipo.ENTRADA || e.tipo() == EventoTrazabilidadDto.Tipo.SALIDA);
        if (constancia && SecurityUtils.tieneRol(Rol.GESTIONAR_MOVIMIENTO)) {
            Long movimientoId = e.movimientoId();
            Anchor enlace = new Anchor(Descargas.pdf("constancia-" + movimientoId + ".pdf",
                    () -> reportes.constanciaMovimiento(movimientoId)), "Constancia No. " + movimientoId);
            enlace.setTarget("_blank");
            enlace.setId("traza-constancia-" + indice);
            fila.add(enlace);
        }
        return fila;
    }

    private void buscar() {
        String texto = serial.getValue();
        TrazabilidadDto[] encontrada = new TrazabilidadDto[1];
        boolean ok = Notificaciones.ejecutar(() -> encontrada[0] = trazabilidad.porSerial(texto));
        if (!ok) {
            detalle.setVisible(false);
            serial.focus();
            return;
        }
        mostrar(encontrada[0]);
    }

    private void mostrar(TrazabilidadDto t) {
        info.removeAll();
        info.add(dato("Serial", t.serial()), dato("Equipo", t.equipo()), dato("Categoría", t.categoria()),
                dato("Estado de la unidad", Etiquetas.estadoEquipo(t.estado())),
                dato("Origen del serial", t.generado() ? "Generado por el sistema" : "Fabricante"),
                dato("Situación actual", t.situacion(), estado));
        estado.setText(t.situacion());
        Insignia.tema(estado, t.prestado() ? "badge warning" : t.habilitado() ? "badge success" : "badge error");
        eventos = t.eventos();
        grid.setItems(eventos);
        if (imprimir != null) {
            barraResultado.remove(imprimir);
        }
        imprimir = Descargas.enlaceBoton("traza-imprimir", "Imprimir ficha", VaadinIcon.PRINT,
                "trazabilidad-" + t.serial() + ".pdf", () -> reportes.fichaTrazabilidad(t.unidadId()));
        barraResultado.add(imprimir);
        detalle.setVisible(true);
    }

    private static Div dato(String etiqueta, String valor) {
        return dato(etiqueta, valor, null);
    }

    private static Div dato(String etiqueta, String valor, Span componente) {
        Span e = new Span(etiqueta);
        e.addClassNames(LumoUtility.FontSize.XSMALL, LumoUtility.TextColor.SECONDARY);
        Div d = new Div(e);
        d.getStyle().set("display", "flex").set("flex-direction", "column");
        d.add(componente == null ? new Span(valor) : componente);
        return d;
    }

    /** Ruta de la vista para un serial (codificado para la URL). */
    public static String ruta(String serial) {
        return "trazabilidad/" + URLEncoder.encode(serial, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /** Navega a la trazabilidad del serial. */
    public static void abrir(String serial) {
        UI.getCurrent().navigate(ruta(serial));
    }
}
