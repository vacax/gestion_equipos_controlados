package edu.pucmm.eict.gec.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

/** Reglas de arquitectura de la capa de interfaz (R-56, "la UI solo llama servicios"). */
class ArquitecturaUiTest {

    private static final String PAQUETE_UI = "edu.pucmm.eict.gec.ui";
    private static final String PAQUETE_DOMINIO = "edu.pucmm.eict.gec.domain";

    private static List<Class<?>> clasesUi() throws ClassNotFoundException {
        var escaner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(
                    org.springframework.beans.factory.annotation.AnnotatedBeanDefinition definicion) {
                return true;
            }
        };
        escaner.addIncludeFilter((lector, fabrica) -> true);
        List<Class<?>> clases = new ArrayList<>();
        for (BeanDefinition d : escaner.findCandidateComponents(PAQUETE_UI)) {
            clases.add(Class.forName(d.getBeanClassName()));
        }
        return clases;
    }

    @Test
    void escaneaLasVistasEsperadas() throws Exception {
        List<String> rutas = clasesUi().stream().filter(c -> c.isAnnotationPresent(Route.class))
                .map(c -> c.getAnnotation(Route.class).value()).toList();

        assertThat(rutas).contains("", "login", "categorias", "equipos", "movimientos", "prestamos",
                "prestamos/nuevo", "prestamos/historial", "usuarios", "trazabilidad");
        assertThat(rutas).anyMatch(r -> r.startsWith("prestamos/:id"));
    }

    @Test
    void todaRutaDeclaraSuControlDeAcceso() throws Exception {
        List<Class<?>> rutas = clasesUi().stream().filter(c -> c.isAnnotationPresent(Route.class)).toList();
        assertThat(rutas).isNotEmpty();

        for (Class<?> vista : rutas) {
            boolean abierta = vista.isAnnotationPresent(PermitAll.class)
                    || vista.isAnnotationPresent(AnonymousAllowed.class);
            RolesAllowed roles = vista.getAnnotation(RolesAllowed.class);
            assertThat(abierta || roles != null)
                    .as("%s debe tener @RolesAllowed, @PermitAll o @AnonymousAllowed", vista.getSimpleName())
                    .isTrue();
            if (roles != null) {
                assertThat(roles.value()).as("%s: sin jerarquía de roles, debe incluir ADMIN", vista.getSimpleName())
                        .contains("ADMIN");
            }
            if (!vista.getSimpleName().equals("LoginView")) {
                Route ruta = vista.getAnnotation(Route.class);
                assertThat(ruta.layout()).as("%s usa MainLayout", vista.getSimpleName()).isEqualTo(MainLayout.class);
            }
        }
    }

    @Test
    void laUiNoTocaRepositoriosNiEntidades() throws Exception {
        for (Class<?> clase : clasesUi()) {
            List<Class<?>> usados = new ArrayList<>();
            for (Field f : clase.getDeclaredFields()) {
                usados.add(f.getType());
            }
            for (Constructor<?> c : clase.getDeclaredConstructors()) {
                usados.addAll(Arrays.asList(c.getParameterTypes()));
            }
            for (Method m : clase.getDeclaredMethods()) {
                usados.add(m.getReturnType());
                usados.addAll(Arrays.asList(m.getParameterTypes()));
            }
            for (Class<?> tipo : usados) {
                assertThat(tipo.getSimpleName()).as("%s usa %s", clase.getName(), tipo.getName())
                        .doesNotEndWith("Repository");
                boolean esEntidad = tipo.getName().startsWith(PAQUETE_DOMINIO + ".") && !tipo.isEnum();
                assertThat(esEntidad).as("%s usa la entidad %s", clase.getName(), tipo.getName()).isFalse();
            }
        }
    }

    @Test
    void lasVistasSoloSeInyectanServicios() throws Exception {
        Set<String> permitidos = Set.of("edu.pucmm.eict.gec.service", "edu.pucmm.eict.gec.report",
                "java.time", "com.vaadin.flow.spring.security");
        for (Class<?> clase : clasesUi()) {
            if (!clase.isAnnotationPresent(Route.class)) {
                continue;
            }
            for (Constructor<?> c : clase.getDeclaredConstructors()) {
                for (Class<?> p : c.getParameterTypes()) {
                    assertThat(p.getPackageName()).as("%s inyecta %s", clase.getSimpleName(), p.getName())
                            .isIn(permitidos);
                    assertThat(p.getSimpleName()).doesNotEndWith("Repository");
                }
            }
        }
    }
}
