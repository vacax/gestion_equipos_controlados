package edu.pucmm.eict.gec.service;

/** Crear ({@code id == null}) o editar una categoría (R-01). El nombre se normaliza con trim. */
public record GuardarCategoriaCmd(Long id, String nombre, boolean habilitado) {

    public static final int MAX_NOMBRE = 100;

    public GuardarCategoriaCmd {
        nombre = Textos.normalizar(nombre);
    }

    public static GuardarCategoriaCmd nueva(String nombre) {
        return new GuardarCategoriaCmd(null, nombre, true);
    }

    public void validar() {
        Textos.requerido(nombre, "nombre", MAX_NOMBRE);
    }
}
