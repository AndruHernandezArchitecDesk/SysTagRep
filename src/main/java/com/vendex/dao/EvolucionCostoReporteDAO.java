package com.vendex.dao;

import com.vendex.model.EvolucionCostoReporte;

import java.time.LocalDate;

/**
 * Evolución del costo de un producto: resumen por producto con el costo actual
 * y su compra anterior, o historial cronológico de compras con la variación
 * contra la compra previa. Solo lectura.
 */
public interface EvolucionCostoReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param desde      inicio del período de compras (inclusive)
     * @param hasta      fin del período de compras (inclusive)
     * @param modo       {@code RESUMEN} o {@code HISTORIAL}
     */
    EvolucionCostoReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta, String modo);
}
