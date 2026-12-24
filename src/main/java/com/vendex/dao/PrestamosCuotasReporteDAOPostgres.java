package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.PrestamoCuotaReporteItem;
import com.vendex.model.PrestamosCuotasReporte;
import com.vendex.util.AlertaCuotaUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Arma el reporte de préstamos y cuotas directamente sobre las tablas de
 * préstamos, sin modificar datos.
 *
 * <p><b>Préstamos:</b> todos los préstamos no eliminados (igual que la lista de
 * {@code PrestamoView}). El saldo pendiente es la suma de
 * {@code monto - monto_pagado} de las cuotas no pagadas; las cuotas pagadas se
 * cuentan por estado {@code PAGADA}; la próxima cuota es la no pagada con menor
 * fecha de vencimiento.</p>
 *
 * <p><b>Cuotas pendientes:</b> solo préstamos en estado {@code ACTIVO}, con
 * cuotas no pagadas y falta mayor a cero, igual que
 * {@code PrestamoDAO.listarCuotasPendientes()} usado por las alertas. Cada
 * cuota se clasifica con {@link AlertaCuotaUtil} frente a la fecha de corte:
 * VENCIDA si venció antes del corte y POR VENCER si vence entre el corte y dos
 * días después. Los totales de vencidas y por vencer coinciden con las alertas
 * {@code PRESTAMO_CUOTA_VENCIDA} y {@code PRESTAMO_CUOTA_PROXIMA}.</p>
 */
