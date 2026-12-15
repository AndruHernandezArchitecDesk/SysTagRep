package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.CierreCajaResumen;
import com.vendex.model.PaginaCierres;
import com.vendex.model.Usuario;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CierreCajaReporteDAOPostgres implements CierreCajaReporteDAO {

    private static final Logger LOG = Logger.getLogger(CierreCajaReporteDAO.class.getName());

    private static final String FROM = " FROM caja_sesion cs "
            + "LEFT JOIN usuarios u ON u.id = cs.usuario_id "
            + "LEFT JOIN sucursal s ON s.id = cs.sucursal_id "
            + "LEFT JOIN (SELECT sesion_id, "
            + "                  SUM(CASE WHEN tipo = 'INGRESO' THEN monto ELSE 0 END) AS ingresos, "
            + "                  SUM(CASE WHEN tipo <> 'INGRESO' THEN monto ELSE 0 END) AS egresos "
            + "           FROM caja_movimiento GROUP BY sesion_id) m ON m.sesion_id = cs.id ";

    @Override
    public PaginaCierres listar(LocalDate desde, LocalDate hasta, Integer usuarioId,
                                Integer sucursalId, String filtro, int page, int size) {
        int pagina = Math.max(1, page);
        int tamano = Math.max(1, size);
        List<Object> params = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE 1=1");

        if (desde != null) {
            where.append(" AND cs.fecha_apertura >= ?");
            params.add(desde.atStartOfDay());
        }
        if (hasta != null) {
            where.append(" AND cs.fecha_apertura < ?");
            params.add(hasta.plusDays(1).atStartOfDay());
        }
        if (usuarioId != null && usuarioId > 0) {
            where.append(" AND cs.usuario_id = ?");
            params.add(usuarioId);
        }
        if (sucursalId != null) {
            where.append(" AND cs.sucursal_id = ?");
            params.add(sucursalId);
        }
        if (filtro != null && !filtro.trim().isEmpty()) {
            String like = "%" + filtro.trim() + "%";
            where.append(" AND (u.nombre ILIKE ? OR u.apellido ILIKE ? OR u.username ILIKE ?"
                    + " OR cs.estado ILIKE ? OR cs.observaciones ILIKE ?)");
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }

        int total = 0;
        String sqlCount = "SELECT COUNT(*)" + FROM + where;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sqlCount)) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) total = rs.getInt(1);
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo contar los cierres de caja", e);
            return new PaginaCierres(List.of(), 0, pagina, tamano);
        }

        String sql = "SELECT cs.id, cs.fecha_apertura, cs.fecha_cierre, cs.monto_inicial, "
                + "cs.monto_fisico, cs.diferencia, cs.estado, cs.observaciones, "
                + "COALESCE(NULLIF(TRIM(COALESCE(u.nombre, '') || ' ' || COALESCE(u.apellido, '')), ''), "
                + "         COALESCE(u.username, 'Usuario #' || cs.usuario_id)) AS usuario, "
                + "COALESCE(s.nombre, 'Sucursal ' || COALESCE(cs.sucursal_id, 1)) AS sucursal, "
                + "COALESCE(m.ingresos, 0) AS ingresos, COALESCE(m.egresos, 0) AS egresos "
                + FROM + where
                + " ORDER BY cs.fecha_apertura DESC NULLS LAST, cs.id DESC LIMIT ? OFFSET ?";

        List<CierreCajaResumen> filas = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            int idx = aplicar(ps, params);
            ps.setInt(idx++, tamano);
            ps.setInt(idx, (pagina - 1) * tamano);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CierreCajaResumen c = new CierreCajaResumen();
                    c.setId(rs.getInt("id"));
                    c.setFechaApertura(fecha(rs.getTimestamp("fecha_apertura")));
                    c.setFechaCierre(fecha(rs.getTimestamp("fecha_cierre")));
                    c.setMontoInicial(rs.getBigDecimal("monto_inicial"));
                    c.setMontoFisico(rs.getBigDecimal("monto_fisico"));
                    c.setDiferencia(rs.getBigDecimal("diferencia"));
                    c.setEstado(rs.getString("estado"));
                    c.setObservaciones(rs.getString("observaciones"));
                    c.setUsuario(rs.getString("usuario"));
                    c.setSucursal(rs.getString("sucursal"));
                    c.setIngresos(valor(rs.getBigDecimal("ingresos")));
                    c.setEgresos(valor(rs.getBigDecimal("egresos")));
                    filas.add(c);
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo listar los cierres de caja", e);
            return new PaginaCierres(List.of(), total, pagina, tamano);
        }
        return new PaginaCierres(filas, total, pagina, tamano);
    }

    @Override
    public List<Usuario> listarUsuarios() {
        String sql = "SELECT DISTINCT u.id, u.nombre, u.apellido, u.username "
                + "FROM caja_sesion cs JOIN usuarios u ON u.id = cs.usuario_id "
                + "ORDER BY u.nombre, u.apellido, u.id";
        List<Usuario> usuarios = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Usuario u = new Usuario();
                u.setId(rs.getInt("id"));
                u.setNombre(rs.getString("nombre"));
                u.setApellido(rs.getString("apellido"));
                u.setUsername(rs.getString("username"));
                usuarios.add(u);
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudieron listar los usuarios de caja", e);
        }
        return usuarios;
    }

    private static int aplicar(PreparedStatement ps, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) ps.setObject(idx++, p);
        return idx;
    }

    private static LocalDateTime fecha(Timestamp timestamp) {
        return timestamp != null ? timestamp.toLocalDateTime() : null;
    }

    private static BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
