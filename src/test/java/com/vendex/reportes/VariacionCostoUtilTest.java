package com.vendex.reportes;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VariacionCostoUtilTest {

    @Test
    void calculaDiferenciaYPorcentajeConRedondeoHalfUp() {
        BigDecimal actual = new BigDecimal("67.00");
        BigDecimal anterior = new BigDecimal("23.00");
        assertEquals(new BigDecimal("44.00"), VariacionCostoUtil.diferencia(actual, anterior));
        assertEquals(new BigDecimal("191.3"), VariacionCostoUtil.porcentaje(actual, anterior));
        assertEquals("+$44.00", VariacionCostoUtil.formatearDiferencia(
                VariacionCostoUtil.diferencia(actual, anterior)));
        assertEquals("+191.3 %", VariacionCostoUtil.formatearPct(
                VariacionCostoUtil.porcentaje(actual, anterior)));

        assertEquals(new BigDecimal("-1.00"), VariacionCostoUtil.diferencia(
                new BigDecimal("9.00"), new BigDecimal("10.00")));
        assertEquals("-10.0", VariacionCostoUtil.porcentaje(
                new BigDecimal("9.00"), new BigDecimal("10.00")).toPlainString());
        assertEquals("-$1.00", VariacionCostoUtil.formatearDiferencia(
                new BigDecimal("-1.00")));
    }

    @Test
    void sinReferenciaONoPositivoNoInventaValor() {
        assertNull(VariacionCostoUtil.diferencia(new BigDecimal("1.00"), null));
        assertNull(VariacionCostoUtil.porcentaje(null, new BigDecimal("1.00")));
        assertNull(VariacionCostoUtil.porcentaje(new BigDecimal("1.00"), BigDecimal.ZERO));
        assertEquals("—", VariacionCostoUtil.formatearDiferencia(null));
        assertEquals("—", VariacionCostoUtil.formatearPct(null));
        assertEquals("$0.00", VariacionCostoUtil.formatearDiferencia(BigDecimal.ZERO));
        assertEquals("0.0 %", VariacionCostoUtil.formatearPct(BigDecimal.ZERO));
    }
}
