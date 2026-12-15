package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.ComprobanteEstadoReporteDAO;
import com.vendex.model.PaginaComprobantes;
import com.vendex.model.SeguimientoSriItem;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API del reporte tributario de comprobantes por estado. */
public class ReporteComprobantesApiController {

    private final ComprobanteEstadoReporteDAO dao;

    public ReporteComprobantesApiController() {
        this(AppContext.getInstance());
    }

    public ReporteComprobantesApiController(AppContext ctx) {
        this.dao = ctx.comprobanteEstadoReporteDAO;
    }

    public void listar(Context ctx) {
        int page = entero(ctx.queryParam("page"), 1);
        int size = entero(ctx.queryParam("size"), 25);
        LocalDate desde = fecha(ctx.queryParam("desde"));
        LocalDate hasta = fecha(ctx.queryParam("hasta"));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        String tipo = ctx.queryParam("tipo");
        String estado = ctx.queryParam("estado");
        String filtro = ctx.queryParam("q");

        PaginaComprobantes pagina = dao.listar(desde, hasta, tipo, estado,
                sucursalId, filtro, page, size);

        List<Map<String, Object>> items = new ArrayList<>();
        for (SeguimientoSriItem c : pagina.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("tipo", c.getTipo());
            m.put("tipoLabel", c.getTipoLabel());
            m.put("codigo", c.getCodigo());
            m.put("numComprobante", c.getNumComprobante());
            m.put("fecha", c.getFecha() != null ? c.getFecha().toString() : null);
            m.put("cliente", c.getNombreCliente());
            m.put("total", decimal(c.getTotal()));
            m.put("estadoSri", c.getEstadoSri());
            m.put("claveAcceso", c.getClaveAcceso());
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("items", items);
        resp.put("total", pagina.getTotal());
        resp.put("page", pagina.getPage());
        resp.put("size", pagina.getSize());
        resp.put("porEstado", pagina.getPorEstado());
        ctx.json(resp);
    }

    private static String decimal(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
    }

    private static int entero(String valor, int defecto) {
        try {
            return valor != null ? Math.max(1, Integer.parseInt(valor)) : defecto;
        } catch (NumberFormatException e) {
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

    private static LocalDate fecha(String valor) {
        if (valor == null || valor.isBlank()) return null;
        try {
            return LocalDate.parse(valor);
        } catch (Exception e) {
            return null;
        }
    }
}
