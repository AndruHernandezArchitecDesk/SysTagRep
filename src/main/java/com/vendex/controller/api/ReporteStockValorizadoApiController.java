package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.StockValorizadoReporteDAO;
import com.vendex.model.StockValorizado;
import com.vendex.model.StockValorizadoItem;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** API del stock valorizado para clientes en modo REST. */
public class ReporteStockValorizadoApiController {

    private final StockValorizadoReporteDAO dao;

    public ReporteStockValorizadoApiController() {
        this(AppContext.getInstance());
    }

    public ReporteStockValorizadoApiController(AppContext ctx) {
        this.dao = ctx.stockValorizadoReporteDAO;
    }

    public void listar(Context ctx) {
        String agrupacion = agrupacion(ctx.queryParam("agrupacion"));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        StockValorizado stock = dao.cargar(agrupacion, sucursalId);

        List<Map<String, Object>> items = new ArrayList<>();
        for (StockValorizadoItem item : stock.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("codigo", item.getCodigo());
            m.put("descripcion", item.getDescripcion());
            m.put("marca", item.getMarca());
            m.put("grupo", item.getGrupo());
            m.put("sucursal", item.getSucursal());
            m.put("lotes", item.getLotes());
            m.put("cantidad", decimal(item.getCantidad()));
            m.put("costoPromedio", decimal(item.getCostoPromedio()));
            m.put("valor", decimal(item.getValor()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("agrupacion", stock.getAgrupacion());
        resp.put("productos", stock.getProductos());
        resp.put("lotes", stock.getLotes());
        resp.put("lotesSinCosto", stock.getLotesSinCosto());
        resp.put("lotesNegativos", stock.getLotesNegativos());
        resp.put("unidades", decimal(stock.getUnidades()));
        resp.put("valorTotal", decimal(stock.getValorTotal()));
        resp.put("valorLotesNegativos", decimal(stock.getValorLotesNegativos()));
        resp.put("items", items);
        ctx.json(resp);
    }

    private static String agrupacion(String valor) {
        if (valor == null) return "PRODUCTO";
        String modo = valor.trim().toUpperCase(Locale.ROOT);
        return switch (modo) {
            case "MARCA", "GRUPO", "SUCURSAL" -> modo;
            default -> "PRODUCTO";
        };
    }

    private static String decimal(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
    }

    private static Integer enteroOpcional(String valor) {
        try {
            return valor != null && !valor.isBlank() ? Integer.valueOf(valor.trim()) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
