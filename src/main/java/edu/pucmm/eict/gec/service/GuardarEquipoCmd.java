package edu.pucmm.eict.gec.service;

/** Crear ({@code id == null}) o editar un equipo (R-02, R-04). */
public record GuardarEquipoCmd(Long id, String nombre, Long categoriaId, boolean requiereSerial, boolean habilitado) {

    public static final int MAX_NOMBRE = 150;

    public GuardarEquipoCmd {
        nombre = Textos.normalizar(nombre);
    }

    public static GuardarEquipoCmd nuevo(String nombre, Long categoriaId, boolean requiereSerial) {
        return new GuardarEquipoCmd(null, nombre, categoriaId, requiereSerial, true);
    }

    public void validar() {
        Textos.requerido(nombre, "nombre", MAX_NOMBRE);
        if (categoriaId == null) {
            throw new ReglaNegocioException("Debe seleccionar una categoría");
        }
    }
}
