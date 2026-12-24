package com.vendex.util;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Regla única para clasificar las cuotas pendientes de préstamos frente a una
 * fecha de referencia. La usan tanto {@code AlertaService} (alertas de cuotas
 * vencidas y próximas a vencer) como el reporte de préstamos y cuotas, para que
 * ambos coincidan exactamente.
 *
 * <p>Una cuota es <b>VENCIDA</b> cuando su vencimiento es anterior al corte;
 * está <b>POR VENCER</b> cuando vence el mismo día del corte o dentro de los
 * siguientes {@link #DIAS_PROXIMA} días (inclusive). El resto queda
 * <b>PENDIENTE</b>.</p>
 */
public final class AlertaCuotaUtil {

    /** Ventana de alerta anticipada: hoy + 2 días, igual que las alertas de cuotas. */
    public static final int DIAS_PROXIMA = 2;

    public static final String SITUACION_VENCIDA = "VENCIDA";
    public static final String SITUACION_POR_VENCER = "POR VENCER";
    public static final String SITUACION_PENDIENTE = "PENDIENTE";

    private AlertaCuotaUtil() {
    }

    /** Vencimiento anterior al día de corte. */
    public static boolean esVencida(LocalDate vencimiento, LocalDate hoy) {
        return vencimiento != null && hoy != null && vencimiento.isBefore(hoy);
    }

    /** Vence hoy o dentro de los próximos {@link #DIAS_PROXIMA} días (sin estar vencida). */
    public static boolean esPorVencer(LocalDate vencimiento, LocalDate hoy) {
        if (vencimiento == null || hoy == null) return false;
        return !vencimiento.isBefore(hoy) && !vencimiento.isAfter(hoy.plusDays(DIAS_PROXIMA));
    }

    /** Clasificación de la cuota: VENCIDA, POR VENCER o PENDIENTE. */
    public static String situacion(LocalDate vencimiento, LocalDate hoy) {
        if (esVencida(vencimiento, hoy)) return SITUACION_VENCIDA;
        if (esPorVencer(vencimiento, hoy)) return SITUACION_POR_VENCER;
        return SITUACION_PENDIENTE;
    }

    /** Días transcurridos desde el vencimiento (positivo para cuotas vencidas). */
    public static long diasVencida(LocalDate vencimiento, LocalDate hoy) {
        return ChronoUnit.DAYS.between(vencimiento, hoy);
    }

    /** Días que faltan para el vencimiento (0 si vence hoy). */
    public static long diasParaVencer(LocalDate vencimiento, LocalDate hoy) {
        return ChronoUnit.DAYS.between(hoy, vencimiento);
    }
}
