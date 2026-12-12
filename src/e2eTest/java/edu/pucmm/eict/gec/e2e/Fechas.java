package edu.pucmm.eict.gec.e2e;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Fechas de las pruebas: "hoy" en la zona de la aplicación y formato dd/MM/yyyy. */
public final class Fechas {

    public static final ZoneId ZONA = ZoneId.of("America/Santo_Domingo");
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Fechas() {
    }

    public static LocalDate hoy() {
        return LocalDate.now(ZONA);
    }

    public static LocalDate haceDias(int dias) {
        return hoy().minusDays(dias);
    }

    public static LocalDate dentroDeDias(int dias) {
        return hoy().plusDays(dias);
    }

    public static String formatear(LocalDate fecha) {
        return FORMATO.format(fecha);
    }
}
