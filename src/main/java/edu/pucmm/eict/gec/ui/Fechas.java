package edu.pucmm.eict.gec.ui;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.vaadin.flow.component.datepicker.DatePicker;

/** Formato de fechas dd/MM/yyyy y {@link DatePicker} en español. */
public final class Fechas {

    public static final Locale LOCALE = Locale.forLanguageTag("es-DO");
    public static final String PATRON = "dd/MM/yyyy";
    public static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern(PATRON);
    public static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final List<String> MESES = List.of("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
            "agosto", "septiembre", "octubre", "noviembre", "diciembre");
    private static final List<String> DIAS = List.of("domingo", "lunes", "martes", "miércoles", "jueves", "viernes",
            "sábado");
    private static final List<String> DIAS_CORTOS = List.of("dom", "lun", "mar", "mié", "jue", "vie", "sáb");

    private Fechas() {
    }

    public static String formatear(LocalDate fecha) {
        return fecha == null ? "" : FECHA.format(fecha);
    }

    public static String formatear(LocalDateTime fecha) {
        return fecha == null ? "" : FECHA_HORA.format(fecha);
    }

    public static DatePicker.DatePickerI18n i18n() {
        return new DatePicker.DatePickerI18n()
                .setMonthNames(MESES)
                .setWeekdays(DIAS)
                .setWeekdaysShort(DIAS_CORTOS)
                .setFirstDayOfWeek(1)
                .setToday("Hoy")
                .setCancel("Cancelar")
                .setDateFormat(PATRON)
                .setBadInputErrorMessage("Fecha inválida (use dd/MM/yyyy)")
                .setRequiredErrorMessage("La fecha es obligatoria")
                .setMinErrorMessage("La fecha es demasiado antigua")
                .setMaxErrorMessage("La fecha no puede ser posterior a hoy");
    }

    public static DatePicker selector(String etiqueta) {
        DatePicker picker = new DatePicker(etiqueta);
        picker.setLocale(LOCALE);
        picker.setI18n(i18n());
        picker.setPlaceholder("dd/MM/yyyy");
        return picker;
    }
}
