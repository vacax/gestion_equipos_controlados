package edu.pucmm.eict.gec.ui;

import java.util.ArrayList;
import java.util.List;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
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
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.service.CategoriaService;
import edu.pucmm.eict.gec.service.ConsultaPrestamoService;
import edu.pucmm.eict.gec.service.EquipoService;
import edu.pucmm.eict.gec.service.GuardarEquipoCmd;
import edu.pucmm.eict.gec.service.dto.CategoriaDto;
import edu.pucmm.eict.gec.service.dto.PendienteEquipoDto;
import edu.pucmm.eict.gec.service.dto.UnidadDto;

import jakarta.annotation.security.RolesAllowed;

@Route(value = "equipos", layout = MainLayout.class)
@PageTitle("Equipos | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_EQUIPO"})
public class EquipoView extends VerticalLayout {

    private final transient EquipoService equipos;
    private final transient CategoriaService categorias;
    private final transient ConsultaPrestamoService consultas;
    private final Grid<EquipoResumen> grid = new Grid<>();
    private final TextField filtro = new TextField();

    public EquipoView(EquipoService equipos, CategoriaService categorias, ConsultaPrestamoService consultas) {
        this.equipos = equipos;
        this.categorias = categorias;
        this.consultas = consultas;
        setSizeFull();

        filtro.setId("equipo-filtro");
        filtro.setPlaceholder("Buscar por equipo o categoría");
        filtro.setAriaLabel("Buscar equipos");
        filtro.setPrefixComponent(VaadinIcon.SEARCH.create());
        filtro.setClearButtonVisible(true);
        filtro.setValueChangeMode(ValueChangeMode.LAZY);
        filtro.setWidth("min(24rem, 100%)");
        filtro.addValueChangeListener(e -> refrescar());

        Button nuevo = new Button("Nuevo equipo", VaadinIcon.PLUS.create(), e -> abrirFormulario(null));
        nuevo.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        nuevo.setId("equipo-nuevo");

        HorizontalLayout barra = new HorizontalLayout(new H2("Equipos"), nuevo);
        barra.setWidthFull();
        barra.setAlignItems(FlexComponent.Alignment.CENTER);
        barra.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        configurarGrid();
        add(barra, filtro, grid);
        refrescar();
    }

    private void configurarGrid() {
        grid.setId("equipo-grid");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
        grid.addColumn(EquipoResumen::nombre).setHeader("Nombre").setSortable(true).setFlexGrow(3).setWidth("12rem");
        grid.addColumn(EquipoResumen::categoriaNombre).setHeader("Categoría").setSortable(true).setFlexGrow(2).setWidth("9rem");
        grid.addColumn(e -> Etiquetas.siNo(e.requiereSerial())).setHeader("Requiere serial")
                .setComparator(EquipoResumen::requiereSerial).setSortable(true).setAutoWidth(true);
        grid.addColumn(EquipoResumen::total).setHeader("Total").setSortable(true).setAutoWidth(true)
                .setTextAlign(com.vaadin.flow.component.grid.ColumnTextAlign.END);
        grid.addColumn(EquipoResumen::disponible).setHeader("Disponible").setSortable(true).setAutoWidth(true)
                .setTextAlign(com.vaadin.flow.component.grid.ColumnTextAlign.END);
        grid.addColumn(EquipoResumen::prestado).setHeader("Prestado").setSortable(true).setAutoWidth(true)
                .setTextAlign(com.vaadin.flow.component.grid.ColumnTextAlign.END);
        grid.addComponentColumn(e -> {
            Span badge = new Span(Etiquetas.habilitado(e.habilitado()));
            Insignia.tema(badge, e.habilitado() ? "badge success" : "badge contrast");
            return badge;
        }).setHeader("Estado").setComparator(EquipoResumen::habilitado).setSortable(true).setAutoWidth(true);
        grid.addComponentColumn(this::acciones).setHeader("Acciones").setFlexGrow(0).setWidth("10rem");
        grid.setEmptyStateText("No hay equipos que mostrar");
        grid.setHeight("60vh");
        grid.setMinHeight("20rem");
    }

    private HorizontalLayout acciones(EquipoResumen e) {
        Button editar = icono(VaadinIcon.EDIT, "Editar", "equipo-editar-" + e.id(), x -> abrirFormulario(e));
        Button unidades = icono(VaadinIcon.LIST, "Unidades", "equipo-unidades-" + e.id(), x -> abrirUnidades(e));
        Button pendientes = icono(VaadinIcon.CLOCK, "Préstamos pendientes", "equipo-pendientes-" + e.id(),
                x -> abrirPendientes(e));
        HorizontalLayout fila = new HorizontalLayout(editar, unidades, pendientes);
        fila.setSpacing(false);
        return fila;
    }

