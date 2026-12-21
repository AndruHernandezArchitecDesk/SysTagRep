package com.vendex.dao;

import com.vendex.model.VentasVendedorReporte;

import java.time.LocalDate;

/**
 * Ventas netas del período agrupadas por vendedor (usuario emisor de la
 * factura) y cumplimiento de metas diarias/semanales de préstamos activos,
 * con la misma lógica de período y ventas que las alertas. Solo lectura.
 */
public interface VentasVendedorReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param desde      inicio del período de ventas por vendedor (inclusive)
     * @param hasta      fin del período de ventas por vendedor (inclusive)
     */
    VentasVendedorReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta);
}
