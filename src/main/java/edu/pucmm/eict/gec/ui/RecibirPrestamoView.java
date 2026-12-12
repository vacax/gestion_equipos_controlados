package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.theme.lumo.LumoUtility;

import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.ResultadoDevolucion;
import edu.pucmm.eict.gec.report.ReporteService;
import edu.pucmm.eict.gec.service.ConsultaPrestamoService;
import edu.pucmm.eict.gec.service.PrestamoService;
import edu.pucmm.eict.gec.service.ReglaNegocioException;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.PrestamoLineaDto;

import jakarta.annotation.security.RolesAllowed;

/** Detalle de un préstamo y recepción de sus unidades (R-30 a R-35). */
@Route(value = "prestamos/:id([0-9]+)", layout = MainLayout.class)
@PageTitle("Recibir préstamo | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
public class RecibirPrestamoView extends VerticalLayout implements BeforeEnterObserver {

    private final transient ConsultaPrestamoService consultas;
    private final transient PrestamoService prestamos;
    private final transient ReporteService reportes;

    private final H2 titulo = new H2();
    private final Div info = new Div();
    private final Span estado = new Span();
    private final Grid<PrestamoLineaDto> grid = new Grid<>();
    private final Button recibirTodo = new Button("Recibir todo", VaadinIcon.CHECK_CIRCLE.create());
    private final HorizontalLayout acciones = new HorizontalLayout();
    private Grid.Column<PrestamoLineaDto> columnaAcciones;
    private Long prestamoId;

    public RecibirPrestamoView(ConsultaPrestamoService consultas, PrestamoService prestamos,
            ReporteService reportes) {
        this.consultas = consultas;
        this.prestamos = prestamos;
        this.reportes = reportes;

        info.setId("prestamo-detalle-info");
        info.addClassNames(LumoUtility.Gap.Column.LARGE, LumoUtility.Gap.Row.SMALL);
        info.getStyle().set("display", "grid").set("grid-template-columns", "repeat(auto-fit, minmax(14rem, 1fr))");
        info.setWidthFull();
        estado.setId("prestamo-estado");

        Button volver = new Button("Volver", VaadinIcon.ARROW_LEFT.create(),
                e -> UI.getCurrent().navigate(PrestamosView.class));
        volver.setId("volver");
        recibirTodo.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        recibirTodo.setId("recibir-todo");
        recibirTodo.addClickListener(e -> confirmarRecibirTodo());
        acciones.add(volver, recibirTodo);
        acciones.setWrap(true);

        configurarGrid();
        HorizontalLayout encabezado = new HorizontalLayout(titulo, estado);
        encabezado.setAlignItems(FlexComponent.Alignment.CENTER);
        add(encabezado, info, grid, acciones);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        String valor = event.getRouteParameters().get("id").orElse("");
        try {
            prestamoId = Long.valueOf(valor);
            cargar();
        } catch (ReglaNegocioException | NumberFormatException e) {
            Notificaciones.error(e instanceof ReglaNegocioException ? e.getMessage() : "El préstamo no existe");
            event.forwardTo(PrestamosView.class);
        }
    }

    private void configurarGrid() {
        grid.setId("detalle-grid");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
        grid.addColumn(PrestamoLineaDto::equipo).setHeader("Equipo").setFlexGrow(1).setAutoWidth(true);
        grid.addComponentColumn(l -> {
            Anchor enlace = new Anchor(TrazabilidadView.ruta(l.serial()), l.serial());
            enlace.setId("detalle-serial-" + l.detalleId());
            enlace.setTitle("Ver la trazabilidad de la unidad");
            return enlace;
        }).setHeader("Serial").setAutoWidth(true).setComparator(PrestamoLineaDto::serial);
        grid.addComponentColumn(l -> {
            Span s = new Span(l.devuelto() ? Etiquetas.resultado(l.resultado()) : "Pendiente");
            String tema = !l.devuelto() ? "badge contrast" : switch (l.resultado()) {
                case BUENO -> "badge success";
                case DANADO -> "badge warning";
                case PERDIDO -> "badge error";
            };
            Insignia.tema(s, tema);
            return s;
        }).setHeader("Estado").setAutoWidth(true);
        grid.addColumn(PrestamoLineaDto::recibidoPor).setHeader("Recibido por").setAutoWidth(true);
        grid.addColumn(l -> Fechas.formatear(l.fechaDevolucion())).setHeader("Recepción").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(PrestamoLineaDto::nota).setHeader("Nota").setFlexGrow(1).setWidth("5rem")
                .setTooltipGenerator(PrestamoLineaDto::nota);
        columnaAcciones = grid.addComponentColumn(this::botones).setHeader("Acciones").setFlexGrow(0).setAutoWidth(true)
                .setFrozenToEnd(true);
        grid.setAllRowsVisible(true);
        grid.setEmptyStateText("El préstamo no tiene unidades");
    }

    private HorizontalLayout botones(PrestamoLineaDto l) {
        HorizontalLayout fila = new HorizontalLayout();
        fila.setSpacing(false);
        fila.setWrap(false);
        if (l.devuelto()) {
            return fila;
        }
        Button recibir = new Button("Recibir", VaadinIcon.CHECK.create(), e -> recibir(l.detalleId(),
                ResultadoDevolucion.BUENO, null));
        recibir.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_SUCCESS);
        recibir.setId("detalle-recibir-" + l.detalleId());
        Button danado = new Button("Dañado", VaadinIcon.WARNING.create(), e -> pedirNota(l, ResultadoDevolucion.DANADO));
        danado.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_WARNING);
        danado.setId("detalle-danado-" + l.detalleId());
        Button perdido = new Button("Perdido", VaadinIcon.CLOSE_CIRCLE.create(), e -> pedirNota(l, ResultadoDevolucion.PERDIDO));
        perdido.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR);
        perdido.setId("detalle-perdido-" + l.detalleId());
        fila.add(recibir, danado, perdido);
        fila.setPadding(false);
        return fila;
    }

    private void cargar() {
        PrestamoDetalleDto d = consultas.obtenerDetalle(prestamoId);
        pintar(d);
    }

    private void pintar(PrestamoDetalleDto d) {
        titulo.setText("Préstamo No. " + d.id());
        estado.setText(d.estado().name());
        Insignia.tema(estado, d.estado() == EstadoPrestamo.PRESTADO
                ? (d.vencido() ? "badge error" : "badge") : "badge success");

        info.removeAll();
        info.add(dato("Estudiante", d.estudiante()), dato("Matrícula", d.matricula()),
                dato("Fecha de solicitud", Fechas.formatear(d.fechaSolicitud())),
                dato("Fecha límite", Fechas.formatear(d.fechaLimite())
                        + (d.vencido() ? " - " + Etiquetas.vencido(d.diasAtraso()) : "")),
                dato("Registrado por", d.registradoPor()),
                dato("Unidades pendientes", d.pendientes() + " de " + d.totalUnidades()),
                dato("Observación", d.observacion() == null || d.observacion().isBlank() ? "-" : d.observacion()));

        grid.setItems(d.lineas());
        grid.recalculateColumnWidths();
        boolean pendiente = d.estado() == EstadoPrestamo.PRESTADO && d.pendientes() > 0;
        recibirTodo.setVisible(pendiente);
        columnaAcciones.setVisible(pendiente);

        acciones.getChildren().filter(c -> "imprimir-comprobante".equals(c.getId().orElse(null))).toList()
                .forEach(acciones::remove);
        long id = d.id();
        acciones.add(Descargas.enlaceBoton("imprimir-comprobante", "Imprimir comprobante", VaadinIcon.PRINT,
                "recepcion-" + id + ".pdf", () -> reportes.comprobanteRecepcion(id)));
    }

    private static Div dato(String etiqueta, String valor) {
        Span e = new Span(etiqueta);
        e.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.FontSize.SMALL);
        Span v = new Span(valor == null ? "" : valor);
        v.addClassNames(LumoUtility.FontWeight.MEDIUM);
        Div d = new Div(e, v);
        d.addClassNames(LumoUtility.Display.FLEX, LumoUtility.FlexDirection.COLUMN);
        return d;
    }

    private void recibir(Long detalleId, ResultadoDevolucion resultado, String nota) {
        Notificaciones.ejecutar(() -> {
            PrestamoDetalleDto d = prestamos.recibirDetalle(detalleId, resultado, nota);
            Notificaciones.exito(d.estado() == EstadoPrestamo.DEVUELTO
                    ? "Unidad recibida. El préstamo quedó devuelto"
                    : "Unidad recibida (resultado: " + Etiquetas.resultado(resultado) + ")");
            pintar(d);
        });
    }

    /** Anomalía (dañado/perdido): la nota es obligatoria (R-32). */
    private void pedirNota(PrestamoLineaDto linea, ResultadoDevolucion resultado) {
        Dialog dialogo = new Dialog();
        dialogo.setHeaderTitle("Recibir como " + Etiquetas.resultado(resultado).toLowerCase() + ": "
                + linea.equipo() + " (" + linea.serial() + ")");
        dialogo.setWidth("min(32rem, 96vw)");

        TextArea nota = new TextArea("Nota (obligatoria)");
        nota.setId("anomalia-nota");
        nota.setRequiredIndicatorVisible(true);
        nota.setMaxLength(PrestamoService.MAX_NOTA);
        nota.setWidthFull();
        nota.setMinHeight("7rem");
        FormLayout form = new FormLayout(nota);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
        dialogo.add(form);

        Button confirmar = new Button("Confirmar", e -> {
            if (nota.getValue() == null || nota.getValue().isBlank()) {
                nota.setInvalid(true);
                nota.setErrorMessage("La nota es obligatoria");
                return;
            }
            dialogo.close();
            recibir(linea.detalleId(), resultado, nota.getValue());
        });
        confirmar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        confirmar.setId("anomalia-confirmar");
        Button cancelar = new Button("Cancelar", e -> dialogo.close());
        cancelar.setId("anomalia-cancelar");
        dialogo.getFooter().add(cancelar, confirmar);
        dialogo.open();
        nota.focus();
    }

    private void confirmarRecibirTodo() {
        ConfirmDialog dialogo = new ConfirmDialog();
        dialogo.setHeader("Recibir todo");
        dialogo.setText("Se recibirán como buenas todas las unidades pendientes de este préstamo. ¿Continuar?");
        dialogo.setCancelable(true);
        dialogo.setCancelText("Cancelar");
        Button confirmar = new Button("Recibir todo");
        confirmar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        confirmar.setId("recibir-todo-confirmar");
        dialogo.setConfirmButton(confirmar);
        dialogo.addConfirmListener(e -> Notificaciones.ejecutar(() -> {
            PrestamoDetalleDto d = prestamos.recibirTodo(prestamoId);
            Notificaciones.exito("Préstamo No. " + d.id() + " recibido por completo");
            pintar(d);
        }));
        dialogo.open();
    }
}
