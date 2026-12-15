package com.vendex.remote;

import com.vendex.dao.ComprobanteEstadoReporteDAO;
import com.vendex.model.PaginaComprobantes;
import com.vendex.model.SeguimientoSriItem;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cliente REST del reporte de comprobantes por estado. */
public class ComprobanteEstadoReporteDAORest implements ComprobanteEstadoReporteDAO {

    private final RestClient rest;

    public ComprobanteEstadoReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public PaginaComprobantes listar(LocalDate desde, LocalDate hasta, String tipo, String estado,
                                     Integer sucursalId, String filtro, int page, int size) {
        StringBuilder qs = new StringBuilder()
                .append("page=").append(Math.max(1, page))
                .append("&size=").append(Math.max(1, size));
        if (desde != null) qs.append("&desde=").append(desde);
        if (hasta != null) qs.append("&hasta=").append(hasta);
        if (tipo != null && !tipo.isBlank()) qs.append("&tipo=").append(enc(tipo));
        if (estado != null && !estado.isBlank()) qs.append("&estado=").append(enc(estado));
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
        if (filtro != null && !filtro.trim().isEmpty()) qs.append("&q=").append(enc(filtro));

        try {
            Map<?, ?> resp = rest.get("/api/reportes/comprobantes-estado?" + qs, Map.class);
            if (resp == null) return new PaginaComprobantes(List.of(), 0, page, size, Map.of());

            List<SeguimientoSriItem> filas = new ArrayList<>();
            if (resp.get("items") instanceof List<?> items) {
                for (Object o : items) {
                    if (!(o instanceof Map<?, ?> m)) continue;
                    SeguimientoSriItem it = new SeguimientoSriItem();
                    it.setTipo(texto(m.get("tipo")));
                    it.setCodigo(texto(m.get("codigo")));
                    it.setNumComprobante(texto(m.get("numComprobante")));
                    it.setFecha(fecha(m.get("fecha")));
                    it.setNombreCliente(texto(m.get("cliente")));
                    it.setTotal(decimal(m.get("total")));
                    it.setEstadoSri(texto(m.get("estadoSri")));
                    it.setClaveAcceso(texto(m.get("claveAcceso")));
                    filas.add(it);
                }
            }

            Map<String, Integer> porEstado = new LinkedHashMap<>();
            if (resp.get("porEstado") instanceof Map<?, ?> mapa) {
                for (Map.Entry<?, ?> e : mapa.entrySet()) {
                    porEstado.put(texto(e.getKey()), entero(e.getValue()));
                }
            }

            return new PaginaComprobantes(filas, entero(resp.get("total")),
                    entero(resp.get("page")), entero(resp.get("size")), porEstado);
        } catch (Exception e) {
            return new PaginaComprobantes(List.of(), 0, page, size, Map.of());
        }
    }

    private static String enc(String valor) {
        return URLEncoder.encode(valor.trim(), StandardCharsets.UTF_8);
    }

    private static String texto(Object o) {
        return o != null ? String.valueOf(o) : "";
    }

    private static int entero(Object o) {
        if (o instanceof Number n) return n.intValue();
        try {
            return o != null ? Integer.parseInt(String.valueOf(o)) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static BigDecimal decimal(Object o) {
        if (o instanceof BigDecimal b) return b;
        if (o == null) return BigDecimal.ZERO;
        try {
            return new BigDecimal(String.valueOf(o));
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static LocalDateTime fecha(Object o) {
        if (o == null) return null;
        try {
            return LocalDateTime.parse(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }
}
