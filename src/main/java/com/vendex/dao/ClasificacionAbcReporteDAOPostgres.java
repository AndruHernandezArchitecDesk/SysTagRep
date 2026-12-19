package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.ClasificacionAbc;
import com.vendex.model.ClasificacionAbcItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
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
 * Calcula la clasificación ABC de productos por venta o utilidad del período.
 *
 * <p>Ventas: se toma el valor sin IVA de {@code factura_detalle} y se le resta
 * el valor sin IVA de las notas de crédito autorizadas del período. El costo de
 * venta es la cantidad por el {@code costo_sin_iva} del lote vendido; la
 * utilidad es venta menos costo. Se excluyen servicios y documentos anulados.
 * Se consideran productos con venta neta positiva.</p>
 *
 * <p>Los productos se ordenan por la métrica elegida de mayor a menor y se
 * calcula la participación y el acumulado sobre el total de esa métrica. Un
 * producto pertenece a la clase A si su acumulado previo está por debajo del
 * umbral A, a B si está por debajo de A+B y a C el resto. Así el primer
 * producto siempre es A aunque por sí solo supere el umbral A.</p>
 */
public class ClasificacionAbcReporteDAOPostgres implements ClasificacionAbcReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(ClasificacionAbcReporteDAO.class.getName());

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
            + ")"
            + " SELECT clave,"
            + "   MAX(codigo) AS codigo,"
            + "   MAX(descripcion) AS descripcion,"
            + "   COALESCE(SUM(venta), 0) AS venta,"
            + "   COALESCE(SUM(cantidad), 0) AS cantidad,"
            + "   COALESCE(SUM(costo), 0) AS costo"
            + " FROM mov"
            + " GROUP BY clave";

    @Override
    public ClasificacionAbc cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                   String metrica, int umbralA, int umbralB) {
        String modo = "UTILIDAD".equalsIgnoreCase(metrica != null ? metrica.trim() : "")
                ? "UTILIDAD" : "VENTA";
        int a = Math.max(1, Math.min(98, umbralA));
        int b = Math.max(1, Math.min(99 - a, umbralB));

        LocalDate inicio = desde != null ? desde : LocalDate.now().withDayOfYear(1);
        LocalDate fin = hasta != null ? hasta : LocalDate.now();
        if (inicio.isAfter(fin)) {
            LocalDate tmp = inicio;
            inicio = fin;
            fin = tmp;
        }
        int sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : 0;

        ClasificacionAbc resultado = new ClasificacionAbc();
        resultado.setMetrica(modo);
        resultado.setUmbralA(a);
        resultado.setUmbralB(b);

        try (Connection con = DatabaseConnection.getConnection()) {
            List<Producto> productos = cargarProductos(con, sucursal, inicio, fin);
            productos.sort(comparador(modo));

            BigDecimal totalVenta = BigDecimal.ZERO;
            BigDecimal totalUtilidad = BigDecimal.ZERO;
            for (Producto p : productos) {
                totalVenta = totalVenta.add(p.venta);
                totalUtilidad = totalUtilidad.add(p.utilidad);
            }
            totalVenta = totalVenta.setScale(2, RoundingMode.HALF_UP);
            totalUtilidad = totalUtilidad.setScale(2, RoundingMode.HALF_UP);

            BigDecimal denominador = "UTILIDAD".equals(modo) ? totalUtilidad : totalVenta;
            boolean hayBase = denominador.signum() > 0;
            BigDecimal cien = BigDecimal.valueOf(100);
            BigDecimal acumulado = BigDecimal.ZERO;
            int cantidadA = 0, cantidadB = 0, cantidadC = 0;

            List<ClasificacionAbcItem> items = new ArrayList<>();
            for (Producto p : productos) {
                BigDecimal valorMetrica = "UTILIDAD".equals(modo) ? p.utilidad : p.venta;
                BigDecimal pctPrevio = hayBase
                        ? acumulado.multiply(cien).divide(denominador, 6, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                BigDecimal participacion = hayBase
                        ? valorMetrica.multiply(cien).divide(denominador, 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                acumulado = acumulado.add(valorMetrica);
                BigDecimal pctAcumulado = hayBase
                        ? acumulado.multiply(cien).divide(denominador, 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;

                String clase;
                if (!hayBase) {
                    clase = "C";
                } else if (pctPrevio.compareTo(BigDecimal.valueOf(a)) < 0) {
                    clase = "A";
                } else if (pctPrevio.compareTo(BigDecimal.valueOf((long) a + b)) < 0) {
                    clase = "B";
                } else {
                    clase = "C";
                }
                switch (clase) {
                    case "A" -> cantidadA++;
                    case "B" -> cantidadB++;
                    default -> cantidadC++;
                }

                ClasificacionAbcItem item = new ClasificacionAbcItem();
                item.setClase(clase);
                item.setCodigo(p.codigo.isEmpty() ? "(sin código)" : p.codigo);
                item.setDescripcion(p.descripcion.isEmpty() ? "(Sin descripción)" : p.descripcion);
                item.setUnidades(p.cantidad.setScale(0, RoundingMode.HALF_UP).intValue());
                item.setVenta(p.venta.setScale(2, RoundingMode.HALF_UP));
                item.setUtilidad(p.utilidad.setScale(2, RoundingMode.HALF_UP));
                item.setParticipacion(participacion);
                item.setAcumulado(pctAcumulado);
                items.add(item);
            }

            resultado.setProductos(items.size());
            resultado.setClaseA(cantidadA);
            resultado.setClaseB(cantidadB);
            resultado.setClaseC(cantidadC);
            resultado.setTotalVenta(totalVenta);
            resultado.setTotalUtilidad(totalUtilidad);
            resultado.setItems(items);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular la clasificación ABC", e);
        }
        return resultado;
    }

    private static List<Producto> cargarProductos(Connection con, int sucursal,
                                                  LocalDate desde, LocalDate hasta)
            throws SQLException {
        List<Producto> productos = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(MOV_SQL)) {
            ps.setObject(1, desde);
            ps.setObject(2, hasta);
            ps.setInt(3, sucursal);
            ps.setInt(4, sucursal);
            ps.setObject(5, desde);
            ps.setObject(6, hasta);
            ps.setInt(7, sucursal);
            ps.setInt(8, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal venta = nvl(rs.getBigDecimal("venta"));
                    if (venta.signum() <= 0) continue;
                    BigDecimal costo = nvl(rs.getBigDecimal("costo"));
                    Producto p = new Producto();
                    p.codigo = texto(rs.getString("codigo"));
                    p.descripcion = texto(rs.getString("descripcion"));
                    p.cantidad = nvl(rs.getBigDecimal("cantidad"));
                    p.venta = venta;
                    p.utilidad = venta.subtract(costo);
                    productos.add(p);
                }
            }
        }
        return productos;
    }

    private static Comparator<Producto> comparador(String metrica) {
        Comparator<Producto> porMetrica = "UTILIDAD".equals(metrica)
                ? Comparator.comparing((Producto p) -> p.utilidad, Comparator.reverseOrder())
                : Comparator.comparing((Producto p) -> p.venta, Comparator.reverseOrder());
        return porMetrica
                .thenComparing(p -> p.descripcion.toLowerCase(Locale.ROOT))
                .thenComparing(p -> p.codigo.toLowerCase(Locale.ROOT));
    }

    private static BigDecimal nvl(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static String texto(String valor) {
        return valor != null ? valor.trim() : "";
    }

    private static final class Producto {
        String codigo = "";
        String descripcion = "";
        BigDecimal cantidad = BigDecimal.ZERO;
        BigDecimal venta = BigDecimal.ZERO;
        BigDecimal utilidad = BigDecimal.ZERO;
    }
}
