package com.vendex.controller.api;

import com.vendex.api.ApiAuthException;
import com.vendex.config.AppContext;
import com.vendex.dao.EvolucionCostoReporteDAO;
import com.vendex.model.EvolucionCostoItem;
import com.vendex.model.EvolucionCostoReporte;
import com.vendex.util.PermisosReporte;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * API de evolución de costos. Requiere el permiso {@code REPORTE_COMPRAS};
 * responde 403 si la sesión no lo tiene.
 */
public class ReporteEvolucionCostosApiController {

    private final EvolucionCostoReporteDAO dao;

    public ReporteEvolucionCostosApiController() {
        this(AppContext.getInstance());
    }

    public ReporteEvolucionCostosApiController(AppContext ctx) {
        this.dao = ctx.evolucionCostoReporteDAO;
    }

    public void listar(Context ctx) {
        if (!PermisosReporte.puedeVerCompras()) {
            throw new ApiAuthException(403,
                    "Se requiere el permiso REPORTE_COMPRAS para ver la evolución de costos");
        }
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fecha(ctx.queryParam("desde"), hoy.withDayOfMonth(1));
        LocalDate hasta = fecha(ctx.queryParam("hasta"), hoy);
        String modo = normalizarModo(ctx.queryParam("modo"));

        EvolucionCostoReporte reporte = dao.cargar(sucursalId, desde, hasta, modo);

        List<Map<String, Object>> items = new ArrayList<>();
        for (EvolucionCostoItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("posicion", item.getPosicion());
            m.put("codigo", item.getCodigo());
            m.put("descripcion", item.getDescripcion());
            m.put("fecha", item.getFecha() != null ? item.getFecha().toString() : null);
            m.put("proveedor", item.getProveedor());
            m.put("factura", item.getFactura());
            m.put("cantidad", item.getCantidad());
            m.put("compras", item.getCompras());
            m.put("costoUnitario", decimal(item.getCostoUnitario()));
            m.put("costoActual", decimal(item.getCostoActual()));
            m.put("costoAnterior", decimalOpcional(item.getCostoAnterior()));
            m.put("variacion", decimalOpcional(item.getVariacion()));
            m.put("variacionPct", decimalOpcional(item.getVariacionPct()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("modo", reporte.getModo());
        resp.put("productos", reporte.getProductos());
        resp.put("compras", reporte.getCompras());
        resp.put("conAlza", reporte.getConAlza());
        resp.put("conBaja", reporte.getConBaja());
        resp.put("sinCambio", reporte.getSinCambio());
        resp.put("sinReferencia", reporte.getSinReferencia());
        resp.put("items", items);
        ctx.json(resp);
    }

    private static String normalizarModo(String modo) {
        return modo != null && "HISTORIAL".equalsIgnoreCase(modo.trim())
                ? "HISTORIAL" : "RESUMEN";
    }

    private static LocalDate fecha(String valor, LocalDate defecto) {
        try {
            return valor != null && !valor.isBlank() ? LocalDate.parse(valor.trim()) : defecto;
        } catch (Exception e) {
            return defecto;
        }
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

    private static String decimalOpcional(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : null;
    }
}
