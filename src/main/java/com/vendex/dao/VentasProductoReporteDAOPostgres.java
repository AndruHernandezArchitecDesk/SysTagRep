package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.VentasProductoItem;
import com.vendex.model.VentasProductoReporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ventas netas por producto, marca o grupo.
 *
 * <p>Toma el valor sin IVA de {@code factura_detalle} del período y le resta
 * el valor sin IVA de las notas de crédito no anuladas, con la misma base que
 * la clasificación ABC y el reporte de ventas. Excluye servicios
 * (código {@code 000} y descripción {@code SERVICIO LOGISTICO}) y comprobantes
 * anulados.</p>
 *
 * <p>Los productos se identifican por {@code UPPER(TRIM(codigo))}; los lotes
 * sin código se agrupan por separado con {@code ID:<id>}. En agrupación por
 * marca o grupo se usa el lote de inventario vendido; sin marca o grupo se
 * muestran como {@code (Sin marca)} y {@code (Sin grupo)}.</p>
 */
public class VentasProductoReporteDAOPostgres implements VentasProductoReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(VentasProductoReporteDAO.class.getName());

    private static final String MOV_SQL =
            "WITH mov AS ("
            + " SELECT"
            + "   CASE"
            + "     WHEN i.id IS NOT NULL AND UPPER(TRIM(COALESCE(i.codigo, ''))) <> ''"
            + "       THEN UPPER(TRIM(i.codigo))"
            + "     WHEN i.id IS NOT NULL THEN 'ID:' || i.id"
            + "     ELSE 'FD:' || fd.id END AS producto_clave,"
            + "   COALESCE(NULLIF(TRIM(i.codigo), ''), NULLIF(TRIM(fd.codigo), '')) AS codigo,"
            + "   COALESCE(NULLIF(TRIM(i.descripcion), ''), NULLIF(TRIM(fd.descripcion), ''), '') AS descripcion,"
            + "   CASE WHEN i.marca_id IS NOT NULL THEN 'M:' || i.marca_id ELSE 'M:0' END AS marca_clave,"
            + "   CASE WHEN NULLIF(TRIM(m.nombre), '') IS NOT NULL THEN TRIM(m.nombre)"
            + "        ELSE '(Sin marca)' END AS marca_nombre,"
            + "   CASE WHEN i.grupo_id IS NOT NULL THEN 'G:' || i.grupo_id ELSE 'G:0' END AS grupo_clave,"
            + "   CASE WHEN NULLIF(TRIM(g.nombre), '') IS NOT NULL THEN TRIM(g.nombre)"
            + "        ELSE '(Sin grupo)' END AS grupo_nombre,"
            + "   COALESCE(fd.subtotal, fd.precio_total, fd.cantidad * fd.precio_unitario, 0)::numeric AS venta,"
            + "   fd.cantidad::numeric AS cantidad"
            + " FROM factura_detalle fd"
            + " JOIN factura_registro fr ON fr.id = fd.factura_registro_id"
            + " LEFT JOIN inventario i ON i.id = fd.inventario_id"
            + " LEFT JOIN marca m ON m.id = i.marca_id"
            + " LEFT JOIN grupo g ON g.id = i.grupo_id"
            + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, fr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + " UNION ALL"
            + " SELECT"
            + "   CASE"
            + "     WHEN i.id IS NOT NULL AND UPPER(TRIM(COALESCE(i.codigo, ''))) <> ''"
            + "       THEN UPPER(TRIM(i.codigo))"
            + "     WHEN i.id IS NOT NULL THEN 'ID:' || i.id"
            + "     ELSE 'NC:' || ncd.id END AS producto_clave,"
            + "   COALESCE(NULLIF(TRIM(i.codigo), ''), NULLIF(TRIM(fd.codigo), '')) AS codigo,"
            + "   COALESCE(NULLIF(TRIM(i.descripcion), ''), NULLIF(TRIM(fd.descripcion), ''),"
            + "            NULLIF(TRIM(ncd.descripcion), ''), '') AS descripcion,"
            + "   CASE WHEN i.marca_id IS NOT NULL THEN 'M:' || i.marca_id ELSE 'M:0' END AS marca_clave,"
            + "   CASE WHEN NULLIF(TRIM(m.nombre), '') IS NOT NULL THEN TRIM(m.nombre)"
            + "        ELSE '(Sin marca)' END AS marca_nombre,"
            + "   CASE WHEN i.grupo_id IS NOT NULL THEN 'G:' || i.grupo_id ELSE 'G:0' END AS grupo_clave,"
            + "   CASE WHEN NULLIF(TRIM(g.nombre), '') IS NOT NULL THEN TRIM(g.nombre)"
            + "        ELSE '(Sin grupo)' END AS grupo_nombre,"
            + "   -COALESCE(ncd.precio_total_sin_impuesto,"
            + "             ncd.cantidad * COALESCE(ncd.precio_unitario, 0) - COALESCE(ncd.descuento, 0), 0)::numeric AS venta,"
            + "   -ncd.cantidad::numeric AS cantidad"
            + " FROM nota_credito_detalle ncd"
            + " JOIN nota_credito_registro ncr ON ncr.id = ncd.nota_credito_id"
            + " LEFT JOIN factura_detalle fd ON fd.id = ncd.factura_detalle_id"
            + " LEFT JOIN inventario i ON i.id = COALESCE(ncd.inventario_id, fd.inventario_id)"
            + " LEFT JOIN marca m ON m.id = i.marca_id"
            + " LEFT JOIN grupo g ON g.id = i.grupo_id"
            + " WHERE COALESCE(ncr.fecha_emision, ncr.creado_en)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, ncr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(ncr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + ")";

    @Override
    public VentasProductoReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                        String agrupacion, String orden) {
        String modo = normalizarAgrupacion(agrupacion);
        String ordenModo = normalizarOrden(orden);
        int sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : 0;
        LocalDate inicio = desde != null ? desde : LocalDate.now();
        LocalDate fin = hasta != null ? hasta : LocalDate.now();
        if (inicio.isAfter(fin)) {
            LocalDate tmp = inicio;
            inicio = fin;
            fin = tmp;
        }

        VentasProductoReporte resultado = new VentasProductoReporte();
        resultado.setAgrupacion(modo);
        resultado.setOrden(ordenModo);

        String claveExpr;
        String codigoExpr;
        String descripcionExpr;
        switch (modo) {
            case "MARCA" -> {
                claveExpr = "marca_clave";
                codigoExpr = "''::text";
                descripcionExpr = "marca_nombre";
            }
            case "GRUPO" -> {
                claveExpr = "grupo_clave";
                codigoExpr = "''::text";
                descripcionExpr = "grupo_nombre";
            }
            default -> {
                claveExpr = "producto_clave";
                codigoExpr = "codigo";
                descripcionExpr = "descripcion";
            }
        }

        String sql = MOV_SQL
                + " SELECT " + claveExpr + " AS clave,"
                + "   MAX(" + codigoExpr + ") AS codigo,"
                + "   MAX(" + descripcionExpr + ") AS descripcion,"
                + "   COALESCE(SUM(cantidad), 0) AS cantidad,"
                + "   COALESCE(SUM(venta), 0) AS venta"
                + " FROM mov"
                + " GROUP BY " + claveExpr;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, inicio);
            ps.setObject(2, fin);
            ps.setInt(3, sucursal);
            ps.setInt(4, sucursal);
            ps.setObject(5, inicio);
            ps.setObject(6, fin);
            ps.setInt(7, sucursal);
            ps.setInt(8, sucursal);

            List<VentasProductoItem> items = new ArrayList<>();
            BigDecimal totalVenta = BigDecimal.ZERO;
            BigDecimal totalUnidades = BigDecimal.ZERO;
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal cantidad = nvl(rs.getBigDecimal("cantidad"));
                    BigDecimal venta = nvl(rs.getBigDecimal("venta"));

                    VentasProductoItem item = new VentasProductoItem();
                    String codigo = texto(rs.getString("codigo"));
                    String descripcion = texto(rs.getString("descripcion"));
                    if ("PRODUCTO".equals(modo)) {
                        item.setCodigo(codigo.isEmpty() ? "(sin código)" : codigo);
                        item.setDescripcion(descripcion.isEmpty() ? "(Sin descripción)" : descripcion);
                    } else {
                        item.setCodigo("");
                        item.setDescripcion(descripcion.isEmpty()
                                ? ("MARCA".equals(modo) ? "(Sin marca)" : "(Sin grupo)")
                                : descripcion);
                    }
                    item.setUnidades(cantidad.setScale(0, RoundingMode.HALF_UP).intValue());
                    item.setVenta(venta.setScale(2, RoundingMode.HALF_UP));
                    items.add(item);

                    totalUnidades = totalUnidades.add(cantidad);
                    totalVenta = totalVenta.add(venta);
                }
            }

            Comparator<VentasProductoItem> porUnidades = "ASC".equals(ordenModo)
                    ? Comparator.comparingInt(VentasProductoItem::getUnidades)
                    : Comparator.comparingInt(VentasProductoItem::getUnidades).reversed();
            Comparator<VentasProductoItem> porVenta = "ASC".equals(ordenModo)
                    ? Comparator.comparing(VentasProductoItem::getVenta)
                    : Comparator.comparing(VentasProductoItem::getVenta).reversed();
            items.sort(porUnidades
                    .thenComparing(porVenta)
                    .thenComparing(i -> i.getDescripcion().toLowerCase(Locale.ROOT))
                    .thenComparing(i -> i.getCodigo().toLowerCase(Locale.ROOT)));

            for (int i = 0; i < items.size(); i++) {
                items.get(i).setPosicion(i + 1);
            }

            resultado.setRegistros(items.size());
            resultado.setTotalUnidades(totalUnidades.setScale(0, RoundingMode.HALF_UP).intValue());
            resultado.setTotalVenta(totalVenta.setScale(2, RoundingMode.HALF_UP));
            resultado.setItems(items);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular las ventas por producto", e);
        }
        return resultado;
    }

    private static String normalizarAgrupacion(String agrupacion) {
        if (agrupacion == null) return "PRODUCTO";
        String valor = agrupacion.trim().toUpperCase(Locale.ROOT);
        return switch (valor) {
            case "MARCA", "GRUPO" -> valor;
            default -> "PRODUCTO";
        };
    }

    private static String normalizarOrden(String orden) {
        return orden != null && "ASC".equalsIgnoreCase(orden.trim()) ? "ASC" : "DESC";
    }

    private static BigDecimal nvl(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static String texto(String valor) {
        return valor != null ? valor.trim() : "";
    }
}
