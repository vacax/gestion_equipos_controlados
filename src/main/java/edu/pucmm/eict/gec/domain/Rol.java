package edu.pucmm.eict.gec.domain;

/** Roles fijos del sistema. Spring Security los ve como {@code ROLE_<nombre>}. ADMIN tiene acceso a todo. */
public enum Rol {
    ADMIN,
    GESTIONAR_EQUIPO,
    GESTIONAR_CATEGORIA_EQUIPO,
    GESTIONAR_MOVIMIENTO,
    GESTIONAR_USUARIO,
    GESTIONAR_PRESTAMO;

    public String authority() {
        return "ROLE_" + name();
    }
}
