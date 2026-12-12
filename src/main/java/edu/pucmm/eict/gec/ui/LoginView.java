package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.login.LoginForm;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route("login")
@PageTitle("Iniciar sesión | Gestión de Equipos Controlados")
@AnonymousAllowed
public class LoginView extends VerticalLayout implements BeforeEnterObserver {

    private final LoginForm login = new LoginForm();

    public LoginView() {
        setSizeFull();
        setAlignItems(FlexComponent.Alignment.CENTER);
        setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);

        Image logo = new Image("images/logopucmm.png", "Logo PUCMM");
        logo.setHeight("96px");
        logo.setWidth("96px");

        H1 titulo = new H1("Gestión de Equipos Controlados");

        login.setAction("login");
        login.setI18n(crearI18n());
        login.setId("login-form");

        add(logo, titulo, login);
    }

    private static LoginI18n crearI18n() {
        LoginI18n i18n = new LoginI18n();

        LoginI18n.Form form = new LoginI18n.Form();
        form.setTitle("Iniciar sesión");
        form.setUsername("Usuario");
        form.setPassword("Contraseña");
        form.setSubmit("Entrar");
        form.setForgotPassword("");
        i18n.setForm(form);

        LoginI18n.ErrorMessage error = new LoginI18n.ErrorMessage();
        error.setTitle("Usuario o contraseña incorrectos");
        error.setMessage("Verifique sus credenciales e intente de nuevo.");
        error.setUsername("El usuario es obligatorio");
        error.setPassword("La contraseña es obligatoria");
        i18n.setErrorMessage(error);

        return i18n;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        login.setError(event.getLocation().getQueryParameters().getParameters().containsKey("error"));
    }
}
