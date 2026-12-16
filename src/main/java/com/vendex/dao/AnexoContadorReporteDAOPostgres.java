package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.AnexoContador;
import com.vendex.model.CompraAnexoFila;
import com.vendex.model.RetencionReporteFila;
import com.vendex.model.SeguimientoSriItem;
import com.vendex.model.VentaAnexoFila;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consulta las cuatro hojas del exportable para el contador. Ventas excluye
 * facturas anuladas; Compras agrupa las líneas por factura; Retenciones y
 * Anulados reutilizan los reportes tributarios ya validados.
 */
public class AnexoContadorReporteDAOPostgres implements AnexoContadorReporteDAO {

    private static final Logger LOG = Logger.getLogger(AnexoContadorReporteDAO.class.getName());

    private final RetencionReporteDAO retencionDAO = new RetencionReporteDAOPostgres();
    private final ComprobanteEstadoReporteDAO comprobanteDAO = new ComprobanteEstadoReporteDAOPostgres();

    private static final String VENTAS_FROM =
            " FROM factura_registro fr"
            + " LEFT JOIN cliente c ON c.id = fr.cliente_id"
            + " LEFT JOIN sucursal s ON s.id = fr.sucursal_id";

    private static final String VENTAS_WHERE_BASE =
            " WHERE UPPER(COALESCE(fr.estado_sri, '')) NOT IN ('ANULADO', 'ANULADA')";

    private static final String COMPRAS_FROM =
            " FROM factura_proveedor fp"
            + " LEFT JOIN proveedor p ON p.id = fp.proveedor_id"
            + " LEFT JOIN sucursal s ON s.id = fp.sucursal_id";

    private static final String COMPRAS_SELECT =
            "SELECT MIN(fp.fecha) AS fecha,"
            + " COALESCE(fp.numero_factura, '') AS numero_factura,"
            + " COALESCE(p.nombre, 'Sin proveedor') AS proveedor,"
            + " COALESCE(p.identificacion, '') AS identificacion,"
            + " SUM(COALESCE(fp.costo_sin_iva, 0) * COALESCE(fp.cantidad, 1)) AS base_imponible,"
            + " SUM(COALESCE(fp.iva, 0) * COALESCE(fp.cantidad, 1)) AS iva,"
            + " SUM(COALESCE(fp.total_linea, (COALESCE(fp.costo_sin_iva, 0) + COALESCE(fp.iva, 0))"
            + "     * COALESCE(fp.cantidad, 1))) AS total,"
            + " COUNT(*) AS lineas,"
            + " COALESCE(s.nombre, 'Sucursal ' || COALESCE(fp.sucursal_id, 1)) AS sucursal";

    private static final String COMPRAS_GROUP =
            " GROUP BY fp.numero_factura, fp.proveedor_id, p.nombre, p.identificacion,"
            + " fp.fecha::date, COALESCE(fp.sucursal_id, 1), s.nombre";

    @Override
    public AnexoContador cargar(LocalDate desde, LocalDate hasta, Integer sucursalId, String filtro) {
        AnexoContador anexo = new AnexoContador();
        try (Connection con = DatabaseConnection.getConnection()) {
            anexo.setVentas(ventas(con, desde, hasta, sucursalId, filtro));
            anexo.setCompras(compras(con, desde, hasta, sucursalId, filtro));
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo cargar el anexo para el contador", e);
            return anexo;
        }

        List<RetencionReporteFila> retenciones = retencionDAO.listar(
                desde, hasta, "TODOS", sucursalId, filtro, 1, Integer.MAX_VALUE).getItems();
        anexo.setRetenciones(retenciones != null ? retenciones : List.of());

        List<SeguimientoSriItem> anulados = comprobanteDAO.listar(
                desde, hasta, "TODOS", "ANULADO", sucursalId, filtro, 1, Integer.MAX_VALUE).getItems();
        anexo.setAnulados(anulados != null ? anulados : List.of());
        return anexo;
    }

