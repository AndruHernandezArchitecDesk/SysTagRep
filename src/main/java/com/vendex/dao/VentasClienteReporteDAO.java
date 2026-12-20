package com.vendex.dao;

import com.vendex.model.VentasClienteReporte;

import java.time.LocalDate;

/**
 * Ventas netas del período por cliente con número de facturas, ticket
 * promedio, última compra y ranking. Solo lectura.
 */
public interface VentasClienteReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param desde      inicio del período (inclusive)
     * @param hasta      fin del período (inclusive); también es la fecha de
     *                   referencia para la última compra y los días sin comprar
     * @param orden      {@code MEJORES} (mayor venta) o {@code INACTIVOS}
     *                   (más tiempo sin comprar)
     */
    VentasClienteReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                String orden);
}
