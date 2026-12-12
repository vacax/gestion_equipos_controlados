package edu.pucmm.eict.gec.ui;

import java.time.Clock;
import java.time.LocalDate;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.theme.lumo.LumoUtility;

import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.report.ReporteService;
import edu.pucmm.eict.gec.service.ConsultaPrestamoService;
import edu.pucmm.eict.gec.service.CrearPrestamoCmd;
import edu.pucmm.eict.gec.service.EquipoService;
import edu.pucmm.eict.gec.service.PrestamoService;
import edu.pucmm.eict.gec.service.dto.PrestamoDetalleDto;
import edu.pucmm.eict.gec.service.dto.UnidadDto;

import jakarta.annotation.security.RolesAllowed;

@Route(value = "prestamos/nuevo", layout = MainLayout.class)
@PageTitle("Nuevo préstamo | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_PRESTAMO"})
public class NuevoPrestamoView extends VerticalLayout {

    private static final int DIAS_LIMITE_POR_DEFECTO = 7;

    private final transient PrestamoService prestamos;
    private final transient ConsultaPrestamoService consultas;
    private final transient EquipoService equipos;
    private final transient ReporteService reportes;
    private final transient LineasPrestamo lineas = new LineasPrestamo();

    private final Binder<PrestamoFormulario> binder = new Binder<>();
    private final Grid<LineasPrestamo.Linea> grid = new Grid<>();
    private final ComboBox<EquipoResumen> equipo = new ComboBox<>("Equipo");
    private final TextField serial = new TextField("Serial");
    private final IntegerField cantidad = new IntegerField("Cantidad");
    private final ComboBox<UnidadDto> unidad = new ComboBox<>("Serial disponible");
    private final Button agregarCantidad = new Button("Agregar cantidad", VaadinIcon.PLUS.create());
    private final Button agregarUnidad = new Button("Agregar unidad", VaadinIcon.PLUS.create());

    public NuevoPrestamoView(PrestamoService prestamos, ConsultaPrestamoService consultas, EquipoService equipos,
            ReporteService reportes, Clock reloj) {
        this.prestamos = prestamos;
        this.consultas = consultas;
        this.equipos = equipos;
        this.reportes = reportes;
        LocalDate hoy = LocalDate.now(reloj);

        add(new H2("Nuevo préstamo"), crearDatos(hoy), new H3("Equipos a prestar"), crearLineas(), crearBotones());
        refrescarGrid();
    }

