package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.ProductosSinRotacionReporteDAO;
import com.vendex.model.ProductoSinRotacion;
import com.vendex.model.ProductoSinRotacionItem;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API de productos sin rotación para clientes en modo REST. */
public class ReporteProductosSinRotacionApiController {

    private final ProductosSinRotacionReporteDAO dao;

    public ReporteProductosSinRotacionApiController() {
        this(AppContext.getInstance());
    }

    public ReporteProductosSinRotacionApiController(AppContext ctx) {
        this.dao = ctx.productosSinRotacionReporteDAO;
    }

    public void listar(Context ctx) {
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        int dias = entero(ctx.queryParam("dias"), 90);

        ProductoSinRotacion reporte = dao.cargar(sucursalId, dias);

        List<Map<String, Object>> items = new ArrayList<>();
        for (ProductoSinRotacionItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("codigo", item.getCodigo());
            m.put("descripcion", item.getDescripcion());
            m.put("proveedor", item.getProveedor());
            m.put("sucursal", item.getSucursal());
            m.put("lotes", item.getLotes());
            m.put("stock", item.getStock());
            m.put("costoUnitario", decimal(item.getCostoUnitario()));
            m.put("costoInmovilizado", decimal(item.getCostoInmovilizado()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("dias", reporte.getDias());
        resp.put("productos", reporte.getProductos());
        resp.put("unidades", reporte.getUnidades());
        resp.put("costoInmovilizado", decimal(reporte.getCostoInmovilizado()));
        resp.put("items", items);
        ctx.json(resp);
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