public class PrestamosCuotasReporteDAOPostgres implements PrestamosCuotasReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(PrestamosCuotasReporteDAO.class.getName());

    private static final String PRESTAMOS_SQL =
            "SELECT p.id, p.entidad_id, ef.nombre AS entidad, p.monto_principal,"
            + " p.tasa_periodo_pct, p.periodicidad, p.numero_cuotas, p.cuota_monto,"
            + " p.total_a_pagar, p.total_interes, p.fecha_inicio, p.estado,"
            + " p.meta_periodicidad, p.meta_monto, p.fecha_registro"
            + " FROM prestamo p"
            + " INNER JOIN entidad_financiera ef ON ef.id = p.entidad_id"
            + " WHERE p.estado IS DISTINCT FROM 'ELIMINADO'"
            + " ORDER BY CASE WHEN p.estado = 'ACTIVO' THEN 0 ELSE 1 END,"
            + " p.fecha_registro DESC, p.id DESC";

    private static final String CUOTAS_SQL =
            "SELECT c.id, c.prestamo_id, c.numero, c.fecha_vencimiento,"
            + " c.monto, c.monto_pagado, c.estado"
            + " FROM prestamo_cuota c"
            + " INNER JOIN prestamo p ON p.id = c.prestamo_id"
            + " WHERE p.estado IS DISTINCT FROM 'ELIMINADO'"
            + " ORDER BY c.prestamo_id, c.numero";

    @Override
    public PrestamosCuotasReporte cargar(LocalDate fechaCorte) {
        LocalDate corte = fechaCorte != null ? fechaCorte : LocalDate.now();
        SQLException ultimo = null;
        for (int intento = 0; intento < 2; intento++) {
            try (Connection con = DatabaseConnection.getConnection()) {
                return cargar(con, corte);
            } catch (SQLException e) {
                ultimo = e;
                if (intento == 0 && e.getMessage() != null
                        && e.getMessage().contains("does not exist")) {
                    try {
                        DatabaseConnection.ensurePrestamoSchema();
                    } catch (Exception ignore) {
                    }
                    continue;
                }
                break;
            }
        }
        LOG.log(Level.WARNING, "No se pudo cargar el reporte de préstamos y cuotas", ultimo);
        PrestamosCuotasReporte vacio = new PrestamosCuotasReporte();
        vacio.setFechaCorte(corte);
        return vacio;
    }

    private PrestamosCuotasReporte cargar(Connection con, LocalDate corte) throws SQLException {
        PrestamosCuotasReporte reporte = new PrestamosCuotasReporte();
        reporte.setFechaCorte(corte);
        Map<Integer, PrestamoCuotaReporteItem> porPrestamo = new LinkedHashMap<>();

        try (PreparedStatement ps = con.prepareStatement(PRESTAMOS_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                PrestamoCuotaReporteItem item = new PrestamoCuotaReporteItem();
                item.setPrestamoId(rs.getInt("id"));
                item.setEntidad(rs.getString("entidad"));
                item.setPrincipal(rs.getBigDecimal("monto_principal"));
                item.setTasaPct(rs.getBigDecimal("tasa_periodo_pct"));
                item.setPeriodicidad(rs.getString("periodicidad"));
                item.setTotalCuotas(rs.getInt("numero_cuotas"));
                item.setCuotaMonto(rs.getBigDecimal("cuota_monto"));
                item.setTotalAPagar(rs.getBigDecimal("total_a_pagar"));
                item.setTotalInteres(rs.getBigDecimal("total_interes"));
                Date fi = rs.getDate("fecha_inicio");
                if (fi != null) item.setFechaInicio(fi.toLocalDate());
                item.setEstadoPrestamo(rs.getString("estado"));
                Timestamp fr = rs.getTimestamp("fecha_registro");
                if (fr != null) item.setFechaRegistro(fr.toLocalDateTime());
                reporte.getPrestamos().add(item);
                porPrestamo.put(item.getPrestamoId(), item);
            }
        }

        int activos = 0;
        for (PrestamoCuotaReporteItem p : reporte.getPrestamos()) {
            if ("ACTIVO".equalsIgnoreCase(p.getEstadoPrestamo())) activos++;
        }
        reporte.setTotalPrestamos(reporte.getPrestamos().size());
        reporte.setPrestamosActivos(activos);

        try (PreparedStatement ps = con.prepareStatement(CUOTAS_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int prestamoId = rs.getInt("prestamo_id");
                PrestamoCuotaReporteItem prestamo = porPrestamo.get(prestamoId);
                if (prestamo == null) continue;

                int cuotaId = rs.getInt("id");
                int numero = rs.getInt("numero");
                Date fv = rs.getDate("fecha_vencimiento");
                LocalDate venc = fv != null ? fv.toLocalDate() : null;
                BigDecimal monto = nvl(rs.getBigDecimal("monto"));
                BigDecimal pagado = nvl(rs.getBigDecimal("monto_pagado"));
                String estado = texto(rs.getString("estado"));
                boolean pagada = "PAGADA".equalsIgnoreCase(estado);
                BigDecimal falta = monto.subtract(pagado);

                if (pagada) {
                    prestamo.setPagadas(prestamo.getPagadas() + 1);
                    continue;
                }

                // Saldo y próxima cuota igual que PrestamoView / PrestamoDAOPostgres.
                prestamo.setSaldo(prestamo.getSaldo().add(falta));
                if (venc != null && (prestamo.getProximoVencimiento() == null
                        || venc.isBefore(prestamo.getProximoVencimiento())
                        || (venc.equals(prestamo.getProximoVencimiento())
                        && numero < prestamo.getProximaCuota()))) {
                    prestamo.setProximaCuota(numero);
                    prestamo.setProximoVencimiento(venc);
                    prestamo.setFaltaProxima(falta);
                }

                // Cuotas pendientes alertables: solo préstamos activos y falta > 0.
                if (!"ACTIVO".equalsIgnoreCase(prestamo.getEstadoPrestamo())
                        || falta.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                String situacion = AlertaCuotaUtil.situacion(venc, corte);
                PrestamoCuotaReporteItem cuota = new PrestamoCuotaReporteItem();
                cuota.setCuotaId(cuotaId);
                cuota.setPrestamoId(prestamoId);
                cuota.setEntidad(prestamo.getEntidad());
                cuota.setNumeroCuota(numero);
                cuota.setFechaVencimiento(venc);
                cuota.setMonto(monto);
                cuota.setMontoPagado(pagado);
                cuota.setFalta(falta);
                cuota.setEstadoCuota(estado);
                cuota.setSituacion(situacion);
                reporte.getCuotas().add(cuota);

                if (AlertaCuotaUtil.SITUACION_VENCIDA.equals(situacion)) {
                    prestamo.setVencidas(prestamo.getVencidas() + 1);
                    reporte.setCuotasVencidas(reporte.getCuotasVencidas() + 1);
                    reporte.setMontoVencido(reporte.getMontoVencido().add(falta));
                } else if (AlertaCuotaUtil.SITUACION_POR_VENCER.equals(situacion)) {
                    prestamo.setPorVencer(prestamo.getPorVencer() + 1);
                    reporte.setCuotasPorVencer(reporte.getCuotasPorVencer() + 1);
                    reporte.setMontoPorVencer(reporte.getMontoPorVencer().add(falta));
                }
            }
        }

        BigDecimal saldo = BigDecimal.ZERO;
        for (PrestamoCuotaReporteItem p : reporte.getPrestamos()) {
            p.setPendientes(Math.max(0, p.getTotalCuotas() - p.getPagadas()));
            saldo = saldo.add(p.getSaldo());
        }
        reporte.setSaldoPendiente(saldo.setScale(2, RoundingMode.HALF_UP));
        reporte.setMontoVencido(reporte.getMontoVencido().setScale(2, RoundingMode.HALF_UP));
        reporte.setMontoPorVencer(reporte.getMontoPorVencer().setScale(2, RoundingMode.HALF_UP));

        List<PrestamoCuotaReporteItem> cuotas = reporte.getCuotas();
        cuotas.sort(Comparator
                .comparing(PrestamoCuotaReporteItem::getFechaVencimiento,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(PrestamoCuotaReporteItem::getNumeroCuota)
                .thenComparingInt(PrestamoCuotaReporteItem::getPrestamoId)
                .thenComparingInt(PrestamoCuotaReporteItem::getCuotaId));
        return reporte;
    }

    private static BigDecimal nvl(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static String texto(String valor) {
        return valor != null ? valor.trim() : "";
    }
}
