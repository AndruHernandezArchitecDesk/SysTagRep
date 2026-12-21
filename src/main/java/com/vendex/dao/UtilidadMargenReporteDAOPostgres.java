package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.UtilidadMargenItem;
import com.vendex.model.UtilidadMargenReporte;
import com.vendex.reportes.MargenUtil;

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
 * Utilidad y margen por producto y por factura.
 *
 * <p>Usa la misma base de ventas netas que la clasificación ABC y las ventas
 * por producto: valor sin IVA de {@code factura_detalle} menos el valor sin
 * IVA de las notas de crédito no anuladas, excluyendo servicios (código
 * {@code 000} y descripción {@code SERVICIO LOGISTICO}) y comprobantes
 * anulados. El costo de venta valoriza la cantidad al
 * {@code costo_sin_iva} del lote de inventario y las notas de crédito
 * revierten cantidad, venta y costo.</p>
 *
 * <p>El margen se calcula con la misma fórmula del asistente de IA:
 * {@code (venta - costo) / venta * 100}, redondeado a un decimal HALF_UP
 * mediante {@link MargenUtil}. La vista por factura agrupa los movimientos
 * por la factura original; una nota de crédito del período se descuenta de su
 * factura aunque la factura sea de un período anterior, manteniendo los
 * totales iguales al resumen y a la vista por producto.</p>
 */
