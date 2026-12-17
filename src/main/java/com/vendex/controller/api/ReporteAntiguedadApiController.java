package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.AntiguedadSaldoReporteDAO;
import com.vendex.model.AntiguedadDocumento;
import com.vendex.model.AntiguedadSaldoFila;
import com.vendex.model.PaginaAntiguedadSaldo;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API de antigüedad de saldos para clientes en modo REST. */
public class ReporteAntiguedadApiController {

    private final AntiguedadSaldoReporteDAO dao;

    public ReporteAntiguedadApiController() {
        this(AppContext.getInstance());
    }

    public ReporteAntiguedadApiController(AppContext ctx) {
        this.dao = ctx.antiguedadSaldoReporteDAO;
    }

    public void listar(Context ctx) {
        String tipo = tipo(ctx.queryParam("tipo"));
        LocalDate corte = fecha(ctx.queryParam("corte"), LocalDate.now());
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        String filtro = ctx.queryParam("q");
        int page = entero(ctx.queryParam("page"), 1);
        int size = entero(ctx.queryParam("size"), 25);

        PaginaAntiguedadSaldo pagina = dao.listar(tipo, corte, sucursalId, filtro, page, size);

        List<Map<String, Object>> items = new ArrayList<>();
        for (AntiguedadSaldoFila f : pagina.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("terceroId", f.getTerceroId());
            m.put("identificacion", f.getIdentificacion());
            m.put("tercero", f.getTercero());
            m.put("corriente", decimal(f.getCorriente()));
            m.put("d1a30", decimal(f.getD1a30()));
            m.put("d31a60", decimal(f.getD31a60()));
            m.put("d61a90", decimal(f.getD61a90()));
            m.put("mas90", decimal(f.getMas90()));
            m.put("total", decimal(f.getTotal()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("items", items);
        resp.put("total", pagina.getTotal());
        resp.put("page", pagina.getPage());
        resp.put("size", pagina.getSize());
        ctx.json(resp);
    }

    public void detalle(Context ctx) {
        String tipo = tipo(ctx.queryParam("tipo"));
        LocalDate corte = fecha(ctx.queryParam("corte"), LocalDate.now());
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        int terceroId = entero(ctx.queryParam("terceroId"), 0);

        List<Map<String, Object>> items = new ArrayList<>();
        if (terceroId > 0) {
            for (AntiguedadDocumento d : dao.detalle(tipo, terceroId, corte, sucursalId)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("codigo", d.getCodigo());
                m.put("descripcion", d.getDescripcion());
                m.put("fecha", d.getFecha() != null ? d.getFecha().toString() : null);
                m.put("vencimiento", d.getVencimiento() != null
                        ? d.getVencimiento().toString() : null);
                m.put("diasVencido", d.getDiasVencido());
                m.put("total", decimal(d.getTotal()));
                m.put("adelanto", decimal(d.getAdelanto()));
                m.put("saldo", decimal(d.getSaldo()));
                items.add(m);
            }
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("items", items);
        ctx.json(resp);
    }

    private static String tipo(String valor) {
        return valor != null && "PAGAR".equalsIgnoreCase(valor.trim()) ? "PAGAR" : "COBRAR";
    }

    private static String decimal(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
    }

    private static int entero(String valor, int defecto) {
        try {
            return valor != null ? Math.max(0, Integer.parseInt(valor.trim())) : defecto;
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

    private static LocalDate fecha(String valor, LocalDate defecto) {
        if (valor == null || valor.isBlank()) return defecto;
        try {
            return LocalDate.parse(valor);
        } catch (Exception e) {
            return defecto;
        }
    }
}
