package com.vendex.dao;

import com.vendex.model.UtilidadMargenReporte;

import java.time.LocalDate;

/**
 * Reporte de utilidad y margen por producto y por factura, con resumen del
 * período y notas de crédito descontadas. Solo lectura.
 */
public interface UtilidadMargenReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param desde      inicio del período (inclusive)
     * @param hasta      fin del período (inclusive)
     * @param modo       {@code PRODUCTO} o {@code FACTURA}
     */
    UtilidadMargenReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta, String modo);
}
