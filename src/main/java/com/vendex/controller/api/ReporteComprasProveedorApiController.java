package com.vendex.controller.api;

import com.vendex.api.ApiAuthException;
import com.vendex.config.AppContext;
import com.vendex.dao.ComprasProveedorReporteDAO;
import com.vendex.model.CompraProveedorItem;
import com.vendex.model.ComprasProveedorReporte;
import com.vendex.util.PermisosReporte;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * API de compras por proveedor. Requiere el permiso {@code REPORTE_COMPRAS};
 * responde 403 si la sesión no lo tiene.
 */
public class ReporteComprasProveedorApiController {

    private final ComprasProveedorReporteDAO dao;

    public ReporteComprasProveedorApiController() {
        this(AppContext.getInstance());
    }

    public ReporteComprasProveedorApiController(AppContext ctx) {
        this.dao = ctx.comprasProveedorReporteDAO;
    }

    public void listar(Context ctx) {
        if (!PermisosReporte.puedeVerCompras()) {
            throw new ApiAuthException(403,
                    "Se requiere el permiso REPORTE_COMPRAS para ver compras por proveedor");
        }
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fecha(ctx.queryParam("desde"), hoy.withDayOfMonth(1));
        LocalDate hasta = fecha(ctx.queryParam("hasta"), hoy);

        ComprasProveedorReporte reporte = dao.cargar(sucursalId, desde, hasta);

        List<Map<String, Object>> items = new ArrayList<>();
        for (CompraProveedorItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("posicion", item.getPosicion());
            m.put("proveedorId", item.getProveedorId());
            m.put("proveedor", item.getProveedor());
            m.put("identificacion", item.getIdentificacion());
            m.put("facturas", item.getFacturas());
            m.put("monto", decimal(item.getMonto()));
            m.put("creditoPendiente", decimal(item.getCreditoPendiente()));
            m.put("ultimaCompra", item.getUltimaCompra() != null
                    ? item.getUltimaCompra().toString() : null);
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("proveedores", reporte.getProveedores());
        resp.put("totalFacturas", reporte.getTotalFacturas());
        resp.put("totalMonto", decimal(reporte.getTotalMonto()));
        resp.put("totalCreditoPendiente", decimal(reporte.getTotalCreditoPendiente()));
        resp.put("items", items);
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
