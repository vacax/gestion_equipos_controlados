package edu.pucmm.eict.gec.service;

/** Baja de una unidad (R-14, R-15). El comentario (motivo) es obligatorio. */
public record SalidaCmd(Long equipoSerialId, String comentario) {

    public static final int MAX_COMENTARIO = 500;

    public SalidaCmd {
        comentario = Textos.normalizar(comentario);
    }

    public void validar() {
        if (equipoSerialId == null) {
            throw new ReglaNegocioException("Debe seleccionar la unidad");
        }
        if (comentario == null) {
            throw new ReglaNegocioException("El motivo de la baja es obligatorio");
        }
        Textos.maximo(comentario, "motivo", MAX_COMENTARIO);
    }
}
