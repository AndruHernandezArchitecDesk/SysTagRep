package com.vendex.reportes;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Fórmula única de margen sobre precio usada por el reporte de utilidad y
 * margen. Coincide exactamente con el criterio del asistente de IA y del
 * análisis empresarial: {@code (venta - costo) / venta * 100}, con un decimal
 * y redondeo HALF_UP.
 */
public final class MargenUtil {

    private static final BigDecimal CIEN = new BigDecimal("100");

    private MargenUtil() {}

    public static BigDecimal margenPct(BigDecimal venta, BigDecimal costo) {
        if (venta == null || venta.signum() == 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        BigDecimal costoFinal = costo != null ? costo : BigDecimal.ZERO;
        return venta.subtract(costoFinal)
                .multiply(CIEN)
                .divide(venta, 1, RoundingMode.HALF_UP);
    }

    public static String formatear(BigDecimal margenPct) {
        BigDecimal valor = margenPct != null ? margenPct : BigDecimal.ZERO;
        return valor.setScale(1, RoundingMode.HALF_UP).toPlainString() + " %";
    }
}