    private static List<VentaAnexoFila> ventas(Connection con, LocalDate desde, LocalDate hasta,
                                               Integer sucursalId, String filtro) throws SQLException {
        StringBuilder where = new StringBuilder(VENTAS_WHERE_BASE);
        List<Object> params = new ArrayList<>();
        agregarFiltrosFechaSucursal(where, params, "fr.fecha", "COALESCE(fr.sucursal_id, 1)",
                desde, hasta, sucursalId);
        if (texto(filtro)) {
            String like = like(filtro);
            where.append(" AND (LOWER(COALESCE(fr.num_comprobante, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(fr.codigo, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(c.nombre, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(c.identificacion, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(fr.clave_acceso, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(fr.estado_sri, '')) LIKE ?)");
            for (int i = 0; i < 6; i++) params.add(like);
        }

        String sql = "SELECT fr.fecha,"
                + " COALESCE(NULLIF(fr.num_comprobante, ''), fr.codigo) AS comprobante,"
                + " COALESCE(c.nombre, '') AS cliente,"
                + " COALESCE(c.identificacion, '') AS identificacion,"
                + " COALESCE(fr.subtotal, 0) AS subtotal,"
                + " COALESCE(fr.descuento, 0) AS descuento,"
                + " COALESCE(fr.iva, 0) AS iva,"
                + " COALESCE(fr.total, 0) AS total,"
                + " COALESCE(fr.forma_pago, '') AS forma_pago,"
                + " COALESCE(fr.estado_sri, '') AS estado_sri,"
                + " COALESCE(fr.clave_acceso, '') AS clave_acceso,"
                + " COALESCE(s.nombre, 'Sucursal ' || COALESCE(fr.sucursal_id, 1)) AS sucursal"
                + VENTAS_FROM + where + " ORDER BY fr.fecha, fr.id";

        List<VentaAnexoFila> filas = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    VentaAnexoFila f = new VentaAnexoFila();
                    Timestamp fecha = rs.getTimestamp("fecha");
                    f.setFecha(fecha != null ? fecha.toLocalDateTime() : null);
                    f.setComprobante(rs.getString("comprobante"));
                    f.setCliente(rs.getString("cliente"));
                    f.setIdentificacion(rs.getString("identificacion"));
                    f.setSubtotal(valor(rs.getBigDecimal("subtotal")));
                    f.setDescuento(valor(rs.getBigDecimal("descuento")));
                    f.setIva(valor(rs.getBigDecimal("iva")));
                    f.setTotal(valor(rs.getBigDecimal("total")));
                    f.setFormaPago(rs.getString("forma_pago"));
                    f.setEstadoSri(rs.getString("estado_sri"));
                    f.setClaveAcceso(rs.getString("clave_acceso"));
                    f.setSucursal(rs.getString("sucursal"));
                    filas.add(f);
                }
            }
        }
        return filas;
    }

    private static List<CompraAnexoFila> compras(Connection con, LocalDate desde, LocalDate hasta,
                                                 Integer sucursalId, String filtro) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        agregarFiltrosFechaSucursal(where, params, "fp.fecha", "COALESCE(fp.sucursal_id, 1)",
                desde, hasta, sucursalId);
        if (texto(filtro)) {
            String like = like(filtro);
            where.append(" AND (LOWER(COALESCE(fp.numero_factura, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(p.nombre, '')) LIKE ?")
                    .append(" OR LOWER(COALESCE(p.identificacion, '')) LIKE ?)");
            for (int i = 0; i < 3; i++) params.add(like);
        }

        String sql = COMPRAS_SELECT + COMPRAS_FROM + where + COMPRAS_GROUP
                + " ORDER BY MIN(fp.fecha), fp.numero_factura, p.nombre";
        List<CompraAnexoFila> filas = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CompraAnexoFila f = new CompraAnexoFila();
                    Timestamp fecha = rs.getTimestamp("fecha");
                    f.setFecha(fecha != null ? fecha.toLocalDateTime().toLocalDate() : null);
                    f.setNumeroFactura(rs.getString("numero_factura"));
                    f.setProveedor(rs.getString("proveedor"));
                    f.setIdentificacion(rs.getString("identificacion"));
                    f.setBaseImponible(valor(rs.getBigDecimal("base_imponible")));
                    f.setIva(valor(rs.getBigDecimal("iva")));
                    f.setTotal(valor(rs.getBigDecimal("total")));
                    f.setLineas(rs.getInt("lineas"));
                    f.setSucursal(rs.getString("sucursal"));
                    filas.add(f);
                }
            }
        }
        return filas;
    }

    private static void agregarFiltrosFechaSucursal(StringBuilder where, List<Object> params,
                                                    String columnaFecha, String columnaSucursal,
                                                    LocalDate desde, LocalDate hasta,
                                                    Integer sucursalId) {
        if (desde != null) {
            where.append(" AND ").append(columnaFecha).append(" >= ?");
            params.add(desde.atStartOfDay());
        }
        if (hasta != null) {
            where.append(" AND ").append(columnaFecha).append(" < ?");
            params.add(hasta.plusDays(1).atStartOfDay());
        }
        if (sucursalId != null) {
            where.append(" AND ").append(columnaSucursal).append(" = ?");
            params.add(sucursalId);
        }
    }

    private static boolean texto(String valor) {
        return valor != null && !valor.trim().isEmpty();
    }

    private static String like(String valor) {
        return "%" + valor.trim().toLowerCase() + "%";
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
