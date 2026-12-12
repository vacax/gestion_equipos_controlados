package edu.pucmm.eict.gec.e2e;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Datos únicos por prueba: permiten correr en cualquier orden, repetidas y en paralelo sobre la misma BD. */
public final class Datos {

    private final String sufijo = UUID.randomUUID().toString().substring(0, 8).toUpperCase();

    public static Datos nuevos() {
        return new Datos();
    }

    public String sufijo() {
        return sufijo;
    }

    /** Nombre único legible, p. ej. {@code Laptop A1B2C3D4}. */
    public String nombre(String base) {
        return base + " " + sufijo;
    }

    /** Matrícula única (cabe en el límite del campo). */
    public String matricula() {
        return String.format("%d-%04d-%s", 2000 + ThreadLocalRandom.current().nextInt(26), ThreadLocalRandom.current().nextInt(10000), sufijo.substring(0, 4));
    }

    /** Serial de fabricante único. */
    public String serial(String prefijo, int n) {
        return prefijo + "-" + sufijo + "-" + n;
    }
}
