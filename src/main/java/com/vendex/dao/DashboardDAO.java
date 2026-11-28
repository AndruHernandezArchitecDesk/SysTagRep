package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public interface DashboardDAO {

    Map<String, Double> ventasPorDia(int ultimosDias);

    Map<String, Double> facturasPorDia(int ultimosDias);

    Map<String, Double> facturasNetasPorDia(int ultimosDias);

    Map<String, Integer> inventarioPorMarca();

    Map<String, Integer> inventarioPorGrupo();

    double ventasDelDia(LocalDate fecha);

    double ventasNetasDelDia(LocalDate fecha);

    Map<String, Double> notasCreditoPorDia(int ultimosDias);

    int notasCreditoEmitidasDelDia(LocalDate fecha);

    Map<String, Double> notasDebitoPorDia(int ultimosDias);

    int notasDebitoEmitidasDelDia(LocalDate fecha);

    int facturasEmitidasDelDia(LocalDate fecha);

    int productosVendidosDelDia(LocalDate fecha);

    int clientesAtendidosDelDia(LocalDate fecha);

    Map<String, Double> comprasPorDia(int ultimosDias);

    /**
     * Estadísticas de ventas mensuales: total, promedio, máximo y porcentaje de crecimiento.
     * @return Map con claves: "total", "promedio", "maximo", "crecimientoPorcentaje"
     */
    Map<String, Double> estadisticasVentasMensuales(int ultimosMeses);

    /**
     * Ventas por mes para gráfico de área (últimos N meses).
     * Clave: "YYYY-MM", Valor: total ventas del mes
     */
    Map<String, Double> ventasPorMes(int ultimosMeses);

    /**
     * Clientes acumulados por mes (crecimiento acumulado, únicos, sin duplicados).
     * Clave: "YYYY-MM", Valor: total de clientes registrados hasta el cierre de ese mes.
     */
    Map<String, Double> clientesAcumuladosPorMes();

    /**
     * Ventas agrupadas por forma de pago.
     * Clave: nombre forma de pago, Valor: monto total vendido.
     */
    Map<String, Double> ventasPorFormaPago();
}
