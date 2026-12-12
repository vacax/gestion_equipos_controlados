package edu.pucmm.eict.gec.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.html.Header;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.spring.security.AuthenticationContext;
import com.vaadin.flow.theme.lumo.LumoUtility;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.security.SecurityUtils;
import edu.pucmm.eict.gec.service.ConsultaPrestamoService;

import jakarta.annotation.security.PermitAll;

/** Estructura común: encabezado con logo y nombre del sistema, menú de usuario y navegación lateral por rol. */
@PermitAll
public class MainLayout extends AppLayout implements AfterNavigationObserver {

    private final transient AuthenticationContext authenticationContext;
    private final transient ConsultaPrestamoService consultas;
    private final Span avisoTexto = new Span();
    private Component aviso;

    public MainLayout(AuthenticationContext authenticationContext, ConsultaPrestamoService consultas) {
        this.authenticationContext = authenticationContext;
        this.consultas = consultas;
        setPrimarySection(Section.DRAWER);
        addHeader();
        addToDrawer(crearNavegacion());
    }

    private void addHeader() {
        Image logo = new Image("images/logopucmm.png", "Logo PUCMM");
        logo.setHeight("40px");
        logo.setWidth("40px");

        Span titulo = new Span("Gestión de Equipos Controlados");
        titulo.addClassNames(LumoUtility.FontSize.LARGE, LumoUtility.FontWeight.SEMIBOLD, LumoUtility.Display.HIDDEN,
                LumoUtility.Display.Breakpoint.Medium.FLEX);

        HorizontalLayout marca = new HorizontalLayout(logo, titulo);
        marca.setAlignItems(FlexComponent.Alignment.CENTER);

        aviso = crearAviso();
        HorizontalLayout derecha = new HorizontalLayout(aviso, crearMenuUsuario());
        derecha.setAlignItems(FlexComponent.Alignment.CENTER);
        Header header = new Header(new DrawerToggle(), marca, derecha);
        header.addClassNames(LumoUtility.Display.FLEX, LumoUtility.AlignItems.CENTER,
                LumoUtility.JustifyContent.BETWEEN, LumoUtility.Width.FULL,
                LumoUtility.Padding.Horizontal.MEDIUM);
        addToNavbar(header);
    }

    /** Insignia con los préstamos por vencer (R-42); es un enlace a Préstamos solo si el rol lo permite. */
    private Component crearAviso() {
        Insignia.tema(avisoTexto, "badge contrast");
        avisoTexto.addClassNames(LumoUtility.Whitespace.NOWRAP);
        avisoTexto.setText("Por vencer: 0");
        if (SecurityUtils.tieneRol(Rol.GESTIONAR_PRESTAMO)) {
            RouterLink enlace = new RouterLink();
            enlace.setRoute(PrestamosView.class);
            enlace.add(avisoTexto);
            enlace.getElement().setAttribute("title","Préstamos activos que vencen en los próximos "
                    + ConsultaPrestamoService.DIAS_POR_VENCER + " días");
            enlace.setId("aviso-por-vencer");
            return enlace;
        }
        avisoTexto.setId("aviso-por-vencer");
        return avisoTexto;
    }

    @Override
    public void afterNavigation(AfterNavigationEvent event) {
        long n = consultas.contarPorVencer();
        avisoTexto.setText("Por vencer: " + n);
        Insignia.tema(avisoTexto, n > 0 ? "badge warning" : "badge contrast");
        aviso.getElement().setAttribute("data-cantidad", String.valueOf(n));
    }

    private MenuBar crearMenuUsuario() {
        String username = authenticationContext.getPrincipalName().orElse("Usuario");
        MenuBar menu = new MenuBar();
        menu.addThemeVariants(MenuBarVariant.LUMO_TERTIARY_INLINE);
        menu.setId("menu-usuario");
        var item = menu.addItem(new HorizontalLayout(VaadinIcon.USER.create(), new Span(username)));
        item.getSubMenu().addItem("Cerrar sesión", e -> authenticationContext.logout()).setId("cerrar-sesion");
        return menu;
    }

    private SideNav crearNavegacion() {
        SideNav nav = new SideNav();
        nav.setId("navegacion");
        agregar(nav, "Dashboard", "", VaadinIcon.DASHBOARD);
        agregar(nav, "Préstamos", "prestamos", VaadinIcon.HANDSHAKE, Rol.GESTIONAR_PRESTAMO);
        agregar(nav, "Historial", "prestamos/historial", VaadinIcon.TIME_BACKWARD, Rol.GESTIONAR_PRESTAMO);
        agregar(nav, "Movimientos", "movimientos", VaadinIcon.EXCHANGE, Rol.GESTIONAR_MOVIMIENTO);
        agregar(nav, "Equipos", "equipos", VaadinIcon.LAPTOP, Rol.GESTIONAR_EQUIPO);
        agregar(nav, "Trazabilidad", "trazabilidad", VaadinIcon.SEARCH_PLUS, Rol.GESTIONAR_EQUIPO,
                Rol.GESTIONAR_PRESTAMO, Rol.GESTIONAR_MOVIMIENTO);
        agregar(nav, "Categorías", "categorias", VaadinIcon.TAGS, Rol.GESTIONAR_CATEGORIA_EQUIPO);
        agregar(nav, "Usuarios", "usuarios", VaadinIcon.USERS, Rol.GESTIONAR_USUARIO);
        return nav;
    }

    /** Agrega la entrada solo si el usuario tiene alguno de los roles (sin roles = cualquier autenticado). */
    private static void agregar(SideNav nav, String texto, String ruta, VaadinIcon icono, Rol... roles) {
        if (roles.length == 0 || SecurityUtils.tieneRol(roles)) {
            nav.addItem(new SideNavItem(texto, ruta, icono.create()));
        }
    }
}
