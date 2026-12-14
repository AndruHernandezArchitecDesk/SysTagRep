package com.vendex.remote;

import com.vendex.dao.ProformaHistorialDAO;
import com.vendex.model.PaginaProformas;
import com.vendex.model.ProformaDoc;
import com.vendex.model.ProformaResumen;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ProformaHistorialDAORest implements ProformaHistorialDAO {

    private final RestClient rest;

    public ProformaHistorialDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public PaginaProformas listar(String filtro, LocalDate desde, LocalDate hasta, Integer sucursalId,
                                  int page, int size) {
        StringBuilder qs = new StringBuilder();
        qs.append("page=").append(Math.max(1, page)).append("&size=").append(Math.max(1, size));
        if (filtro != null && !filtro.trim().isEmpty()) {
            qs.append("&q=").append(URLEncoder.encode(filtro.trim(), StandardCharsets.UTF_8));
        }
        if (desde != null) qs.append("&desde=").append(desde);
        if (hasta != null) qs.append("&hasta=").append(hasta);
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
        try {
            Map<?, ?> resp = rest.get("/api/proformas?" + qs, Map.class);
            if (resp == null) return new PaginaProformas(List.of(), 0, page, size);
            List<ProformaResumen> filas = new ArrayList<>();
            Object rawItems = resp.get("items");
            if (rawItems instanceof List<?> lista) {
                for (Object o : lista) {
                    if (o instanceof Map<?, ?> m) {
                        ProformaResumen p = new ProformaResumen();
                        p.setId(entero(m.get("id")));
                        p.setCodigo(texto(m.get("codigo")));
                        p.setFecha(fecha(m.get("fecha")));
                        p.setCliente(texto(m.get("cliente")));
                        p.setIdentificacion(texto(m.get("identificacion")));
                        p.setFormaPago(texto(m.get("formaPago")));
                        p.setItems(entero(m.get("items")));
                        p.setTotal(decimal(m.get("total")));
                        p.setUsuario(texto(m.get("usuario")));
                        p.setSucursal(texto(m.get("sucursal")));
                        filas.add(p);
                    }
                }
            }
            return new PaginaProformas(filas, entero(resp.get("total")),
                    entero(resp.get("page")), entero(resp.get("size")));
        } catch (Exception e) {
            return new PaginaProformas(List.of(), 0, page, size);
        }
    }

    @Override
    public ProformaDoc obtener(int id) {
        try {
            Map<?, ?> m = rest.get("/api/proformas/" + id, Map.class);
            if (m == null) return null;
            ProformaDoc doc = new ProformaDoc();
            doc.setId(entero(m.get("id")));
            doc.setCodigo(texto(m.get("codigo")));
            doc.setFecha(fecha(m.get("fecha")));
            doc.setFormaPago(texto(m.get("formaPago")));
            doc.setClienteNombre(texto(m.get("clienteNombre")));
            doc.setClienteIdentificacion(texto(m.get("clienteIdentificacion")));
            doc.setClienteDireccion(texto(m.get("clienteDireccion")));
            doc.setClienteTelefono(texto(m.get("clienteTelefono")));
            doc.setClienteCorreo(texto(m.get("clienteCorreo")));
            doc.setSubtotal(decimal(m.get("subtotal")));
            doc.setIva(decimal(m.get("iva")));
            doc.setDescuento(decimal(m.get("descuento")));
            doc.setTotal(decimal(m.get("total")));
            if (m.get("lineas") instanceof List<?> lista) {
                for (Object o : lista) {
                    if (o instanceof Map<?, ?> lm) {
                        ProformaDoc.Linea l = new ProformaDoc.Linea();
                        l.setDescripcion(texto(lm.get("descripcion")));
                        l.setCantidad(entero(lm.get("cantidad")));
                        l.setPrecioUnitario(decimal(lm.get("precioUnitario")));
                        l.setTotal(decimal(lm.get("total")));
                        doc.getLineas().add(l);
                    }
                }
            }
            return doc;
        } catch (Exception e) {
            return null;
        }
    }

    private static String texto(Object o) { return o != null ? String.valueOf(o) : ""; }

    private static int entero(Object o) {
        if (o instanceof Number n) return n.intValue();
        try { return o != null ? Integer.parseInt(String.valueOf(o)) : 0; }
        catch (NumberFormatException e) { return 0; }
    }

    private static BigDecimal decimal(Object o) {
        if (o instanceof BigDecimal b) return b;
        if (o == null) return BigDecimal.ZERO;
        try { return new BigDecimal(String.valueOf(o)); }
        catch (NumberFormatException e) { return BigDecimal.ZERO; }
    }

    private static LocalDateTime fecha(Object o) {
        if (o == null) return null;
        try { return LocalDateTime.parse(String.valueOf(o)); }
        catch (Exception e) { return null; }
    }
}
