package com.vendex.reportes;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Fórmula única de variación de costo usada por la evolución de costos:
 * {@code actual - anterior} y {@code (actual - anterior) / anterior * 100},
 * con dos y un decimal respectivamente (HALF_UP). Sin referencia anterior no
 * hay variación.
 */
public final class VariacionCostoUtil {

    private static final BigDecimal CIEN = new BigDecimal("100");

    private VariacionCostoUtil() {}

    public static BigDecimal diferencia(BigDecimal actual, BigDecimal anterior) {
        if (actual == null || anterior == null) return null;
        return actual.subtract(anterior).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal porcentaje(BigDecimal actual, BigDecimal anterior) {
        if (actual == null || anterior == null || anterior.signum() == 0) return null;
        return actual.subtract(anterior)
                .multiply(CIEN)
                .divide(anterior, 1, RoundingMode.HALF_UP);
    }

    public static String formatearDiferencia(BigDecimal diferencia) {
        if (diferencia == null) return "—";
        BigDecimal valor = diferencia.setScale(2, RoundingMode.HALF_UP);
        String abs = valor.abs().toPlainString();
        if (valor.signum() > 0) return "+$" + abs;
        if (valor.signum() < 0) return "-$" + abs;
        return "$0.00";
    }

    public static String formatearPct(BigDecimal porcentaje) {
        if (porcentaje == null) return "—";
        BigDecimal valor = porcentaje.setScale(1, RoundingMode.HALF_UP);
        String signo = valor.signum() > 0 ? "+" : "";
        return signo + valor.toPlainString() + " %";
    }
}
