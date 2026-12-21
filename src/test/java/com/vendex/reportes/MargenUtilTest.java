package com.vendex.reportes;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** El margen del reporte usa exactamente la fórmula y redondeo del asistente de IA. */
class MargenUtilTest {

    @Test
    void margenCoincideConFormulaDelAsistenteIa() {
        // Caso del asistente: (precio - costo) / precio * 100 con un decimal HALF_UP.
        assertEquals(new BigDecimal("42.0"),
                MargenUtil.margenPct(new BigDecimal("36.00"), new BigDecimal("20.87")));
        assertEquals(new BigDecimal("13.1"),
                MargenUtil.margenPct(new BigDecimal("36.00"), new BigDecimal("31.30")));
        // Venta histórica consolidada de dos lotes del mismo código.
        assertEquals(new BigDecimal("27.5"),
                MargenUtil.margenPct(new BigDecimal("72.00"), new BigDecimal("52.17")));
        assertEquals("40.5 %", MargenUtil.formatear(
                MargenUtil.margenPct(new BigDecimal("18844.88"), new BigDecimal("11211.94"))));
    }

    @Test
    void sinVentaElMargenEsCero() {
        assertEquals(new BigDecimal("0.0"),
                MargenUtil.margenPct(BigDecimal.ZERO, new BigDecimal("10.00")));
        assertEquals(new BigDecimal("0.0"),
                MargenUtil.margenPct(null, new BigDecimal("10.00")));
        assertEquals(new BigDecimal("100.0"),
                MargenUtil.margenPct(new BigDecimal("10.00"), BigDecimal.ZERO));
    }
}
