package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.ProformaHistorialDAO;
import com.vendex.model.PaginaProformas;
import com.vendex.model.ProformaDoc;
import com.vendex.model.ProformaResumen;
import io.javalin.http.Context;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API del historial de proformas (paginado) para clientes en modo REST. */
public class ProformaApiController {

    private final ProformaHistorialDAO dao;

    public ProformaApiController() {
        this(AppContext.getInstance());
    }

    public ProformaApiController(AppContext ctx) {
        this.dao = ctx.proformaHistorialDAO;
    }

    public void listar(Context ctx) {
        int page = entero(ctx.queryParam("page"), 1);
        int size = entero(ctx.queryParam("size"), 25);
        String filtro = ctx.queryParam("q");
        LocalDate desde = fecha(ctx.queryParam("desde"));
        LocalDate hasta = fecha(ctx.queryParam("hasta"));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));

        PaginaProformas pagina = dao.listar(filtro, desde, hasta, sucursalId, page, size);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ProformaResumen p : pagina.getItems()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("codigo", p.getCodigo());
            m.put("fecha", p.getFecha() != null ? p.getFecha().toString() : null);
            m.put("cliente", p.getCliente());
            m.put("identificacion", p.getIdentificacion());
            m.put("formaPago", p.getFormaPago());
            m.put("items", p.getItems());
            m.put("total", p.getTotal());
            m.put("usuario", p.getUsuario());
            m.put("sucursal", p.getSucursal());
            items.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("items", items);
        resp.put("total", pagina.getTotal());
        resp.put("page", pagina.getPage());
        resp.put("size", pagina.getSize());
        ctx.json(resp);
    }

    public void obtener(Context ctx) {
        int id;
        try { id = Integer.parseInt(ctx.pathParam("id")); }
        catch (NumberFormatException e) { ctx.status(400).json(Map.of("error", "Id inválido")); return; }

        ProformaDoc doc = dao.obtener(id);
        if (doc == null) {
            ctx.status(404).json(Map.of("error", "Proforma no encontrada"));
            return;
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("id", doc.getId());
        resp.put("codigo", doc.getCodigo());
        resp.put("fecha", doc.getFecha() != null ? doc.getFecha().toString() : null);
        resp.put("formaPago", doc.getFormaPago());
        resp.put("clienteNombre", doc.getClienteNombre());
        resp.put("clienteIdentificacion", doc.getClienteIdentificacion());
        resp.put("clienteDireccion", doc.getClienteDireccion());
        resp.put("clienteTelefono", doc.getClienteTelefono());
        resp.put("clienteCorreo", doc.getClienteCorreo());
        resp.put("subtotal", doc.getSubtotal());
        resp.put("iva", doc.getIva());
        resp.put("descuento", doc.getDescuento());
        resp.put("total", doc.getTotal());
        List<Map<String, Object>> lineas = new ArrayList<>();
        for (ProformaDoc.Linea l : doc.getLineas()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("descripcion", l.getDescripcion());
            m.put("cantidad", l.getCantidad());
            m.put("precioUnitario", l.getPrecioUnitario());
            m.put("total", l.getTotal());
            lineas.add(m);
        }
        resp.put("lineas", lineas);
        ctx.json(resp);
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
