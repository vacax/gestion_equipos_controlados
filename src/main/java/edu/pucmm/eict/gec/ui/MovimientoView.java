package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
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

import edu.pucmm.eict.gec.domain.TipoMovimiento;
import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.report.ReporteService;
import edu.pucmm.eict.gec.service.EntradaCmd;
import edu.pucmm.eict.gec.service.EquipoService;
import edu.pucmm.eict.gec.service.MovimientoService;
import edu.pucmm.eict.gec.service.SalidaCmd;
import edu.pucmm.eict.gec.service.dto.MovimientoDto;
import edu.pucmm.eict.gec.service.dto.UnidadDto;

import jakarta.annotation.security.RolesAllowed;

@Route(value = "movimientos", layout = MainLayout.class)
@PageTitle("Movimientos | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_MOVIMIENTO"})
public class MovimientoView extends VerticalLayout {

    private static final int LIMITE_BUSQUEDA = 50;

    private final transient MovimientoService movimientos;
    private final transient EquipoService equipos;
    private final transient ReporteService reportes;
    private final Grid<MovimientoDto> grid = new Grid<>();

    public MovimientoView(MovimientoService movimientos, EquipoService equipos, ReporteService reportes) {
        this.movimientos = movimientos;
        this.equipos = equipos;
        this.reportes = reportes;
        setSizeFull();

        Button entrada = new Button("Registrar entrada", VaadinIcon.DOWNLOAD.create(), e -> abrirEntrada());
        entrada.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        entrada.setId("entrada-abrir");
        Button salida = new Button("Registrar salida", VaadinIcon.UPLOAD.create(), e -> abrirSalida());
        salida.addThemeVariants(ButtonVariant.LUMO_ERROR);
        salida.setId("salida-abrir");

        HorizontalLayout acciones = new HorizontalLayout(entrada, salida);
        HorizontalLayout barra = new HorizontalLayout(new H2("Movimientos de inventario"), acciones);
        barra.setWidthFull();
        barra.setAlignItems(FlexComponent.Alignment.CENTER);
        barra.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        barra.setWrap(true);

        grid.setId("movimiento-grid");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
        grid.addColumn(m -> Fechas.formatear(m.fecha())).setHeader("Fecha").setAutoWidth(true);
        grid.addComponentColumn(m -> {
            Span s = new Span(Etiquetas.tipoMovimiento(m.tipo()));
            Insignia.tema(s, m.tipo() == TipoMovimiento.ENTRADA ? "badge success" : "badge error");
            return s;
        }).setHeader("Tipo").setAutoWidth(true);
        grid.addColumn(MovimientoDto::equipo).setHeader("Equipo").setFlexGrow(2).setAutoWidth(true);
        grid.addColumn(MovimientoDto::serial).setHeader("Serial").setAutoWidth(true);
        grid.addColumn(MovimientoDto::cantidad).setHeader("Cantidad").setAutoWidth(true);
        grid.addColumn(MovimientoDto::comentario).setHeader("Comentario").setFlexGrow(3);
        grid.addColumn(MovimientoDto::usuario).setHeader("Usuario").setAutoWidth(true);
        // R-17: cada movimiento se puede reimprimir (constancia de entrada R-63 o de salida R-64).
        grid.addComponentColumn(m -> Descargas.enlaceBoton("movimiento-constancia-" + m.id(), null,
                VaadinIcon.FILE_TEXT, nombreConstancia(m.tipo(), m.id()), () -> reportes.constanciaMovimiento(m.id())))
                .setHeader("Constancia").setAutoWidth(true).setFlexGrow(0);
        grid.setEmptyStateText("Aún no hay movimientos");
        grid.setHeight("65vh");
        grid.setMinHeight("20rem");
        cargar();

        add(barra, grid);
    }

    private static String nombreConstancia(TipoMovimiento tipo, Long id) {
        return "constancia-" + (tipo == TipoMovimiento.ENTRADA ? "entrada" : "salida") + "-" + id + ".pdf";
    }

    /** Abre la constancia recién generada en una pestaña nueva (R-17). */
    private void abrirConstancia(MovimientoDto m) {
        Descargas.abrirEnPestana(this, nombreConstancia(m.tipo(), m.id()), () -> reportes.constanciaMovimiento(m.id()));
    }

    /** Historial paginado en el servidor (más recientes primero). */
    private void cargar() {
        grid.setItemsPageable(
                pageable -> movimientos.listar(pageable).getContent(),
                pageable -> movimientos.listar(pageable).getTotalElements());
    }

