package com.vendex.dao;

import com.vendex.model.ClasificacionAbc;

import java.time.LocalDate;

/**
 * Clasificación ABC: ordena los productos por venta o utilidad del período y
 * los clasifica acumuladamente en A, B y C según umbrales configurables.
 * Solo lectura.
 */
public interface ClasificacionAbcReporteDAO {

    /**
     * @param sucursalId sucursal a consultar; {@code 0} o null consolida todas
     * @param desde      inicio del período (inclusive)
     * @param hasta      fin del período (inclusive)
     * @param metrica    {@code VENTA} o {@code UTILIDAD}
     * @param umbralA    porcentaje acumulado máximo de la clase A (1..98)
     * @param umbralB    porcentaje siguiente de la clase B (1..99-A)
     */
    ClasificacionAbc cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                            String metrica, int umbralA, int umbralB);
}
