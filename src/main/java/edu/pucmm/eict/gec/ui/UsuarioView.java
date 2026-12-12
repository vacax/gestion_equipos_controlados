package edu.pucmm.eict.gec.ui;

import java.util.Set;
import java.util.regex.Pattern;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.checkbox.CheckboxGroupVariant;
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
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.service.GuardarUsuarioCmd;
import edu.pucmm.eict.gec.service.UsuarioService;
import edu.pucmm.eict.gec.service.dto.UsuarioDto;

import jakarta.annotation.security.RolesAllowed;

@Route(value = "usuarios", layout = MainLayout.class)
@PageTitle("Usuarios | Gestión de Equipos Controlados")
@RolesAllowed({"ADMIN", "GESTIONAR_USUARIO"})
public class UsuarioView extends VerticalLayout {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private final transient UsuarioService servicio;
    private final Grid<UsuarioDto> grid = new Grid<>();

    public UsuarioView(UsuarioService servicio) {
        this.servicio = servicio;
        setSizeFull();

        Button nuevo = new Button("Nuevo usuario", VaadinIcon.PLUS.create(), e -> abrirFormulario(null));
        nuevo.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        nuevo.setId("usuario-nuevo");
        HorizontalLayout barra = new HorizontalLayout(new H2("Usuarios"), nuevo);
        barra.setWidthFull();
        barra.setAlignItems(FlexComponent.Alignment.CENTER);
        barra.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        grid.setId("usuario-grid");
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
        grid.addColumn(UsuarioDto::username).setHeader("Usuario").setSortable(true).setAutoWidth(true);
        grid.addColumn(UsuarioDto::nombre).setHeader("Nombre").setSortable(true).setFlexGrow(2).setAutoWidth(true);
        grid.addColumn(UsuarioDto::email).setHeader("Correo").setSortable(true).setFlexGrow(2).setWidth("14rem");
        grid.addColumn(u -> Etiquetas.roles(u.roles())).setHeader("Roles").setFlexGrow(3);
        grid.addComponentColumn(u -> {
            Span s = new Span(Etiquetas.habilitado(u.habilitado()));
            Insignia.tema(s, u.habilitado() ? "badge success" : "badge contrast");
            return s;
        }).setHeader("Estado").setComparator(UsuarioDto::habilitado).setSortable(true).setAutoWidth(true);
        grid.addComponentColumn(u -> {
            Button editar = new Button(VaadinIcon.EDIT.create(), e -> abrirFormulario(u));
            editar.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            editar.setAriaLabel("Editar " + u.username());
            editar.setTooltipText("Editar");
            editar.setId("usuario-editar-" + u.id());
            return editar;
        }).setHeader("Acciones").setFlexGrow(0).setWidth("8rem");
        grid.setEmptyStateText("No hay usuarios");
        grid.setHeight("65vh");
        grid.setMinHeight("20rem");

        add(barra, grid);
        refrescar();
    }

    private void refrescar() {
        Notificaciones.ejecutar(() -> grid.setItems(servicio.listar()));
    }

