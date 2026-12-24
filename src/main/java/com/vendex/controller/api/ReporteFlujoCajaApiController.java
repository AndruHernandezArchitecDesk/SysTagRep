package com.vendex.controller.api;

import com.vendex.api.ApiAuthException;
import com.vendex.config.AppContext;
import com.vendex.dao.FlujoCajaReporteDAO;
import com.vendex.model.FlujoCajaMovimiento;
import com.vendex.model.FlujoCajaReporte;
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
 * API del reporte de flujo de caja. Requiere el permiso
 * {@code REPORTE_FINANCIERO}; responde 403 si la sesión no lo tiene.
 */
public class ReporteFlujoCajaApiController {

    private final FlujoCajaReporteDAO dao;

    public ReporteFlujoCajaApiController() {
        this(AppContext.getInstance());
    }

    public ReporteFlujoCajaApiController(AppContext ctx) {
        this.dao = ctx.flujoCajaReporteDAO;
    }

    public void listar(Context ctx) {
        if (!PermisosReporte.puedeVerFinanciero()) {
            throw new ApiAuthException(403,
                    "Se requiere el permiso REPORTE_FINANCIERO para ver el flujo de caja");
        }
        LocalDate hasta = fecha(ctx.queryParam("hasta"), LocalDate.now());
        LocalDate desde = fecha(ctx.queryParam("desde"), hasta.withDayOfMonth(1));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));

        FlujoCajaReporte reporte = dao.cargar(desde, hasta, sucursalId);

        List<Map<String, Object>> items = new ArrayList<>();
        for (FlujoCajaMovimiento mov : reporte.getMovimientos()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fecha", fechaHora(mov.getFecha()));
            m.put("sesionId", mov.getSesionId());
            m.put("sesionEstado", mov.getSesionEstado());
            m.put("sucursal", mov.getSucursal());
            m.put("usuario", mov.getUsuario());
            m.put("tipo", mov.getTipo());
            m.put("rubro", mov.getRubro());
            m.put("descripcion", mov.getDescripcion());
            m.put("referenciaTipo", mov.getReferenciaTipo());
            m.put("referenciaId", mov.getReferenciaId());
            m.put("referencia", mov.getReferencia());
            m.put("ingreso", decimal(mov.getIngreso()));
            m.put("egreso", decimal(mov.getEgreso()));
            m.put("saldo", decimal(mov.getSaldo()));
            items.add(m);
        }

        List<Map<String, Object>> rubros = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : reporte.getTotalesPorRubro().entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rubro", e.getKey());
            m.put("monto", decimal(e.getValue()));
            rubros.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("desde", fecha(reporte.getDesde()));
        resp.put("hasta", fecha(reporte.getHasta()));
        resp.put("sucursalId", reporte.getSucursalId());
        resp.put("sesiones", reporte.getSesiones());
        resp.put("sesionesCerradas", reporte.getSesionesCerradas());
        resp.put("totalMovimientos", reporte.getTotalMovimientos());
        resp.put("totalAperturas", decimal(reporte.getTotalAperturas()));
        resp.put("totalIngresos", decimal(reporte.getTotalIngresos()));
        resp.put("totalEgresos", decimal(reporte.getTotalEgresos()));
        resp.put("totalRetiros", decimal(reporte.getTotalRetiros()));
        resp.put("totalAjustes", decimal(reporte.getTotalAjustes()));
        resp.put("totalSalidas", decimal(reporte.getTotalSalidas()));
        resp.put("netoMovimientos", decimal(reporte.getNetoMovimientos()));
        resp.put("saldoFinal", decimal(reporte.getSaldoFinal()));
        resp.put("saldoSegunCierres", decimal(reporte.getSaldoSegunCierres()));
        resp.put("diferenciaCierres", decimal(reporte.getDiferenciaCierres()));
        resp.put("cuadra", reporte.isCuadra());
        resp.put("rubros", rubros);
        resp.put("items", items);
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

    private static Integer enteroOpcional(String valor) {
        try {
            return valor != null && !valor.isBlank() ? Integer.valueOf(valor.trim()) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String decimal(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
    }
}
