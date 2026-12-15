package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.PaginaComprobantes;
import com.vendex.model.SeguimientoSriItem;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consulta unificada de comprobantes para el reporte tributario.
 * La numeración se arma igual que en Seguimiento SRI; el estado se toma del
 * registro electrónico cuando existe, con respaldo en la tabla de origen.
 */
public class ComprobanteEstadoReporteDAOPostgres implements ComprobanteEstadoReporteDAO {

    private static final Logger LOG = Logger.getLogger(ComprobanteEstadoReporteDAO.class.getName());

    /**
     * Los registros históricos mezclan estados en masculino y femenino
     * (AUTORIZADO/AUTORIZADA, ANULADO/ANULADA, etc.). Se comparan y agrupan
     * siempre con esta forma canónica.
     */
    private static final String ESTADO_NORMALIZADO =
            "CASE WHEN UPPER(COALESCE(estado, '')) IN ('AUTORIZADO', 'AUTORIZADA') THEN 'AUTORIZADO' "
            + "WHEN UPPER(COALESCE(estado, '')) IN ('ANULADO', 'ANULADA') THEN 'ANULADO' "
            + "WHEN UPPER(COALESCE(estado, '')) IN ('RECHAZADO', 'RECHAZADA') THEN 'RECHAZADA' "
            + "WHEN UPPER(COALESCE(estado, '')) IN ('DEVUELTO', 'DEVUELTA') THEN 'DEVUELTA' "
            + "WHEN UPPER(COALESCE(estado, '')) IN ('NO AUTORIZADO', 'NO AUTORIZADA') THEN 'NO AUTORIZADO' "
            + "ELSE UPPER(COALESCE(estado, '')) END";

    private static final String Q_FACTURA =
            "SELECT 'FACTURA' AS tipo, fr.id AS registro_id, fr.codigo AS codigo, "
            + "COALESCE(NULLIF(fr.num_comprobante, ''), fr.codigo) AS num_comprobante, "
            + "fr.fecha AS fecha, c.nombre AS cliente, COALESCE(fr.total, 0) AS total, "
            + "COALESCE(ce.estado_sri, fr.estado_sri) AS estado, fr.clave_acceso AS clave_acceso, "
            + "COALESCE(fr.sucursal_id, 1) AS sucursal_id "
            + "FROM factura_registro fr "
            + "LEFT JOIN cliente c ON c.id = fr.cliente_id "
            + "LEFT JOIN comprobantes_electronicos ce ON ce.clave_acceso = fr.clave_acceso";

    private static final String Q_NC =
            "SELECT 'NC' AS tipo, ncr.id AS registro_id, "
            + "(ncr.establecimiento || '-' || ncr.punto_emision || '-' || ncr.secuencial) AS codigo, "
            + "(ncr.establecimiento || '-' || ncr.punto_emision || '-' || ncr.secuencial) AS num_comprobante, "
            + "ncr.fecha_emision AS fecha, c.nombre AS cliente, COALESCE(ncr.valor_modificacion, 0) AS total, "
            + "COALESCE(ce.estado_sri, ncr.estado_sri) AS estado, ncr.clave_acceso AS clave_acceso, "
            + "COALESCE(ncr.sucursal_id, 1) AS sucursal_id "
            + "FROM nota_credito_registro ncr "
            + "LEFT JOIN cliente c ON c.id = ncr.cliente_id "
            + "LEFT JOIN comprobantes_electronicos ce ON ce.clave_acceso = ncr.clave_acceso";

    private static final String Q_ND =
            "SELECT 'ND' AS tipo, ndr.id AS registro_id, "
            + "(ndr.establecimiento || '-' || ndr.punto_emision || '-' || ndr.secuencial) AS codigo, "
            + "(ndr.establecimiento || '-' || ndr.punto_emision || '-' || ndr.secuencial) AS num_comprobante, "
            + "ndr.fecha_emision AS fecha, c.nombre AS cliente, COALESCE(ndr.valor_total, 0) AS total, "
            + "COALESCE(ce.estado_sri, ndr.estado_sri) AS estado, ndr.clave_acceso AS clave_acceso, "
            + "COALESCE(ndr.sucursal_id, 1) AS sucursal_id "
            + "FROM nota_debito_registro ndr "
            + "LEFT JOIN cliente c ON c.id = ndr.cliente_id "
            + "LEFT JOIN comprobantes_electronicos ce ON ce.clave_acceso = ndr.clave_acceso";

