package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.CompraProveedorItem;
import com.vendex.model.ComprasProveedorReporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Compras por proveedor: suma {@code factura_proveedor.total_linea} (monto con
 * IVA), cuenta facturas distintas por proveedor y muestra el crédito pendiente
 * de {@code cuentas_por_pagar} ({@code estado='Pendiente'}, saldo
 * {@code total - adelanto}) registrado hasta la fecha de corte.
 *
 * <p>Compatible con esquemas legacy sin {@code sucursal_id} ni
 * {@code inventario_id} en {@code factura_proveedor}: en ese caso la sucursal
 * se deduce del lote de inventario que coincide con factura, proveedor y
 * código, y si no hay coincidencia usa la sucursal 1.</p>
 */
public class ComprasProveedorReporteDAOPostgres implements ComprasProveedorReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(ComprasProveedorReporteDAO.class.getName());

    @Override
    public ComprasProveedorReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta) {
        int sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : 0;
        LocalDate inicio = desde != null ? desde : LocalDate.now();
        LocalDate fin = hasta != null ? hasta : LocalDate.now();
        if (inicio.isAfter(fin)) {
            LocalDate tmp = inicio;
            inicio = fin;
            fin = tmp;
        }

        ComprasProveedorReporte reporte = new ComprasProveedorReporte();
        try (Connection con = DatabaseConnection.getConnection()) {
            boolean tieneSucursal = columnaExiste(con, "factura_proveedor", "sucursal_id");
            boolean tieneInventario = columnaExiste(con, "factura_proveedor", "inventario_id");
            boolean tieneCuentas = tablaExiste(con, "cuentas_por_pagar");

            String joinInv = "";
            String sucursalExpr;
            if (tieneSucursal && tieneInventario) {
                joinInv = " LEFT JOIN inventario inv ON inv.id = fp.inventario_id";
                sucursalExpr = "COALESCE(fp.sucursal_id, inv.sucursal_id, 1)";
            } else if (tieneSucursal) {
                sucursalExpr = "COALESCE(fp.sucursal_id, 1)";
            } else if (tieneInventario) {
                joinInv = " LEFT JOIN inventario inv ON inv.id = fp.inventario_id";
                sucursalExpr = "COALESCE(inv.sucursal_id, 1)";
            } else {
                sucursalExpr = "COALESCE((SELECT MIN(i2.sucursal_id) FROM inventario i2"
                        + " WHERE i2.numero_factura = fp.numero_factura"
                        + "   AND COALESCE(i2.proveedor_id, 0) = COALESCE(fp.proveedor_id, 0)"
                        + "   AND UPPER(TRIM(COALESCE(i2.codigo, ''))) ="
                        + "       UPPER(TRIM(COALESCE(NULLIF(TRIM(fp.codigo_manual), ''),"
                        + "                        NULLIF(TRIM(fp.codigo), ''), '')))), 1)";
            }

            String ctePendientes = "";
            String joinPendientes = "";
            if (tieneCuentas) {
                ctePendientes = ", pendientes AS ("
                        + " SELECT cpp.proveedor_id,"
                        + "   COALESCE(SUM(CASE"
                        + "     WHEN COALESCE(cpp.total, 0) - COALESCE(cpp.adelanto, 0) > 0"
                        + "     THEN COALESCE(cpp.total, 0) - COALESCE(cpp.adelanto, 0)"
                        + "     ELSE 0 END), 0) AS credito_pendiente"
                        + " FROM cuentas_por_pagar cpp"
                        + " LEFT JOIN inventario i ON i.id = cpp.inventario_id"
                        + " WHERE cpp.estado = 'Pendiente'"
                        + "   AND cpp.fecha_registro::date <= ?"
                        + "   AND (? = 0 OR COALESCE(i.sucursal_id, 1) = ?)"
                        + " GROUP BY cpp.proveedor_id"
                        + ")";
                joinPendientes = " LEFT JOIN pendientes pe ON pe.proveedor_id = a.proveedor_id";
            }

            String sql = "WITH compras AS ("
                    + " SELECT fp.id, fp.proveedor_id, fp.numero_factura,"
                    + "   COALESCE(fp.total_linea, 0) AS total,"
                    + "   fp.fecha,"
                    + "   " + sucursalExpr + " AS sucursal_id"
                    + " FROM factura_proveedor fp"
                    + joinInv
                    + " WHERE fp.fecha::date BETWEEN ? AND ?"
                    + "), agrupado AS ("
                    + " SELECT proveedor_id,"
                    + "   COUNT(DISTINCT CASE WHEN TRIM(COALESCE(numero_factura, '')) <> ''"
                    + "                      THEN TRIM(numero_factura)"
                    + "                      ELSE 'ID:' || id END) AS facturas,"
                    + "   COALESCE(SUM(total), 0) AS monto,"
                    + "   MAX(fecha)::date AS ultima_compra"
                    + " FROM compras"
                    + " WHERE (? = 0 OR sucursal_id = ?)"
                    + " GROUP BY proveedor_id"
                    + ")"
                    + ctePendientes
                    + " SELECT a.proveedor_id,"
                    + "   COALESCE(NULLIF(TRIM(p.nombre), ''), '(Sin proveedor)') AS proveedor,"
                    + "   COALESCE(TRIM(p.identificacion), '') AS identificacion,"
                    + "   a.facturas, a.monto,"
                    + (tieneCuentas ? "   COALESCE(pe.credito_pendiente, 0) AS credito_pendiente,"
                           : "   0::numeric AS credito_pendiente,")
                    + "   a.ultima_compra"
                    + " FROM agrupado a"
                    + " LEFT JOIN proveedor p ON p.id = a.proveedor_id"
                    + joinPendientes
                    + " ORDER BY a.monto DESC, proveedor ASC";

            List<CompraProveedorItem> items = new ArrayList<>();
            BigDecimal totalMonto = BigDecimal.ZERO;
            BigDecimal totalCredito = BigDecimal.ZERO;
            int totalFacturas = 0;
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                int idx = 1;
                ps.setObject(idx++, inicio);
                ps.setObject(idx++, fin);
                ps.setInt(idx++, sucursal);
                ps.setInt(idx++, sucursal);
                if (tieneCuentas) {
                    ps.setObject(idx++, fin);
                    ps.setInt(idx++, sucursal);
                    ps.setInt(idx, sucursal);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BigDecimal monto = nvl(rs.getBigDecimal("monto"))
                                .setScale(2, RoundingMode.HALF_UP);
                        BigDecimal credito = tieneCuentas
                                ? nvl(rs.getBigDecimal("credito_pendiente"))
                                        .setScale(2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

                        CompraProveedorItem item = new CompraProveedorItem();
                        item.setProveedorId(rs.getInt("proveedor_id"));
                        item.setProveedor(rs.getString("proveedor"));
                        item.setIdentificacion(rs.getString("identificacion"));
                        item.setFacturas(rs.getInt("facturas"));
                        item.setMonto(monto);
                        item.setCreditoPendiente(credito);
                        item.setUltimaCompra(rs.getObject("ultima_compra", LocalDate.class));
                        items.add(item);

                        totalMonto = totalMonto.add(monto);
                        totalCredito = totalCredito.add(credito);
                        totalFacturas += item.getFacturas();
                    }
                }
            }

            for (int i = 0; i < items.size(); i++) {
                items.get(i).setPosicion(i + 1);
            }
            reporte.setItems(items);
            reporte.setProveedores(items.size());
            reporte.setTotalFacturas(totalFacturas);
            reporte.setTotalMonto(totalMonto.setScale(2, RoundingMode.HALF_UP));
            reporte.setTotalCreditoPendiente(totalCredito.setScale(2, RoundingMode.HALF_UP));
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular compras por proveedor", e);
        }
        return reporte;
    }

    private static BigDecimal nvl(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static boolean columnaExiste(Connection con, String tabla, String columna)
            throws SQLException {
        DatabaseMetaData md = con.getMetaData();
        String t = tabla.toLowerCase(Locale.ROOT);
        String c = columna.toLowerCase(Locale.ROOT);
        for (String patron : new String[]{t, t.toUpperCase(Locale.ROOT)}) {
            try (ResultSet rs = md.getColumns(null, null, patron, null)) {
                while (rs.next()) {
                    String nombre = rs.getString("COLUMN_NAME");
                    if (nombre != null && nombre.equalsIgnoreCase(c)) return true;
                }
            }
        }
        return false;
    }

    private static boolean tablaExiste(Connection con, String tabla) throws SQLException {
        DatabaseMetaData md = con.getMetaData();
        for (String patron : new String[]{tabla.toLowerCase(Locale.ROOT),
                tabla.toUpperCase(Locale.ROOT)}) {
            try (ResultSet rs = md.getTables(null, null, patron, null)) {
                while (rs.next()) {
                    String nombre = rs.getString("TABLE_NAME");
                    if (nombre != null && nombre.equalsIgnoreCase(tabla)) return true;
                }
            }
        }
        return false;
    }
}
