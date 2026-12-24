package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.FlujoCajaMovimiento;
import com.vendex.model.FlujoCajaReporte;
import com.vendex.util.FlujoCajaRubroUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Arma el flujo de caja directamente desde {@code caja_sesion} y
 * {@code caja_movimiento}, sin modificar datos.
 *
 * <p>Por cada sesión abierta en el período (mismo criterio de fechas que el
 * reporte de cierres de caja) agrega una fila de apertura con su
 * {@code monto_inicial} y luego sus movimientos. El saldo acumulado resultante
 * al terminar cada sesión es exactamente {@code monto_inicial + ingresos -
 * egresos - retiros - ajustes}, igual que el esperado del cierre y la regla de
 * signos de {@code CajaService}. Por eso el saldo final del período coincide
 * con la suma de los cierres de caja.</p>
 */
public class FlujoCajaReporteDAOPostgres implements FlujoCajaReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(FlujoCajaReporteDAO.class.getName());

    private static final String SESIONES_BASE =
            "SELECT cs.id, cs.usuario_id, cs.fecha_apertura, cs.fecha_cierre,"
            + " cs.monto_inicial, cs.estado, cs.sucursal_id,"
            + " COALESCE(s.nombre, 'Sucursal ' || COALESCE(cs.sucursal_id, 1)) AS sucursal,"
            + " COALESCE(NULLIF(TRIM(COALESCE(u.nombre, '') || ' ' || COALESCE(u.apellido, '')), ''),"
            + "          COALESCE(u.username, 'Usuario #' || cs.usuario_id)) AS usuario"
            + " FROM caja_sesion cs"
            + " LEFT JOIN usuarios u ON u.id = cs.usuario_id"
            + " LEFT JOIN sucursal s ON s.id = cs.sucursal_id"
            + " WHERE 1=1";

    private static final String MOVIMIENTOS_BASE =
            "SELECT m.id, m.sesion_id, m.tipo, m.monto, m.descripcion,"
            + " m.referencia_id, m.referencia_tipo, m.fecha, m.usuario_id,"
            + " COALESCE(NULLIF(TRIM(COALESCE(um.nombre, '') || ' ' || COALESCE(um.apellido, '')), ''),"
            + "          COALESCE(um.username, us.username, 'Usuario #' || COALESCE(m.usuario_id, cs.usuario_id)))"
            + "   AS usuario"
            + " FROM caja_movimiento m"
            + " INNER JOIN caja_sesion cs ON cs.id = m.sesion_id"
            + " LEFT JOIN usuarios um ON um.id = m.usuario_id"
            + " LEFT JOIN usuarios us ON us.id = cs.usuario_id"
            + " WHERE 1=1";

    private static final String CIERRES_BASE =
            "SELECT COALESCE(SUM(cs.monto_inicial + COALESCE(m.neto, 0)), 0) AS saldo"
            + " FROM caja_sesion cs"
            + " LEFT JOIN (SELECT sesion_id,"
            + "   SUM(CASE WHEN tipo = 'INGRESO' THEN monto ELSE -monto END) AS neto"
            + "   FROM caja_movimiento GROUP BY sesion_id) m ON m.sesion_id = cs.id"
            + " WHERE 1=1";

    @Override
    public FlujoCajaReporte cargar(LocalDate desde, LocalDate hasta, Integer sucursalId) {
        FlujoCajaReporte reporte = new FlujoCajaReporte();
        reporte.setDesde(desde);
        reporte.setHasta(hasta);
        reporte.setSucursalId(sucursalId);
        Integer sucursal = sucursalId != null && sucursalId > 0 ? sucursalId : null;

        try (Connection con = DatabaseConnection.getConnection()) {
            List<SesionCruda> sesiones = cargarSesiones(con, desde, hasta, sucursal);
            Map<Integer, List<MovimientoCrudo>> movimientos =
                    cargarMovimientos(con, desde, hasta, sucursal);
            BigDecimal saldoSegunCierres = cargarSaldoCierres(con, desde, hasta, sucursal);

            List<FlujoCajaMovimiento> filas = new ArrayList<>();
            Map<String, BigDecimal> totalesPorRubro = new LinkedHashMap<>();
            for (String rubro : FlujoCajaRubroUtil.ORDEN) {
                totalesPorRubro.put(rubro, BigDecimal.ZERO);
            }

            BigDecimal saldo = BigDecimal.ZERO;
            BigDecimal aperturas = BigDecimal.ZERO;
            BigDecimal ingresos = BigDecimal.ZERO;
            BigDecimal egresos = BigDecimal.ZERO;
            BigDecimal retiros = BigDecimal.ZERO;
            BigDecimal ajustes = BigDecimal.ZERO;
            int cerradas = 0;
            int totalMovimientos = 0;

            for (SesionCruda s : sesiones) {
                if ("CERRADA".equalsIgnoreCase(s.estado)) cerradas++;
                BigDecimal inicial = nvl(s.montoInicial);
                aperturas = aperturas.add(inicial);
                saldo = saldo.add(inicial);

                FlujoCajaMovimiento apertura = new FlujoCajaMovimiento();
                apertura.setFecha(s.fechaApertura);
                apertura.setSesionId(s.id);
                apertura.setSesionEstado(s.estado);
                apertura.setSucursal(s.sucursal);
                apertura.setUsuario(s.usuario);
                apertura.setTipo("APERTURA");
                apertura.setRubro(FlujoCajaRubroUtil.APERTURA);
                apertura.setDescripcion("Monto inicial de la sesión #" + s.id);
                apertura.setIngreso(inicial);
                apertura.setEgreso(BigDecimal.ZERO);
                apertura.setSaldo(saldo);
                filas.add(apertura);

                for (MovimientoCrudo m : movimientos.getOrDefault(s.id, List.of())) {
                    totalMovimientos++;
                    BigDecimal monto = nvl(m.monto);
                    String tipo = m.tipo != null
                            ? m.tipo.trim().toUpperCase(Locale.ROOT) : "";
                    String rubro = FlujoCajaRubroUtil.clasificar(
                            tipo, m.descripcion, m.referenciaTipo);
                    boolean esIngreso = FlujoCajaRubroUtil.esIngreso(tipo);

                    FlujoCajaMovimiento fila = new FlujoCajaMovimiento();
                    fila.setFecha(m.fecha != null ? m.fecha : s.fechaApertura);
                    fila.setSesionId(s.id);
                    fila.setSesionEstado(s.estado);
                    fila.setSucursal(s.sucursal);
                    fila.setUsuario(m.usuario != null && !m.usuario.isBlank()
                            ? m.usuario : s.usuario);
                    fila.setTipo(tipo);
                    fila.setRubro(rubro);
                    fila.setDescripcion(m.descripcion != null && !m.descripcion.isBlank()
                            ? m.descripcion : "(Sin descripción)");
                    fila.setReferenciaId(m.referenciaId);
                    fila.setReferenciaTipo(m.referenciaTipo);

                    if (esIngreso) {
                        fila.setIngreso(monto);
                        fila.setEgreso(BigDecimal.ZERO);
                        saldo = saldo.add(monto);
                        ingresos = ingresos.add(monto);
                    } else {
                        fila.setIngreso(BigDecimal.ZERO);
                        fila.setEgreso(monto);
                        saldo = saldo.subtract(monto);
                        switch (tipo) {
                            case "RETIRO" -> retiros = retiros.add(monto);
                            case "AJUSTE" -> ajustes = ajustes.add(monto);
                            default -> egresos = egresos.add(monto);
                        }
                    }
                    fila.setSaldo(saldo);
                    filas.add(fila);
                    totalesPorRubro.merge(rubro, monto, BigDecimal::add);
                }
            }

            BigDecimal neto = ingresos.subtract(egresos).subtract(retiros).subtract(ajustes);
            reporte.setSesiones(sesiones.size());
            reporte.setSesionesCerradas(cerradas);
            reporte.setTotalMovimientos(totalMovimientos);
            reporte.setTotalAperturas(aperturas);
            reporte.setTotalIngresos(ingresos);
            reporte.setTotalEgresos(egresos);
            reporte.setTotalRetiros(retiros);
            reporte.setTotalAjustes(ajustes);
            reporte.setNetoMovimientos(neto);
            reporte.setSaldoFinal(saldo);
            reporte.setSaldoSegunCierres(saldoSegunCierres);
            reporte.setCuadra(saldo.compareTo(saldoSegunCierres) == 0);
            reporte.setTotalesPorRubro(totalesPorRubro);
            reporte.setMovimientos(filas);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo cargar el flujo de caja", e);
        }
        return reporte;
    }

    private static List<SesionCruda> cargarSesiones(Connection con, LocalDate desde,
                                                     LocalDate hasta, Integer sucursalId)
            throws SQLException {
        StringBuilder sql = new StringBuilder(SESIONES_BASE);
        List<Object> params = new ArrayList<>();
        aplicarFiltros(sql, params, desde, hasta, sucursalId);
        sql.append(" ORDER BY cs.fecha_apertura ASC NULLS LAST, cs.id ASC");

        List<SesionCruda> lista = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql.toString())) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SesionCruda s = new SesionCruda();
                    s.id = rs.getInt("id");
                    s.fechaApertura = fecha(rs.getTimestamp("fecha_apertura"));
                    s.montoInicial = rs.getBigDecimal("monto_inicial");
                    s.estado = texto(rs.getString("estado"));
                    s.sucursal = texto(rs.getString("sucursal"));
                    s.usuario = texto(rs.getString("usuario"));
                    lista.add(s);
                }
            }
        }
        return lista;
    }

    private static Map<Integer, List<MovimientoCrudo>> cargarMovimientos(
            Connection con, LocalDate desde, LocalDate hasta, Integer sucursalId)
            throws SQLException {
        StringBuilder sql = new StringBuilder(MOVIMIENTOS_BASE);
        List<Object> params = new ArrayList<>();
        aplicarFiltros(sql, params, desde, hasta, sucursalId);
        sql.append(" ORDER BY cs.fecha_apertura ASC NULLS LAST, cs.id ASC,")
                .append(" m.fecha ASC NULLS LAST, m.id ASC");

        Map<Integer, List<MovimientoCrudo>> porSesion = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement(sql.toString())) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MovimientoCrudo m = new MovimientoCrudo();
                    m.sesionId = rs.getInt("sesion_id");
                    m.tipo = rs.getString("tipo");
                    m.monto = rs.getBigDecimal("monto");
                    m.descripcion = rs.getString("descripcion");
                    int refId = rs.getInt("referencia_id");
                    m.referenciaId = rs.wasNull() ? null : refId;
                    m.referenciaTipo = rs.getString("referencia_tipo");
                    m.fecha = fecha(rs.getTimestamp("fecha"));
                    m.usuario = texto(rs.getString("usuario"));
                    porSesion.computeIfAbsent(m.sesionId, k -> new ArrayList<>()).add(m);
                }
            }
        }
        return porSesion;
    }

    private static BigDecimal cargarSaldoCierres(Connection con, LocalDate desde,
                                                  LocalDate hasta, Integer sucursalId)
            throws SQLException {
        StringBuilder sql = new StringBuilder(CIERRES_BASE);
        List<Object> params = new ArrayList<>();
        aplicarFiltros(sql, params, desde, hasta, sucursalId);
        try (PreparedStatement ps = con.prepareStatement(sql.toString())) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return nvl(rs.getBigDecimal("saldo"));
            }
        }
        return BigDecimal.ZERO;
    }

    private static void aplicarFiltros(StringBuilder sql, List<Object> params,
                                       LocalDate desde, LocalDate hasta, Integer sucursalId) {
        if (desde != null) {
            sql.append(" AND cs.fecha_apertura >= ?");
            params.add(desde.atStartOfDay());
        }
        if (hasta != null) {
            sql.append(" AND cs.fecha_apertura < ?");
            params.add(hasta.plusDays(1).atStartOfDay());
        }
        if (sucursalId != null && sucursalId > 0) {
            sql.append(" AND cs.sucursal_id = ?");
            params.add(sucursalId);
        }
    }

    private static void aplicar(PreparedStatement ps, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) ps.setObject(idx++, p);
    }

    private static LocalDateTime fecha(Timestamp timestamp) {
        return timestamp != null ? timestamp.toLocalDateTime() : null;
    }

    private static BigDecimal nvl(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static String texto(String valor) {
        return valor != null ? valor : "";
    }

    private static final class SesionCruda {
        int id;
        LocalDateTime fechaApertura;
        BigDecimal montoInicial;
        String estado;
        String sucursal;
        String usuario;
    }

    private static final class MovimientoCrudo {
        int sesionId;
        String tipo;
        BigDecimal monto;
        String descripcion;
        Integer referenciaId;
        String referenciaTipo;
        LocalDateTime fecha;
        String usuario;
    }
}
