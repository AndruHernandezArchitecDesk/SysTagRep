package com.vendex.dao;

import com.vendex.model.PrestamosCuotasReporte;

import java.time.LocalDate;

/**
 * Reporte de préstamos y cuotas (solo lectura). Devuelve los préstamos no
 * eliminados y las cuotas pendientes de los préstamos activos clasificadas
 * frente a la fecha de corte con la misma regla que las alertas de cuotas.
 */
public interface PrestamosCuotasReporteDAO {

    /**
     * @param fechaCorte día de referencia para cuotas vencidas y por vencer;
     *                   si es null se usa la fecha actual.
     */
    PrestamosCuotasReporte cargar(LocalDate fechaCorte);
}
