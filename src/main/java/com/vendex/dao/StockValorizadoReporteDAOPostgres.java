package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.StockValorizado;
import com.vendex.model.StockValorizadoItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Calcula el stock valorizado lote a lote.
 *
 * <p>Cada fila de {@code inventario} es un lote de compra con su propio
 * {@code costo_sin_iva}; las ventas descuentan la cantidad del lote vendido.
 * Por eso el valor de las existencias es la suma de {@code cantidad * costo} de
 * los lotes activos, incluyendo los lotes con cantidad negativa (faltantes),
 * para que el total cuadre con las compras menos las ventas. El costo unitario
 * mostrado es el promedio ponderado resultante (valor total / unidades).</p>
 */
public class StockValorizadoReporteDAOPostgres implements StockValorizadoReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(StockValorizadoReporteDAO.class.getName());

    private static final String BASE =
            "WITH base AS ("
            + " SELECT i.id, i.codigo, i.descripcion, i.cantidad, i.sucursal_id,"
            + "   COALESCE(i.costo_sin_iva, 0) AS costo,"
            + "   COALESCE(NULLIF(TRIM(m.nombre), ''), '') AS marca,"
            + "   COALESCE(NULLIF(TRIM(g.nombre), ''), '') AS grupo,"
            + "   COALESCE(NULLIF(TRIM(s.nombre), ''), 'Sucursal ' || i.sucursal_id,"
            + "            '(Sin sucursal)') AS sucursal"
            + " FROM inventario i"
            + " LEFT JOIN marca m ON m.id = i.marca_id"
            + " LEFT JOIN grupo g ON g.id = i.grupo_id"
            + " LEFT JOIN sucursal s ON s.id = i.sucursal_id"
            + " WHERE i.estado = true"
            + "   AND i.cantidad <> 0"
            + "   AND (? = 0 OR i.sucursal_id = ?)"
            + ") ";

    private static final String POR_PRODUCTO =
            BASE
            + "SELECT MAX(NULLIF(TRIM(codigo), '')) AS codigo,"
            + "   COALESCE(MAX(descripcion), '') AS descripcion,"
            + "   CASE WHEN COUNT(DISTINCT NULLIF(marca, '')) > 1 THEN 'Varias'"
            + "        ELSE COALESCE(MAX(NULLIF(marca, '')), '') END AS marca,"
            + "   CASE WHEN COUNT(DISTINCT NULLIF(grupo, '')) > 1 THEN 'Varios'"
            + "        ELSE COALESCE(MAX(NULLIF(grupo, '')), '') END AS grupo,"
            + "   CASE WHEN COUNT(DISTINCT sucursal_id) > 1 THEN 'Varias'"
            + "        ELSE MAX(sucursal) END AS sucursal,"
            + "   COUNT(*) AS lotes,"
            + "   SUM(cantidad) AS cantidad,"
            + "   SUM(cantidad * costo) AS valor"
            + " FROM base"
            + " GROUP BY COALESCE(NULLIF(UPPER(TRIM(codigo)), ''), 'ID:' || id)"
            + " ORDER BY valor DESC, descripcion ASC";

    private static final String POR_MARCA =
            BASE
            + "SELECT '' AS codigo,"
            + "   COALESCE(MAX(NULLIF(marca, '')), '(Sin marca)') AS descripcion,"
            + "   COALESCE(MAX(NULLIF(marca, '')), '(Sin marca)') AS marca,"
            + "   '' AS grupo,"
            + "   CASE WHEN COUNT(DISTINCT sucursal_id) > 1 THEN 'Varias'"
            + "        ELSE MAX(sucursal) END AS sucursal,"
            + "   COUNT(*) AS lotes,"
            + "   SUM(cantidad) AS cantidad,"
            + "   SUM(cantidad * costo) AS valor"
            + " FROM base"
            + " GROUP BY COALESCE(NULLIF(marca, ''), '(Sin marca)')"
            + " ORDER BY valor DESC, descripcion ASC";

    private static final String POR_GRUPO =
            BASE
            + "SELECT '' AS codigo,"
            + "   COALESCE(MAX(NULLIF(grupo, '')), '(Sin grupo)') AS descripcion,"
            + "   '' AS marca,"
            + "   COALESCE(MAX(NULLIF(grupo, '')), '(Sin grupo)') AS grupo,"
            + "   CASE WHEN COUNT(DISTINCT sucursal_id) > 1 THEN 'Varias'"
            + "        ELSE MAX(sucursal) END AS sucursal,"
            + "   COUNT(*) AS lotes,"
            + "   SUM(cantidad) AS cantidad,"
            + "   SUM(cantidad * costo) AS valor"
            + " FROM base"
            + " GROUP BY COALESCE(NULLIF(grupo, ''), '(Sin grupo)')"
            + " ORDER BY valor DESC, descripcion ASC";

    private static final String POR_SUCURSAL =
            BASE
            + "SELECT '' AS codigo,"
            + "   MAX(sucursal) AS descripcion,"
            + "   '' AS marca,"
            + "   '' AS grupo,"
            + "   MAX(sucursal) AS sucursal,"
            + "   COUNT(*) AS lotes,"
            + "   SUM(cantidad) AS cantidad,"
            + "   SUM(cantidad * costo) AS valor"
            + " FROM base"
            + " GROUP BY sucursal_id, sucursal"
            + " ORDER BY valor DESC, descripcion ASC";

    private static final String TOTALES =
            "SELECT COUNT(*) AS lotes,"
            + "   COUNT(DISTINCT COALESCE(NULLIF(UPPER(TRIM(codigo)), ''), 'ID:' || id)) AS productos,"
            + "   COALESCE(SUM(cantidad), 0) AS unidades,"
            + "   COALESCE(SUM(cantidad * COALESCE(costo_sin_iva, 0)), 0) AS valor,"
            + "   COALESCE(SUM(CASE WHEN cantidad > 0 AND COALESCE(costo_sin_iva, 0) = 0"
            + "        THEN 1 ELSE 0 END), 0) AS lotes_sin_costo,"
            + "   COALESCE(SUM(CASE WHEN cantidad < 0 THEN 1 ELSE 0 END), 0) AS lotes_negativos,"
            + "   COALESCE(SUM(CASE WHEN cantidad < 0"
            + "        THEN cantidad * COALESCE(costo_sin_iva, 0) ELSE 0 END), 0) AS valor_negativo"
            + " FROM inventario"
            + " WHERE estado = true AND cantidad <> 0"
            + "   AND (? = 0 OR sucursal_id = ?)";

    @Override
    public StockValorizado cargar(String agrupacion, Integer sucursalId) {
        String modo = normalizar(agrupacion);
        StockValorizado stock = new StockValorizado();
        stock.setAgrupacion(modo);
        int sucursal = sucursalId != null ? sucursalId : 0;

        try (Connection con = DatabaseConnection.getConnection()) {
            cargarTotales(con, stock, sucursal);
            List<StockValorizadoItem> items = new ArrayList<>();
            String sql = switch (modo) {
                case "MARCA" -> POR_MARCA;
                case "GRUPO" -> POR_GRUPO;
                case "SUCURSAL" -> POR_SUCURSAL;
                default -> POR_PRODUCTO;
            };
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, sucursal);
                ps.setInt(2, sucursal);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) items.add(leerItem(rs, modo));
                }
            }
            stock.setItems(items);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular el stock valorizado", e);
        }
        return stock;
    }

    private static void cargarTotales(Connection con, StockValorizado stock, int sucursal)
            throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(TOTALES)) {
            ps.setInt(1, sucursal);
            ps.setInt(2, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return;
                stock.setLotes(rs.getInt("lotes"));
                stock.setProductos(rs.getInt("productos"));
                stock.setUnidades(rs.getBigDecimal("unidades"));
                stock.setValorTotal(rs.getBigDecimal("valor"));
                stock.setLotesSinCosto(rs.getInt("lotes_sin_costo"));
                stock.setLotesNegativos(rs.getInt("lotes_negativos"));
                stock.setValorLotesNegativos(rs.getBigDecimal("valor_negativo"));
            }
        }
    }

    private static StockValorizadoItem leerItem(ResultSet rs, String agrupacion)
            throws SQLException {
        StockValorizadoItem item = new StockValorizadoItem();
        String codigo = rs.getString("codigo");
        if (codigo != null && !codigo.isBlank()) {
            item.setCodigo(codigo);
        } else if ("PRODUCTO".equals(agrupacion)) {
            item.setCodigo("(sin código)");
        }
        item.setDescripcion(rs.getString("descripcion"));
        item.setMarca(rs.getString("marca"));
        item.setGrupo(rs.getString("grupo"));
        item.setSucursal(rs.getString("sucursal"));
        item.setLotes(rs.getInt("lotes"));

        BigDecimal cantidad = rs.getBigDecimal("cantidad");
        BigDecimal valor = rs.getBigDecimal("valor");
        item.setCantidad(cantidad);
        item.setValor(valor);
        item.setCostoPromedio(cantidad != null && cantidad.signum() != 0 && valor != null
                ? valor.divide(cantidad, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        return item;
    }

    private static String normalizar(String agrupacion) {
        if (agrupacion == null) return "PRODUCTO";
        String valor = agrupacion.trim().toUpperCase(Locale.ROOT);
        return switch (valor) {
            case "MARCA", "GRUPO", "SUCURSAL" -> valor;
            default -> "PRODUCTO";
        };
    }
}
