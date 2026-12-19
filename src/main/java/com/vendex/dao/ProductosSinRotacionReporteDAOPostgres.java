package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.ProductoSinRotacion;
import com.vendex.model.ProductoSinRotacionItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Arma el reporte de productos sin rotación.
 *
 * <p>Agrupa los lotes activos ({@code cantidad <> 0}) por producto, suma su
 * stock y su valor ({@code cantidad * costo_sin_iva}) y excluye los servicios.
 * Se listan los productos con stock mayor a cero que no tuvieron ventas netas
 * en los últimos N días: las facturas del período se restan con las notas de
 * crédito que reingresan stock. El costo inmovilizado es la suma del valor de
 * los lotes del producto; el costo unitario es ese valor dividido por el stock
 * (promedio ponderado).</p>
 */
public class ProductosSinRotacionReporteDAOPostgres implements ProductosSinRotacionReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(ProductosSinRotacionReporteDAO.class.getName());

    private static final String CLAVE_INV =
            "CASE WHEN UPPER(TRIM(COALESCE(i.codigo, ''))) = '' THEN 'ID:' || i.id"
            + " ELSE UPPER(TRIM(i.codigo)) END";

    private static final String PRODUCTOS_SQL =
            "SELECT i.id, i.codigo, i.descripcion, i.cantidad, i.costo_sin_iva,"
            + "   COALESCE(NULLIF(TRIM(s.nombre), ''), 'Sucursal ' || i.sucursal_id) AS sucursal,"
            + "   i.proveedor_id, COALESCE(NULLIF(TRIM(p.nombre), ''), '') AS proveedor,"
            + "   i.fecha_ingreso"
            + " FROM inventario i"
            + " LEFT JOIN sucursal s ON s.id = i.sucursal_id"
            + " LEFT JOIN proveedor p ON p.id = i.proveedor_id"
            + " WHERE i.estado = true"
            + "   AND i.cantidad <> 0"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + "   AND (? = 0 OR i.sucursal_id = ?)"
            + " ORDER BY i.id ASC";

    private static final String VENTAS_SQL =
            "SELECT " + CLAVE_INV + " AS clave,"
            + "   COALESCE(SUM(fd.cantidad), 0) AS cantidad"
            + " FROM factura_detalle fd"
            + " JOIN factura_registro fr ON fr.id = fd.factura_registro_id"
            + " JOIN inventario i ON i.id = fd.inventario_id"
            + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, fr.sucursal_id, 1) = ?)"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + " GROUP BY 1";

    private static final String NC_SQL =
            "SELECT " + CLAVE_INV + " AS clave,"
            + "   COALESCE(SUM(ncd.cantidad), 0) AS cantidad"
            + " FROM nota_credito_detalle ncd"
            + " JOIN nota_credito_registro ncr ON ncr.id = ncd.nota_credito_id"
            + " LEFT JOIN factura_detalle fd ON fd.id = ncd.factura_detalle_id"
            + " JOIN inventario i ON i.id = COALESCE(ncd.inventario_id, fd.inventario_id)"
            + " WHERE ncr.reingresa_stock = true"
            + "   AND COALESCE(ncr.fecha_emision, ncr.creado_en)::date BETWEEN ? AND ?"
            + "   AND (? = 0 OR COALESCE(i.sucursal_id, ncr.sucursal_id, 1) = ?)"
            + "   AND UPPER(TRIM(COALESCE(i.codigo, ''))) <> '000'"
            + "   AND UPPER(TRIM(COALESCE(i.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
            + " GROUP BY 1";

    @Override
    public ProductoSinRotacion cargar(Integer sucursalId, int dias) {
        int ventana = Math.max(1, dias);
        int sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : 0;
        LocalDate hoy = LocalDate.now();
        LocalDate desde = hoy.minusDays(ventana - 1L);

        ProductoSinRotacion resultado = new ProductoSinRotacion();
        resultado.setDias(ventana);

        try (Connection con = DatabaseConnection.getConnection()) {
            Map<String, Acumulado> productos = cargarProductos(con, sucursal);
            Map<String, Integer> ventas = cargarVentas(con, sucursal, desde, hoy);

            List<ProductoSinRotacionItem> items = new ArrayList<>();
            int unidades = 0;
            BigDecimal costoTotal = BigDecimal.ZERO;

            for (Acumulado a : productos.values()) {
                if (a.stock <= 0) continue;
                if (ventas.getOrDefault(a.clave, 0) > 0) continue;

                BigDecimal valor = a.valor != null ? a.valor : BigDecimal.ZERO;
                BigDecimal unitario = valor.divide(BigDecimal.valueOf(a.stock), 4, RoundingMode.HALF_UP);

                ProductoSinRotacionItem item = new ProductoSinRotacionItem();
                item.setCodigo(a.codigo.isEmpty() ? "(sin código)" : a.codigo);
                item.setDescripcion(a.descripcion.isEmpty() ? "(Sin descripción)" : a.descripcion);
                String proveedor = a.proveedorHabitual();
                item.setProveedor(proveedor.isEmpty() ? "(Sin proveedor)" : proveedor);
                item.setSucursal(a.sucursalVisible());
                item.setLotes(a.lotes);
                item.setStock(a.stock);
                item.setCostoUnitario(unitario);
                item.setCostoInmovilizado(valor.setScale(2, RoundingMode.HALF_UP));
                items.add(item);

                unidades += a.stock;
                costoTotal = costoTotal.add(valor);
            }

            items.sort(Comparator
                    .comparing(ProductoSinRotacionItem::getCostoInmovilizado,
                            Comparator.reverseOrder())
                    .thenComparing(i -> i.getDescripcion().toLowerCase(Locale.ROOT))
                    .thenComparing(i -> i.getCodigo().toLowerCase(Locale.ROOT)));

            resultado.setProductos(items.size());
            resultado.setUnidades(unidades);
            resultado.setCostoInmovilizado(costoTotal.setScale(2, RoundingMode.HALF_UP));
            resultado.setItems(items);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular los productos sin rotación", e);
        }
        return resultado;
    }

    private static Map<String, Acumulado> cargarProductos(Connection con, int sucursal)
            throws SQLException {
        Map<String, Acumulado> map = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement(PRODUCTOS_SQL)) {
            ps.setInt(1, sucursal);
            ps.setInt(2, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    String codigo = normalizar(rs.getString("codigo"));
                    String clave = codigo.isEmpty() ? "ID:" + id : codigo;
                    Acumulado a = map.computeIfAbsent(clave, k -> new Acumulado(k));

                    int cantidad = rs.getInt("cantidad");
                    BigDecimal costo = rs.getBigDecimal("costo_sin_iva");
                    if (costo == null) costo = BigDecimal.ZERO;
                    a.stock += cantidad;
                    a.lotes++;
                    a.valor = a.valor.add(costo.multiply(BigDecimal.valueOf(cantidad)));

                    LocalDateTime fecha = fechaHora(rs.getTimestamp("fecha_ingreso"));
                    String descripcion = texto(rs.getString("descripcion"));
                    String sucursalNombre = texto(rs.getString("sucursal"));
                    if (!sucursalNombre.isEmpty()) a.sucursales.add(sucursalNombre);

                    if (masReciente(fecha, id, a.fechaUltimo, a.idUltimo)) {
                        a.fechaUltimo = fecha;
                        a.idUltimo = id;
                        a.codigo = codigo;
                        a.descripcion = descripcion;
                        a.sucursalUltima = sucursalNombre;
                    }

                    int proveedorId = rs.getInt("proveedor_id");
                    if (rs.wasNull()) proveedorId = 0;
                    String proveedor = texto(rs.getString("proveedor"));
                    if (proveedorId > 0 && !proveedor.isEmpty()) {
                        String key = proveedorId + "|" + proveedor;
                        ProveedorConteo pc = a.proveedores.computeIfAbsent(key,
                                k -> new ProveedorConteo(proveedor));
                        pc.conteo++;
                        if (masReciente(fecha, id, pc.fechaUltimo, pc.idUltimo)) {
                            pc.fechaUltimo = fecha;
                            pc.idUltimo = id;
                        }
                    }
                }
            }
        }
        return map;
    }

    private static Map<String, Integer> cargarVentas(Connection con, int sucursal,
                                                      LocalDate desde, LocalDate hasta)
            throws SQLException {
        Map<String, Integer> ventas = new HashMap<>();
        leerCantidades(con, VENTAS_SQL, sucursal, desde, hasta, ventas, 1);
        leerCantidades(con, NC_SQL, sucursal, desde, hasta, ventas, -1);
        return ventas;
    }

    private static void leerCantidades(Connection con, String sql, int sucursal,
                                       LocalDate desde, LocalDate hasta,
                                       Map<String, Integer> destino, int signo)
            throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, desde);
            ps.setObject(2, hasta);
            ps.setInt(3, sucursal);
            ps.setInt(4, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String clave = rs.getString("clave");
                    int cantidad = entero(rs.getBigDecimal("cantidad"));
                    if (clave == null) continue;
                    if (signo > 0) destino.merge(clave, cantidad, Integer::sum);
                    else destino.merge(clave, -cantidad, Integer::sum);
                }
            }
        }
    }

    private static boolean masReciente(LocalDateTime fechaNueva, int idNuevo,
                                       LocalDateTime fechaActual, int idActual) {
        if (fechaActual == null && fechaNueva != null) return true;
        if (fechaActual != null && fechaNueva == null) return false;
        if (fechaNueva != null) {
            int cmp = fechaNueva.compareTo(fechaActual);
            if (cmp != 0) return cmp > 0;
        }
        return idNuevo > idActual;
    }

    private static String normalizar(String valor) {
        return valor != null ? valor.trim().toUpperCase(Locale.ROOT) : "";
    }

    private static String texto(String valor) {
        return valor != null ? valor.trim() : "";
    }

    private static int entero(BigDecimal valor) {
        return valor != null ? valor.setScale(0, RoundingMode.HALF_UP).intValue() : 0;
    }

    private static LocalDateTime fechaHora(Timestamp ts) {
        return ts != null ? ts.toLocalDateTime() : null;
    }

    private static final class Acumulado {
        final String clave;
        int stock;
        int lotes;
        BigDecimal valor = BigDecimal.ZERO;
        String codigo = "";
        String descripcion = "";
        String sucursalUltima = "";
        LocalDateTime fechaUltimo;
        int idUltimo = -1;
        final Set<String> sucursales = new LinkedHashSet<>();
        final Map<String, ProveedorConteo> proveedores = new LinkedHashMap<>();

        Acumulado(String clave) {
            this.clave = clave;
        }

        String proveedorHabitual() {
            ProveedorConteo mejor = null;
            for (ProveedorConteo pc : proveedores.values()) {
                if (mejor == null) {
                    mejor = pc;
                    continue;
                }
                if (pc.conteo > mejor.conteo) {
                    mejor = pc;
                } else if (pc.conteo == mejor.conteo
                        && masReciente(pc.fechaUltimo, pc.idUltimo, mejor.fechaUltimo, mejor.idUltimo)) {
                    mejor = pc;
                }
            }
            return mejor != null ? mejor.nombre : "";
        }

        String sucursalVisible() {
            if (sucursales.size() <= 1) return sucursalUltima;
            return "Varias";
        }
    }

    private static final class ProveedorConteo {
        final String nombre;
        int conteo;
        LocalDateTime fechaUltimo;
        int idUltimo = -1;

        ProveedorConteo(String nombre) {
            this.nombre = nombre;
        }
    }
}
