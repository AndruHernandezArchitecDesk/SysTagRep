package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.VentasClienteItem;
import com.vendex.model.VentasClienteReporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ventas por cliente con ranking, ticket promedio y última compra.
 *
 * <p>El monto del período usa la misma base que la clasificación ABC y las
 * ventas por producto: valor sin IVA de {@code factura_detalle} menos el valor
 * sin IVA de las notas de crédito no anuladas, excluyendo servicios
 * (código {@code 000} y descripción {@code SERVICIO LOGISTICO}) y comprobantes
 * anulados.</p>
 *
 * <p>Se listan todos los clientes, incluso los que no compraron en el período,
 * para poder detectar a quienes dejaron de comprar. La última compra y los
 * días sin comprar se calculan hasta el fin del rango ({@code hasta}) y solo
 * consideran facturas no anuladas.</p>
 */
public class VentasClienteReporteDAOPostgres implements VentasClienteReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(VentasClienteReporteDAO.class.getName());

    private static final String SQL =
            "WITH facturado AS ("
            + " SELECT fr.cliente_id AS cliente_id,"
            + "   SUM(COALESCE(fd.subtotal, fd.precio_total, fd.cantidad * fd.precio_unitario, 0))::numeric AS venta"
            + " FROM factura_detalle fd"
            + " JOIN factura_registro fr ON fr.id = fd.factura_registro_id"
            + " LEFT JOIN inventario i ON i.id = fd.inventario_id"
            + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, fr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + "   AND fr.cliente_id IS NOT NULL"
            + " GROUP BY fr.cliente_id"
            + "),"
            + " notas AS ("
            + " SELECT COALESCE(ncr.cliente_id, fr.cliente_id) AS cliente_id,"
            + "   SUM(-COALESCE(ncd.precio_total_sin_impuesto,"
            + "                ncd.cantidad * COALESCE(ncd.precio_unitario, 0) - COALESCE(ncd.descuento, 0), 0))::numeric AS venta"
            + " FROM nota_credito_detalle ncd"
            + " JOIN nota_credito_registro ncr ON ncr.id = ncd.nota_credito_id"
            + " LEFT JOIN factura_detalle fd ON fd.id = ncd.factura_detalle_id"
            + " LEFT JOIN factura_registro fr ON fr.id = COALESCE(ncr.factura_registro_id, fd.factura_registro_id)"
            + " LEFT JOIN inventario i ON i.id = COALESCE(ncd.inventario_id, fd.inventario_id)"
            + " WHERE COALESCE(ncr.fecha_emision, ncr.creado_en)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, ncr.sucursal_id, fr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(ncr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + "   AND COALESCE(ncr.cliente_id, fr.cliente_id) IS NOT NULL"
            + " GROUP BY COALESCE(ncr.cliente_id, fr.cliente_id)"
            + "),"
            + " facturas AS ("
            + " SELECT fr.cliente_id AS cliente_id, COUNT(*)::int AS facturas"
            + " FROM factura_registro fr"
            + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(fr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND fr.cliente_id IS NOT NULL"
            + " GROUP BY fr.cliente_id"
            + "),"
            + " ultimas AS ("
            + " SELECT fr.cliente_id AS cliente_id,"
            + "   MAX(COALESCE(fr.fecha, fr.fecha_registro))::date AS ultima"
            + " FROM factura_registro fr"
            + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date <= ?"
            + "   AND (? = 0 OR COALESCE(fr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND fr.cliente_id IS NOT NULL"
            + " GROUP BY fr.cliente_id"
            + ")"
            + " SELECT c.id AS cliente_id,"
            + "   COALESCE(NULLIF(TRIM(c.nombre), ''), '(Sin nombre)') AS nombre,"
            + "   COALESCE(TRIM(c.identificacion), '') AS identificacion,"
            + "   COALESCE(fa.facturas, 0) AS facturas,"
            + "   (COALESCE(f.venta, 0) + COALESCE(n.venta, 0))::numeric AS venta,"
            + "   u.ultima AS ultima_compra"
            + " FROM cliente c"
            + " LEFT JOIN facturas fa ON fa.cliente_id = c.id"
            + " LEFT JOIN facturado f ON f.cliente_id = c.id"
            + " LEFT JOIN notas n ON n.cliente_id = c.id"
            + " LEFT JOIN ultimas u ON u.cliente_id = c.id";

    @Override
    public VentasClienteReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                       String orden) {
        String ordenModo = normalizarOrden(orden);
        int sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : 0;
        LocalDate inicio = desde != null ? desde : LocalDate.now();
        LocalDate fin = hasta != null ? hasta : LocalDate.now();
        if (inicio.isAfter(fin)) {
            LocalDate tmp = inicio;
            inicio = fin;
            fin = tmp;
        }

        VentasClienteReporte resultado = new VentasClienteReporte();
        resultado.setOrden(ordenModo);

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(SQL)) {
            int p = 1;
            // facturado
            ps.setObject(p++, inicio);
            ps.setObject(p++, fin);
            ps.setInt(p++, sucursal);
            ps.setInt(p++, sucursal);
            // notas
            ps.setObject(p++, inicio);
            ps.setObject(p++, fin);
            ps.setInt(p++, sucursal);
            ps.setInt(p++, sucursal);
            // facturas
            ps.setObject(p++, inicio);
            ps.setObject(p++, fin);
            ps.setInt(p++, sucursal);
            ps.setInt(p++, sucursal);
            // ultimas
            ps.setObject(p++, fin);
            ps.setInt(p++, sucursal);
            ps.setInt(p++, sucursal);

            List<VentasClienteItem> items = new ArrayList<>();
            int totalFacturas = 0;
            BigDecimal totalVenta = BigDecimal.ZERO;
            int conCompras = 0;

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    VentasClienteItem item = new VentasClienteItem();
                    item.setClienteId(rs.getInt("cliente_id"));
                    item.setNombre(rs.getString("nombre"));
                    item.setIdentificacion(rs.getString("identificacion"));

                    int facturas = Math.max(0, rs.getInt("facturas"));
                    BigDecimal venta = nvl(rs.getBigDecimal("venta"))
                            .setScale(2, RoundingMode.HALF_UP);
                    item.setFacturas(facturas);
                    item.setVenta(venta);
                    item.setTicketPromedio(facturas > 0
                            ? venta.divide(BigDecimal.valueOf(facturas), 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

                    LocalDate ultima = rs.getObject("ultima_compra", LocalDate.class);
                    item.setUltimaCompra(ultima);
                    item.setDiasSinComprar(ultima != null
                            ? (int) Math.max(0, ChronoUnit.DAYS.between(ultima, fin))
                            : -1);

                    items.add(item);
                    totalFacturas += facturas;
                    totalVenta = totalVenta.add(venta);
                    if (facturas > 0) conCompras++;
                }
            }

            Comparator<VentasClienteItem> comparador;
            if ("INACTIVOS".equals(ordenModo)) {
                comparador = Comparator
                        .comparingInt(VentasClienteItem::getDiasSinComprar)
                        .reversed()
                        .thenComparing(VentasClienteItem::getVenta, Comparator.reverseOrder())
                        .thenComparing(i -> i.getNombre().toLowerCase(Locale.ROOT))
                        .thenComparingInt(VentasClienteItem::getClienteId);
            } else {
                comparador = Comparator
                        .comparing(VentasClienteItem::getVenta, Comparator.reverseOrder())
                        .thenComparing(Comparator.comparingInt(VentasClienteItem::getFacturas).reversed())
                        .thenComparing(i -> i.getNombre().toLowerCase(Locale.ROOT))
                        .thenComparingInt(VentasClienteItem::getClienteId);
            }
            items.sort(comparador);
            for (int i = 0; i < items.size(); i++) {
                items.get(i).setPosicion(i + 1);
            }

            totalVenta = totalVenta.setScale(2, RoundingMode.HALF_UP);
            resultado.setClientes(items.size());
            resultado.setClientesConCompras(conCompras);
            resultado.setClientesSinCompras(items.size() - conCompras);
            resultado.setTotalFacturas(totalFacturas);
            resultado.setTotalVenta(totalVenta);
            resultado.setTicketPromedio(totalFacturas > 0
                    ? totalVenta.divide(BigDecimal.valueOf(totalFacturas), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            resultado.setItems(items);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular las ventas por cliente", e);
        }
        return resultado;
    }

    private static String normalizarOrden(String orden) {
        return orden != null && "INACTIVOS".equalsIgnoreCase(orden.trim())
                ? "INACTIVOS" : "MEJORES";
    }

    private static BigDecimal nvl(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