    private static Button icono(VaadinIcon icono, String texto, String id,
            com.vaadin.flow.component.ComponentEventListener<com.vaadin.flow.component.ClickEvent<Button>> accion) {
        Button b = new Button(icono.create(), accion);
        b.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        b.setAriaLabel(texto);
        b.setTooltipText(texto);
        b.setId(id);
        return b;
    }

    private void refrescar() {
        Notificaciones.ejecutar(() -> grid.setItems(equipos.listar(filtro.getValue())));
    }

    private void abrirFormulario(EquipoResumen existente) {
        Dialog dialogo = new Dialog();
        dialogo.setHeaderTitle(existente == null ? "Nuevo equipo" : "Editar equipo");
        dialogo.setWidth("min(30rem, 96vw)");

        TextField nombre = new TextField("Nombre");
        nombre.setId("equipo-nombre");
        nombre.setMaxLength(GuardarEquipoCmd.MAX_NOMBRE);
        nombre.setRequiredIndicatorVisible(true);

        List<CategoriaDto> opciones = new ArrayList<>(categorias.listarHabilitadas());
        ComboBox<CategoriaDto> categoria = new ComboBox<>("Categoría");
        categoria.setId("equipo-categoria");
        categoria.setRequiredIndicatorVisible(true);
        categoria.setItemLabelGenerator(CategoriaDto::nombre);
        if (existente != null && opciones.stream().noneMatch(c -> c.id().equals(existente.categoriaId()))) {
            opciones.add(new CategoriaDto(existente.categoriaId(), existente.categoriaNombre(), false));
        }
        categoria.setItems(opciones);

        Checkbox requiereSerial = new Checkbox("Requiere serial");
        requiereSerial.setId("equipo-requiere-serial");
        Checkbox habilitado = new Checkbox("Habilitado");
        habilitado.setId("equipo-habilitado");
        if (existente != null && (existente.total() > 0 || existente.prestado() > 0)) {
            requiereSerial.setEnabled(false);
            requiereSerial.setTooltipText("No se puede cambiar: el equipo ya tiene unidades");
        }

        Binder<EquipoFormulario> binder = new Binder<>();
        Long idActual = existente == null ? null : existente.id();
        binder.forField(nombre)
                .asRequired("El nombre es obligatorio")
                .withValidator(v -> equipos.nombreDisponible(v, idActual), "Ya existe un equipo con ese nombre")
                .bind(EquipoFormulario::getNombre, EquipoFormulario::setNombre);
        binder.forField(categoria).asRequired("Debe seleccionar una categoría")
                .bind(EquipoFormulario::getCategoria, EquipoFormulario::setCategoria);
        binder.forField(requiereSerial).bind(EquipoFormulario::isRequiereSerial, EquipoFormulario::setRequiereSerial);
        binder.forField(habilitado).bind(EquipoFormulario::isHabilitado, EquipoFormulario::setHabilitado);

        EquipoFormulario bean = new EquipoFormulario();
        if (existente == null) {
            bean.setHabilitado(true);
        } else {
            bean.setNombre(existente.nombre());
            bean.setCategoria(opciones.stream().filter(c -> c.id().equals(existente.categoriaId())).findFirst()
                    .orElse(null));
            bean.setRequiereSerial(existente.requiereSerial());
            bean.setHabilitado(existente.habilitado());
        }
        binder.setBean(bean);

        FormLayout form = new FormLayout(nombre, categoria, requiereSerial, habilitado);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
        dialogo.add(form);

        Button guardar = new Button("Guardar", e -> {
            if (binder.validate().isOk()) {
                EquipoFormulario f = binder.getBean();
                boolean ok = Notificaciones.ejecutar(() -> equipos.guardar(new GuardarEquipoCmd(idActual,
                        f.getNombre(), f.getCategoria().id(), f.isRequiereSerial(), f.isHabilitado())));
                if (ok) {
                    Notificaciones.exito("Equipo guardado");
                    dialogo.close();
                    refrescar();
                }
            }
        });
        guardar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        guardar.addClickShortcut(Key.ENTER);
        guardar.setId("equipo-guardar");
        Button cancelar = new Button("Cancelar", e -> dialogo.close());
        cancelar.setId("equipo-cancelar");
        dialogo.getFooter().add(cancelar, guardar);
        dialogo.open();
        nombre.focus();
    }

