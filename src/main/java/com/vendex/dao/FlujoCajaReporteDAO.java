package com.vendex.dao;

import com.vendex.model.FlujoCajaReporte;

import java.time.LocalDate;

/**
 * Flujo de caja por sesiones cuya apertura cae en un rango de fechas:
 * aperturas, movimientos clasificados por rubro y saldo acumulado. Solo
 * lectura.
 */
public interface FlujoCajaReporteDAO {

    /**
     * @param desde      inicio del período según {@code caja_sesion.fecha_apertura}
     * @param hasta      fin del período (inclusive)
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     */
    FlujoCajaReporte cargar(LocalDate desde, LocalDate hasta, Integer sucursalId);
}
