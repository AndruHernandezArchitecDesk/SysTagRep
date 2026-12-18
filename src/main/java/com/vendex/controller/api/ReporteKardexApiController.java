package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.KardexReporteDAO;
import com.vendex.model.Kardex;
import com.vendex.model.KardexMovimiento;
import com.vendex.model.KardexProducto;
import io.javalin.http.Context;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API del Kardex por producto y sucursal para clientes en modo REST. */
public class ReporteKardexApiController {

    private final KardexReporteDAO dao;

    public ReporteKardexApiController() {
        this(AppContext.getInstance());
    }

    public ReporteKardexApiController(AppContext ctx) {
        this.dao = ctx.kardexReporteDAO;
    }

    public void productos(Context ctx) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (KardexProducto producto : dao.productos()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("codigo", producto.getCodigo());
            m.put("descripcion", producto.getDescripcion());
            items.add(m);
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("items", items);
        ctx.json(resp);
    }

    public void cargar(Context ctx) {
        String codigo = ctx.queryParam("codigo");
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        LocalDate desde = fecha(ctx.queryParam("desde"));
        LocalDate hasta = fecha(ctx.queryParam("hasta"));

        Kardex kardex = dao.cargar(codigo, sucursalId, desde, hasta);

        List<Map<String, Object>> movimientos = new ArrayList<>();
        for (KardexMovimiento mov : kardex.getMovimientos()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fecha", mov.getFecha() != null ? mov.getFecha().toString() : null);
            m.put("tipo", mov.getTipo());
            m.put("documento", mov.getDocumento());
            m.put("descripcion", mov.getDescripcion());
            m.put("entrada", mov.getEntrada());
            m.put("salida", mov.getSalida());
            m.put("saldo", mov.getSaldo());
            movimientos.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("codigo", kardex.getCodigo());
        resp.put("descripcion", kardex.getDescripcion());
        resp.put("sucursalId", kardex.getSucursalId());
        resp.put("sucursal", kardex.getSucursal());
        resp.put("saldoInicial", kardex.getSaldoInicial());
        resp.put("totalEntradas", kardex.getTotalEntradas());
        resp.put("totalSalidas", kardex.getTotalSalidas());
        resp.put("saldoFinal", kardex.getSaldoFinal());
        resp.put("stockActual", kardex.getStockActual());
        resp.put("diferenciaStock", kardex.getDiferenciaStock());
        resp.put("movimientos", movimientos);
        ctx.json(resp);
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
            return LocalDate.parse(valor.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
