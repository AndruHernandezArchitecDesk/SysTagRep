package com.vendex.dao;

import com.vendex.model.PaginaResumenIva;

import java.time.LocalDate;

/**
 * Reporte mensual de IVA: ventas, notas de crédito y compras del período.
 * Solo lectura; los documentos anulados no se suman.
 */
public interface ResumenIvaReporteDAO {

    PaginaResumenIva listar(LocalDate desde, LocalDate hasta, Integer sucursalId,
                            String filtroMes, int page, int size);
}
