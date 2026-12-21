package com.vendex.controller.api;

import com.vendex.api.ApiAuthException;
import com.vendex.config.AppContext;
import com.vendex.dao.UtilidadMargenReporteDAO;
import com.vendex.model.UtilidadMargenItem;
import com.vendex.model.UtilidadMargenReporte;
import com.vendex.util.PermisosReporte;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** API de utilidad y margen, restringida al dueño/administrador y REPORTE_FINANCIERO. */
public class ReporteUtilidadMargenApiController {

    private final UtilidadMargenReporteDAO dao;

    public ReporteUtilidadMargenApiController() {
        this(AppContext.getInstance());
    }

    public ReporteUtilidadMargenApiController(AppContext ctx) {
        this.dao = ctx.utilidadMargenReporteDAO;
    }

    public void listar(Context ctx) {
        if (!PermisosReporte.puedeVerUtilidadYMargen()) {
            throw new ApiAuthException(403,
                    "El reporte de utilidad y margen está restringido al dueño/administrador");
        }
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fecha(ctx.queryParam("desde"), hoy.withDayOfMonth(1));
        LocalDate hasta = fecha(ctx.queryParam("hasta"), hoy);
        String modo = normalizarModo(ctx.queryParam("modo"));

        UtilidadMargenReporte reporte = dao.cargar(sucursalId, desde, hasta, modo);

        List<Map<String, Object>> items = new ArrayList<>();
        for (UtilidadMargenItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("posicion", item.getPosicion());
            m.put("facturaId", item.getFacturaId());
            m.put("codigo", item.getCodigo());
            m.put("descripcion", item.getDescripcion());
            m.put("fecha", item.getFecha() != null ? item.getFecha().toString() : null);
            m.put("unidades", item.getUnidades());
            m.put("venta", decimal(item.getVenta()));
            m.put("costo", decimal(item.getCosto()));
            m.put("utilidad", decimal(item.getUtilidad()));
            m.put("margenPct", decimal(item.getMargenPct()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("modo", reporte.getModo());
        resp.put("productos", reporte.getProductos());
        resp.put("facturas", reporte.getFacturas());
        resp.put("totalUnidades", reporte.getTotalUnidades());
        resp.put("totalVenta", decimal(reporte.getTotalVenta()));
        resp.put("totalCosto", decimal(reporte.getTotalCosto()));
        resp.put("totalUtilidad", decimal(reporte.getTotalUtilidad()));
        resp.put("margenPct", decimal(reporte.getMargenPct()));
        resp.put("items", items);
        ctx.json(resp);
    }

    private static String normalizarModo(String modo) {
        return modo != null && "FACTURA".equalsIgnoreCase(modo.trim())
                ? "FACTURA" : "PRODUCTO";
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
}
