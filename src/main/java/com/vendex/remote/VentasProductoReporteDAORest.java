package com.vendex.remote;

import com.vendex.dao.VentasProductoReporteDAO;
import com.vendex.model.VentasProductoItem;
import com.vendex.model.VentasProductoReporte;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Cliente REST de ventas por producto, marca o grupo. */
public class VentasProductoReporteDAORest implements VentasProductoReporteDAO {

    private final RestClient rest;

    public VentasProductoReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public VentasProductoReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                        String agrupacion, String orden) {
        String modo = normalizarAgrupacion(agrupacion);
        String ordenModo = orden != null && "ASC".equalsIgnoreCase(orden.trim()) ? "ASC" : "DESC";
        VentasProductoReporte reporte = new VentasProductoReporte();
        reporte.setAgrupacion(modo);
        reporte.setOrden(ordenModo);
        try {
            StringBuilder qs = new StringBuilder();
            qs.append("agrupacion=").append(enc(modo))
                    .append("&orden=").append(enc(ordenModo));
            if (desde != null) qs.append("&desde=").append(enc(desde.toString()));
            if (hasta != null) qs.append("&hasta=").append(enc(hasta.toString()));
            if (sucursalId != null && sucursalId > 0) qs.append("&sucursalId=").append(sucursalId);

            var resp = rest.get("/api/reportes/ventas-producto?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            String agrupacionResp = texto(mapa.get("agrupacion"));
            reporte.setAgrupacion(agrupacionResp.isEmpty() ? modo : normalizarAgrupacion(agrupacionResp));
            String ordenResp = texto(mapa.get("orden"));
            reporte.setOrden("ASC".equalsIgnoreCase(ordenResp) ? "ASC" : ordenModo);
            reporte.setRegistros(entero(mapa.get("registros"), 0));
            reporte.setTotalUnidades(entero(mapa.get("totalUnidades"), 0));
            reporte.setTotalVenta(decimal(mapa.get("totalVenta")));

            List<VentasProductoItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                VentasProductoItem item = new VentasProductoItem();
                item.setPosicion(entero(m.get("posicion"), items.size() + 1));
                item.setCodigo(texto(m.get("codigo")));
                item.setDescripcion(texto(m.get("descripcion")));
                item.setUnidades(entero(m.get("unidades"), 0));
                item.setVenta(decimal(m.get("venta")));
                items.add(item);
            }
            reporte.setItems(items);
        } catch (Exception e) {
            return reporte;
        }
        return reporte;
    }

    private static String normalizarAgrupacion(String agrupacion) {
        if (agrupacion == null) return "PRODUCTO";
        String valor = agrupacion.trim().toUpperCase(Locale.ROOT);
        return switch (valor) {
            case "MARCA", "GRUPO" -> valor;
            default -> "PRODUCTO";
        };
    }

    private static String enc(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    private static List<Map<?, ?>> mapas(Object valor) {
        List<Map<?, ?>> lista = new ArrayList<>();
        if (valor instanceof List<?> items) {
            for (Object o : items) {
                if (o instanceof Map<?, ?> m) lista.add(m);
            }
        }
        return lista;
    }

    private static String texto(Object o) {
        return o != null ? String.valueOf(o) : "";
    }

    private static int entero(Object o, int defecto) {
        if (o instanceof Number n) return n.intValue();
        try {
            return o != null ? Integer.parseInt(String.valueOf(o)) : defecto;
        } catch (NumberFormatException e) {
            return defecto;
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
}
