package com.vendex.controller;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class IngresoMercaderiaPrecioTest {

    @Test
    void precioVentaBaseSinIva_costo23Margen40_genera3220() {
        BigDecimal precio = IngresoMercaderiaController.calcularPrecioVentaBase(new BigDecimal("23"), 40);
        assertEquals(new BigDecimal("32.20"), precio.setScale(2, RoundingMode.HALF_UP));
    }

    @Test
    void precioVentaBaseSinIva_costo35Margen40_genera4900() {
        BigDecimal precio = IngresoMercaderiaController.calcularPrecioVentaBase(new BigDecimal("35"), 40);
        assertEquals(new BigDecimal("49.00"), precio.setScale(2, RoundingMode.HALF_UP));
    }

    @Test
    void precioVentaBaseSinIva_margenCero_igualAlCosto() {
        BigDecimal precio = IngresoMercaderiaController.calcularPrecioVentaBase(new BigDecimal("10"), 0);
        assertEquals(new BigDecimal("10.00"), precio.setScale(2, RoundingMode.HALF_UP));
    }
}