    private static final String Q_GUIA =
            "SELECT 'GUIA' AS tipo, gr.id AS registro_id, "
            + "(gr.establecimiento || '-' || gr.punto_emision || '-' || gr.secuencial) AS codigo, "
            + "(gr.establecimiento || '-' || gr.punto_emision || '-' || gr.secuencial) AS num_comprobante, "
            + "gr.fecha_emision AS fecha, "
            + "COALESCE(dest.razon_social_destinatario, gr.razon_social_transportista) AS cliente, "
            + "0::numeric AS total, COALESCE(ce.estado_sri, gr.estado_sri) AS estado, "
            + "gr.clave_acceso AS clave_acceso, COALESCE(gr.sucursal_id, 1) AS sucursal_id "
            + "FROM guia_remision_registro gr "
            + "LEFT JOIN LATERAL (SELECT gd.razon_social_destinatario "
            + "                   FROM guia_remision_destinatario gd "
            + "                   WHERE gd.guia_remision_id = gr.id ORDER BY gd.id LIMIT 1) dest ON TRUE "
            + "LEFT JOIN comprobantes_electronicos ce ON ce.clave_acceso = gr.clave_acceso";

    private static final String Q_RET =
            "SELECT 'RETENCION' AS tipo, r.id AS registro_id, "
            + "(r.establecimiento || '-' || r.punto_emision || '-' || r.secuencial) AS codigo, "
            + "(r.establecimiento || '-' || r.punto_emision || '-' || r.secuencial) AS num_comprobante, "
            + "r.fecha_emision AS fecha, r.razon_social_sujeto AS cliente, "
            + "COALESCE((SELECT SUM(rd.valor_retenido) "
            + "          FROM retencion_documento_sustento rds "
            + "          JOIN retencion_detalle rd ON rd.doc_sustento_id = rds.id "
            + "          WHERE rds.retencion_id = r.id), 0::numeric) AS total, "
            + "COALESCE(ce.estado_sri, r.estado_sri) AS estado, r.clave_acceso AS clave_acceso, "
            + "COALESCE(r.sucursal_id, 1) AS sucursal_id "
            + "FROM retencion_registro r "
            + "LEFT JOIN comprobantes_electronicos ce ON ce.clave_acceso = r.clave_acceso";

    @Override
    public PaginaComprobantes listar(LocalDate desde, LocalDate hasta, String tipo, String estado,
                                     Integer sucursalId, String filtro, int page, int size) {
        int pagina = Math.max(1, page);
        int tamano = Math.max(1, size);

        FiltroSql base = construirFiltro(desde, hasta, tipo, sucursalId, filtro);
        FiltroSql conEstado = base.conEstado(estado);

        try (Connection con = DatabaseConnection.getConnection()) {
            String union = union(con);
            int total = contar(con, union, conEstado);
            Map<String, Integer> porEstado = resumenEstados(con, union, base);
            List<SeguimientoSriItem> filas = filas(con, union, conEstado, pagina, tamano);
            return new PaginaComprobantes(filas, total, pagina, tamano, porEstado);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo consultar los comprobantes por estado", e);
            return new PaginaComprobantes(List.of(), 0, pagina, tamano, Map.of());
        }
    }

