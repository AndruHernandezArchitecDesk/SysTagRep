package com.vendex.dao;

import com.vendex.model.CierreCajaResumen;
import com.vendex.model.PaginaCierres;
import com.vendex.model.Usuario;

import java.time.LocalDate;
import java.util.List;

/** Consulta paginada de cierres de caja para Reportería (solo lectura). */
public interface CierreCajaReporteDAO {

    /**
     * @param desde      fecha inicial inclusive (puede ser null)
     * @param hasta      fecha final inclusive (puede ser null)
     * @param usuarioId  usuario que abrió la caja; null o 0 para todos
     * @param sucursalId sucursal; null para todas
     * @param filtro     texto libre sobre usuario, estado u observaciones (puede ser null)
     */
    PaginaCierres listar(LocalDate desde, LocalDate hasta, Integer usuarioId,
                         Integer sucursalId, String filtro, int page, int size);

    /** Usuarios que tienen al menos una sesión de caja registrada. */
    List<Usuario> listarUsuarios();
}