    private void abrirUnidades(EquipoResumen equipo) {
        Notificaciones.ejecutar(() -> {
            List<UnidadDto> unidades = equipos.unidades(equipo.id());
            Dialog dialogo = new Dialog();
            dialogo.setHeaderTitle("Unidades de " + equipo.nombre());
            dialogo.setWidth("min(46rem, 96vw)");

            Grid<UnidadDto> g = new Grid<>();
            g.setId("unidades-grid");
            g.addColumn(UnidadDto::serial).setHeader("Serial").setSortable(true).setAutoWidth(true).setFlexGrow(2);
            g.addColumn(u -> Etiquetas.estadoEquipo(u.estado())).setHeader("Estado").setSortable(true);
            g.addColumn(u -> u.prestado() ? "Prestada" : "En inventario").setHeader("Situación");
            g.addColumn(u -> u.habilitado() ? "Activa" : "De baja").setHeader("Baja");
            g.addColumn(u -> Etiquetas.siNo(u.generado())).setHeader("Generado").setAutoWidth(true);
            g.addComponentColumn(u -> {
                Button traza = new Button(VaadinIcon.SEARCH_PLUS.create(), x -> {
                    dialogo.close();
                    TrazabilidadView.abrir(u.serial());
                });
                traza.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ICON);
                traza.setAriaLabel("Trazabilidad de " + u.serial());
                traza.setTooltipText("Trazabilidad");
                traza.setId("unidad-traza-" + u.id());
                return traza;
            }).setHeader("Trazabilidad").setAutoWidth(true).setFlexGrow(0);
            g.setItems(unidades);
            g.setEmptyStateText("El equipo no tiene unidades");
            g.setAllRowsVisible(unidades.size() <= 10);
            if (unidades.size() > 10) {
                g.setHeight("24rem");
            }
            dialogo.add(g);
            dialogo.getFooter().add(cerrar(dialogo, "unidades-cerrar"));
            dialogo.open();
        });
    }

    private void abrirPendientes(EquipoResumen equipo) {
        Notificaciones.ejecutar(() -> {
            List<PendienteEquipoDto> pendientes = consultas.pendientesPorEquipo(equipo.id());
            Dialog dialogo = new Dialog();
            dialogo.setHeaderTitle("Préstamos pendientes de " + equipo.nombre());
            dialogo.setWidth("min(56rem, 96vw)");

            Grid<PendienteEquipoDto> g = new Grid<>();
            g.setId("pendientes-grid");
            g.addColumn(PendienteEquipoDto::prestamoId).setHeader("Préstamo No.").setSortable(true).setAutoWidth(true);
            g.addColumn(PendienteEquipoDto::estudiante).setHeader("Estudiante").setSortable(true).setFlexGrow(2);
            g.addColumn(PendienteEquipoDto::matricula).setHeader("Matrícula").setSortable(true);
            g.addColumn(PendienteEquipoDto::serial).setHeader("Serial").setSortable(true);
            g.addComponentColumn(p -> {
                Span s = new Span(Fechas.formatear(p.fechaLimite()));
                if (p.vencido()) {
                    Insignia.tema(s, "badge error");
                }
                return s;
            }).setHeader("Fecha límite").setComparator(PendienteEquipoDto::fechaLimite).setSortable(true)
                    .setAutoWidth(true);
            g.setItems(pendientes);
            g.setEmptyStateText("No hay unidades de este equipo prestadas");
            g.setAllRowsVisible(pendientes.size() <= 10);
            if (pendientes.size() > 10) {
                g.setHeight("24rem");
            }
            dialogo.add(g);
            dialogo.getFooter().add(cerrar(dialogo, "pendientes-cerrar"));
            dialogo.open();
        });
    }

    private static Button cerrar(Dialog dialogo, String id) {
        Button b = new Button("Cerrar", e -> dialogo.close());
        b.setId(id);
        return b;
    }

    /** Bean mutable del formulario de equipo. */
    public static class EquipoFormulario {
        private String nombre;
        private CategoriaDto categoria;
        private boolean requiereSerial;
        private boolean habilitado;

        public String getNombre() {
            return nombre;
        }

        public void setNombre(String nombre) {
            this.nombre = nombre;
        }

        public CategoriaDto getCategoria() {
            return categoria;
        }

        public void setCategoria(CategoriaDto categoria) {
            this.categoria = categoria;
        }

        public boolean isRequiereSerial() {
            return requiereSerial;
        }

        public void setRequiereSerial(boolean requiereSerial) {
            this.requiereSerial = requiereSerial;
        }

        public boolean isHabilitado() {
            return habilitado;
        }

        public void setHabilitado(boolean habilitado) {
            this.habilitado = habilitado;
        }
    }
}
