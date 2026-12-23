package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.EvolucionCostoItem;
import com.vendex.model.EvolucionCostoReporte;
import com.vendex.reportes.VariacionCostoUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Evolución del costo por producto.
 *
 * <p>Las compras salen de {@code factura_proveedor} agrupadas por el código
 * real ({@code codigo_manual}, respaldo {@code codigo}) y excluyen servicios
 * ({@code 000}/{@code SERVICIO LOGISTICO}). El costo actual es el del lote
 * activo más reciente con stock en {@code inventario}; si el producto no tiene
 * lote activo con stock se usa el del último lote activo y, si tampoco existe,
 * el de la última compra del período. La compra anterior de referencia es el
 * último costo de compra distinto al actual; si todos coinciden, la compra
 * inmediatamente anterior. El historial muestra cada compra y su variación
 * contra la compra previa del mismo producto.</p>
 *
 * <p>Compatible con esquemas legacy sin {@code sucursal_id} ni
 * {@code inventario_id} en {@code factura_proveedor}.</p>
 */
public class EvolucionCostoReporteDAOPostgres implements EvolucionCostoReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(EvolucionCostoReporteDAO.class.getName());

    private static final String CODIGO_COMPRA =
            "UPPER(TRIM(COALESCE(NULLIF(TRIM(fp.codigo_manual), ''),"
            + " NULLIF(TRIM(fp.codigo), ''), '')))";

    @Override
    public EvolucionCostoReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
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

        EvolucionCostoReporte reporte = new EvolucionCostoReporte();
        reporte.setModo(modoNormalizado);
        try (Connection con = DatabaseConnection.getConnection()) {
            List<LineaCompra> lineas = cargarCompras(con, sucursal, inicio, fin);
            Map<String, BigDecimal> costoActualInventario = cargarCostoActualInventario(con, sucursal);

            Map<String, List<LineaCompra>> porCodigo = new LinkedHashMap<>();
            for (LineaCompra linea : lineas) {
                porCodigo.computeIfAbsent(linea.codigo, k -> new ArrayList<>()).add(linea);
            }

            List<EvolucionCostoItem> resumen = new ArrayList<>();
            Map<String, BigDecimal> costoActualPorCodigo = new HashMap<>();
            int conAlza = 0;
            int conBaja = 0;
            int sinCambio = 0;
            int sinReferencia = 0;

            for (Map.Entry<String, List<LineaCompra>> entry : porCodigo.entrySet()) {
                String codigo = entry.getKey();
                List<LineaCompra> compras = entry.getValue();
                if (compras.isEmpty()) continue;
                LineaCompra ultima = compras.get(compras.size() - 1);
                BigDecimal costoActual = costoActualInventario.get(codigo);
                if (costoActual == null) costoActual = ultima.costo;
                costoActual = costoActual.setScale(2, RoundingMode.HALF_UP);
                costoActualPorCodigo.put(codigo, costoActual);

                BigDecimal costoAnterior = null;
                for (int i = compras.size() - 1; i >= 0; i--) {
                    BigDecimal costo = compras.get(i).costo;
                    if (costo.compareTo(costoActual) != 0) {
                        costoAnterior = costo;
                        break;
                    }
                }
                if (costoAnterior == null && compras.size() >= 2) {
                    costoAnterior = compras.get(compras.size() - 2).costo;
                }
                if (costoAnterior != null) {
                    costoAnterior = costoAnterior.setScale(2, RoundingMode.HALF_UP);
                }

                BigDecimal variacion = VariacionCostoUtil.diferencia(costoActual, costoAnterior);
                BigDecimal variacionPct = VariacionCostoUtil.porcentaje(costoActual, costoAnterior);

                EvolucionCostoItem item = new EvolucionCostoItem();
                item.setCodigo(codigo);
                item.setDescripcion(descripcionResumen(compras));
                item.setFecha(ultima.fecha);
                item.setProveedor(ultima.proveedor);
                item.setFactura(ultima.factura);
                item.setCantidad(sumarCantidades(compras));
                item.setCompras(compras.size());
                item.setCostoUnitario(ultima.costo.setScale(2, RoundingMode.HALF_UP));
                item.setCostoActual(costoActual);
                item.setCostoAnterior(costoAnterior);
                item.setVariacion(variacion);
                item.setVariacionPct(variacionPct);
                resumen.add(item);

                if (variacion == null) sinReferencia++;
                else if (variacion.signum() > 0) conAlza++;
                else if (variacion.signum() < 0) conBaja++;
                else sinCambio++;
            }

            resumen.sort(Comparator
                    .comparing(EvolucionCostoItem::getVariacionPct,
                            Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(EvolucionCostoItem::getVariacion,
                            Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(EvolucionCostoItem::getCodigo,
                            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));

            List<EvolucionCostoItem> items;
            if ("HISTORIAL".equals(modoNormalizado)) {
                items = construirHistorial(lineas, costoActualPorCodigo);
            } else {
                items = resumen;
            }
            for (int i = 0; i < items.size(); i++) {
                items.get(i).setPosicion(i + 1);
            }

            reporte.setProductos(porCodigo.size());
            reporte.setCompras(lineas.size());
            reporte.setConAlza(conAlza);
            reporte.setConBaja(conBaja);
            reporte.setSinCambio(sinCambio);
            reporte.setSinReferencia(sinReferencia);
            reporte.setItems(items);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular la evolución de costos", e);
        }
        return reporte;
    }

    private static List<EvolucionCostoItem> construirHistorial(
            List<LineaCompra> lineas, Map<String, BigDecimal> costoActualPorCodigo) {
        List<EvolucionCostoItem> items = new ArrayList<>();
        Map<String, BigDecimal> costoPrevio = new HashMap<>();
        for (LineaCompra linea : lineas) {
            BigDecimal anterior = costoPrevio.get(linea.codigo);
            BigDecimal actual = linea.costo.setScale(2, RoundingMode.HALF_UP);
            BigDecimal anteriorRedondeado = anterior != null
                    ? anterior.setScale(2, RoundingMode.HALF_UP) : null;

            EvolucionCostoItem item = new EvolucionCostoItem();
            item.setCodigo(linea.codigo);
            item.setDescripcion(linea.descripcion);
            item.setFecha(linea.fecha);
            item.setProveedor(linea.proveedor);
            item.setFactura(linea.factura);
            item.setCantidad(linea.cantidad);
            item.setCostoUnitario(actual);
            BigDecimal costoActual = costoActualPorCodigo.get(linea.codigo);
            if (costoActual != null) item.setCostoActual(costoActual);
            item.setCostoAnterior(anteriorRedondeado);
            item.setVariacion(VariacionCostoUtil.diferencia(actual, anteriorRedondeado));
            item.setVariacionPct(VariacionCostoUtil.porcentaje(actual, anteriorRedondeado));
            items.add(item);
            costoPrevio.put(linea.codigo, linea.costo);
        }
        return items;
    }

    private static List<LineaCompra> cargarCompras(Connection con, int sucursal,
                                                   LocalDate inicio, LocalDate fin)
            throws SQLException {
        boolean tieneSucursal = columnaExiste(con, "factura_proveedor", "sucursal_id");
        boolean tieneInventario = columnaExiste(con, "factura_proveedor", "inventario_id");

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
                    + "   AND UPPER(TRIM(COALESCE(i2.codigo, ''))) = " + CODIGO_COMPRA + "), 1)";
        }

        String sql = "WITH compras AS ("
                + " SELECT fp.id,"
                + "   COALESCE(NULLIF(TRIM(fp.codigo_manual), ''),"
                + "            NULLIF(TRIM(fp.codigo), ''), '') AS codigo,"
                + "   COALESCE(TRIM(fp.descripcion), '') AS descripcion,"
                + "   COALESCE(NULLIF(TRIM(p.nombre), ''), '(Sin proveedor)') AS proveedor,"
                + "   COALESCE(NULLIF(TRIM(fp.numero_factura), ''), '') AS factura,"
                + "   COALESCE(fp.costo_sin_iva, 0) AS costo_sin_iva,"
                + "   COALESCE(fp.cantidad, 0) AS cantidad,"
                + "   fp.fecha,"
                + "   " + sucursalExpr + " AS sucursal_id"
                + " FROM factura_proveedor fp"
                + " LEFT JOIN proveedor p ON p.id = fp.proveedor_id"
                + joinInv
                + " WHERE fp.fecha::date BETWEEN ? AND ?"
                + "   AND " + CODIGO_COMPRA + " NOT IN ('', '000')"
                + "   AND UPPER(TRIM(COALESCE(fp.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
                + ")"
                + " SELECT id, codigo, descripcion, proveedor, factura, costo_sin_iva,"
                + "   cantidad, fecha, sucursal_id"
                + " FROM compras"
                + " WHERE (? = 0 OR sucursal_id = ?)"
                + " ORDER BY fecha ASC, id ASC";

        List<LineaCompra> lineas = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            int idx = 1;
            ps.setObject(idx++, inicio);
            ps.setObject(idx++, fin);
            ps.setInt(idx++, sucursal);
            ps.setInt(idx, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String codigo = normalizarCodigo(rs.getString("codigo"));
                    if (codigo.isEmpty() || "000".equals(codigo)) continue;
                    LineaCompra linea = new LineaCompra();
                    linea.id = rs.getLong("id");
                    linea.codigo = codigo;
                    linea.descripcion = texto(rs.getString("descripcion"));
                    linea.proveedor = texto(rs.getString("proveedor"));
                    linea.factura = texto(rs.getString("factura"));
                    linea.costo = nvl(rs.getBigDecimal("costo_sin_iva"));
                    linea.cantidad = Math.max(0, rs.getInt("cantidad"));
                    java.sql.Date fecha = rs.getDate("fecha");
                    linea.fecha = fecha != null ? fecha.toLocalDate() : null;
                    lineas.add(linea);
                }
            }
        }
        return lineas;
    }

    private static Map<String, BigDecimal> cargarCostoActualInventario(Connection con, int sucursal)
            throws SQLException {
        String sql = "SELECT cod, costo, fecha_ingreso, id, cantidad FROM ("
                + " SELECT UPPER(TRIM(i.codigo)) AS cod,"
                + "   COALESCE(i.costo_sin_iva, 0) AS costo,"
                + "   i.fecha_ingreso, i.id,"
                + "   COALESCE(i.cantidad, 0) AS cantidad,"
                + "   CASE WHEN COALESCE(i.cantidad, 0) > 0 THEN 0 ELSE 1 END AS prioridad,"
                + "   COALESCE(i.sucursal_id, 1) AS sucursal_id"
                + " FROM inventario i"
                + " WHERE TRIM(COALESCE(i.codigo, '')) <> ''"
                + "   AND COALESCE(i.estado, true) = true"
                + "   AND i.costo_sin_iva IS NOT NULL"
                + ") inv"
                + " WHERE (? = 0 OR sucursal_id = ?)"
                + " ORDER BY cod ASC, prioridad ASC, fecha_ingreso DESC NULLS LAST, id DESC";

        Map<String, BigDecimal> costos = new HashMap<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, sucursal);
            ps.setInt(2, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String codigo = normalizarCodigo(rs.getString("cod"));
                    if (codigo.isEmpty() || costos.containsKey(codigo)) continue;
                    costos.put(codigo, nvl(rs.getBigDecimal("costo")));
                }
            }
        }
        return costos;
    }

    private static String descripcionResumen(List<LineaCompra> compras) {
        for (int i = compras.size() - 1; i >= 0; i--) {
            String descripcion = compras.get(i).descripcion;
            if (!descripcion.isEmpty()) return descripcion;
        }
        return compras.isEmpty() ? "" : compras.get(0).codigo;
    }

    private static int sumarCantidades(List<LineaCompra> compras) {
        long total = 0;
        for (LineaCompra compra : compras) total += compra.cantidad;
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, total));
    }

    private static String normalizarModo(String modo) {
        return modo != null && "HISTORIAL".equalsIgnoreCase(modo.trim())
                ? "HISTORIAL" : "RESUMEN";
    }

    private static String normalizarCodigo(String codigo) {
        return codigo != null ? codigo.trim().toUpperCase(Locale.ROOT) : "";
    }

    private static String texto(String valor) {
        return valor != null ? valor.trim() : "";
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

    private static final class LineaCompra {
        long id;
        String codigo;
        String descripcion;
        String proveedor;
        String factura;
        BigDecimal costo;
        int cantidad;
        LocalDate fecha;
    }
}
