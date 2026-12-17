package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.EstadoCuenta;
import com.vendex.model.EstadoCuentaMovimiento;
import com.vendex.model.TerceroEstadoCuenta;

import java.math.BigDecimal;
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
 * Arma el estado de cuenta desde las cuentas por cobrar o por pagar.
 *
 * <p>Los cargos son los documentos que originaron la cuenta; los abonos usan el
 * acumulado {@code adelanto} de la cuenta (el sistema no guarda cada pago por
 * separado, por eso se imputa en la fecha de registro de la cuenta). Las
 * cuentas marcadas como {@code Pagado} quedan canceladas por su total. En ventas
 * también se restan las notas de crédito autorizadas asociadas a facturas que
 * generaron cuenta por cobrar. El saldo final de una consulta que llega hasta
 * hoy coincide con el saldo pendiente de la cartera.</p>
 */
public class EstadoCuentaReporteDAOPostgres implements EstadoCuentaReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(EstadoCuentaReporteDAO.class.getName());

    private static final String MOV_COBRAR =
            "SELECT fecha, orden, tipo, documento, descripcion, cargo, abono, sucursal_id, ref_id FROM ("
            + " SELECT COALESCE(nv.fecha, fr.fecha, cpc.fecha_registro)::date AS fecha,"
            + "   0 AS orden,"
            + "   CASE WHEN cpc.factura_registro_id IS NOT NULL THEN 'Factura' ELSE 'Proforma' END AS tipo,"
            + "   COALESCE(nv.codigo, fr.codigo, '') AS documento,"
            + "   'Venta a crédito' AS descripcion,"
            + "   COALESCE(cpc.total, 0) AS cargo,"
            + "   0::numeric AS abono,"
            + "   COALESCE(nv.sucursal_id, fr.sucursal_id, 1) AS sucursal_id,"
            + "   cpc.id AS ref_id"
            + " FROM cuentas_por_cobrar cpc"
            + " LEFT JOIN nota_venta_registro nv ON nv.id = cpc.nota_venta_id"
            + " LEFT JOIN factura_registro fr ON fr.id = cpc.factura_registro_id"
            + " WHERE cpc.cliente_id = ?"
            + " UNION ALL"
            + " SELECT cpc.fecha_registro::date, 1, 'Abono / adelanto',"
            + "   COALESCE(nv.codigo, fr.codigo, ''),"
            + "   CASE WHEN cpc.estado = 'Pagado' THEN 'Cancelación total del crédito'"
            + "        ELSE 'Pago aplicado al crédito' END,"
            + "   0::numeric,"
            + "   GREATEST(COALESCE(cpc.adelanto, 0),"
            + "            CASE WHEN cpc.estado = 'Pagado' THEN COALESCE(cpc.total, 0) ELSE 0 END),"
            + "   COALESCE(nv.sucursal_id, fr.sucursal_id, 1), cpc.id"
            + " FROM cuentas_por_cobrar cpc"
            + " LEFT JOIN nota_venta_registro nv ON nv.id = cpc.nota_venta_id"
            + " LEFT JOIN factura_registro fr ON fr.id = cpc.factura_registro_id"
            + " WHERE cpc.cliente_id = ?"
            + "   AND (COALESCE(cpc.adelanto, 0) > 0 OR cpc.estado = 'Pagado')"
            + " UNION ALL"
            + " SELECT ncr.fecha_emision::date, 2, 'Nota de crédito',"
            + "   COALESCE(NULLIF(CONCAT_WS('-', NULLIF(ncr.establecimiento, ''),"
            + "     NULLIF(ncr.punto_emision, ''), NULLIF(ncr.secuencial, '')), ''),"
            + "     ncr.clave_acceso, ''),"
            + "   COALESCE(NULLIF(TRIM(ncr.motivo), ''), 'Nota de crédito sobre factura a crédito'),"
            + "   0::numeric,"
            + "   COALESCE(NULLIF(ncr.valor_modificacion, 0),"
            + "     COALESCE(ncr.total_sin_impuestos, 0) + COALESCE(ncr.valor_iva, 0)),"
            + "   COALESCE(ncr.sucursal_id, fr2.sucursal_id, 1), ncr.id"
            + " FROM nota_credito_registro ncr"
            + " LEFT JOIN factura_registro fr2 ON fr2.id = ncr.factura_registro_id"
            + " WHERE ncr.cliente_id = ?"
            + "   AND UPPER(COALESCE(ncr.estado_sri, '')) = 'AUTORIZADO'"
            + "   AND ncr.factura_registro_id IS NOT NULL"
            + "   AND EXISTS (SELECT 1 FROM cuentas_por_cobrar c2"
            + "       WHERE c2.factura_registro_id = ncr.factura_registro_id)"
            + ") mov WHERE (? = 0 OR sucursal_id = ?)";

    private static final String MOV_PAGAR =
            "WITH cuentas AS ("
            + " SELECT cpp.id, COALESCE(cpp.total, 0) AS total,"
            + "   CASE WHEN cpp.estado = 'Pagado'"
            + "        THEN GREATEST(COALESCE(cpp.adelanto, 0), COALESCE(cpp.total, 0))"
            + "        ELSE COALESCE(cpp.adelanto, 0) END AS adelanto,"
            + "   cpp.fecha_registro::date AS fecha,"
            + "   COALESCE(i.sucursal_id, 1) AS sucursal_id,"
            + "   COALESCE(NULLIF(i.numero_factura, ''), 'Crédito #' || cpp.id) AS documento,"
            + "   COALESCE(NULLIF(i.descripcion, ''), 'Compra a crédito') AS descripcion"
            + " FROM cuentas_por_pagar cpp"
            + " LEFT JOIN inventario i ON i.id = cpp.inventario_id"
            + " WHERE cpp.proveedor_id = ?"
            + "), agrupado AS ("
            + " SELECT documento, MIN(fecha) AS fecha, sucursal_id,"
            + "   SUM(total) AS total,"
            + "   SUM(adelanto) AS adelanto,"
            + "   COUNT(*) AS lineas,"
            + "   MIN(descripcion) AS descripcion"
            + " FROM cuentas"
            + " GROUP BY documento, sucursal_id"
            + ")"
            + " SELECT fecha, orden, tipo, documento, descripcion, cargo, abono, sucursal_id, ref_id FROM ("
            + "   SELECT fecha, 0 AS orden, 'Factura de compra' AS tipo, documento,"
            + "     CASE WHEN lineas > 1"
            + "       THEN 'Compra a crédito (' || lineas || ' líneas)'"
            + "       ELSE descripcion END AS descripcion,"
            + "     total AS cargo, 0::numeric AS abono, sucursal_id, 1 AS ref_id"
            + "   FROM agrupado"
            + "   UNION ALL"
            + "   SELECT fecha, 1, 'Abono / adelanto', documento, 'Pago aplicado a la compra',"
            + "     0::numeric, adelanto, sucursal_id, 2 AS ref_id"
            + "   FROM agrupado WHERE adelanto > 0"
            + ") mov WHERE (? = 0 OR sucursal_id = ?)";

    private static final String TERCEROS_COBRAR =
            "SELECT DISTINCT cl.id, cl.nombre, COALESCE(cl.identificacion, '') AS identificacion"
            + " FROM cliente cl"
            + " INNER JOIN cuentas_por_cobrar cpc ON cpc.cliente_id = cl.id"
            + " ORDER BY cl.nombre ASC, cl.id ASC";

    private static final String TERCEROS_PAGAR =
            "SELECT DISTINCT pv.id, pv.nombre, COALESCE(pv.identificacion, '') AS identificacion"
            + " FROM proveedor pv"
            + " INNER JOIN cuentas_por_pagar cpp ON cpp.proveedor_id = pv.id"
            + " ORDER BY pv.nombre ASC, pv.id ASC";

    @Override
    public List<TerceroEstadoCuenta> terceros(String tipo) {
        boolean pagar = esPagar(tipo);
        List<TerceroEstadoCuenta> lista = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(pagar ? TERCEROS_PAGAR : TERCEROS_COBRAR);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                TerceroEstadoCuenta t = new TerceroEstadoCuenta();
                t.setId(rs.getInt("id"));
                t.setNombre(rs.getString("nombre"));
                t.setIdentificacion(rs.getString("identificacion"));
                lista.add(t);
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudieron listar los terceros con cuenta", e);
        }
        return lista;
    }

    @Override
    public EstadoCuenta cargar(String tipo, int terceroId, LocalDate desde, LocalDate hasta,
                               Integer sucursalId, String filtro) {
        boolean pagar = esPagar(tipo);
        EstadoCuenta estado = new EstadoCuenta();
        estado.setTipo(pagar ? "PAGAR" : "COBRAR");
        estado.setTerceroId(terceroId);
        if (terceroId <= 0) return estado;

        int sucursal = sucursalId != null ? sucursalId : 0;
        LocalDate inicio = desde != null ? desde : LocalDate.of(1900, 1, 1);
        LocalDate fin = hasta != null ? hasta : LocalDate.now();

        try (Connection con = DatabaseConnection.getConnection()) {
            datosTercero(con, estado, pagar);
            List<MovimientoCrudo> movimientos = pagar
                    ? movimientosPagar(con, terceroId, sucursal)
                    : movimientosCobrar(con, terceroId, sucursal);

            movimientos.sort(Comparator
                    .comparing((MovimientoCrudo m) -> m.fecha,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparingInt(m -> m.orden)
                    .thenComparing(m -> m.documento, Comparator.nullsFirst(String::compareTo))
                    .thenComparingLong(m -> m.refId));

            BigDecimal saldoInicial = BigDecimal.ZERO;
            for (MovimientoCrudo m : movimientos) {
                if (m.fecha != null && m.fecha.isBefore(inicio)) {
                    saldoInicial = saldoInicial.add(m.cargo).subtract(m.abono);
                }
            }

            BigDecimal saldo = saldoInicial;
            BigDecimal totalCargos = BigDecimal.ZERO;
            BigDecimal totalAbonos = BigDecimal.ZERO;
            String texto = filtro != null ? filtro.trim().toLowerCase(Locale.ROOT) : "";
            List<EstadoCuentaMovimiento> rango = new ArrayList<>();
            for (MovimientoCrudo m : movimientos) {
                if (m.fecha == null || m.fecha.isBefore(inicio) || m.fecha.isAfter(fin)) continue;
                saldo = saldo.add(m.cargo).subtract(m.abono);
                totalCargos = totalCargos.add(m.cargo);
                totalAbonos = totalAbonos.add(m.abono);
                if (!texto.isEmpty() && !coincide(m, texto)) continue;

                EstadoCuentaMovimiento mov = new EstadoCuentaMovimiento();
                mov.setFecha(m.fecha);
                mov.setTipo(m.tipo);
                mov.setDocumento(m.documento);
                mov.setDescripcion(m.descripcion);
                mov.setCargo(m.cargo);
                mov.setAbono(m.abono);
                mov.setSaldo(saldo);
                rango.add(mov);
            }

            estado.setSaldoInicial(saldoInicial);
            estado.setTotalCargos(totalCargos);
            estado.setTotalAbonos(totalAbonos);
            estado.setSaldoFinal(saldo);
            estado.setMovimientos(rango);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo cargar el estado de cuenta", e);
        }
        return estado;
    }

    private static boolean coincide(MovimientoCrudo m, String texto) {
        return contiene(m.tipo, texto) || contiene(m.documento, texto)
                || contiene(m.descripcion, texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    private static void datosTercero(Connection con, EstadoCuenta estado, boolean pagar)
            throws SQLException {
        String sql = pagar
                ? "SELECT nombre, COALESCE(identificacion, '') AS identificacion FROM proveedor WHERE id = ?"
                : "SELECT nombre, COALESCE(identificacion, '') AS identificacion FROM cliente WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, estado.getTerceroId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    estado.setTercero(rs.getString("nombre"));
                    estado.setIdentificacion(rs.getString("identificacion"));
                }
            }
        }
    }

    private static List<MovimientoCrudo> movimientosCobrar(Connection con, int terceroId,
                                                             int sucursal) throws SQLException {
        List<MovimientoCrudo> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(MOV_COBRAR)) {
            int idx = 1;
            ps.setInt(idx++, terceroId);
            ps.setInt(idx++, terceroId);
            ps.setInt(idx++, terceroId);
            ps.setInt(idx++, sucursal);
            ps.setInt(idx, sucursal);
            leerMovimientos(ps, lista);
        }
        return lista;
    }

    private static List<MovimientoCrudo> movimientosPagar(Connection con, int terceroId,
                                                           int sucursal) throws SQLException {
        List<MovimientoCrudo> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(MOV_PAGAR)) {
            ps.setInt(1, terceroId);
            ps.setInt(2, sucursal);
            ps.setInt(3, sucursal);
            leerMovimientos(ps, lista);
        }
        return lista;
    }

    private static void leerMovimientos(PreparedStatement ps, List<MovimientoCrudo> lista)
            throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                MovimientoCrudo m = new MovimientoCrudo();
                m.fecha = fecha(rs.getDate("fecha"));
                m.orden = rs.getInt("orden");
                m.tipo = rs.getString("tipo");
                m.documento = rs.getString("documento");
                m.descripcion = rs.getString("descripcion");
                m.cargo = valor(rs.getBigDecimal("cargo"));
                m.abono = valor(rs.getBigDecimal("abono"));
                m.refId = rs.getLong("ref_id");
                lista.add(m);
            }
        }
    }

    private static boolean esPagar(String tipo) {
        return "PAGAR".equalsIgnoreCase(tipo);
    }

    private static BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static LocalDate fecha(Date valor) {
        return valor != null ? valor.toLocalDate() : null;
    }

    private static final class MovimientoCrudo {
        LocalDate fecha;
        int orden;
        String tipo;
        String documento;
        String descripcion;
        BigDecimal cargo;
        BigDecimal abono;
        long refId;
    }
}