    private FormLayout crearDatos(LocalDate hoy) {
        TextField nombre = new TextField("Nombre del estudiante");
        nombre.setId("prestamo-nombre");
        nombre.setMaxLength(CrearPrestamoCmd.MAX_NOMBRE);
        nombre.setRequiredIndicatorVisible(true);
        TextField matricula = new TextField("Matrícula");
        matricula.setId("prestamo-matricula");
        matricula.setMaxLength(CrearPrestamoCmd.MAX_MATRICULA);
        matricula.setRequiredIndicatorVisible(true);
        DatePicker solicitud = Fechas.selector("Fecha de solicitud");
        solicitud.setId("prestamo-fecha-solicitud");
        solicitud.setMax(hoy);
        solicitud.setRequiredIndicatorVisible(true);
        DatePicker limite = Fechas.selector("Fecha límite");
        limite.setId("prestamo-fecha-limite");
        limite.setRequiredIndicatorVisible(true);
        TextArea observacion = new TextArea("Observación");
        observacion.setId("prestamo-observacion");
        observacion.setMaxLength(CrearPrestamoCmd.MAX_OBSERVACION);
        observacion.setMinHeight("5rem");

        binder.forField(nombre).asRequired("El nombre es obligatorio")
                .bind(PrestamoFormulario::getNombre, PrestamoFormulario::setNombre);
        binder.forField(matricula).asRequired("La matrícula es obligatoria")
                .bind(PrestamoFormulario::getMatricula, PrestamoFormulario::setMatricula);
        binder.forField(solicitud).asRequired("La fecha de solicitud es obligatoria")
                .withValidator(f -> !f.isAfter(hoy), "La fecha de solicitud no puede ser posterior a hoy")
                .bind(PrestamoFormulario::getFechaSolicitud, PrestamoFormulario::setFechaSolicitud);
        binder.forField(limite).asRequired("La fecha límite es obligatoria")
                .withValidator(f -> solicitud.getValue() == null || !f.isBefore(solicitud.getValue()),
                        "La fecha límite no puede ser anterior a la fecha de solicitud")
                .bind(PrestamoFormulario::getFechaLimite, PrestamoFormulario::setFechaLimite);
        binder.forField(observacion).bind(PrestamoFormulario::getObservacion, PrestamoFormulario::setObservacion);

        PrestamoFormulario bean = new PrestamoFormulario();
        bean.setFechaSolicitud(hoy);
        bean.setFechaLimite(hoy.plusDays(DIAS_LIMITE_POR_DEFECTO));
        binder.setBean(bean);
        // La fecha límite depende de la de solicitud: se revalida al cambiar esta.
        solicitud.addValueChangeListener(e -> binder.validate());

        FormLayout form = new FormLayout(nombre, matricula, solicitud, limite, observacion);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1), new FormLayout.ResponsiveStep("32rem", 2));
        form.setColspan(observacion, 2);
        return form;
    }

    private VerticalLayout crearLineas() {
        serial.setId("linea-serial");
        serial.setPlaceholder("Escanee o escriba y pulse Enter");
        serial.setClearButtonVisible(true);
        serial.addKeyPressListener(com.vaadin.flow.component.Key.ENTER, e -> agregarPorSerial());
        Button agregarSerial = new Button("Agregar serial", VaadinIcon.PLUS.create(), e -> agregarPorSerial());
        agregarSerial.setId("linea-serial-agregar");

        equipo.setId("linea-equipo");
        equipo.setPlaceholder("Equipo con unidades disponibles");
        equipo.setItemLabelGenerator(e -> LineasPrestamo.etiquetaEquipo(e, libres(e)));
        recargarEquipos();
        equipo.addValueChangeListener(e -> alternarModo(e.getValue()));

        cantidad.setId("linea-cantidad");
        cantidad.setMin(1);
        cantidad.setStepButtonsVisible(true);
        cantidad.setValue(1);
        cantidad.setWidth("9rem");
        agregarCantidad.addClickListener(e -> agregarPorCantidad());
        agregarCantidad.setId("linea-cantidad-agregar");

        // Equipos con serial (R-24a): se elige la unidad exacta entre los seriales disponibles de ese equipo.
        unidad.setId("linea-unidad");
        unidad.setPlaceholder("Escriba parte del serial");
        unidad.setItemLabelGenerator(UnidadDto::serial);
        unidad.setWidth("16rem");
        unidad.setItems(query -> {
            EquipoResumen elegido = equipo.getValue();
            if (elegido == null) {
                return java.util.stream.Stream.<UnidadDto>empty();
            }
            int yaAgregados = (int) lineas.tomadas(elegido.id());
            return consultas.serialesDisponibles(elegido.id(), query.getFilter().orElse(""),
                            query.getOffset() + query.getLimit() + yaAgregados).stream()
                    .filter(u -> !lineas.yaAgregado(u.serial()))
                    .skip(query.getOffset()).limit(query.getLimit());
        });
        agregarUnidad.addClickListener(e -> agregarPorUnidad());
        agregarUnidad.setId("linea-unidad-agregar");

        HorizontalLayout porSerial = new HorizontalLayout(serial, agregarSerial);
        porSerial.setAlignItems(FlexComponent.Alignment.BASELINE);
        porSerial.setWrap(true);
        serial.setWidth("22rem");
        HorizontalLayout porCantidad = new HorizontalLayout(equipo, cantidad, agregarCantidad, unidad, agregarUnidad);
        porCantidad.setAlignItems(FlexComponent.Alignment.BASELINE);
        porCantidad.setWrap(true);
        equipo.setWidth("22rem");
        alternarModo(null);

        grid.setId("lineas-grid");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_COMPACT);
        grid.addColumn(l -> l.tipo().etiqueta()).setHeader("Tipo").setAutoWidth(true);
        grid.addColumn(LineasPrestamo.Linea::equipo).setHeader("Equipo").setFlexGrow(2);
        grid.addColumn(l -> l.tipo() == LineasPrestamo.Tipo.SERIAL ? l.serial() : "-").setHeader("Serial")
                .setAutoWidth(true);
        grid.addColumn(l -> l.tipo() == LineasPrestamo.Tipo.SERIAL ? "1" : String.valueOf(l.cantidad()))
                .setHeader("Cantidad").setAutoWidth(true);
        grid.addComponentColumn(l -> {
            int indice = lineas.lineas().indexOf(l);
            Button quitar = new Button(VaadinIcon.TRASH.create(), e -> {
                lineas.quitar(lineas.lineas().indexOf(l));
                refrescarGrid();
            });
            quitar.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ERROR);
            quitar.setAriaLabel("Quitar " + l.equipo());
            quitar.setTooltipText("Quitar");
            quitar.setId("linea-quitar-" + indice);
            return quitar;
        }).setHeader("Quitar").setFlexGrow(0).setWidth("7rem");
        grid.setEmptyStateText("Aún no ha agregado equipos");
        grid.setAllRowsVisible(true);
        grid.setMinHeight("8rem");

        VerticalLayout cuerpo = new VerticalLayout(porSerial, porCantidad, grid);
        cuerpo.setPadding(false);
        return cuerpo;
    }

    private HorizontalLayout crearBotones() {
        Button guardar = new Button("Guardar préstamo", VaadinIcon.CHECK.create(), e -> guardar());
        guardar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        guardar.setId("prestamo-guardar");
        Button cancelar = new Button("Cancelar", e -> UI.getCurrent().navigate(PrestamosView.class));
        cancelar.setId("prestamo-cancelar");
        HorizontalLayout botones = new HorizontalLayout(guardar, cancelar);
        botones.addClassNames(LumoUtility.Margin.Top.MEDIUM);
        return botones;
    }

    /** Unidades que quedan libres del equipo descontando lo ya agregado a la solicitud. */
    private long libres(EquipoResumen e) {
        return Math.max(0, e.disponible() - lineas.tomadas(e.id()));
    }

    private void recargarEquipos() {
        Notificaciones.ejecutar(() -> equipo.setItems(equipos.listarHabilitados().stream()
                .filter(e -> e.disponible() > 0).toList()));
    }

    private void refrescarGrid() {
        grid.setItems(lineas.lineas());
        equipo.getDataProvider().refreshAll();
        unidad.getDataProvider().refreshAll();
    }

    /** Equipo con serial: se muestra el selector de seriales y se oculta la cantidad (R-24a); sin serial, al revés. */
    private void alternarModo(EquipoResumen elegido) {
        boolean porSerial = LineasPrestamo.pideSerial(elegido);
        cantidad.setVisible(!porSerial);
        agregarCantidad.setVisible(!porSerial);
        unidad.setVisible(porSerial);
        agregarUnidad.setVisible(porSerial);
        unidad.clear();
        unidad.getDataProvider().refreshAll();
    }

    private void agregarPorUnidad() {
        UnidadDto elegida = unidad.getValue();
        if (elegida == null) {
            Notificaciones.error("Debe seleccionar un serial");
            return;
        }
        boolean ok = Notificaciones.ejecutar(() -> lineas.agregarUnidad(elegida));
        if (ok) {
            unidad.clear();
            refrescarGrid();
        }
    }

    private void agregarPorSerial() {
        String texto = serial.getValue();
        if (texto == null || texto.isBlank()) {
            Notificaciones.error("Escriba el serial");
            return;
        }
        boolean ok = Notificaciones.ejecutar(() -> lineas.agregarSerial(consultas.buscarPorSerial(texto)));
        if (ok) {
            serial.clear();
            refrescarGrid();
        }
        serial.focus();
    }

    private void agregarPorCantidad() {
        EquipoResumen elegido = equipo.getValue();
        if (elegido == null) {
            Notificaciones.error("Debe seleccionar un equipo");
            return;
        }
        boolean ok = Notificaciones.ejecutar(() -> lineas.agregarCantidad(elegido, cantidad.getValue()));
        if (ok) {
            equipo.clear();
            cantidad.setValue(1);
            refrescarGrid();
        }
    }

    private void guardar() {
        if (!binder.validate().isOk()) {
            Notificaciones.error("Revise los datos del formulario");
            return;
        }
        PrestamoFormulario f = binder.getBean();
        PrestamoDetalleDto[] creado = new PrestamoDetalleDto[1];
        boolean ok = Notificaciones.ejecutar(() -> creado[0] = prestamos.crearPrestamo(
                lineas.armar(f.getNombre(), f.getMatricula(), f.getFechaSolicitud(), f.getFechaLimite(),
                        f.getObservacion())));
        if (!ok) {
            recargarEquipos();
            return;
        }
        long id = creado[0].id();
        Notificaciones.exito("Préstamo No. " + id + " registrado");
        Descargas.abrirEnPestana(this, "prestamo-" + id + ".pdf", () -> reportes.comprobantePrestamo(id));
        UI.getCurrent().navigate("prestamos/" + id);
    }
}
