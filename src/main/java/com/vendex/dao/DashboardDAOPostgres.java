package com.vendex.dao;

import com.vendex.config.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

public class DashboardDAOPostgres implements DashboardDAO {

    /**
     * Ventas por día: suma de totales de nota_venta_detalle agrupada por fecha de registro de nota_venta_registro.
     */
    public Map<String, Double> ventasPorDia(int ultimosDias) {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = "SELECT CAST(nvr.fecha_registro AS DATE) AS dia, SUM(nvd.total) AS total_ventas " +
                     "FROM nota_venta_registro nvr " +
                     "JOIN nota_venta_detalle nvd ON nvd.nota_venta_registro_id = nvr.id " +
                     "WHERE nvr.fecha_registro >= NOW() - (? || ' days')::INTERVAL " +
                     "GROUP BY dia ORDER BY dia ASC";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ultimosDias);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String dia = rs.getDate("dia").toLocalDate().toString();
                double total = rs.getDouble("total_ventas");
                mapa.merge(dia, total, Double::sum);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return mapa;
    }

    /**
     * Facturas electrónicas por día: suma de total de factura_registro agrupada por fecha.
     */
    public Map<String, Double> facturasPorDia(int ultimosDias) {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = "SELECT CAST(fecha_registro AS DATE) AS dia, SUM(total) AS total_facturas " +
                     "FROM factura_registro " +
                     "WHERE fecha_registro >= NOW() - (? || ' days')::INTERVAL " +
                     "GROUP BY dia ORDER BY dia ASC";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ultimosDias);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String dia = rs.getDate("dia").toLocalDate().toString();
                double total = rs.getDouble("total_facturas");
                mapa.merge(dia, total, Double::sum);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        // restar NC para ventas netas si se requiere en grafico
        return mapa;
    }

    public Map<String, Double> facturasNetasPorDia(int ultimosDias) {
        Map<String, Double> fact = facturasPorDia(ultimosDias);
        Map<String, Double> nc = notasCreditoPorDia(ultimosDias);
        for (String k: nc.keySet()) fact.merge(k, -nc.get(k), Double::sum);
        return fact;
    }

    /**
     * Inventario por marca: suma de cantidad agrupada por marca.
     */
    public Map<String, Integer> inventarioPorMarca() {
        Map<String, Integer> mapa = new LinkedHashMap<>();
        String sql = "SELECT m.nombre AS marca, SUM(i.cantidad) AS total " +
                     "FROM inventario i JOIN marca m ON i.marca_id = m.id " +
                     "GROUP BY m.nombre ORDER BY total DESC";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                mapa.put(rs.getString("marca"), rs.getInt("total"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return mapa;
    }

    /**
     * Inventario por grupo: suma de cantidad agrupada por grupo.
     */
    public Map<String, Integer> inventarioPorGrupo() {
        Map<String, Integer> mapa = new LinkedHashMap<>();
        String sql = "SELECT g.nombre AS grupo, SUM(i.cantidad) AS total " +
                     "FROM inventario i JOIN grupo g ON i.grupo_id = g.id " +
                     "GROUP BY g.nombre ORDER BY total DESC";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                mapa.put(rs.getString("grupo"), rs.getInt("total"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return mapa;
    }

    /**
     * Ventas del día neto: facturas - notas de crédito autorizadas del dia.
     */
    public double ventasDelDia(LocalDate fecha) {
        double total = 0.0;
        String sql = "SELECT COALESCE(SUM(total), 0) AS total_ventas FROM factura_registro WHERE CAST(fecha AS DATE) = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, fecha);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) total = rs.getDouble("total_ventas");
        } catch (SQLException e) { e.printStackTrace(); }
        double nc = 0.0;
        String sqlNc = "SELECT COALESCE(SUM(valor_modificacion),0) FROM nota_credito_registro WHERE estado_sri='AUTORIZADA' AND CAST(fecha_emision AS DATE)=?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sqlNc)) {
            ps.setObject(1, fecha);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) nc = rs.getDouble(1);
        } catch (SQLException e) { /* tabla puede no existir aun */ }
        return total - nc;
    }

    public double ventasNetasDelDia(LocalDate fecha) { return ventasDelDia(fecha); }

    public Map<String, Double> notasCreditoPorDia(int ultimosDias) {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = "SELECT CAST(fecha_emision AS DATE) AS dia, SUM(valor_modificacion) AS total FROM nota_credito_registro WHERE estado_sri='AUTORIZADA' AND fecha_emision >= NOW() - (? || ' days')::INTERVAL GROUP BY dia ORDER BY dia ASC";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ultimosDias);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) mapa.put(rs.getDate("dia").toLocalDate().toString(), rs.getDouble("total"));
        } catch (SQLException e) { /* ignore si tabla no existe */ }
        return mapa;
    }

    public int notasCreditoEmitidasDelDia(LocalDate fecha) {
        String sql = "SELECT COUNT(*) FROM nota_credito_registro WHERE CAST(fecha_emision AS DATE)=?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, fecha);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {}
        return 0;
    }

    public Map<String, Double> notasDebitoPorDia(int ultimosDias) {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = "SELECT CAST(fecha_emision AS DATE) AS dia, SUM(valor_total) AS total FROM nota_debito_registro WHERE estado_sri='AUTORIZADO' AND fecha_emision >= NOW() - (? || ' days')::INTERVAL GROUP BY dia ORDER BY dia ASC";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ultimosDias);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) mapa.put(rs.getDate("dia").toLocalDate().toString(), rs.getDouble("total"));
        } catch (SQLException e) { /* ignore si tabla no existe */ }
        return mapa;
    }

    public int notasDebitoEmitidasDelDia(LocalDate fecha) {
        String sql = "SELECT COUNT(*) FROM nota_debito_registro WHERE CAST(fecha_emision AS DATE)=?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, fecha);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {}
        return 0;
    }

    /**
     * Facturas emitidas: cantidad de registros de factura_registro de la fecha indicada.
     */
    public int facturasEmitidasDelDia(LocalDate fecha) {
        int conteo = 0;
        String sql = "SELECT COUNT(*) AS cantidad FROM factura_registro WHERE CAST(fecha AS DATE) = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, fecha);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                conteo = rs.getInt("cantidad");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return conteo;
    }

    /**
     * Productos vendidos: suma de cantidad de factura_detalle de las facturas de la fecha indicada.
     */
    public int productosVendidosDelDia(LocalDate fecha) {
        int cantidad = 0;
        String sql = "SELECT COALESCE(SUM(fd.cantidad), 0) AS cantidad " +
                     "FROM factura_detalle fd " +
                     "JOIN factura_registro fr ON fr.id = fd.factura_registro_id " +
                     "WHERE CAST(fr.fecha AS DATE) = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, fecha);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                cantidad = rs.getInt("cantidad");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return cantidad;
    }

    /**
     * Clientes atendidos: clientes distintos con facturas en la fecha indicada.
     */
    public int clientesAtendidosDelDia(LocalDate fecha) {
        int conteo = 0;
        String sql = "SELECT COUNT(DISTINCT fr.cliente_id) AS cantidad " +
                     "FROM factura_registro fr WHERE CAST(fr.fecha AS DATE) = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, fecha);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                conteo = rs.getInt("cantidad");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return conteo;
    }

    /**
     * Compras por día: suma de (costo_sin_iva * cantidad) de inventario agrupada por fecha_ingreso.
     */
    public Map<String, Double> comprasPorDia(int ultimosDias) {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = "SELECT CAST(fecha_ingreso AS DATE) AS dia, SUM(costo_sin_iva * cantidad) AS total_compras " +
                     "FROM inventario " +
                     "WHERE fecha_ingreso IS NOT NULL " +
                     "AND fecha_ingreso >= NOW() - (? || ' days')::INTERVAL " +
                     "GROUP BY dia ORDER BY dia ASC";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ultimosDias);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String dia = rs.getDate("dia").toLocalDate().toString();
                double total = rs.getDouble("total_compras");
                mapa.merge(dia, total, Double::sum);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return mapa;
    }

    /**
     * Ventas por mes para gráfico de área (últimos N meses).
     * Clave: "YYYY-MM", Valor: total ventas del mes (facturas - notas crédito)
     */
    @Override
    public Map<String, Double> ventasPorMes(int ultimosMeses) {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = """
            SELECT to_char(fecha, 'YYYY-MM') AS mes, SUM(total) AS total_mes
            FROM factura_registro
            WHERE fecha >= NOW() - (? || ' months')::INTERVAL
            GROUP BY mes
            ORDER BY mes ASC
            """;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ultimosMeses);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String mes = rs.getString("mes");
                double total = rs.getDouble("total_mes");
                mapa.put(mes, total);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        // Restar notas de crédito
        Map<String, Double> nc = notasCreditoPorMes(ultimosMeses);
        for (String k : nc.keySet()) {
            mapa.merge(k, -nc.get(k), Double::sum);
        }
        return mapa;
    }

    /**
     * Notas de crédito por mes para restar de las ventas.
     */
    private Map<String, Double> notasCreditoPorMes(int ultimosMeses) {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = """
            SELECT to_char(fecha_emision, 'YYYY-MM') AS mes, SUM(valor_modificacion) AS total_mes
            FROM nota_credito_registro
            WHERE estado_sri = 'AUTORIZADA'
              AND fecha_emision >= NOW() - (? || ' months')::INTERVAL
            GROUP BY mes
            ORDER BY mes ASC
            """;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ultimosMeses);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String mes = rs.getString("mes");
                double total = rs.getDouble("total_mes");
                mapa.put(mes, total);
            }
        } catch (SQLException e) {
            // ignore si tabla no existe
        }
        return mapa;
    }

    /**
     * Estadísticas de ventas mensuales: total, promedio, máximo y porcentaje de crecimiento.
     * @return Map con claves: "total", "promedio", "maximo", "crecimientoPorcentaje"
     */
    @Override
    public Map<String, Double> clientesAcumuladosPorMes() {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = """
            SELECT mes, SUM(total_mes) OVER (ORDER BY mes ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS acumulado
            FROM (
              SELECT to_char(fecha_registro, 'YYYY-MM') AS mes, COUNT(DISTINCT id) AS total_mes
              FROM cliente
              WHERE fecha_registro IS NOT NULL
              GROUP BY mes
            ) t
            ORDER BY mes
            """;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String mes = rs.getString("mes");
                double acumulado = rs.getDouble("acumulado");
                mapa.put(mes, acumulado);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return mapa;
    }

    /**
     * Estadísticas de ventas mensuales: total, promedio, máximo y porcentaje de crecimiento.
     * @return Map con claves: "total", "promedio", "maximo", "crecimientoPorcentaje"
     */
    @Override
    public Map<String, Double> estadisticasVentasMensuales(int ultimosMeses) {
        Map<String, Double> resultado = new LinkedHashMap<>();
        Map<String, Double> ventasPorMes = ventasPorMes(ultimosMeses);

        if (ventasPorMes.isEmpty()) {
            resultado.put("total", 0.0);
            resultado.put("promedio", 0.0);
            resultado.put("maximo", 0.0);
            resultado.put("crecimientoPorcentaje", 0.0);
            return resultado;
        }

        double total = 0.0;
        double maximo = Double.MIN_VALUE;
        int count = 0;
        Double primerMes = null;
        Double ultimoMes = null;

        for (Map.Entry<String, Double> entry : ventasPorMes.entrySet()) {
            double valor = entry.getValue();
            total += valor;
            if (valor > maximo) maximo = valor;
            count++;
            if (primerMes == null) primerMes = valor;
            ultimoMes = valor;
        }

        double promedio = count > 0 ? total / count : 0.0;
        double crecimiento = 0.0;
        if (primerMes != null && primerMes > 0 && ultimoMes != null) {
            crecimiento = ((ultimoMes - primerMes) / primerMes) * 100.0;
        }

        resultado.put("total", total);
        resultado.put("promedio", promedio);
        resultado.put("maximo", maximo);
        resultado.put("crecimientoPorcentaje", crecimiento);

        return resultado;
    }

    /**
     * Ventas agrupadas por forma de pago.
     * Clave: nombre forma de pago, Valor: monto total vendido.
     */
    @Override
    public Map<String, Double> ventasPorFormaPago() {
        Map<String, Double> mapa = new LinkedHashMap<>();
        String sql = """
            SELECT forma_pago, SUM(total) AS total_forma
            FROM factura_registro
            WHERE forma_pago IS NOT NULL AND forma_pago != ''
            GROUP BY forma_pago
            ORDER BY total_forma DESC
            """;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String forma = rs.getString("forma_pago");
                double total = rs.getDouble("total_forma");
                mapa.put(forma, total);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return mapa;
    }
}
