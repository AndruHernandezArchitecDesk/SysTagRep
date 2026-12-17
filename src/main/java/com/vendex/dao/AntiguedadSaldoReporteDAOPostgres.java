package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.AntiguedadDocumento;
import com.vendex.model.AntiguedadSaldoFila;
import com.vendex.model.PaginaAntiguedadSaldo;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consulta la antigüedad de saldos directamente sobre las cuentas pendientes.
 * No recalcula intereses ni cuotas: usa {@code total - adelanto}, igual que las
 * vistas de cartera, para que los totales cuadren con ellas.
 */
public class AntiguedadSaldoReporteDAOPostgres implements AntiguedadSaldoReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(AntiguedadSaldoReporteDAO.class.getName());

    private static final String DOCS_COBRAR =
            "WITH docs AS ("
            + " SELECT cpc.cliente_id AS tercero_id,"
            + "   COALESCE(cl.nombre, '') AS tercero,"
            + "   COALESCE(cl.identificacion, '') AS identificacion,"
            + "   COALESCE(nv.codigo, fr.codigo, '') AS codigo,"
            + "   '' AS descripcion,"
            + "   COALESCE(nv.fecha, fr.fecha)::date AS fecha,"
            + "   (cpc.fecha_registro::date + make_interval(days => COALESCE(cpc.meses_plazo, 0)))::date AS vencimiento,"
            + "   COALESCE(cpc.total, 0) AS total,"
            + "   COALESCE(cpc.adelanto, 0) AS adelanto,"
            + "   COALESCE(cpc.total, 0) - COALESCE(cpc.adelanto, 0) AS saldo,"
            + "   cpc.fecha_registro::date AS fecha_registro,"
            + "   COALESCE(nv.sucursal_id, fr.sucursal_id, 1) AS sucursal_id"
            + " FROM cuentas_por_cobrar cpc"
            + " INNER JOIN cliente cl ON cl.id = cpc.cliente_id"
            + " LEFT JOIN nota_venta_registro nv ON nv.id = cpc.nota_venta_id"
            + " LEFT JOIN factura_registro fr ON fr.id = cpc.factura_registro_id"
            + " WHERE cpc.estado = 'Pendiente'"
            + ")";

    private static final String DOCS_PAGAR =
            "WITH docs AS ("
            + " SELECT cpp.proveedor_id AS tercero_id,"
            + "   COALESCE(pv.nombre, '') AS tercero,"
            + "   COALESCE(pv.identificacion, '') AS identificacion,"
            + "   COALESCE(i.codigo, i.numero_factura, '') AS codigo,"
            + "   COALESCE(i.descripcion, '') AS descripcion,"
            + "   COALESCE(i.fecha_ingreso, cpp.fecha_registro)::date AS fecha,"
            + "   (cpp.fecha_registro::date + make_interval(months => COALESCE(cpp.meses_plazo, 0)))::date AS vencimiento,"
            + "   COALESCE(cpp.total, 0) AS total,"
            + "   COALESCE(cpp.adelanto, 0) AS adelanto,"
            + "   COALESCE(cpp.total, 0) - COALESCE(cpp.adelanto, 0) AS saldo,"
            + "   cpp.fecha_registro::date AS fecha_registro,"
            + "   COALESCE(i.sucursal_id, 1) AS sucursal_id"
            + " FROM cuentas_por_pagar cpp"
            + " INNER JOIN proveedor pv ON pv.id = cpp.proveedor_id"
            + " LEFT JOIN inventario i ON i.id = cpp.inventario_id"
            + " WHERE cpp.estado = 'Pendiente'"
            + ")";

    private static final String CON_DIAS =
            ", con_dias AS ("
            + " SELECT *, (?::date - vencimiento) AS dias"
            + " FROM docs"
            + " WHERE saldo > 0"
            + "   AND fecha_registro <= ?::date"
            + "   AND (? = 0 OR sucursal_id = ?)"
            + "   AND (? = '' OR tercero ILIKE ? OR identificacion ILIKE ?)"
            + ") ";

    private static final String SELECT_AGRUPADO =
            "SELECT tercero_id, tercero, identificacion,"
            + " SUM(CASE WHEN dias <= 0 THEN saldo ELSE 0 END) AS corriente,"
            + " SUM(CASE WHEN dias BETWEEN 1 AND 30 THEN saldo ELSE 0 END) AS d1_30,"
            + " SUM(CASE WHEN dias BETWEEN 31 AND 60 THEN saldo ELSE 0 END) AS d31_60,"
            + " SUM(CASE WHEN dias BETWEEN 61 AND 90 THEN saldo ELSE 0 END) AS d61_90,"
            + " SUM(CASE WHEN dias > 90 THEN saldo ELSE 0 END) AS mas90,"
            + " SUM(saldo) AS total"
            + " FROM con_dias"
            + " GROUP BY tercero_id, tercero, identificacion";

    @Override
    public PaginaAntiguedadSaldo listar(String tipo, LocalDate corte, Integer sucursalId,
                                        String filtro, int page, int size) {
        int pagina = Math.max(1, page);
        int tamano = Math.max(1, size);
        LocalDate fechaCorte = corte != null ? corte : LocalDate.now();
        int sucursal = sucursalId != null ? sucursalId : 0;
        String texto = filtro != null ? filtro.trim() : "";
        String like = "%" + texto + "%";
        String base = cte(tipo) + CON_DIAS;

        try (Connection con = DatabaseConnection.getConnection()) {
            int total;
            String sqlCount = base + "SELECT COUNT(*) FROM ("
                    + "SELECT 1 FROM con_dias GROUP BY tercero_id, tercero, identificacion) x";
            try (PreparedStatement ps = con.prepareStatement(sqlCount)) {
                aplicarFiltros(ps, fechaCorte, sucursal, texto, like);
                total = 0;
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) total = rs.getInt(1);
                }
            }

            List<AntiguedadSaldoFila> filas = new ArrayList<>();
            String sql = base + SELECT_AGRUPADO + " ORDER BY total DESC, tercero ASC LIMIT ? OFFSET ?";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                int idx = aplicarFiltros(ps, fechaCorte, sucursal, texto, like);
                ps.setInt(idx++, tamano);
                ps.setInt(idx, (pagina - 1) * tamano);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        AntiguedadSaldoFila f = new AntiguedadSaldoFila();
                        f.setTerceroId(rs.getInt("tercero_id"));
                        f.setTercero(rs.getString("tercero"));
                        f.setIdentificacion(rs.getString("identificacion"));
                        f.setCorriente(rs.getBigDecimal("corriente"));
                        f.setD1a30(rs.getBigDecimal("d1_30"));
                        f.setD31a60(rs.getBigDecimal("d31_60"));
                        f.setD61a90(rs.getBigDecimal("d61_90"));
                        f.setMas90(rs.getBigDecimal("mas90"));
                        f.setTotal(rs.getBigDecimal("total"));
                        filas.add(f);
                    }
                }
            }
            return new PaginaAntiguedadSaldo(filas, total, pagina, tamano);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo calcular la antigüedad de saldos", e);
            return new PaginaAntiguedadSaldo(List.of(), 0, pagina, tamano);
        }
    }

    @Override
    public List<AntiguedadDocumento> detalle(String tipo, int terceroId, LocalDate corte,
                                             Integer sucursalId) {
        LocalDate fechaCorte = corte != null ? corte : LocalDate.now();
        int sucursal = sucursalId != null ? sucursalId : 0;
        String sql = cte(tipo)
                + " SELECT codigo, descripcion, fecha, vencimiento,"
                + " (?::date - vencimiento) AS dias, total, adelanto, saldo"
                + " FROM docs"
                + " WHERE tercero_id = ? AND saldo > 0"
                + "   AND fecha_registro <= ?::date"
                + "   AND (? = 0 OR sucursal_id = ?)"
                + " ORDER BY vencimiento ASC, codigo ASC";

        List<AntiguedadDocumento> documentos = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            int idx = 1;
            ps.setObject(idx++, fechaCorte);
            ps.setInt(idx++, terceroId);
            ps.setObject(idx++, fechaCorte);
            ps.setInt(idx++, sucursal);
            ps.setInt(idx, sucursal);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AntiguedadDocumento d = new AntiguedadDocumento();
                    d.setCodigo(rs.getString("codigo"));
                    d.setDescripcion(rs.getString("descripcion"));
                    d.setFecha(fecha(rs.getDate("fecha")));
                    d.setVencimiento(fecha(rs.getDate("vencimiento")));
                    d.setDiasVencido(rs.getInt("dias"));
                    d.setTotal(rs.getBigDecimal("total"));
                    d.setAdelanto(rs.getBigDecimal("adelanto"));
                    d.setSaldo(rs.getBigDecimal("saldo"));
                    documentos.add(d);
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo obtener el detalle de antigüedad", e);
        }
        return documentos;
    }

    private static String cte(String tipo) {
        return "PAGAR".equalsIgnoreCase(tipo) ? DOCS_PAGAR : DOCS_COBRAR;
    }

    private static int aplicarFiltros(PreparedStatement ps, LocalDate corte, int sucursal,
                                      String texto, String like) throws SQLException {
        int idx = 1;
        ps.setObject(idx++, corte);
        ps.setObject(idx++, corte);
        ps.setInt(idx++, sucursal);
        ps.setInt(idx++, sucursal);
        ps.setString(idx++, texto);
        ps.setString(idx++, like);
        ps.setString(idx, like);
        return idx + 1;
    }

    private static LocalDate fecha(Date valor) {
        return valor != null ? valor.toLocalDate() : null;
    }
}
