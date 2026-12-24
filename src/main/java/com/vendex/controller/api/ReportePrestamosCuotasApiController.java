package com.vendex.controller.api;

import com.vendex.api.ApiAuthException;
import com.vendex.config.AppContext;
import com.vendex.dao.PrestamosCuotasReporteDAO;
import com.vendex.model.PrestamoCuotaReporteItem;
import com.vendex.model.PrestamosCuotasReporte;
import com.vendex.util.PermisosReporte;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * API del reporte de préstamos y cuotas. Requiere el permiso
 * {@code REPORTE_FINANCIERO}; responde 403 si la sesión no lo tiene.
 */
public class ReportePrestamosCuotasApiController {

    private final PrestamosCuotasReporteDAO dao;

    public ReportePrestamosCuotasApiController() {
        this(AppContext.getInstance());
    }

    public ReportePrestamosCuotasApiController(AppContext ctx) {
        this.dao = ctx.prestamosCuotasReporteDAO;
    }

    public void listar(Context ctx) {
        if (!PermisosReporte.puedeVerFinanciero()) {
            throw new ApiAuthException(403,
                    "Se requiere el permiso REPORTE_FINANCIERO para ver préstamos y cuotas");
        }
        LocalDate corte = fecha(ctx.queryParam("corte"), LocalDate.now());
        PrestamosCuotasReporte reporte = dao.cargar(corte);

        List<Map<String, Object>> prestamos = new ArrayList<>();
        for (PrestamoCuotaReporteItem item : reporte.getPrestamos()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("prestamoId", item.getPrestamoId());
            m.put("entidad", item.getEntidad());
            m.put("estadoPrestamo", item.getEstadoPrestamo());
            m.put("principal", decimal(item.getPrincipal()));
            m.put("tasaPct", decimal(item.getTasaPct()));
            m.put("periodicidad", item.getPeriodicidad());
            m.put("cuotaMonto", decimal(item.getCuotaMonto()));
            m.put("totalAPagar", decimal(item.getTotalAPagar()));
            m.put("totalInteres", decimal(item.getTotalInteres()));
            m.put("totalCuotas", item.getTotalCuotas());
            m.put("pagadas", item.getPagadas());
            m.put("pendientes", item.getPendientes());
            m.put("saldo", decimal(item.getSaldo()));
            m.put("proximaCuota", item.getProximaCuota());
            m.put("proximoVencimiento", fecha(item.getProximoVencimiento()));
            m.put("faltaProxima", decimalOpcional(item.getFaltaProxima()));
            m.put("fechaInicio", fecha(item.getFechaInicio()));
            m.put("fechaRegistro", fechaHora(item.getFechaRegistro()));
            m.put("vencidas", item.getVencidas());
            m.put("porVencer", item.getPorVencer());
            prestamos.add(m);
        }

        List<Map<String, Object>> cuotas = new ArrayList<>();
        for (PrestamoCuotaReporteItem item : reporte.getCuotas()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("cuotaId", item.getCuotaId());
            m.put("prestamoId", item.getPrestamoId());
            m.put("entidad", item.getEntidad());
            m.put("numeroCuota", item.getNumeroCuota());
            m.put("fechaVencimiento", fecha(item.getFechaVencimiento()));
            m.put("monto", decimal(item.getMonto()));
            m.put("montoPagado", decimal(item.getMontoPagado()));
            m.put("falta", decimal(item.getFalta()));
            m.put("estadoCuota", item.getEstadoCuota());
            m.put("situacion", item.getSituacion());
            cuotas.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("fechaCorte", fecha(reporte.getFechaCorte()));
        resp.put("totalPrestamos", reporte.getTotalPrestamos());
        resp.put("prestamosActivos", reporte.getPrestamosActivos());
        resp.put("cuotasVencidas", reporte.getCuotasVencidas());
        resp.put("montoVencido", decimal(reporte.getMontoVencido()));
        resp.put("cuotasPorVencer", reporte.getCuotasPorVencer());
        resp.put("montoPorVencer", decimal(reporte.getMontoPorVencer()));
        resp.put("saldoPendiente", decimal(reporte.getSaldoPendiente()));
        resp.put("prestamos", prestamos);
        resp.put("cuotas", cuotas);
        ctx.json(resp);
    }

    private static LocalDate fecha(String valor, LocalDate defecto) {
        try {
            return valor != null && !valor.isBlank() ? LocalDate.parse(valor.trim()) : defecto;
        } catch (Exception e) {
            return defecto;
        }
    }

    private static String fecha(LocalDate valor) {
        return valor != null ? valor.toString() : null;
    }

    private static String fechaHora(LocalDateTime valor) {
        return valor != null ? valor.toString() : null;
    }

    private static String decimal(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
    }

    private static String decimalOpcional(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : null;
    }
}
