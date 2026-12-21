package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.VentasVendedorReporteDAO;
import com.vendex.model.MetaVentaItem;
import com.vendex.model.VentasVendedorItem;
import com.vendex.model.VentasVendedorReporte;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API de ventas por vendedor y cumplimiento de metas para clientes REST. */
public class ReporteVentasVendedorApiController {

    private final VentasVendedorReporteDAO dao;

    public ReporteVentasVendedorApiController() {
        this(AppContext.getInstance());
    }

    public ReporteVentasVendedorApiController(AppContext ctx) {
        this.dao = ctx.ventasVendedorReporteDAO;
    }

    public void listar(Context ctx) {
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fecha(ctx.queryParam("desde"), hoy.withDayOfMonth(1));
        LocalDate hasta = fecha(ctx.queryParam("hasta"), hoy);

        VentasVendedorReporte reporte = dao.cargar(sucursalId, desde, hasta);

        List<Map<String, Object>> items = new ArrayList<>();
        for (VentasVendedorItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("posicion", item.getPosicion());
            m.put("usuarioId", item.getUsuarioId());
            m.put("vendedor", item.getVendedor());
            m.put("facturas", item.getFacturas());
            m.put("venta", decimal(item.getVenta()));
            m.put("ticketPromedio", decimal(item.getTicketPromedio()));
            items.add(m);
        }

        List<Map<String, Object>> metas = new ArrayList<>();
        for (MetaVentaItem meta : reporte.getMetas()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("prestamoId", meta.getPrestamoId());
            m.put("entidad", meta.getEntidad());
            m.put("periodicidad", meta.getPeriodicidad());
            m.put("desde", meta.getDesde() != null ? meta.getDesde().toString() : null);
            m.put("hasta", meta.getHasta() != null ? meta.getHasta().toString() : null);
            m.put("ventas", decimal(meta.getVentas()));
            m.put("meta", decimal(meta.getMeta()));
            m.put("faltante", decimal(meta.getFaltante()));
            m.put("cumplimientoPct", decimal(meta.getCumplimientoPct()));
            m.put("cumplida", meta.isCumplida());
            metas.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("vendedores", reporte.getVendedores());
        resp.put("totalFacturas", reporte.getTotalFacturas());
        resp.put("totalVenta", decimal(reporte.getTotalVenta()));
        resp.put("ticketPromedio", decimal(reporte.getTicketPromedio()));
        resp.put("fechaReferenciaMetas", reporte.getFechaReferenciaMetas() != null
                ? reporte.getFechaReferenciaMetas().toString() : null);
        resp.put("metasCumplidas", reporte.getMetasCumplidas());
        resp.put("metasNoCumplidas", reporte.getMetasNoCumplidas());
        resp.put("items", items);
        resp.put("metas", metas);
        ctx.json(resp);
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
