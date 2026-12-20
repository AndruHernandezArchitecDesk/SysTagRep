package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.VentasClienteReporteDAO;
import com.vendex.model.VentasClienteItem;
import com.vendex.model.VentasClienteReporte;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** API de ventas por cliente para clientes en modo REST. */
public class ReporteVentasClienteApiController {

    private final VentasClienteReporteDAO dao;

    public ReporteVentasClienteApiController() {
        this(AppContext.getInstance());
    }

    public ReporteVentasClienteApiController(AppContext ctx) {
        this.dao = ctx.ventasClienteReporteDAO;
    }

    public void listar(Context ctx) {
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fecha(ctx.queryParam("desde"), hoy.withDayOfMonth(1));
        LocalDate hasta = fecha(ctx.queryParam("hasta"), hoy);
        String orden = normalizarOrden(ctx.queryParam("orden"));

        VentasClienteReporte reporte = dao.cargar(sucursalId, desde, hasta, orden);

        List<Map<String, Object>> items = new ArrayList<>();
        for (VentasClienteItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("posicion", item.getPosicion());
            m.put("clienteId", item.getClienteId());
            m.put("nombre", item.getNombre());
            m.put("identificacion", item.getIdentificacion());
            m.put("facturas", item.getFacturas());
            m.put("venta", decimal(item.getVenta()));
            m.put("ticketPromedio", decimal(item.getTicketPromedio()));
            m.put("ultimaCompra", item.getUltimaCompra() != null
                    ? item.getUltimaCompra().toString() : null);
            m.put("diasSinComprar", item.getDiasSinComprar());
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("orden", reporte.getOrden());
        resp.put("clientes", reporte.getClientes());
        resp.put("clientesConCompras", reporte.getClientesConCompras());
        resp.put("clientesSinCompras", reporte.getClientesSinCompras());
        resp.put("totalFacturas", reporte.getTotalFacturas());
        resp.put("totalVenta", decimal(reporte.getTotalVenta()));
        resp.put("ticketPromedio", decimal(reporte.getTicketPromedio()));
        resp.put("items", items);
        ctx.json(resp);
    }

    private static String normalizarOrden(String orden) {
        return orden != null && "INACTIVOS".equalsIgnoreCase(orden.trim())
                ? "INACTIVOS" : "MEJORES";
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
