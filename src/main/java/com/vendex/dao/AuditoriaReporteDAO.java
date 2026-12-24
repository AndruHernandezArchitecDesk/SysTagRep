package com.vendex.dao;

import com.vendex.model.AuditoriaReporte;

import java.time.LocalDate;

/**
 * Auditoría de acciones ({@code auditoria_accion}) en un rango de fechas, con
 * filtros por usuario, acción, módulo y texto, y opción de excluir las
 * denegaciones de permiso. Solo lectura.
 */
public interface AuditoriaReporteDAO {

    /**
     * @param desde            inicio del período (inclusive) sobre {@code creado_en}
     * @param hasta            fin del período (inclusive) sobre {@code creado_en}
     * @param usuarioId        usuario a consultar; {@code 0} o null para todos
     * @param accion           código de permiso/acción exacto; vacío/null para todas
     * @param modulo           categoría del permiso; vacío/null para todos
     * @param incluirDenegados {@code true} incluye resultado {@code DENEGADO};
     *                         {@code false} las excluye
     * @param texto            búsqueda libre en usuario, acción, módulo, resultado,
     *                         detalle y sucursal; vacío/null sin búsqueda
     * @param pagina           página solicitada (1-based)
     * @param tamano           registros por página
     */
    AuditoriaReporte cargar(LocalDate desde, LocalDate hasta, Integer usuarioId,
                            String accion, String modulo, boolean incluirDenegados,
                            String texto, int pagina, int tamano);
}
