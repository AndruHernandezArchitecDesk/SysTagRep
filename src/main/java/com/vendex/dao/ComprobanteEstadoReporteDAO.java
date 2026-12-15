package com.vendex.dao;

import com.vendex.model.PaginaComprobantes;

import java.time.LocalDate;

/**
 * Reporte de comprobantes electrónicos por tipo y estado SRI (solo lectura).
 * Unifica facturas, notas de crédito, notas de débito, guías de remisión y
 * retenciones en una sola consulta paginada.
 */
public interface ComprobanteEstadoReporteDAO {

    /**
     * @param desde      fecha inicial inclusive (puede ser null)
     * @param hasta      fecha final inclusive (puede ser null)
     * @param tipo       TODOS, FACTURA, NC, ND, GUIA o RETENCION
     * @param estado     TODOS, SIN AUTORIZAR o un estado SRI concreto
     * @param sucursalId sucursal; null para todas
     * @param filtro     texto libre sobre número, cliente, estado, clave o tipo
     */
    PaginaComprobantes listar(LocalDate desde, LocalDate hasta, String tipo, String estado,
                              Integer sucursalId, String filtro, int page, int size);
}
