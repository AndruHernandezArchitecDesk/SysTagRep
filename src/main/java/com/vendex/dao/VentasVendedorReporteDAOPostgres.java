package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.MetaVentaItem;
import com.vendex.model.Prestamo;
import com.vendex.model.VentasVendedorItem;
import com.vendex.model.VentasVendedorReporte;
import com.vendex.service.PrestamoService;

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
 * Ventas netas por vendedor (usuario emisor de la factura) y cumplimiento de
 * metas diarias/semanales.
 *
 * <p>La venta por vendedor usa la misma base que el resto de reportes de
 * ventas: valor sin IVA de {@code factura_detalle} menos notas de crédito no
 * anuladas, excluyendo servicios y comprobantes anulados. La nota de crédito
 * se atribuye al vendedor de la factura original; las ventas históricas sin
 * {@code usuario_id} se agrupan como {@code Sin vendedor}.</p>
 *
 * <p>Las metas se evalúan con exactamente la misma lógica que las alertas:
 * préstamos activos con meta configurada, período anterior completo (DIARIA =
 * ayer; SEMANAL = últimos 7 días terminando ayer), ventas totales de
 * {@link VentaResumenDAOPostgres#listarPorRango(LocalDate, LocalDate)} y
 * {@link PrestamoService#verificarMeta(Prestamo, LocalDate, LocalDate)}.
 * Las alertas no filtran por sucursal, por lo que las metas del reporte
 * tampoco se filtran para mostrar siempre los mismos números.</p>
 */
public class VentasVendedorReporteDAOPostgres implements VentasVendedorReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(VentasVendedorReporteDAO.class.getName());

    private static final String VENTAS_SQL =
            "WITH facturado AS ("
            + " SELECT COALESCE(fr.usuario_id, 0) AS usuario_id,"
            + "   SUM(COALESCE(fd.subtotal, fd.precio_total, fd.cantidad * fd.precio_unitario, 0))::numeric AS venta"
            + " FROM factura_detalle fd"
            + " JOIN factura_registro fr ON fr.id = fd.factura_registro_id"
            + " LEFT JOIN inventario i ON i.id = fd.inventario_id"
            + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, fr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + " GROUP BY COALESCE(fr.usuario_id, 0)"
            + "),"
            + " notas AS ("
            + " SELECT COALESCE(CASE WHEN fr.id IS NOT NULL THEN fr.usuario_id ELSE ncr.usuario_id END, 0) AS usuario_id,"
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
            + " GROUP BY COALESCE(CASE WHEN fr.id IS NOT NULL THEN fr.usuario_id ELSE ncr.usuario_id END, 0)"
            + "),"
            + " facturas AS ("
            + " SELECT COALESCE(fr.usuario_id, 0) AS usuario_id, COUNT(*)::int AS facturas"
            + " FROM factura_registro fr"
            + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(fr.sucursal_id, 1) = ?)"
            + "   AND COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
            + " GROUP BY COALESCE(fr.usuario_id, 0)"
            + "),"
            + " claves AS ("
            + " SELECT usuario_id FROM facturado"
            + " UNION"
            + " SELECT usuario_id FROM notas"
            + " UNION"
            + " SELECT usuario_id FROM facturas"
            + ")"
            + " SELECT k.usuario_id,"
            + "   CASE WHEN k.usuario_id = 0 THEN 'Sin vendedor'"
            + "        ELSE COALESCE(NULLIF(TRIM(COALESCE(u.nombre, '') || ' ' || COALESCE(u.apellido, '')), ''),"
            + "                      NULLIF(TRIM(u.username), ''),"
            + "                      'Usuario #' || k.usuario_id)"
            + "   END AS vendedor,"
            + "   COALESCE(fa.facturas, 0) AS facturas,"
            + "   (COALESCE(f.venta, 0) + COALESCE(n.venta, 0))::numeric AS venta"
            + " FROM claves k"
            + " LEFT JOIN usuarios u ON u.id = k.usuario_id"
            + " LEFT JOIN facturas fa ON fa.usuario_id = k.usuario_id"
            + " LEFT JOIN facturado f ON f.usuario_id = k.usuario_id"
            + " LEFT JOIN notas n ON n.usuario_id = k.usuario_id";

    private final PrestamoDAO prestamoDAO;
    private final PrestamoService prestamoService;

    public VentasVendedorReporteDAOPostgres() {
        this(new PrestamoDAOPostgres(), new PrestamoService());
    }

    public VentasVendedorReporteDAOPostgres(PrestamoDAO prestamoDAO,
                                            PrestamoService prestamoService) {
        this.prestamoDAO = prestamoDAO;
        this.prestamoService = prestamoService;
    }

    @Override
    public VentasVendedorReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta) {
        int sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : 0;
        LocalDate inicio = desde != null ? desde : LocalDate.now();
        LocalDate fin = hasta != null ? hasta : LocalDate.now();
        if (inicio.isAfter(fin)) {
            LocalDate tmp = inicio;
            inicio = fin;
            fin = tmp;
        }

        VentasVendedorReporte resultado = new VentasVendedorReporte();
        List<VentasVendedorItem> items = new ArrayList<>();
        int totalFacturas = 0;
        BigDecimal totalVenta = BigDecimal.ZERO;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(VENTAS_SQL)) {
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

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    VentasVendedorItem item = new VentasVendedorItem();
                    item.setUsuarioId(rs.getInt("usuario_id"));
                    item.setVendedor(rs.getString("vendedor"));
                    int facturas = Math.max(0, rs.getInt("facturas"));
                    BigDecimal venta = nvl(rs.getBigDecimal("venta"))
                            .setScale(2, RoundingMode.HALF_UP);
                    item.setFacturas(facturas);
                    item.setVenta(venta);
                    item.setTicketPromedio(facturas > 0
                            ? venta.divide(BigDecimal.valueOf(facturas), 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    items.add(item);
                    totalFacturas += facturas;
                    totalVenta = totalVenta.add(venta);
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular las ventas por vendedor", e);
        }

        items.sort(Comparator
                .comparing(VentasVendedorItem::getVenta, Comparator.reverseOrder())
                .thenComparing(Comparator.comparingInt(VentasVendedorItem::getFacturas).reversed())
                .thenComparing(i -> i.getVendedor().toLowerCase(Locale.ROOT))
                .thenComparingInt(VentasVendedorItem::getUsuarioId));
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setPosicion(i + 1);
        }

        totalVenta = totalVenta.setScale(2, RoundingMode.HALF_UP);
        int vendedores = (int) items.stream().filter(i -> i.getUsuarioId() > 0).count();
        resultado.setVendedores(vendedores);
        resultado.setTotalFacturas(totalFacturas);
        resultado.setTotalVenta(totalVenta);
        resultado.setTicketPromedio(totalFacturas > 0
                ? totalVenta.divide(BigDecimal.valueOf(totalFacturas), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        resultado.setItems(items);

        cargarMetas(resultado, LocalDate.now());
        return resultado;
    }

    /**
     * Replica la evaluación de {@code AlertaService.generarAlertasMetas()} usando
     * el mismo DAO de préstamos y el mismo servicio de verificación.
     */
    private void cargarMetas(VentasVendedorReporte resultado, LocalDate referencia) {
        resultado.setFechaReferenciaMetas(referencia);
        List<MetaVentaItem> metas = new ArrayList<>();
        int cumplidas = 0;
        int noCumplidas = 0;

        if (prestamoDAO != null && prestamoService != null) {
            List<Prestamo> prestamos;
            try {
                prestamos = prestamoDAO.listarPrestamosConMeta();
            } catch (Exception e) {
                prestamos = List.of();
            }
            for (Prestamo p : prestamos) {
                if (p.getMetaMonto() == null || p.getMetaPeriodicidad() == null) continue;
                try {
                    LocalDate[] rango = PrestamoService.rangoPeriodoAnterior(
                            p.getMetaPeriodicidad(), referencia);
                    Object[] res = prestamoService.verificarMeta(p, rango[0], rango[1]);
                    boolean cumplida = (Boolean) res[0];
                    BigDecimal ventas = nvl((BigDecimal) res[1]).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal meta = nvl((BigDecimal) res[2]).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal faltante = nvl((BigDecimal) res[3]).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal cumplimiento = meta.signum() > 0
                            ? ventas.multiply(BigDecimal.valueOf(100))
                                    .divide(meta, 2, RoundingMode.HALF_UP)
                            : (cumplida
                                    ? BigDecimal.valueOf(100).setScale(2, RoundingMode.HALF_UP)
                                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

                    MetaVentaItem item = new MetaVentaItem();
                    item.setPrestamoId(p.getId());
                    item.setEntidad(p.getEntidadNombre() != null && !p.getEntidadNombre().isBlank()
                            ? p.getEntidadNombre()
                            : "Préstamo #" + p.getId());
                    item.setPeriodicidad(p.getMetaPeriodicidad().trim().toUpperCase(Locale.ROOT));
                    item.setDesde(rango[0]);
                    item.setHasta(rango[1]);
                    item.setVentas(ventas);
                    item.setMeta(meta);
                    item.setFaltante(faltante);
                    item.setCumplimientoPct(cumplimiento);
                    item.setCumplida(cumplida);
                    metas.add(item);
                    if (cumplida) cumplidas++;
                    else noCumplidas++;
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "No se pudo evaluar la meta del préstamo " + p.getId(), e);
                }
            }
        }

        metas.sort(Comparator.comparingInt(MetaVentaItem::getPrestamoId));
        resultado.setMetas(metas);
        resultado.setMetasCumplidas(cumplidas);
        resultado.setMetasNoCumplidas(noCumplidas);
    }

    private static BigDecimal nvl(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
