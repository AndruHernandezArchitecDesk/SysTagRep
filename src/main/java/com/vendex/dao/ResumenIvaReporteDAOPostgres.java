package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.PaginaResumenIva;
import com.vendex.model.ResumenIvaMes;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Agrega por mes las ventas (base gravada y 0 %), las notas de crédito que
 * restan y las compras ingresadas. La base gravada usa
 * {@code subtotal - descuento} y el IVA almacenado, sin recalcular tarifas
 * históricas.
 */
public class ResumenIvaReporteDAOPostgres implements ResumenIvaReporteDAO {

    private static final Logger LOG = Logger.getLogger(ResumenIvaReporteDAO.class.getName());

    private static final String CTE =
            "WITH mov AS ("
            + " SELECT TO_CHAR(fr.fecha, 'YYYY-MM') AS mes, 'VENTA' AS origen,"
            + "   CASE WHEN COALESCE(fr.iva, 0) <> 0"
            + "        THEN COALESCE(fr.subtotal, 0) - COALESCE(fr.descuento, 0) ELSE 0 END AS base_gravada,"
            + "   CASE WHEN COALESCE(fr.iva, 0) = 0"
            + "        THEN COALESCE(fr.subtotal, 0) - COALESCE(fr.descuento, 0) ELSE 0 END AS base_cero,"
            + "   COALESCE(fr.iva, 0) AS iva"
            + " FROM factura_registro fr"
            + " WHERE COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND fr.fecha >= ? AND fr.fecha < ? AND (? = 0 OR COALESCE(fr.sucursal_id, 1) = ?)"
            + " UNION ALL"
            + " SELECT TO_CHAR(ncr.fecha_emision, 'YYYY-MM'), 'NC',"
            + "   CASE WHEN COALESCE(ncr.valor_iva, 0) <> 0"
            + "        THEN COALESCE(ncr.total_sin_impuestos, 0) ELSE 0 END,"
            + "   CASE WHEN COALESCE(ncr.valor_iva, 0) = 0"
            + "        THEN COALESCE(ncr.total_sin_impuestos, 0) ELSE 0 END,"
            + "   COALESCE(ncr.valor_iva, 0)"
            + " FROM nota_credito_registro ncr"
            + " WHERE COALESCE(ncr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND ncr.fecha_emision >= ? AND ncr.fecha_emision < ?"
            + "   AND (? = 0 OR COALESCE(ncr.sucursal_id, 1) = ?)"
            + " UNION ALL"
            + " SELECT TO_CHAR(fp.fecha, 'YYYY-MM'), 'COMPRA',"
            + "   COALESCE(fp.costo_sin_iva, 0) * COALESCE(fp.cantidad, 0), 0,"
            + "   COALESCE(fp.iva, 0) * COALESCE(fp.cantidad, 0)"
            + " FROM factura_proveedor fp"
            + " WHERE fp.fecha >= ? AND fp.fecha < ? AND (? = 0 OR COALESCE(fp.sucursal_id, 1) = ?)"
            + ") ";

    private static final String SELECT_MES =
            "SELECT mes,"
            + " SUM(CASE WHEN origen = 'VENTA' THEN base_gravada ELSE 0 END) AS ventas_base_gravada,"
            + " SUM(CASE WHEN origen = 'VENTA' THEN base_cero ELSE 0 END) AS ventas_base_cero,"
            + " SUM(CASE WHEN origen = 'VENTA' THEN iva ELSE 0 END) AS ventas_iva,"
            + " SUM(CASE WHEN origen = 'NC' THEN base_gravada ELSE 0 END) AS nc_base_gravada,"
            + " SUM(CASE WHEN origen = 'NC' THEN base_cero ELSE 0 END) AS nc_base_cero,"
            + " SUM(CASE WHEN origen = 'NC' THEN iva ELSE 0 END) AS nc_iva,"
            + " SUM(CASE WHEN origen = 'COMPRA' THEN base_gravada ELSE 0 END) AS compras_base,"
            + " SUM(CASE WHEN origen = 'COMPRA' THEN iva ELSE 0 END) AS compras_iva"
            + " FROM mov";

    @Override
    public PaginaResumenIva listar(LocalDate desde, LocalDate hasta, Integer sucursalId,
                                   String filtroMes, int page, int size) {
        int pagina = Math.max(1, page);
        int tamano = Math.max(1, size);
        LocalDate inicio = desde != null ? desde : LocalDate.of(1900, 1, 1);
        LocalDate fin = hasta != null ? hasta : LocalDate.of(2100, 12, 31);
        int sucursal = sucursalId != null ? sucursalId : 0;

        String whereMes = filtroMes != null && !filtroMes.trim().isBlank()
                ? " WHERE mes ILIKE ?" : "";
        List<Object> params = params(inicio, fin, sucursal);
        if (!whereMes.isEmpty()) params.add("%" + filtroMes.trim() + "%");

        try (Connection con = DatabaseConnection.getConnection()) {
            int total = contar(con, whereMes, params);
            List<ResumenIvaMes> filas = filas(con, whereMes, params, pagina, tamano);
            return new PaginaResumenIva(filas, total, pagina, tamano);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular el resumen de IVA", e);
            return new PaginaResumenIva(List.of(), 0, pagina, tamano);
        }
    }

    private static int contar(Connection con, String whereMes, List<Object> params) throws SQLException {
        String sql = CTE + "SELECT COUNT(*) FROM (SELECT mes FROM mov" + whereMes
                + " GROUP BY mes) x";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static List<ResumenIvaMes> filas(Connection con, String whereMes, List<Object> params,
                                             int pagina, int tamano) throws SQLException {
        String sql = CTE + SELECT_MES + whereMes
                + " GROUP BY mes ORDER BY mes DESC LIMIT ? OFFSET ?";
        List<ResumenIvaMes> filas = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            int idx = aplicar(ps, params);
            ps.setInt(idx++, tamano);
            ps.setInt(idx, (pagina - 1) * tamano);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ResumenIvaMes r = new ResumenIvaMes();
                    r.setMes(rs.getString("mes"));
                    r.setVentasBaseGravada(rs.getBigDecimal("ventas_base_gravada"));
                    r.setVentasBaseCero(rs.getBigDecimal("ventas_base_cero"));
                    r.setVentasIva(rs.getBigDecimal("ventas_iva"));
                    r.setNcBaseGravada(rs.getBigDecimal("nc_base_gravada"));
                    r.setNcBaseCero(rs.getBigDecimal("nc_base_cero"));
                    r.setNcIva(rs.getBigDecimal("nc_iva"));
                    r.setComprasBase(rs.getBigDecimal("compras_base"));
                    r.setComprasIva(rs.getBigDecimal("compras_iva"));
                    filas.add(r);
                }
            }
        }
        return filas;
    }

    private static List<Object> params(LocalDate desde, LocalDate hasta, int sucursal) {
        List<Object> params = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            params.add(desde.atStartOfDay());
            params.add(hasta.plusDays(1).atStartOfDay());
            params.add(sucursal);
            params.add(sucursal);
        }
        return params;
    }

    private static int aplicar(PreparedStatement ps, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) ps.setObject(idx++, p);
        return idx;
    }
}