    private void abrirEntrada() {
        Dialog dialogo = new Dialog();
        dialogo.setHeaderTitle("Registrar entrada");
        dialogo.setWidth("min(34rem, 96vw)");

        ComboBox<EquipoResumen> equipo = new ComboBox<>("Equipo");
        equipo.setId("entrada-equipo");
        equipo.setRequiredIndicatorVisible(true);
        equipo.setItemLabelGenerator(e -> e.nombre() + (e.requiereSerial() ? " (con serial)" : ""));
        equipo.setPlaceholder("Escriba para buscar");
        equipo.setItems(equipos.listarHabilitados());

        IntegerField cantidad = new IntegerField("Cantidad");
        cantidad.setId("entrada-cantidad");
        cantidad.setMin(1);
        cantidad.setMax(EntradaCmd.MAX_CANTIDAD);
        cantidad.setStepButtonsVisible(true);
        cantidad.setValue(1);
        cantidad.setRequiredIndicatorVisible(true);

        TextArea seriales = new TextArea("Seriales (uno por línea)");
        seriales.setId("entrada-seriales");
        seriales.setMinHeight("8rem");
        seriales.setHelperText("Pegue o escriba un serial por línea");
        seriales.setVisible(false);

        TextField comentario = new TextField("Comentario");
        comentario.setId("entrada-comentario");
        comentario.setMaxLength(EntradaCmd.MAX_COMENTARIO);

        equipo.addValueChangeListener(e -> {
            boolean conSerial = e.getValue() != null && e.getValue().requiereSerial();
            seriales.setVisible(conSerial);
            cantidad.setVisible(!conSerial);
        });
        seriales.setValueChangeMode(com.vaadin.flow.data.value.ValueChangeMode.EAGER);
        seriales.addValueChangeListener(e -> seriales.setHelperText(
                EntradaPresenter.parsearSeriales(e.getValue()).size() + " serial(es) ingresado(s)"));

        FormLayout form = new FormLayout(equipo, cantidad, seriales, comentario);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
        dialogo.add(form);

        Button guardar = new Button("Guardar", e -> {
            EquipoResumen elegido = equipo.getValue();
            if (elegido == null) {
                equipo.setInvalid(true);
                equipo.setErrorMessage("Debe seleccionar un equipo");
                return;
            }
            MovimientoDto[] registrado = new MovimientoDto[1];
            boolean ok = Notificaciones.ejecutar(() -> {
                EntradaCmd cmd = EntradaPresenter.armar(elegido.id(), elegido.requiereSerial(), cantidad.getValue(),
                        seriales.getValue(), comentario.getValue());
                MovimientoDto m = movimientos.registrarEntrada(cmd);
                registrado[0] = m;
                Notificaciones.exito("Entrada registrada: " + Etiquetas.unidades(m.cantidad()) + " de " + m.equipo());
            });
            if (ok) {
                dialogo.close();
                cargar();
                abrirConstancia(registrado[0]);
            }
        });
        guardar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        guardar.setId("entrada-guardar");
        Button cancelar = new Button("Cancelar", e -> dialogo.close());
        cancelar.setId("entrada-cancelar");
        dialogo.getFooter().add(cancelar, guardar);
        dialogo.open();
        equipo.focus();
    }

    private void abrirSalida() {
        Dialog dialogo = new Dialog();
        dialogo.setHeaderTitle("Registrar salida (baja de una unidad)");
        dialogo.setWidth("min(34rem, 96vw)");

        ComboBox<UnidadDto> unidad = new ComboBox<>("Unidad (busque por serial)");
        unidad.setId("salida-unidad");
        unidad.setRequiredIndicatorVisible(true);
        unidad.setItemLabelGenerator(u -> u.serial() + " - " + u.equipoNombre());
        unidad.setPlaceholder("Escriba parte del serial");
        unidad.setItems(query -> {
            String texto = query.getFilter().orElse("");
            return movimientos.buscarUnidadesParaSalida(texto, query.getOffset() + query.getLimit()).stream()
                    .skip(query.getOffset()).limit(query.getLimit());
        });

        TextArea comentario = new TextArea("Motivo de la baja");
        comentario.setId("salida-comentario");
        comentario.setMaxLength(SalidaCmd.MAX_COMENTARIO);
        comentario.setRequiredIndicatorVisible(true);
        comentario.setMinHeight("6rem");

        Binder<SalidaFormulario> binder = new Binder<>();
        binder.forField(unidad).asRequired("Debe seleccionar la unidad")
                .bind(SalidaFormulario::getUnidad, SalidaFormulario::setUnidad);
        binder.forField(comentario).asRequired("El motivo de la baja es obligatorio")
                .bind(SalidaFormulario::getComentario, SalidaFormulario::setComentario);
        binder.setBean(new SalidaFormulario());

        FormLayout form = new FormLayout(unidad, comentario);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
        dialogo.add(form);

        Button guardar = new Button("Guardar", e -> {
            if (!binder.validate().isOk()) {
                return;
            }
            SalidaFormulario f = binder.getBean();
            MovimientoDto[] registrado = new MovimientoDto[1];
            boolean ok = Notificaciones.ejecutar(() -> {
                registrado[0] = movimientos.registrarSalida(new SalidaCmd(f.getUnidad().id(), f.getComentario()));
                Notificaciones.exito("Salida registrada: unidad " + f.getUnidad().serial());
            });
            if (ok) {
                dialogo.close();
                cargar();
                abrirConstancia(registrado[0]);
            }
        });
        guardar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        guardar.setId("salida-guardar");
        Button cancelar = new Button("Cancelar", e -> dialogo.close());
        cancelar.setId("salida-cancelar");
        dialogo.getFooter().add(cancelar, guardar);
        dialogo.open();
        unidad.focus();
    }

    /** Bean mutable del formulario de salida. */
    public static class SalidaFormulario {
        private UnidadDto unidad;
        private String comentario;

        public UnidadDto getUnidad() {
            return unidad;
        }

        public void setUnidad(UnidadDto unidad) {
            this.unidad = unidad;
        }

        public String getComentario() {
            return comentario;
        }

        public void setComentario(String comentario) {
            this.comentario = comentario;
        }
    }
}