    private static int contar(Connection con, String union, FiltroSql filtro) throws SQLException {
        String sql = "SELECT COUNT(*) FROM (" + union + ") t " + filtro.where();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            aplicar(ps, filtro.params());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static Map<String, Integer> resumenEstados(Connection con, String union, FiltroSql filtro)
            throws SQLException {
        String sql = "SELECT " + ESTADO_NORMALIZADO + " AS estado, COUNT(*) AS total "
                + "FROM (" + union + ") t " + filtro.where() + " GROUP BY 1 ORDER BY 1";
        Map<String, Integer> resumen = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            aplicar(ps, filtro.params());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) resumen.put(rs.getString("estado"), rs.getInt("total"));
            }
        }
        return resumen;
    }

    private static List<SeguimientoSriItem> filas(Connection con, String union, FiltroSql filtro,
                                                  int pagina, int tamano) throws SQLException {
        String sql = "SELECT * FROM (" + union + ") t " + filtro.where()
                + " ORDER BY fecha DESC NULLS LAST, registro_id DESC LIMIT ? OFFSET ?";
        List<SeguimientoSriItem> filas = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            int idx = aplicar(ps, filtro.params());
            ps.setInt(idx++, tamano);
            ps.setInt(idx, (pagina - 1) * tamano);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) filas.add(mapear(rs));
            }
        }
        return filas;
    }

    private static SeguimientoSriItem mapear(ResultSet rs) throws SQLException {
        SeguimientoSriItem it = new SeguimientoSriItem();
        it.setTipo(rs.getString("tipo"));
        it.setRegistroId(rs.getInt("registro_id"));
        it.setCodigo(rs.getString("codigo"));
        it.setNumComprobante(rs.getString("num_comprobante"));
        Timestamp fecha = rs.getTimestamp("fecha");
        it.setFecha(fecha != null ? fecha.toLocalDateTime() : null);
        it.setNombreCliente(rs.getString("cliente"));
        it.setTotal(valor(rs.getBigDecimal("total")));
        it.setEstadoSri(rs.getString("estado"));
        it.setClaveAcceso(rs.getString("clave_acceso"));
        return it;
    }

    private static FiltroSql construirFiltro(LocalDate desde, LocalDate hasta, String tipo,
                                             Integer sucursalId, String filtro) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (desde != null) {
            where.append(" AND fecha >= ?");
            params.add(desde.atStartOfDay());
        }
        if (hasta != null) {
            where.append(" AND fecha < ?");
            params.add(hasta.plusDays(1).atStartOfDay());
        }
        String t = tipo == null || tipo.isBlank() ? "TODOS" : tipo.trim().toUpperCase();
        if (!"TODOS".equals(t)) {
            where.append(" AND tipo = ?");
            params.add(t);
        }
        if (sucursalId != null) {
            where.append(" AND sucursal_id = ?");
            params.add(sucursalId);
        }
        if (filtro != null && !filtro.trim().isBlank()) {
            String like = "%" + filtro.trim().toLowerCase() + "%";
            where.append(" AND (LOWER(COALESCE(codigo, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(num_comprobante, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(cliente, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(estado, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(clave_acceso, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(tipo, '')) LIKE ?)");
            for (int i = 0; i < 6; i++) params.add(like);
        }
        return new FiltroSql(where.toString(), params);
    }

    private static String union(Connection con) throws SQLException {
        StringBuilder sb = new StringBuilder(Q_FACTURA);
        if (existeTabla(con, "nota_credito_registro")) sb.append(" UNION ALL ").append(Q_NC);
        if (existeTabla(con, "nota_debito_registro")) sb.append(" UNION ALL ").append(Q_ND);
        if (existeTabla(con, "guia_remision_registro")) sb.append(" UNION ALL ").append(Q_GUIA);
        if (existeTabla(con, "retencion_registro")) sb.append(" UNION ALL ").append(Q_RET);
        return sb.toString();
    }

    private static boolean existeTabla(Connection con, String tabla) {
        try (ResultSet rs = con.getMetaData().getTables(null, null, tabla, new String[]{"TABLE"})) {
            return rs.next();
        } catch (SQLException e) {
            return true;
        }
    }

    private static int aplicar(PreparedStatement ps, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) ps.setObject(idx++, p);
        return idx;
    }

    private static BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    /** Filtro SQL ya armado, con sus parámetros en orden. */
    private record FiltroSql(String where, List<Object> params) {

        /** Añade el filtro de estado SRI (no afecta el resumen por estado). */
        FiltroSql conEstado(String estado) {
            String e = estado == null || estado.isBlank() ? "TODOS" : estado.trim().toUpperCase();
            if ("TODOS".equals(e)) return this;
            if ("SIN AUTORIZAR".equals(e)) {
                return new FiltroSql(where
                        + " AND " + ESTADO_NORMALIZADO + " NOT IN ('AUTORIZADO', 'ANULADO')",
                        params);
            }
            List<Object> nuevos = new ArrayList<>(params);
            nuevos.add(e);
            return new FiltroSql(where + " AND " + ESTADO_NORMALIZADO + " = ?", nuevos);
        }
    }
}
