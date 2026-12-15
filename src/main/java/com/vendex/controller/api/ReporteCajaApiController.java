package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.CierreCajaReporteDAO;
import com.vendex.model.CierreCajaResumen;
import com.vendex.model.PaginaCierres;
import com.vendex.model.Usuario;
import io.javalin.http.Context;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API del reporte de cierres de caja para clientes en modo REST. */
public class ReporteCajaApiController {

    private final CierreCajaReporteDAO dao;

    public ReporteCajaApiController() {
        this(AppContext.getInstance());
    }

    public ReporteCajaApiController(AppContext ctx) {
        this.dao = ctx.cierreCajaReporteDAO;
    }

    public void listar(Context ctx) {
        int page = entero(ctx.queryParam("page"), 1);
        int size = entero(ctx.queryParam("size"), 25);
        LocalDate desde = fecha(ctx.queryParam("desde"));
        LocalDate hasta = fecha(ctx.queryParam("hasta"));
        Integer usuarioId = enteroOpcional(ctx.queryParam("usuarioId"));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        String filtro = ctx.queryParam("q");

        PaginaCierres pagina = dao.listar(desde, hasta, usuarioId, sucursalId, filtro, page, size);
        List<Map<String, Object>> items = new ArrayList<>();
        for (CierreCajaResumen c : pagina.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("usuario", c.getUsuario());
            m.put("sucursal", c.getSucursal());
            m.put("fechaApertura", c.getFechaApertura() != null ? c.getFechaApertura().toString() : null);
            m.put("fechaCierre", c.getFechaCierre() != null ? c.getFechaCierre().toString() : null);
            m.put("estado", c.getEstado());
            m.put("montoInicial", decimal(c.getMontoInicial()));
            m.put("ingresos", decimal(c.getIngresos()));
            m.put("egresos", decimal(c.getEgresos()));
            m.put("esperado", decimal(c.getEsperado()));
            m.put("montoFisico", decimal(c.getMontoFisico()));
            m.put("diferencia", decimal(c.getDiferencia()));
            m.put("observaciones", c.getObservaciones());
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("items", items);
        resp.put("total", pagina.getTotal());
        resp.put("page", pagina.getPage());
        resp.put("size", pagina.getSize());
        ctx.json(resp);
    }

    public void usuarios(Context ctx) {
        List<Map<String, Object>> salida = new ArrayList<>();
        for (Usuario u : dao.listarUsuarios()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("nombre", u.getNombre());
            m.put("apellido", u.getApellido());
            m.put("username", u.getUsername());
            salida.add(m);
        }
        ctx.json(salida);
    }

    private static String decimal(java.math.BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
    }

    private static int entero(String valor, int defecto) {
        try { return valor != null ? Math.max(1, Integer.parseInt(valor)) : defecto; }
        catch (NumberFormatException e) { return defecto; }
    }

    private static Integer enteroOpcional(String valor) {
        try { return valor != null && !valor.isBlank() ? Integer.valueOf(valor.trim()) : null; }
        catch (NumberFormatException e) { return null; }
    }

    private static LocalDate fecha(String valor) {
        if (valor == null || valor.isBlank()) return null;
        try { return LocalDate.parse(valor); }
        catch (Exception e) { return null; }
    }
}
