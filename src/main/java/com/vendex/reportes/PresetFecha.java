package com.vendex.reportes;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Presets de fecha reutilizables por todos los reportes. */
public enum PresetFecha {

    HOY("Hoy"),
    AYER("Ayer"),
    ESTA_SEMANA("Esta semana"),
    ESTE_MES("Este mes"),
    MES_ANTERIOR("Mes anterior"),
    ESTE_ANO("Este año"),
    PERSONALIZADO("Personalizado");

    private final String etiqueta;

    PresetFecha(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }

    /** Devuelve {desde, hasta} para el preset, calculado sobre la fecha indicada. */
    public LocalDate[] rango(LocalDate hoy) {
        return switch (this) {
            case HOY -> new LocalDate[]{hoy, hoy};
            case AYER -> {
                LocalDate ayer = hoy.minusDays(1);
                yield new LocalDate[]{ayer, ayer};
            }
            case ESTA_SEMANA -> new LocalDate[]{
                    hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), hoy};
            case ESTE_MES -> new LocalDate[]{hoy.withDayOfMonth(1), hoy};
            case MES_ANTERIOR -> {
                LocalDate primero = hoy.minusMonths(1).withDayOfMonth(1);
                yield new LocalDate[]{primero, primero.with(TemporalAdjusters.lastDayOfMonth())};
            }
            case ESTE_ANO -> new LocalDate[]{hoy.withDayOfYear(1), hoy};
            case PERSONALIZADO -> new LocalDate[]{hoy, hoy};
        };
    }
}