public class UtilidadMargenReporteDAOPostgres implements UtilidadMargenReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(UtilidadMargenReporteDAO.class.getName());

    private static final String CLAVE_VENTA =
            "CASE"
            + " WHEN i.id IS NOT NULL AND UPPER(TRIM(COALESCE(i.codigo, ''))) <> ''"
            + "      THEN UPPER(TRIM(i.codigo))"
            + " WHEN i.id IS NOT NULL THEN 'ID:' || i.id"
            + " ELSE 'FD:' || fd.id END";

    private static final String CLAVE_NC =
            "CASE"
            + " WHEN i.id IS NOT NULL AND UPPER(TRIM(COALESCE(i.codigo, ''))) <> ''"
            + "      THEN UPPER(TRIM(i.codigo))"
            + " WHEN i.id IS NOT NULL THEN 'ID:' || i.id"
            + " ELSE 'NC:' || ncd.id END";

    private static final String MOV_SQL =
            "WITH mov AS ("
            + " SELECT " + CLAVE_VENTA + " AS clave,"
            + "   COALESCE(NULLIF(TRIM(i.codigo), ''), NULLIF(TRIM(fd.codigo), '')) AS codigo,"
            + "   COALESCE(NULLIF(TRIM(i.descripcion), ''), NULLIF(TRIM(fd.descripcion), ''), '') AS descripcion,"
            + "   fr.id AS factura_id,"
            + "   COALESCE(fd.subtotal, fd.precio_total, fd.cantidad * fd.precio_unitario, 0)::numeric AS venta,"
            + "   fd.cantidad::numeric AS cantidad,"
            + "   (fd.cantidad * COALESCE(i.costo_sin_iva, 0))::numeric AS costo"
            + " FROM factura_detalle fd"
            + " JOIN factura_registro fr ON fr.id = fd.factura_registro_id"
            + " LEFT JOIN inventario i ON i.id = fd.inventario_id"
            + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, fr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + " UNION ALL"
            + " SELECT " + CLAVE_NC + " AS clave,"
            + "   COALESCE(NULLIF(TRIM(i.codigo), ''), NULLIF(TRIM(fd.codigo), '')) AS codigo,"
            + "   COALESCE(NULLIF(TRIM(i.descripcion), ''), NULLIF(TRIM(fd.descripcion), ''),"
            + "            NULLIF(TRIM(ncd.descripcion), ''), '') AS descripcion,"
            + "   COALESCE(ncr.factura_registro_id, fd.factura_registro_id) AS factura_id,"
            + "   -COALESCE(ncd.precio_total_sin_impuesto,"
            + "             ncd.cantidad * COALESCE(ncd.precio_unitario, 0) - COALESCE(ncd.descuento, 0), 0)::numeric AS venta,"
            + "   -ncd.cantidad::numeric AS cantidad,"
            + "   -(ncd.cantidad * COALESCE(i.costo_sin_iva, 0))::numeric AS costo"
            + " FROM nota_credito_detalle ncd"
            + " JOIN nota_credito_registro ncr ON ncr.id = ncd.nota_credito_id"
            + " LEFT JOIN factura_detalle fd ON fd.id = ncd.factura_detalle_id"
            + " LEFT JOIN inventario i ON i.id = COALESCE(ncd.inventario_id, fd.inventario_id)"
            + " WHERE COALESCE(ncr.fecha_emision, ncr.creado_en)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, ncr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(ncr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + ")";

    private static final String PRODUCTOS_SQL =
            MOV_SQL
            + " SELECT clave,"
            + "   MAX(codigo) AS codigo,"
            + "   MAX(descripcion) AS descripcion,"
            + "   COALESCE(SUM(cantidad), 0) AS cantidad,"
            + "   COALESCE(SUM(venta), 0) AS venta,"
            + "   COALESCE(SUM(costo), 0) AS costo"
            + " FROM mov"
            + " GROUP BY clave";

    private static final String FACTURAS_SQL =
            MOV_SQL
            + " SELECT m.factura_id,"
            + "   MAX(COALESCE(NULLIF(TRIM(fr.num_comprobante), ''), NULLIF(TRIM(fr.codigo), ''),"
            + "            'Factura #' || m.factura_id)) AS comprobante,"
            + "   MAX(COALESCE(fr.fecha, fr.fecha_registro)::date) AS fecha,"
            + "   MAX(COALESCE(NULLIF(TRIM(c.nombre), ''), '(Sin cliente)')) AS cliente,"
            + "   COALESCE(SUM(m.cantidad), 0) AS cantidad,"
            + "   COALESCE(SUM(m.venta), 0) AS venta,"
            + "   COALESCE(SUM(m.costo), 0) AS costo"
            + " FROM mov m"
            + " JOIN factura_registro fr ON fr.id = m.factura_id"
            + " LEFT JOIN cliente c ON c.id = fr.cliente_id"
            + " GROUP BY m.factura_id";

    @Override
    public UtilidadMargenReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                        String modo) {
        String modoNormalizado = normalizarModo(modo);
        int sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : 0;
        LocalDate inicio = desde != null ? desde : LocalDate.now();
        LocalDate fin = hasta != null ? hasta : LocalDate.now();
        if (inicio.isAfter(fin)) {
            LocalDate tmp = inicio;
            inicio = fin;
            fin = tmp;
        }

        UtilidadMargenReporte resultado = new UtilidadMargenReporte();
        resultado.setModo(modoNormalizado);

        try (Connection con = DatabaseConnection.getConnection()) {
            List<UtilidadMargenItem> productos = cargarProductos(con, sucursal, inicio, fin);
            List<UtilidadMargenItem> facturas = cargarFacturas(con, sucursal, inicio, fin);

            BigDecimal totalVenta = BigDecimal.ZERO;
            BigDecimal totalCosto = BigDecimal.ZERO;
            int totalUnidades = 0;
            for (UtilidadMargenItem item : productos) {
                totalVenta = totalVenta.add(item.getVenta());
                totalCosto = totalCosto.add(item.getCosto());
                totalUnidades += item.getUnidades();
            }
            totalVenta = totalVenta.setScale(2, RoundingMode.HALF_UP);
            totalCosto = totalCosto.setScale(2, RoundingMode.HALF_UP);
            BigDecimal totalUtilidad = totalVenta.subtract(totalCosto)
                    .setScale(2, RoundingMode.HALF_UP);

            resultado.setProductos(productos.size());
            resultado.setFacturas(facturas.size());
            resultado.setTotalUnidades(Math.max(0, totalUnidades));
            resultado.setTotalVenta(totalVenta);
            resultado.setTotalCosto(totalCosto);
            resultado.setTotalUtilidad(totalUtilidad);
            resultado.setMargenPct(MargenUtil.margenPct(totalVenta, totalCosto));
            resultado.setItems("FACTURA".equals(modoNormalizado) ? facturas : productos);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular la utilidad y margen", e);
        }
        return resultado;
    }

    private static List<UtilidadMargenItem> cargarProductos(Connection con, int sucursal,
                                                            LocalDate inicio, LocalDate fin)
            throws SQLException {
        List<UtilidadMargenItem> items = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(PRODUCTOS_SQL)) {
            parametros(ps, sucursal, inicio, fin);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal venta = nvl(rs.getBigDecimal("venta"))
                            .setScale(2, RoundingMode.HALF_UP);
                    BigDecimal costo = nvl(rs.getBigDecimal("costo"))
                            .setScale(2, RoundingMode.HALF_UP);
                    BigDecimal utilidad = venta.subtract(costo)
                            .setScale(2, RoundingMode.HALF_UP);

                    UtilidadMargenItem item = new UtilidadMargenItem();
                    String codigo = texto(rs.getString("codigo"));
                    String descripcion = texto(rs.getString("descripcion"));
                    item.setCodigo(codigo.isEmpty() ? "(sin código)" : codigo);
                    item.setDescripcion(descripcion.isEmpty() ? "(Sin descripción)" : descripcion);
                    item.setUnidades(nvl(rs.getBigDecimal("cantidad"))
                            .setScale(0, RoundingMode.HALF_UP).intValue());
                    item.setVenta(venta);
                    item.setCosto(costo);
                    item.setUtilidad(utilidad);
                    item.setMargenPct(MargenUtil.margenPct(venta, costo));
                    items.add(item);
                }
            }
        }

        items.sort(Comparator
                .comparing(UtilidadMargenItem::getUtilidad, Comparator.reverseOrder())
                .thenComparing(UtilidadMargenItem::getVenta, Comparator.reverseOrder())
                .thenComparing(i -> i.getDescripcion().toLowerCase(Locale.ROOT))
                .thenComparing(i -> i.getCodigo().toLowerCase(Locale.ROOT)));
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setPosicion(i + 1);
        }
        return items;
    }

    private static List<UtilidadMargenItem> cargarFacturas(Connection con, int sucursal,
                                                           LocalDate inicio, LocalDate fin)
            throws SQLException {
        List<UtilidadMargenItem> items = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(FACTURAS_SQL)) {
            parametros(ps, sucursal, inicio, fin);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal venta = nvl(rs.getBigDecimal("venta"))
                            .setScale(2, RoundingMode.HALF_UP);
                    BigDecimal costo = nvl(rs.getBigDecimal("costo"))
                            .setScale(2, RoundingMode.HALF_UP);
                    BigDecimal utilidad = venta.subtract(costo)
                            .setScale(2, RoundingMode.HALF_UP);

                    UtilidadMargenItem item = new UtilidadMargenItem();
                    item.setFacturaId(rs.getInt("factura_id"));
                    item.setCodigo(texto(rs.getString("comprobante")));
                    item.setDescripcion(texto(rs.getString("cliente")));
                    item.setFecha(rs.getObject("fecha", LocalDate.class));
                    item.setUnidades(nvl(rs.getBigDecimal("cantidad"))
                            .setScale(0, RoundingMode.HALF_UP).intValue());
                    item.setVenta(venta);
                    item.setCosto(costo);
                    item.setUtilidad(utilidad);
                    item.setMargenPct(MargenUtil.margenPct(venta, costo));
                    items.add(item);
                }
            }
        }

        items.sort(Comparator
                .comparing(UtilidadMargenItem::getFecha,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(i -> i.getCodigo(), String.CASE_INSENSITIVE_ORDER)
                .thenComparingInt(UtilidadMargenItem::getFacturaId));
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setPosicion(i + 1);
        }
        return items;
    }

    private static void parametros(PreparedStatement ps, int sucursal,
                                   LocalDate inicio, LocalDate fin) throws SQLException {
        ps.setObject(1, inicio);
        ps.setObject(2, fin);
        ps.setInt(3, sucursal);
        ps.setInt(4, sucursal);
        ps.setObject(5, inicio);
        ps.setObject(6, fin);
        ps.setInt(7, sucursal);
        ps.setInt(8, sucursal);
    }

    private static String normalizarModo(String modo) {
        return modo != null && "FACTURA".equalsIgnoreCase(modo.trim())
                ? "FACTURA" : "PRODUCTO";
    }

    private static BigDecimal nvl(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static String texto(String valor) {
        return valor != null ? valor.trim() : "";
    }
}
