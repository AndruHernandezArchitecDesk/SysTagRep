package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.PaginaProformas;
import com.vendex.model.ProformaDoc;
import com.vendex.model.ProformaResumen;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProformaHistorialDAOPostgres implements ProformaHistorialDAO {

    private static final Logger LOG = Logger.getLogger(ProformaHistorialDAO.class.getName());

    private static final String FROM = " FROM nota_venta_registro nvr "
            + "LEFT JOIN cliente c ON c.id = nvr.cliente_id "
            + "LEFT JOIN usuarios u ON u.id = nvr.usuario_id "
            + "LEFT JOIN sucursal s ON s.id = nvr.sucursal_id ";

    @Override
    public PaginaProformas listar(String filtro, LocalDate desde, LocalDate hasta, Integer sucursalId,
                                  int page, int size) {
        int pagina = Math.max(1, page);
        int tamano = Math.max(1, size);
        List<Object> params = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (filtro != null && !filtro.trim().isEmpty()) {
            String like = "%" + filtro.trim() + "%";
            where.append(" AND (nvr.codigo ILIKE ? OR c.nombre ILIKE ? OR c.identificacion ILIKE ?"
                    + " OR u.nombre ILIKE ? OR u.apellido ILIKE ?)");
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (desde != null) {
            where.append(" AND nvr.fecha >= ?");
            params.add(desde.atStartOfDay());
        }
        if (hasta != null) {
            where.append(" AND nvr.fecha < ?");
            params.add(hasta.plusDays(1).atStartOfDay());
        }
        if (sucursalId != null) {
            where.append(" AND nvr.sucursal_id = ?");
            params.add(sucursalId);
        }

        int total = 0;
        String sqlCount = "SELECT COUNT(*)" + FROM + where;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sqlCount)) {
            aplicar(ps, params, 1);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) total = rs.getInt(1);
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo contar el historial de proformas", e);
            return new PaginaProformas(List.of(), 0, pagina, tamano);
        }

        String sql = "SELECT nvr.id, nvr.codigo, nvr.fecha, nvr.forma_pago, "
                + "COALESCE(c.nombre, '') AS cliente, COALESCE(c.identificacion, '') AS identificacion, "
                + "COALESCE(d.items, 0) AS items, COALESCE(d.total, 0) AS total, "
                + "COALESCE(NULLIF(TRIM(COALESCE(u.nombre, '') || ' ' || COALESCE(u.apellido, '')), ''), '') AS usuario, "
                + "COALESCE(s.nombre, '') AS sucursal "
                + "FROM nota_venta_registro nvr "
                + "LEFT JOIN cliente c ON c.id = nvr.cliente_id "
                + "LEFT JOIN usuarios u ON u.id = nvr.usuario_id "
                + "LEFT JOIN sucursal s ON s.id = nvr.sucursal_id "
                + "LEFT JOIN (SELECT nota_venta_registro_id AS rid, COUNT(*) AS items, SUM(total) AS total "
                + "           FROM nota_venta_detalle GROUP BY nota_venta_registro_id) d ON d.rid = nvr.id "
                + where
                + " ORDER BY nvr.fecha DESC NULLS LAST, nvr.id DESC LIMIT ? OFFSET ?";

        List<ProformaResumen> filas = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            int idx = aplicar(ps, params, 1);
            ps.setInt(idx, tamano);
            ps.setInt(idx + 1, (pagina - 1) * tamano);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProformaResumen p = new ProformaResumen();
                    p.setId(rs.getInt("id"));
                    p.setCodigo(rs.getString("codigo"));
                    p.setFecha(rs.getObject("fecha", LocalDateTime.class));
                    p.setCliente(rs.getString("cliente"));
                    p.setIdentificacion(rs.getString("identificacion"));
                    p.setFormaPago(rs.getString("forma_pago"));
                    p.setItems(rs.getInt("items"));
                    p.setTotal(rs.getBigDecimal("total"));
                    p.setUsuario(rs.getString("usuario"));
                    p.setSucursal(rs.getString("sucursal"));
                    filas.add(p);
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo listar el historial de proformas", e);
            return new PaginaProformas(List.of(), total, pagina, tamano);
        }
        return new PaginaProformas(filas, total, pagina, tamano);
    }

    private static int aplicar(PreparedStatement ps, List<Object> params, int desde) throws SQLException {
        int idx = desde;
        for (Object p : params) ps.setObject(idx++, p);
        return idx;
    }

    @Override
    public ProformaDoc obtener(int id) {
        String sqlCabecera = "SELECT nvr.id, nvr.codigo, nvr.fecha, nvr.forma_pago, "
                + "COALESCE(c.nombre, '') AS cliente, COALESCE(c.identificacion, '') AS identificacion, "
                + "COALESCE(c.direccion, '') AS direccion, COALESCE(c.telefono, '') AS telefono, "
                + "COALESCE(c.correo, '') AS correo "
                + "FROM nota_venta_registro nvr LEFT JOIN cliente c ON c.id = nvr.cliente_id "
                + "WHERE nvr.id = ?";
        ProformaDoc doc = null;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sqlCabecera)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    doc = new ProformaDoc();
                    doc.setId(rs.getInt("id"));
                    doc.setCodigo(rs.getString("codigo"));
                    doc.setFecha(rs.getObject("fecha", LocalDateTime.class));
                    doc.setFormaPago(rs.getString("forma_pago"));
                    doc.setClienteNombre(rs.getString("cliente"));
                    doc.setClienteIdentificacion(rs.getString("identificacion"));
                    doc.setClienteDireccion(rs.getString("direccion"));
                    doc.setClienteTelefono(rs.getString("telefono"));
                    doc.setClienteCorreo(rs.getString("correo"));
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo leer la cabecera de la proforma " + id, e);
            return null;
        }
        if (doc == null) return null;

        String sqlDetalle = "SELECT descripcion, cantidad, precio_unitario, subtotal, iva, descuento, total "
                + "FROM nota_venta_detalle WHERE nota_venta_registro_id = ? ORDER BY id";
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal iva = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sqlDetalle)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProformaDoc.Linea l = new ProformaDoc.Linea();
                    l.setDescripcion(rs.getString("descripcion"));
                    l.setCantidad(rs.getInt("cantidad"));
                    l.setPrecioUnitario(valor(rs.getBigDecimal("precio_unitario")));
                    l.setTotal(valor(rs.getBigDecimal("total")));
                    doc.getLineas().add(l);

                    subtotal = subtotal.add(valor(rs.getBigDecimal("subtotal")));
                    iva = iva.add(valor(rs.getBigDecimal("iva")));
                    descuento = descuento.add(valor(rs.getBigDecimal("descuento")));
                    total = total.add(valor(rs.getBigDecimal("total")));
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudieron leer las líneas de la proforma " + id, e);
        }
        doc.setSubtotal(subtotal);
        doc.setIva(iva);
        doc.setDescuento(descuento);
        doc.setTotal(total);
        return doc;
    }

    private static BigDecimal valor(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }
}
