package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.ClasificacionAbcReporteDAO;
import com.vendex.model.ClasificacionAbc;
import com.vendex.model.ClasificacionAbcItem;
import com.vendex.model.Usuario;
import com.vendex.util.SesionActual;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** API de la clasificación ABC para clientes en modo REST. */
public class ReporteClasificacionAbcApiController {

    private final ClasificacionAbcReporteDAO dao;

    public ReporteClasificacionAbcApiController() {
        this(AppContext.getInstance());
    }

    public ReporteClasificacionAbcApiController(AppContext ctx) {
        this.dao = ctx.clasificacionAbcReporteDAO;
    }

    public void listar(Context ctx) {
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fecha(ctx.queryParam("desde"), hoy.withDayOfYear(1));
        LocalDate hasta = fecha(ctx.queryParam("hasta"), hoy);
        int umbralA = entero(ctx.queryParam("umbralA"), 80);
        int umbralB = entero(ctx.queryParam("umbralB"), 15);
        boolean verUtilidad = puedeVerUtilidad();
        String metrica = "UTILIDAD".equalsIgnoreCase(ctx.queryParam("metrica")) && verUtilidad
                ? "UTILIDAD" : "VENTA";

        ClasificacionAbc reporte = dao.cargar(sucursalId, desde, hasta, metrica, umbralA, umbralB);

        List<Map<String, Object>> items = new ArrayList<>();
        for (ClasificacionAbcItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("clase", item.getClase());
            m.put("codigo", item.getCodigo());
            m.put("descripcion", item.getDescripcion());
            m.put("unidades", item.getUnidades());
            m.put("venta", decimal(item.getVenta()));
            if (verUtilidad) m.put("utilidad", decimal(item.getUtilidad()));
            m.put("participacion", decimal(item.getParticipacion()));
            m.put("acumulado", decimal(item.getAcumulado()));
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("metrica", reporte.getMetrica());
        resp.put("umbralA", reporte.getUmbralA());
        resp.put("umbralB", reporte.getUmbralB());
        resp.put("productos", reporte.getProductos());
        resp.put("claseA", reporte.getClaseA());
        resp.put("claseB", reporte.getClaseB());
        resp.put("claseC", reporte.getClaseC());
        resp.put("totalVenta", decimal(reporte.getTotalVenta()));
        if (verUtilidad) resp.put("totalUtilidad", decimal(reporte.getTotalUtilidad()));
        resp.put("items", items);
        ctx.json(resp);
    }

    private static boolean puedeVerUtilidad() {
        Usuario u = SesionActual.getUsuario();
        if (u == null || u.getRol() == null) return false;
        String rol = u.getRol().trim().toUpperCase(Locale.ROOT);
        return "ADMINISTRADOR".equals(rol) || "DUENO".equals(rol) || "DUEÑO".equals(rol);
    }

    private static LocalDate fecha(String valor, LocalDate defecto) {
        try {
            return valor != null && !valor.isBlank() ? LocalDate.parse(valor.trim()) : defecto;
        } catch (Exception e) {
            return defecto;
        }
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
