package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.ReposicionSugeridaReporteDAO;
import com.vendex.model.ReposicionSugerida;
import com.vendex.model.ReposicionSugeridaItem;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** API de la reposición sugerida para clientes en modo REST. */
public class ReporteReposicionSugeridaApiController {

    private final ReposicionSugeridaReporteDAO dao;

    public ReporteReposicionSugeridaApiController() {
        this(AppContext.getInstance());
    }

    public ReporteReposicionSugeridaApiController(AppContext ctx) {
        this.dao = ctx.reposicionSugeridaReporteDAO;
    }

    public void listar(Context ctx) {
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        int minimo = entero(ctx.queryParam("minimo"), 5);
        int dias = entero(ctx.queryParam("dias"), 30);
        String agrupacion = agrupacion(ctx.queryParam("agrupacion"));

        ReposicionSugerida reposicion = dao.cargar(sucursalId, minimo, dias, agrupacion);

        List<Map<String, Object>> items = new ArrayList<>();
        for (ReposicionSugeridaItem item : reposicion.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("prioridad", item.getPrioridad());
            m.put("codigo", item.getCodigo());
            m.put("descripcion", item.getDescripcion());
            m.put("proveedor", item.getProveedor());
            m.put("sucursal", item.getSucursal());
            m.put("stock", item.getStock());
            m.put("minimo", item.getMinimo());
            m.put("ventasDias", item.getVentasDias());
            m.put("promedioDiario", decimal(item.getPromedioDiario()));
            m.put("sugerido", item.getSugerido());
            m.put("costoUnitario", decimal(item.getCostoUnitario()));
            m.put("costoEstimado", decimal(item.getCostoEstimado()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("minimo", reposicion.getMinimo());
        resp.put("dias", reposicion.getDias());
        resp.put("agrupacion", reposicion.getAgrupacion());
        resp.put("productos", reposicion.getProductos());
        resp.put("productosStockNegativo", reposicion.getProductosStockNegativo());
        resp.put("proveedores", reposicion.getProveedores());
        resp.put("unidadesSugeridas", reposicion.getUnidadesSugeridas());
        resp.put("costoEstimado", decimal(reposicion.getCostoEstimado()));
        resp.put("items", items);
        ctx.json(resp);
    }

    private static String agrupacion(String valor) {
        if (valor == null) return "PROVEEDOR";
        String modo = valor.trim().toUpperCase(Locale.ROOT);
        return "PRIORIDAD".equals(modo) ? "PRIORIDAD" : "PROVEEDOR";
    }

    private static int entero(String valor, int defecto) {
        try {
            return valor != null && !valor.isBlank() ? Integer.parseInt(valor.trim()) : defecto;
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

    private static String decimal(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
    }
}
