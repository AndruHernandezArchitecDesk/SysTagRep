package com.vendex.dao;

import com.vendex.model.VentasProductoReporte;

import java.time.LocalDate;

/**
 * Ventas netas del período agrupadas por producto, marca o grupo, en ranking
 * de más o menos vendidos. Solo lectura.
 */
public interface VentasProductoReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param desde      inicio del período (inclusive)
     * @param hasta      fin del período (inclusive)
     * @param agrupacion {@code PRODUCTO}, {@code MARCA} o {@code GRUPO}
     * @param orden      {@code DESC} (más vendidos) o {@code ASC} (menos vendidos)
     */
    VentasProductoReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                 String agrupacion, String orden);
}
