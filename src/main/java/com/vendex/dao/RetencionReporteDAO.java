package com.vendex.dao;

import com.vendex.model.PaginaRetenciones;

import java.time.LocalDate;

/**
 * Reporte de retenciones emitidas: una fila por impuesto retenido, con su
 * documento de sustento y porcentaje. Solo lectura.
 */
public interface RetencionReporteDAO {

    /**
     * @param tipo  null/TODOS, "1" (renta) o "2" (IVA)
     * @param filtro texto libre sobre proveedor, RUC, comprobante, documento o código
     */
    PaginaRetenciones listar(LocalDate desde, LocalDate hasta, String tipo,
                             Integer sucursalId, String filtro, int page, int size);
}
