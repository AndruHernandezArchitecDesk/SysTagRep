package com.vendex.dao;

import com.vendex.model.ProductoSinRotacion;

/**
 * Productos sin rotación: existencias activas con stock mayor a cero y sin
 * ventas netas en los últimos N días, con su costo inmovilizado. Solo lectura.
 */
public interface ProductosSinRotacionReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param dias       ventana sin ventas en días (mínimo 1)
     */
    ProductoSinRotacion cargar(Integer sucursalId, int dias);
}
