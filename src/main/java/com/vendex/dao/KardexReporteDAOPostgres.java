package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.Kardex;
import com.vendex.model.KardexMovimiento;
import com.vendex.model.KardexProducto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Kardex por producto y sucursal.
 *
 * <p>Reconstruye los movimientos observables del sistema:</p>
 * <ul>
 *   <li>compras ({@code factura_proveedor}),</li>
 *   <li>ventas ({@code factura_detalle} + {@code factura_registro}),</li>
 *   <li>notas de crédito con reingreso de stock,</li>
 *   <li>transferencias completadas, si la tabla existe.</li>
 * </ul>
 *
 * <p>El sistema no guarda bitácora de ajustes manuales ni de existencias
 * iniciales. Para que el saldo final coincida con el stock actual cuando el
 * rango llega hasta hoy, la diferencia entre el stock actual y la suma de los
 * movimientos observados se muestra como un movimiento de tipo
 * {@code Ajuste} (saldo inicial / regularización) fechado antes del primer
 * movimiento conocido. También tolera bases antiguas sin las columnas de
 * trazabilidad de compras (V42) ni la tabla de transferencias (V25).</p>
 */
public class KardexReporteDAOPostgres implements KardexReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(KardexReporteDAO.class.getName());

    private static final String CODIGO_INV = "UPPER(TRIM(COALESCE(i.codigo, '')))";
    private static final String CODIGO_INV_SIN_ALIAS = "UPPER(TRIM(COALESCE(codigo, '')))";

    @Override
    public List<KardexProducto> productos() {
        Map<String, KardexProducto> porCodigo = new LinkedHashMap<>();
        String sql = "SELECT " + CODIGO_INV_SIN_ALIAS + " AS codigo,"
                + " COALESCE(descripcion, '') AS descripcion"
                + " FROM inventario"
                + " WHERE estado = true"
                + "   AND " + CODIGO_INV_SIN_ALIAS + " <> '000'"
                + "   AND UPPER(TRIM(COALESCE(descripcion, ''))) <> 'SERVICIO LOGISTICO'"
                + " ORDER BY id DESC";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String codigo = rs.getString("codigo");
                if (porCodigo.containsKey(codigo)) continue;
                KardexProducto producto = new KardexProducto();
                producto.setCodigo(codigo);
                producto.setDescripcion(rs.getString("descripcion"));
                porCodigo.put(codigo, producto);
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudieron listar los productos para Kardex", e);
        }
        List<KardexProducto> lista = new ArrayList<>(porCodigo.values());
        lista.sort(Comparator.comparing((KardexProducto p) ->
                        p.getDescripcion().toLowerCase(Locale.ROOT))
                .thenComparing(p -> p.getCodigo().toLowerCase(Locale.ROOT)));
        return lista;
    }

    @Override
    public Kardex cargar(String codigo, Integer sucursalId, LocalDate desde, LocalDate hasta) {
        String cod = normalizar(codigo);
        int sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : 0;
        LocalDate inicio = desde != null ? desde : LocalDate.of(1900, 1, 1);
        LocalDate fin = hasta != null ? hasta : LocalDate.now();

        Kardex kardex = new Kardex();
        kardex.setCodigo(cod);
        kardex.setSucursalId(sucursal);

        try (Connection con = DatabaseConnection.getConnection()) {
            String descripcion = descripcionProducto(con, cod, sucursal);
            if (descripcion.isEmpty() && cod.isEmpty()) descripcion = "(Sin código)";
            kardex.setDescripcion(descripcion);
            kardex.setSucursal(nombreSucursal(con, sucursal));

            int stockActual = stockActual(con, cod, sucursal);
            kardex.setStockActual(stockActual);
            LocalDateTime fechaInventario = fechaMinimaInventario(con, cod, sucursal);

            List<MovimientoCrudo> movimientos = new ArrayList<>();
            cargarCompras(con, cod, movimientos);
            cargarVentas(con, cod, movimientos);
            cargarNotasCredito(con, cod, movimientos);
            cargarTransferencias(con, cod, movimientos);

            List<MovimientoCrudo> deSucursal = new ArrayList<>();
            for (MovimientoCrudo m : movimientos) {
                if (sucursal == 0 || m.sucursalId == sucursal) deSucursal.add(m);
            }

            int netoObservado = 0;
            for (MovimientoCrudo m : deSucursal) netoObservado += m.cantidad;
            int residual = stockActual - netoObservado;
            if (residual != 0) {
                LocalDateTime ancla = fechaInventario;
                for (MovimientoCrudo m : deSucursal) {
                    if (m.fecha != null && (ancla == null || m.fecha.isBefore(ancla))) {
                        ancla = m.fecha;
                    }
                }
                if (ancla == null) ancla = LocalDateTime.now();
                MovimientoCrudo ajuste = new MovimientoCrudo();
                ajuste.fecha = ancla;
                ajuste.tipo = "Ajuste";
                ajuste.documento = "";
                ajuste.descripcion = "Saldo inicial / ajuste de inventario";
                ajuste.cantidad = residual;
                ajuste.sucursalId = sucursal;
                ajuste.orden = 0;
                deSucursal.add(ajuste);
            }

            deSucursal.sort(Comparator
                    .comparing((MovimientoCrudo m) -> m.fecha,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparingInt(m -> m.orden)
                    .thenComparing(m -> m.documento, Comparator.nullsFirst(String::compareTo))
                    .thenComparingLong(m -> m.refId));

            int saldo = 0;
            for (MovimientoCrudo m : deSucursal) {
                if (m.fecha != null && m.fecha.toLocalDate().isBefore(inicio)) {
                    saldo += m.cantidad;
                }
            }
            int saldoInicial = saldo;
            int entradas = 0;
            int salidas = 0;
            List<KardexMovimiento> rango = new ArrayList<>();
            for (MovimientoCrudo m : deSucursal) {
                if (m.fecha == null) continue;
                LocalDate fecha = m.fecha.toLocalDate();
                if (fecha.isBefore(inicio) || fecha.isAfter(fin)) continue;
                saldo += m.cantidad;
                KardexMovimiento mov = new KardexMovimiento();
                mov.setFecha(m.fecha);
                mov.setTipo(m.tipo);
                mov.setDocumento(m.documento);
                mov.setDescripcion(m.descripcion);
                if (m.cantidad > 0) {
                    mov.setEntrada(m.cantidad);
                    entradas += m.cantidad;
                } else if (m.cantidad < 0) {
                    mov.setSalida(-m.cantidad);
                    salidas += -m.cantidad;
                }
                mov.setSaldo(saldo);
                rango.add(mov);
            }

            kardex.setSaldoInicial(saldoInicial);
            kardex.setTotalEntradas(entradas);
            kardex.setTotalSalidas(salidas);
            kardex.setSaldoFinal(saldo);
            kardex.setMovimientos(rango);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular el Kardex", e);
        }
        return kardex;
    }

    private static void cargarCompras(Connection con, String cod,
                                       List<MovimientoCrudo> destino) throws SQLException {
        boolean tieneInventarioId = columnaExiste(con, "factura_proveedor", "inventario_id");
        boolean tieneSucursalId = columnaExiste(con, "factura_proveedor", "sucursal_id");

        if (tieneInventarioId) {
            String sqlModerna = "SELECT COALESCE(fp.sucursal_id, i.sucursal_id, 1) AS sucursal_id,"
                    + " COALESCE(fp.fecha, CURRENT_TIMESTAMP) AS fecha,"
                    + " COALESCE(fp.numero_factura, '') AS documento,"
                    + " COALESCE(fp.descripcion, '') AS descripcion,"
                    + " fp.cantidad AS cantidad,"
                    + " COALESCE(p.nombre, '') AS tercero,"
                    + " fp.id AS ref_id"
                    + " FROM factura_proveedor fp"
                    + " JOIN inventario i ON i.id = fp.inventario_id"
                    + " LEFT JOIN proveedor p ON p.id = fp.proveedor_id"
                    + " WHERE fp.inventario_id IS NOT NULL"
                    + "   AND i.estado = true"
                    + "   AND " + CODIGO_INV + " = ?"
                    + "   AND " + CODIGO_INV + " <> '000'"
                    + "   AND UPPER(TRIM(COALESCE(i.descripcion, ''))) <> 'SERVICIO LOGISTICO'"
                    + "   AND UPPER(TRIM(COALESCE(fp.codigo_manual, ''))) <> '000'"
                    + "   AND UPPER(TRIM(COALESCE(fp.codigo, ''))) <> '000'"
                    + "   AND UPPER(TRIM(COALESCE(fp.descripcion, ''))) <> 'SERVICIO LOGISTICO'";
            if (!tieneSucursalId) {
                sqlModerna = sqlModerna.replace("COALESCE(fp.sucursal_id, i.sucursal_id, 1)",
                        "COALESCE(i.sucursal_id, 1)");
            }
            leerCompras(con, sqlModerna, cod, destino);
        }

        String subconsultaSucursal = "(SELECT MIN(i2.sucursal_id) FROM inventario i2"
                + " WHERE i2.numero_factura = fp.numero_factura"
                + "   AND COALESCE(i2.proveedor_id, 0) = COALESCE(fp.proveedor_id, 0)"
                + "   AND UPPER(TRIM(COALESCE(i2.codigo, ''))) ="
                + "       UPPER(TRIM(COALESCE(fp.codigo_manual, fp.codigo, ''))))";
        String expresionSucursal = tieneSucursalId
                ? "COALESCE(fp.sucursal_id, " + subconsultaSucursal + ", 1)"
                : "COALESCE(" + subconsultaSucursal + ", 1)";
        String sqlLegada = "SELECT " + expresionSucursal + " AS sucursal_id,"
                + " COALESCE(fp.fecha, CURRENT_TIMESTAMP) AS fecha,"
                + " COALESCE(fp.numero_factura, '') AS documento,"
                + " COALESCE(fp.descripcion, '') AS descripcion,"
                + " fp.cantidad AS cantidad,"
                + " COALESCE(p.nombre, '') AS tercero,"
                + " fp.id AS ref_id"
                + " FROM factura_proveedor fp"
                + " LEFT JOIN proveedor p ON p.id = fp.proveedor_id"
                + " WHERE UPPER(TRIM(COALESCE(fp.codigo_manual, fp.codigo, ''))) = ?"
                + "   AND UPPER(TRIM(COALESCE(fp.codigo_manual, fp.codigo, ''))) <> '000'"
                + "   AND UPPER(TRIM(COALESCE(fp.codigo_manual, ''))) <> '000'"
                + "   AND UPPER(TRIM(COALESCE(fp.codigo, ''))) <> '000'"
                + "   AND UPPER(TRIM(COALESCE(fp.descripcion, ''))) <> 'SERVICIO LOGISTICO'";
        if (tieneInventarioId) {
            sqlLegada += " AND (fp.inventario_id IS NULL OR NOT EXISTS"
                    + " (SELECT 1 FROM inventario ix WHERE ix.id = fp.inventario_id))";
        }
        leerCompras(con, sqlLegada, cod, destino);
    }

    private static void leerCompras(Connection con, String sql, String cod,
                                    List<MovimientoCrudo> destino) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cod);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MovimientoCrudo m = new MovimientoCrudo();
                    m.sucursalId = rs.getInt("sucursal_id");
                    m.fecha = fechaHora(rs.getTimestamp("fecha"));
                    m.tipo = "Compra";
                    m.documento = texto(rs.getString("documento"));
                    String tercero = texto(rs.getString("tercero"));
                    String descripcion = texto(rs.getString("descripcion"));
                    if (!tercero.isEmpty()) {
                        m.descripcion = "Compra a " + tercero
                                + (descripcion.isEmpty() ? "" : " · " + descripcion);
                    } else {
                        m.descripcion = descripcion.isEmpty() ? "Compra de mercadería" : descripcion;
                    }
                    m.cantidad = entero(rs.getBigDecimal("cantidad"));
                    m.orden = 1;
                    m.refId = rs.getLong("ref_id");
                    if (m.sucursalId <= 0) m.sucursalId = 1;
                    if (m.cantidad != 0) destino.add(m);
                }
            }
        }
    }

    private static void cargarVentas(Connection con, String cod,
                                     List<MovimientoCrudo> destino) throws SQLException {
        String sql = "SELECT COALESCE(i.sucursal_id, fr.sucursal_id, 1) AS sucursal_id,"
                + " COALESCE(fr.fecha, fr.fecha_registro, CURRENT_TIMESTAMP) AS fecha,"
                + " COALESCE(NULLIF(TRIM(fr.codigo), ''),"
                + "          NULLIF(TRIM(fr.num_comprobante), ''), 'Factura #' || fr.id) AS documento,"
                + " fd.cantidad AS cantidad,"
                + " COALESCE(cl.nombre, '') AS cliente,"
                + " fd.id AS ref_id"
                + " FROM factura_detalle fd"
                + " JOIN factura_registro fr ON fr.id = fd.factura_registro_id"
                + " JOIN inventario i ON i.id = fd.inventario_id"
                + " LEFT JOIN cliente cl ON cl.id = fr.cliente_id"
                + " WHERE i.estado = true"
                + "   AND UPPER(TRIM(COALESCE(fr.estado_sri, ''))) NOT IN ('ANULADO', 'ANULADA')"
                + "   AND " + CODIGO_INV + " = ?"
                + "   AND " + CODIGO_INV + " <> '000'"
                + "   AND UPPER(TRIM(COALESCE(i.descripcion, ''))) <> 'SERVICIO LOGISTICO'";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cod);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int cantidad = entero(rs.getBigDecimal("cantidad"));
                    if (cantidad == 0) continue;
                    MovimientoCrudo m = new MovimientoCrudo();
                    m.sucursalId = rs.getInt("sucursal_id");
                    m.fecha = fechaHora(rs.getTimestamp("fecha"));
                    m.tipo = "Venta";
                    m.documento = texto(rs.getString("documento"));
                    String cliente = texto(rs.getString("cliente"));
                    m.descripcion = cliente.isEmpty() ? "Venta" : "Venta a " + cliente;
                    m.cantidad = -cantidad;
                    m.orden = 2;
                    m.refId = rs.getLong("ref_id");
                    if (m.sucursalId <= 0) m.sucursalId = 1;
                    destino.add(m);
                }
            }
        }
    }

    private static void cargarNotasCredito(Connection con, String cod,
                                           List<MovimientoCrudo> destino) throws SQLException {
        String sql = "SELECT COALESCE(i.sucursal_id, ncr.sucursal_id, fr.sucursal_id, 1) AS sucursal_id,"
                + " COALESCE(ncr.fecha_emision, ncr.creado_en, CURRENT_TIMESTAMP) AS fecha,"
                + " COALESCE(NULLIF(TRIM(ncr.establecimiento) || '-' ||"
                + "   TRIM(ncr.punto_emision) || '-' || TRIM(ncr.secuencial), ''),"
                + "   NULLIF(TRIM(ncr.clave_acceso), ''), 'NC #' || ncr.id) AS documento,"
                + " COALESCE(ncr.motivo, '') AS motivo,"
                + " ncd.cantidad AS cantidad,"
                + " ncd.id AS ref_id"
                + " FROM nota_credito_detalle ncd"
                + " JOIN nota_credito_registro ncr ON ncr.id = ncd.nota_credito_id"
                + " LEFT JOIN factura_detalle fd ON fd.id = ncd.factura_detalle_id"
                + " JOIN inventario i ON i.id = COALESCE(ncd.inventario_id, fd.inventario_id)"
                + " LEFT JOIN factura_registro fr ON fr.id = ncr.factura_registro_id"
                + " WHERE ncr.reingresa_stock = true"
                + "   AND UPPER(TRIM(COALESCE(ncr.estado_sri, ''))) NOT IN ('ANULADO', 'ANULADA')"
                + "   AND i.estado = true"
                + "   AND " + CODIGO_INV + " = ?"
                + "   AND " + CODIGO_INV + " <> '000'"
                + "   AND UPPER(TRIM(COALESCE(i.descripcion, ''))) <> 'SERVICIO LOGISTICO'";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cod);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int cantidad = entero(rs.getBigDecimal("cantidad"));
                    if (cantidad == 0) continue;
                    MovimientoCrudo m = new MovimientoCrudo();
                    m.sucursalId = rs.getInt("sucursal_id");
                    m.fecha = fechaHora(rs.getTimestamp("fecha"));
                    m.tipo = "Nota de crédito";
                    m.documento = texto(rs.getString("documento"));
                    String motivo = texto(rs.getString("motivo"));
                    m.descripcion = motivo.isEmpty()
                            ? "Reingreso por nota de crédito"
                            : "Nota de crédito · " + motivo;
                    m.cantidad = cantidad;
                    m.orden = 3;
                    m.refId = rs.getLong("ref_id");
                    if (m.sucursalId <= 0) m.sucursalId = 1;
                    destino.add(m);
                }
            }
        }
    }

    private static void cargarTransferencias(Connection con, String cod,
                                             List<MovimientoCrudo> destino) throws SQLException {
        if (!tablaExiste(con, "transferencia_inventario")) return;
        String sql = "SELECT t.id AS ref_id,"
                + " t.origen_sucursal_id AS origen_id,"
                + " t.destino_sucursal_id AS destino_id,"
                + " COALESCE(t.creado_en, CURRENT_TIMESTAMP) AS fecha,"
                + " t.cantidad AS cantidad,"
                + " COALESCE(t.motivo, '') AS motivo,"
                + " COALESCE(so.nombre, 'Sucursal ' || t.origen_sucursal_id) AS origen,"
                + " COALESCE(sd.nombre, 'Sucursal ' || t.destino_sucursal_id) AS destino"
                + " FROM transferencia_inventario t"
                + " JOIN inventario i ON i.id = t.inventario_id"
                + " LEFT JOIN sucursal so ON so.id = t.origen_sucursal_id"
                + " LEFT JOIN sucursal sd ON sd.id = t.destino_sucursal_id"
                + " WHERE UPPER(TRIM(COALESCE(t.estado, 'COMPLETADA'))) = 'COMPLETADA'"
                + "   AND i.estado = true"
                + "   AND " + CODIGO_INV + " = ?"
                + "   AND " + CODIGO_INV + " <> '000'"
                + "   AND UPPER(TRIM(COALESCE(i.descripcion, ''))) <> 'SERVICIO LOGISTICO'";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cod);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int cantidad = Math.abs(entero(rs.getBigDecimal("cantidad")));
                    if (cantidad == 0) continue;
                    long refId = rs.getLong("ref_id");
                    LocalDateTime fecha = fechaHora(rs.getTimestamp("fecha"));
                    String motivo = texto(rs.getString("motivo"));
                    String documento = "TRANSF-" + refId;
                    String origen = texto(rs.getString("origen"));
                    String destinoNombre = texto(rs.getString("destino"));

                    MovimientoCrudo salida = new MovimientoCrudo();
                    salida.sucursalId = rs.getInt("origen_id");
                    salida.fecha = fecha;
                    salida.tipo = "Transferencia";
                    salida.documento = documento;
                    salida.descripcion = "Transferencia a " + destinoNombre
                            + (motivo.isEmpty() ? "" : " · " + motivo);
                    salida.cantidad = -cantidad;
                    salida.orden = 4;
                    salida.refId = refId * 2;
                    if (salida.sucursalId > 0) destino.add(salida);

                    MovimientoCrudo entrada = new MovimientoCrudo();
                    entrada.sucursalId = rs.getInt("destino_id");
                    entrada.fecha = fecha;
                    entrada.tipo = "Transferencia";
                    entrada.documento = documento;
                    entrada.descripcion = "Transferencia desde " + origen
                            + (motivo.isEmpty() ? "" : " · " + motivo);
                    entrada.cantidad = cantidad;
                    entrada.orden = 4;
                    entrada.refId = refId * 2 + 1;
                    if (entrada.sucursalId > 0) destino.add(entrada);
                }
            }
        }
    }

    private static String descripcionProducto(Connection con, String cod, int sucursal)
            throws SQLException {
        String sql = "SELECT COALESCE(descripcion, '') AS descripcion"
                + " FROM inventario"
                + " WHERE estado = true"
                + "   AND " + CODIGO_INV_SIN_ALIAS + " = ?"
                + "   AND UPPER(TRIM(COALESCE(descripcion, ''))) <> 'SERVICIO LOGISTICO'"
                + "   AND (? = 0 OR sucursal_id = ?)"
                + " ORDER BY CASE WHEN cantidad <> 0 THEN 0 ELSE 1 END,"
                + "   CASE WHEN fecha_ingreso IS NULL THEN 1 ELSE 0 END,"
                + "   fecha_ingreso DESC, id DESC"
                + " LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cod);
            ps.setInt(2, sucursal);
            ps.setInt(3, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return texto(rs.getString("descripcion"));
            }
        }
        return "";
    }

    private static int stockActual(Connection con, String cod, int sucursal)
            throws SQLException {
        String sql = "SELECT COALESCE(SUM(cantidad), 0)"
                + " FROM inventario"
                + " WHERE estado = true"
                + "   AND " + CODIGO_INV_SIN_ALIAS + " = ?"
                + "   AND " + CODIGO_INV_SIN_ALIAS + " <> '000'"
                + "   AND UPPER(TRIM(COALESCE(descripcion, ''))) <> 'SERVICIO LOGISTICO'"
                + "   AND (? = 0 OR sucursal_id = ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cod);
            ps.setInt(2, sucursal);
            ps.setInt(3, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static LocalDateTime fechaMinimaInventario(Connection con, String cod, int sucursal)
            throws SQLException {
        String sql = "SELECT MIN(fecha_ingreso)"
                + " FROM inventario"
                + " WHERE estado = true"
                + "   AND " + CODIGO_INV_SIN_ALIAS + " = ?"
                + "   AND " + CODIGO_INV_SIN_ALIAS + " <> '000'"
                + "   AND UPPER(TRIM(COALESCE(descripcion, ''))) <> 'SERVICIO LOGISTICO'"
                + "   AND (? = 0 OR sucursal_id = ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cod);
            ps.setInt(2, sucursal);
            ps.setInt(3, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return fechaHora(rs.getTimestamp(1));
            }
        }
        return null;
    }

    private static String nombreSucursal(Connection con, int sucursal) {
        if (sucursal <= 0) return "Todas las sucursales";
        try (PreparedStatement ps = con.prepareStatement("SELECT nombre FROM sucursal WHERE id = ?")) {
            ps.setInt(1, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String nombre = texto(rs.getString("nombre"));
                    if (!nombre.isEmpty()) return nombre;
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.FINE, "No se pudo obtener el nombre de la sucursal", e);
        }
        return "Sucursal " + sucursal;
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

    private static String normalizar(String codigo) {
        return codigo == null ? "" : codigo.trim().toUpperCase(Locale.ROOT);
    }

    private static String texto(String valor) {
        return valor != null ? valor.trim() : "";
    }

    private static LocalDateTime fechaHora(Timestamp ts) {
        return ts != null ? ts.toLocalDateTime() : null;
    }

    private static int entero(BigDecimal valor) {
        return valor != null ? valor.setScale(0, RoundingMode.HALF_UP).intValue() : 0;
    }

    private static final class MovimientoCrudo {
        LocalDateTime fecha;
        String tipo = "";
        String documento = "";
        String descripcion = "";
        int cantidad;
        int sucursalId;
        int orden;
        long refId;
    }
}
