package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.RetencionReporteDAO;
import com.vendex.model.PaginaRetenciones;
import com.vendex.model.RetencionReporteFila;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API del reporte de retenciones emitidas para clientes en modo REST. */
public class ReporteRetencionesApiController {

    private final RetencionReporteDAO dao;

    public ReporteRetencionesApiController() {
        this(AppContext.getInstance());
    }

    public ReporteRetencionesApiController(AppContext ctx) {
        this.dao = ctx.retencionReporteDAO;
    }

    public void listar(Context ctx) {
        int page = entero(ctx.queryParam("page"), 1);
        int size = entero(ctx.queryParam("size"), 25);
        LocalDate desde = fecha(ctx.queryParam("desde"));
        LocalDate hasta = fecha(ctx.queryParam("hasta"));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        String tipo = ctx.queryParam("tipo");
        String filtro = ctx.queryParam("q");

        PaginaRetenciones pagina = dao.listar(desde, hasta, tipo, sucursalId, filtro, page, size);

        List<Map<String, Object>> items = new ArrayList<>();
        for (RetencionReporteFila f : pagina.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fechaEmision", f.getFechaEmision() != null ? f.getFechaEmision().toString() : null);
            m.put("comprobante", f.getComprobante());
            m.put("sujeto", f.getSujeto());
            m.put("identificacion", f.getIdentificacion());
            m.put("numDocSustento", f.getNumDocSustento());
            m.put("fechaDocSustento", f.getFechaDocSustento() != null
                    ? f.getFechaDocSustento().toString() : null);
            m.put("tipo", f.getTipo());
            m.put("codigoRetencion", f.getCodigoRetencion());
            m.put("descripcion", f.getDescripcion());
            m.put("baseImponible", decimal(f.getBaseImponible()));
            m.put("porcentaje", decimal(f.getPorcentaje()));
            m.put("valorRetenido", decimal(f.getValorRetenido()));
            m.put("estadoSri", f.getEstadoSri());
            m.put("sucursal", f.getSucursal());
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
