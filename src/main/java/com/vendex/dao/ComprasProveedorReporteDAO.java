package com.vendex.dao;

import com.vendex.model.ComprasProveedorReporte;

import java.time.LocalDate;

/**
 * Compras por proveedor en un rango de fechas: monto, número de facturas,
 * crédito pendiente y última compra. Solo lectura.
 */
public interface ComprasProveedorReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param desde      inicio del período (inclusive)
     * @param hasta      fin del período (inclusive) y fecha de corte del crédito
     */
    ComprasProveedorReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta);
}
