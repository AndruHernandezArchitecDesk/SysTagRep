package com.vendex.dao;

import com.vendex.model.PaginaProformas;
import com.vendex.model.ProformaDoc;

import java.time.LocalDate;

/** Historial de proformas (nota_venta_registro) con paginación en servidor. */
public interface ProformaHistorialDAO {

    /**
     * Lista proformas ordenadas de la más reciente a la más antigua.
     *
     * @param filtro     texto libre sobre código, cliente, identificación o usuario (puede ser null)
     * @param desde      fecha inicial inclusive (puede ser null)
     * @param hasta      fecha final inclusive (puede ser null)
     * @param sucursalId sucursal a consultar; null para todas
     * @param page       página solicitada, base 1
     * @param size       registros por página
     */
    PaginaProformas listar(String filtro, LocalDate desde, LocalDate hasta, Integer sucursalId,
                           int page, int size);

    /** Proforma completa con líneas, o null si no existe. */
    ProformaDoc obtener(int id);
}
