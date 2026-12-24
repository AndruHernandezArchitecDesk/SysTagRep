package com.vendex.controller.api;

import com.vendex.api.ApiAuthException;
import com.vendex.config.AppContext;
import com.vendex.dao.AuditoriaReporteDAO;
import com.vendex.model.AuditoriaAccionItem;
import com.vendex.model.AuditoriaReporte;
import com.vendex.model.AuditoriaUsuarioOpcion;
import com.vendex.util.PermisosReporte;
import io.javalin.http.Context;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * API del reporte de auditoría de acciones. Restringido al dueño/administrador
 * con el permiso {@code REPORTE_AUDITORIA}; responde 403 en cualquier otro caso.
 */
public class ReporteAuditoriaApiController {

    private final AuditoriaReporteDAO dao;

    public ReporteAuditoriaApiController() {
        this(AppContext.getInstance());
    }

    public ReporteAuditoriaApiController(AppContext ctx) {
        this.dao = ctx.auditoriaReporteDAO;
    }

    public void listar(Context ctx) {
        if (!PermisosReporte.puedeVerAuditoria()) {
            throw new ApiAuthException(403,
                    "La auditoría está restringida al dueño/administrador con el permiso REPORTE_AUDITORIA");
        }
        LocalDate hasta = fecha(ctx.queryParam("hasta"), LocalDate.now());
        LocalDate desde = fecha(ctx.queryParam("desde"), hasta.withDayOfYear(1));
        Integer usuarioId = enteroOpcional(ctx.queryParam("usuarioId"));
        String accion = ctx.queryParam("accion");
        String modulo = ctx.queryParam("modulo");
        boolean incluirDenegados = booleano(ctx.queryParam("incluirDenegados"), true);
        String texto = ctx.queryParam("q");
        if (texto == null) texto = ctx.queryParam("texto");
        int page = Math.max(1, entero(ctx.queryParam("page"), 1));
        int size = Math.max(1, entero(ctx.queryParam("size"), 25));

        AuditoriaReporte reporte = dao.cargar(desde, hasta, usuarioId, accion, modulo,
                incluirDenegados, texto, page, size);

        List<Map<String, Object>> items = new ArrayList<>();
        for (AuditoriaAccionItem item : reporte.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", item.getId());
            m.put("fecha", fechaHora(item.getFecha()));
            m.put("usuarioId", item.getUsuarioId());
            m.put("usuario", item.getUsuario());
            m.put("accion", item.getAccion());
            m.put("descripcionAccion", item.getDescripcionAccion());
            m.put("modulo", item.getModulo());
            m.put("resultado", item.getResultado());
            m.put("detalle", item.getDetalle());
            m.put("sucursalId", item.getSucursalId());
            m.put("sucursal", item.getSucursal());
            items.add(m);
        }

        List<Map<String, Object>> usuarios = new ArrayList<>();
        for (AuditoriaUsuarioOpcion u : reporte.getUsuarios()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("nombre", u.getNombre());
            usuarios.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("desde", fecha(reporte.getDesde()));
        resp.put("hasta", fecha(reporte.getHasta()));
        resp.put("total", reporte.getTotal());
        resp.put("permitidas", reporte.getPermitidas());
        resp.put("denegadas", reporte.getDenegadas());
        resp.put("usuariosDistintos", reporte.getUsuariosDistintos());
        resp.put("accionesDistintas", reporte.getAccionesDistintas());
        resp.put("pagina", reporte.getPagina());
        resp.put("tamano", reporte.getTamano());
        resp.put("items", items);
        resp.put("usuarios", usuarios);
        resp.put("acciones", reporte.getAcciones());
        resp.put("modulos", reporte.getModulos());
        ctx.json(resp);
    }

    private static LocalDate fecha(String valor, LocalDate defecto) {
        try {
            return valor != null && !valor.isBlank() ? LocalDate.parse(valor.trim()) : defecto;
        } catch (Exception e) {
            return defecto;
        }
    }

    private static String fecha(LocalDate valor) {
        return valor != null ? valor.toString() : null;
    }

    private static String fechaHora(LocalDateTime valor) {
        return valor != null ? valor.toString() : null;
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

    private static boolean booleano(String valor, boolean defecto) {
        if (valor == null || valor.isBlank()) return defecto;
        String v = valor.trim().toLowerCase(java.util.Locale.ROOT);
        if ("true".equals(v) || "1".equals(v) || "si".equals(v) || "sí".equals(v)) return true;
        if ("false".equals(v) || "0".equals(v) || "no".equals(v)) return false;
        return defecto;
    }
}