    private void abrirFormulario(UsuarioDto existente) {
        boolean nuevo = existente == null;
        Long idActual = nuevo ? null : existente.id();
        Dialog dialogo = new Dialog();
        dialogo.setHeaderTitle(nuevo ? "Nuevo usuario" : "Editar usuario");
        dialogo.setWidth("min(36rem, 96vw)");

        TextField username = new TextField("Usuario");
        username.setId("usuario-username");
        username.setMaxLength(50);
        username.setRequiredIndicatorVisible(true);
        TextField nombre = new TextField("Nombre");
        nombre.setId("usuario-nombre");
        nombre.setMaxLength(150);
        nombre.setRequiredIndicatorVisible(true);
        EmailField email = new EmailField("Correo electrónico");
        email.setId("usuario-email");
        email.setMaxLength(150);
        PasswordField password = new PasswordField(nuevo ? "Contraseña" : "Nueva contraseña");
        password.setId("usuario-password");
        password.setRequiredIndicatorVisible(nuevo);
        password.setHelperText(nuevo ? "Mínimo " + GuardarUsuarioCmd.MIN_PASSWORD + " caracteres"
                : "Déjela en blanco para conservar la actual");
        Checkbox habilitado = new Checkbox("Habilitado");
        habilitado.setId("usuario-habilitado");
        CheckboxGroup<Rol> roles = new CheckboxGroup<>("Roles");
        roles.setId("usuario-roles");
        roles.setItems(Rol.values());
        roles.setItemLabelGenerator(Etiquetas::rol);
        roles.addThemeVariants(CheckboxGroupVariant.LUMO_VERTICAL);
        roles.setRequiredIndicatorVisible(true);

        Binder<UsuarioFormulario> binder = new Binder<>();
        binder.forField(username)
                .asRequired("El usuario es obligatorio")
                .withValidator(v -> GuardarUsuarioCmd.USERNAME.matcher(v.strip()).matches(),
                        "Entre 3 y 50 caracteres: letras, números, punto, guion y guion bajo")
                .withValidator(v -> servicio.usernameDisponible(v, idActual), "Ese usuario ya existe")
                .bind(UsuarioFormulario::getUsername, UsuarioFormulario::setUsername);
        binder.forField(nombre).asRequired("El nombre es obligatorio")
                .bind(UsuarioFormulario::getNombre, UsuarioFormulario::setNombre);
        binder.forField(email)
                .withValidator(v -> v == null || v.isBlank() || EMAIL.matcher(v.strip()).matches(),
                        "El correo electrónico no es válido")
                .bind(UsuarioFormulario::getEmail, UsuarioFormulario::setEmail);
        binder.forField(password)
                .withValidator(v -> !nuevo || (v != null && !v.isBlank()), "La contraseña es obligatoria")
                .withValidator(v -> v == null || v.isEmpty() || v.length() >= GuardarUsuarioCmd.MIN_PASSWORD,
                        "La contraseña debe tener al menos " + GuardarUsuarioCmd.MIN_PASSWORD + " caracteres")
                .bind(UsuarioFormulario::getPassword, UsuarioFormulario::setPassword);
        binder.forField(habilitado).bind(UsuarioFormulario::isHabilitado, UsuarioFormulario::setHabilitado);
        binder.forField(roles).withValidator(v -> v != null && !v.isEmpty(), "Debe asignar al menos un rol")
                .bind(UsuarioFormulario::getRoles, UsuarioFormulario::setRoles);

        UsuarioFormulario bean = new UsuarioFormulario();
        if (nuevo) {
            bean.setHabilitado(true);
        } else {
            bean.setUsername(existente.username());
            bean.setNombre(existente.nombre());
            bean.setEmail(existente.email());
            bean.setHabilitado(existente.habilitado());
            bean.setRoles(existente.roles());
        }
        binder.setBean(bean);

        FormLayout form = new FormLayout(username, nombre, email, password, habilitado, roles);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1), new FormLayout.ResponsiveStep("30rem", 2));
        form.setColspan(roles, 2);
        dialogo.add(form);

        Button guardar = new Button("Guardar", e -> {
            if (!binder.validate().isOk()) {
                return;
            }
            UsuarioFormulario f = binder.getBean();
            boolean ok = Notificaciones.ejecutar(() -> servicio.guardar(new GuardarUsuarioCmd(idActual,
                    f.getUsername(), f.getNombre(), f.getEmail(), f.getPassword(), f.isHabilitado(), f.getRoles())));
            if (ok) {
                Notificaciones.exito("Usuario guardado");
                dialogo.close();
                refrescar();
            }
        });
        guardar.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        guardar.addClickShortcut(Key.ENTER);
        guardar.setId("usuario-guardar");
        Button cancelar = new Button("Cancelar", e -> dialogo.close());
        cancelar.setId("usuario-cancelar");
        dialogo.getFooter().add(cancelar, guardar);
        dialogo.open();
        username.focus();
    }

    /** Bean mutable del formulario de usuario. */
    public static class UsuarioFormulario {
        private String username;
        private String nombre;
        private String email;
        private String password;
        private boolean habilitado;
        private Set<Rol> roles = Set.of();

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getNombre() {
            return nombre;
        }

        public void setNombre(String nombre) {
            this.nombre = nombre;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public boolean isHabilitado() {
            return habilitado;
        }

        public void setHabilitado(boolean habilitado) {
            this.habilitado = habilitado;
        }

        public Set<Rol> getRoles() {
            return roles;
        }

        public void setRoles(Set<Rol> roles) {
            this.roles = roles;
        }
    }
}
