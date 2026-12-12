package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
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
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import edu.pucmm.eict.gec.service.CategoriaService;
import edu.pucmm.eict.gec.service.GuardarCategoriaCmd;
import edu.pucmm.eict.gec.service.dto.CategoriaDto;

import jakarta.annotation.security.RolesAllowed;

@Route(value = "categorias", layout = MainLayout.class)
@PageTitle("Categorías | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_CATEGORIA_EQUIPO"})
public class CategoriaView extends VerticalLayout {

    private final transient CategoriaService servicio;
    private final Grid<CategoriaDto> grid = new Grid<>(CategoriaDto.class, false);

    public CategoriaView(CategoriaService servicio) {
        this.servicio = servicio;
        setSizeFull();

        Button nueva = new Button("Nueva categoría", VaadinIcon.PLUS.create(), e -> abrirFormulario(null));
        nueva.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        nueva.setId("categoria-nueva");

        HorizontalLayout barra = new HorizontalLayout(new H2("Categorías de equipos"), nueva);
        barra.setWidthFull();
        barra.setAlignItems(FlexComponent.Alignment.CENTER);
        barra.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        grid.setId("categoria-grid");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
        grid.addColumn(CategoriaDto::nombre).setHeader("Nombre").setSortable(true).setFlexGrow(3);
        grid.addComponentColumn(c -> {
            Span badge = new Span(Etiquetas.habilitado(c.habilitado()));
            Insignia.tema(badge, c.habilitado() ? "badge success" : "badge contrast");
            return badge;
        }).setHeader("Estado").setComparator(CategoriaDto::habilitado).setSortable(true);
        grid.addComponentColumn(c -> {
            Button editar = new Button(VaadinIcon.EDIT.create(), e -> abrirFormulario(c));
            editar.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            editar.setAriaLabel("Editar " + c.nombre());
            editar.setTooltipText("Editar");
            editar.setId("categoria-editar-" + c.id());
            return editar;
        }).setHeader("Acciones").setFlexGrow(0).setWidth("8rem");
        grid.setEmptyStateText("No hay categorías registradas");
        grid.setSizeFull();

        add(barra, grid);
        refrescar();
    }

    private void refrescar() {
        Notificaciones.ejecutar(() -> grid.setItems(servicio.listar()));
    }

    private void abrirFormulario(CategoriaDto existente) {
        Dialog dialogo = new Dialog();
        dialogo.setHeaderTitle(existente == null ? "Nueva categoría" : "Editar categoría");
        dialogo.setWidth("min(28rem, 96vw)");

        TextField nombre = new TextField("Nombre");
        nombre.setId("categoria-nombre");
        nombre.setMaxLength(GuardarCategoriaCmd.MAX_NOMBRE);
        nombre.setRequiredIndicatorVisible(true);
        nombre.setWidthFull();
        Checkbox habilitado = new Checkbox("Habilitada");
        habilitado.setId("categoria-habilitado");

        Binder<CategoriaFormulario> binder = new Binder<>();
        Long idActual = existente == null ? null : existente.id();
        binder.forField(nombre)
                .asRequired("El nombre es obligatorio")
                .withValidator(v -> servicio.nombreDisponible(v, idActual), "Ya existe una categoría con ese nombre")
                .bind(CategoriaFormulario::getNombre, CategoriaFormulario::setNombre);
        binder.forField(habilitado).bind(CategoriaFormulario::isHabilitado, CategoriaFormulario::setHabilitado);
        binder.setBean(existente == null ? new CategoriaFormulario("", true)
                : new CategoriaFormulario(existente.nombre(), existente.habilitado()));

        FormLayout form = new FormLayout(nombre, habilitado);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
        dialogo.add(form);

        Button guardar = new Button("Guardar", e -> {
            if (binder.validate().isOk()) {
                CategoriaFormulario f = binder.getBean();
                boolean ok = Notificaciones.ejecutar(() -> servicio.guardar(
                        new GuardarCategoriaCmd(idActual, f.getNombre(), f.isHabilitado())));
                if (ok) {
                    Notificaciones.exito("Categoría guardada");
                    dialogo.close();
                    refrescar();
                }
            }
        });
        guardar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        guardar.addClickShortcut(com.vaadin.flow.component.Key.ENTER);
        guardar.setId("categoria-guardar");
        Button cancelar = new Button("Cancelar", e -> dialogo.close());
        cancelar.setId("categoria-cancelar");
        dialogo.getFooter().add(cancelar, guardar);
        dialogo.open();
        nombre.focus();
    }

    /** Bean mutable del formulario (el {@code Binder} necesita getters y setters). */
    public static class CategoriaFormulario {
        private String nombre;
        private boolean habilitado;

        public CategoriaFormulario(String nombre, boolean habilitado) {
            this.nombre = nombre;
            this.habilitado = habilitado;
        }

        public String getNombre() {
            return nombre;
        }

        public void setNombre(String nombre) {
            this.nombre = nombre;
        }

        public boolean isHabilitado() {
            return habilitado;
        }

        public void setHabilitado(boolean habilitado) {
            this.habilitado = habilitado;
        }
    }
}
