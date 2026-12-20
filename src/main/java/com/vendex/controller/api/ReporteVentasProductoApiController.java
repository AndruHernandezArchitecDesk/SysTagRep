package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.VentasProductoReporteDAO;
import com.vendex.model.VentasProductoItem;
import com.vendex.model.VentasProductoReporte;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** API de ventas por producto, marca o grupo para clientes en modo REST. */
public class ReporteVentasProductoApiController {

    private final VentasProductoReporteDAO dao;

    public ReporteVentasProductoApiController() {
        this(AppContext.getInstance());
    }

    public ReporteVentasProductoApiController(AppContext ctx) {
        this.dao = ctx.ventasProductoReporteDAO;
    }

    public void listar(Context ctx) {
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fecha(ctx.queryParam("desde"), hoy.withDayOfMonth(1));
        LocalDate hasta = fecha(ctx.queryParam("hasta"), hoy);
        String agrupacion = normalizarAgrupacion(ctx.queryParam("agrupacion"));
        String orden = "ASC".equalsIgnoreCase(ctx.queryParam("orden")) ? "ASC" : "DESC";

        VentasProductoReporte reporte = dao.cargar(sucursalId, desde, hasta, agrupacion, orden);

        List<Map<String, Object>> items = new ArrayList<>();
        for (VentasProductoItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("posicion", item.getPosicion());
            m.put("codigo", item.getCodigo());
            m.put("descripcion", item.getDescripcion());
            m.put("unidades", item.getUnidades());
            m.put("venta", decimal(item.getVenta()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("agrupacion", reporte.getAgrupacion());
        resp.put("orden", reporte.getOrden());
        resp.put("registros", reporte.getRegistros());
        resp.put("totalUnidades", reporte.getTotalUnidades());
        resp.put("totalVenta", decimal(reporte.getTotalVenta()));
        resp.put("items", items);
        ctx.json(resp);
    }

    private static String normalizarAgrupacion(String agrupacion) {
        if (agrupacion == null) return "PRODUCTO";
        return switch (agrupacion.trim().toUpperCase(Locale.ROOT)) {
            case "MARCA" -> "MARCA";
            case "GRUPO" -> "GRUPO";
            default -> "PRODUCTO";
        };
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
