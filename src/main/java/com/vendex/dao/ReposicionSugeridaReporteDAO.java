package com.vendex.dao;

import com.vendex.model.ReposicionSugerida;

/**
 * Reposición sugerida: productos activos con stock por debajo del mínimo,
 * cantidad sugerida según las ventas de los últimos días y costo estimado.
 * Solo lectura.
 */
public interface ReposicionSugeridaReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param minimo     stock mínimo deseado por producto (mínimo 1)
     * @param dias       ventana de ventas recientes en días (mínimo 1)
     * @param agrupacion {@code PROVEEDOR} o {@code PRIORIDAD}
     */
    ReposicionSugerida cargar(Integer sucursalId, int minimo, int dias, String agrupacion);
}
