package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.ResumenIvaReporteDAO;
import com.vendex.model.PaginaResumenIva;
import com.vendex.model.ResumenIvaMes;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API del reporte mensual de IVA para clientes en modo REST. */
public class ReporteIvaApiController {

    private final ResumenIvaReporteDAO dao;

    public ReporteIvaApiController() {
        this(AppContext.getInstance());
    }

    public ReporteIvaApiController(AppContext ctx) {
        this.dao = ctx.resumenIvaReporteDAO;
    }

    public void listar(Context ctx) {
        int page = entero(ctx.queryParam("page"), 1);
        int size = entero(ctx.queryParam("size"), 25);
        LocalDate desde = fecha(ctx.queryParam("desde"));
        LocalDate hasta = fecha(ctx.queryParam("hasta"));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        String filtro = ctx.queryParam("q");

        PaginaResumenIva pagina = dao.listar(desde, hasta, sucursalId, filtro, page, size);

        List<Map<String, Object>> items = new ArrayList<>();
        for (ResumenIvaMes r : pagina.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("mes", r.getMes());
            m.put("ventasBaseGravada", decimal(r.getVentasBaseGravada()));
            m.put("ventasBaseCero", decimal(r.getVentasBaseCero()));
            m.put("ventasIva", decimal(r.getVentasIva()));
            m.put("ncBaseGravada", decimal(r.getNcBaseGravada()));
            m.put("ncBaseCero", decimal(r.getNcBaseCero()));
            m.put("ncIva", decimal(r.getNcIva()));
            m.put("comprasBase", decimal(r.getComprasBase()));
            m.put("comprasIva", decimal(r.getComprasIva()));
            m.put("ivaAPagar", decimal(r.getIvaAPagar()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("items", items);
        resp.put("total", pagina.getTotal());
        resp.put("page", pagina.getPage());
        resp.put("size", pagina.getSize());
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
