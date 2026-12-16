package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.PaginaRetenciones;
import com.vendex.model.RetencionReporteFila;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Consulta paginada del reporte de retenciones emitidas. */
public class RetencionReporteDAOPostgres implements RetencionReporteDAO {

    private static final Logger LOG = Logger.getLogger(RetencionReporteDAO.class.getName());

    private static final String FROM =
            " FROM retencion_registro rr"
            + " JOIN retencion_documento_sustento rds ON rds.retencion_id = rr.id"
            + " JOIN retencion_detalle rd ON rd.doc_sustento_id = rds.id"
            + " LEFT JOIN LATERAL ("
            + "   SELECT t.descripcion FROM tabla_retencion t"
            + "   WHERE t.codigo_retencion = rd.codigo_retencion AND t.tipo = rd.codigo"
            + "   ORDER BY t.vigente_desde DESC LIMIT 1"
            + " ) tr ON TRUE"
            + " LEFT JOIN sucursal s ON s.id = rr.sucursal_id";

    private static final String SELECT =
            "SELECT rr.fecha_emision,"
            + " (rr.establecimiento || '-' || rr.punto_emision || '-' || rr.secuencial) AS comprobante,"
            + " rr.razon_social_sujeto AS sujeto, rr.identificacion_sujeto AS identificacion,"
            + " rds.num_doc_sustento, rds.fecha_emision_doc_sustento, rd.codigo AS tipo,"
            + " rd.codigo_retencion, COALESCE(tr.descripcion, '') AS descripcion,"
            + " rd.base_imponible, rd.porcentaje_retener, rd.valor_retenido, rr.estado_sri,"
            + " COALESCE(s.nombre, 'Sucursal ' || COALESCE(rr.sucursal_id, 1)) AS sucursal"
            + FROM;

    @Override
    public PaginaRetenciones listar(LocalDate desde, LocalDate hasta, String tipo,
                                    Integer sucursalId, String filtro, int page, int size) {
        int pagina = Math.max(1, page);
        int tamano = Math.max(1, size);
        List<Object> params = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE 1=1");

        if (desde != null) {
            where.append(" AND rr.fecha_emision >= ?");
            params.add(desde.atStartOfDay());
        }
        if (hasta != null) {
            where.append(" AND rr.fecha_emision < ?");
            params.add(hasta.plusDays(1).atStartOfDay());
        }
        if (sucursalId != null) {
            where.append(" AND COALESCE(rr.sucursal_id, 1) = ?");
            params.add(sucursalId);
        }
        String t = tipo == null || tipo.isBlank() ? "TODOS" : tipo.trim().toUpperCase();
        if (!"TODOS".equals(t)) {
            where.append(" AND rd.codigo = ?");
            params.add(t);
        }
        if (filtro != null && !filtro.trim().isBlank()) {
            String like = "%" + filtro.trim().toLowerCase() + "%";
            where.append(" AND (LOWER(COALESCE(rr.razon_social_sujeto, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(rr.identificacion_sujeto, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(rr.establecimiento || '-' || rr.punto_emision || '-' || rr.secuencial, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(rds.num_doc_sustento, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(rd.codigo_retencion, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(tr.descripcion, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(rr.estado_sri, '')) LIKE ?)");
            for (int i = 0; i < 7; i++) params.add(like);
        }

        try (Connection con = DatabaseConnection.getConnection()) {
            int total = contar(con, where, params);
            List<RetencionReporteFila> filas = filas(con, where, params, pagina, tamano);
            return new PaginaRetenciones(filas, total, pagina, tamano);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo consultar las retenciones emitidas", e);
            return new PaginaRetenciones(List.of(), 0, pagina, tamano);
        }
    }

    private static int contar(Connection con, StringBuilder where, List<Object> params)
            throws SQLException {
        String sql = "SELECT COUNT(*)" + FROM + where;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static List<RetencionReporteFila> filas(Connection con, StringBuilder where,
                                                    List<Object> params, int pagina, int tamano)
            throws SQLException {
        String sql = SELECT + where
                + " ORDER BY rr.fecha_emision DESC, rr.id DESC, rds.id, rd.id LIMIT ? OFFSET ?";
        List<RetencionReporteFila> filas = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            int idx = aplicar(ps, params);
            ps.setInt(idx++, tamano);
            ps.setInt(idx, (pagina - 1) * tamano);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) filas.add(mapear(rs));
            }
        }
        return filas;
    }

    private static RetencionReporteFila mapear(ResultSet rs) throws SQLException {
        RetencionReporteFila f = new RetencionReporteFila();
        Timestamp fecha = rs.getTimestamp("fecha_emision");
        f.setFechaEmision(fecha != null ? fecha.toLocalDateTime() : null);
        f.setComprobante(rs.getString("comprobante"));
        f.setSujeto(rs.getString("sujeto"));
        f.setIdentificacion(rs.getString("identificacion"));
        f.setNumDocSustento(rs.getString("num_doc_sustento"));
        Date fechaDoc = rs.getDate("fecha_emision_doc_sustento");
        f.setFechaDocSustento(fechaDoc != null ? fechaDoc.toLocalDate() : null);
        f.setTipo(rs.getString("tipo"));
        f.setCodigoRetencion(rs.getString("codigo_retencion"));
        f.setDescripcion(rs.getString("descripcion"));
        f.setBaseImponible(valor(rs.getBigDecimal("base_imponible")));
        f.setPorcentaje(valor(rs.getBigDecimal("porcentaje_retener")));
        f.setValorRetenido(valor(rs.getBigDecimal("valor_retenido")));
        f.setEstadoSri(rs.getString("estado_sri"));
        f.setSucursal(rs.getString("sucursal"));
        return f;
    }

    private static int aplicar(PreparedStatement ps, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) ps.setObject(idx++, p);
        return idx;
    }

    private static BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
