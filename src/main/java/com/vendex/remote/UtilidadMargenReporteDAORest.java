package com.vendex.remote;

import com.vendex.dao.UtilidadMargenReporteDAO;
import com.vendex.model.UtilidadMargenItem;
import com.vendex.model.UtilidadMargenReporte;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Cliente REST de utilidad y margen por producto y por factura. */
public class UtilidadMargenReporteDAORest implements UtilidadMargenReporteDAO {

    private final RestClient rest;

    public UtilidadMargenReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public UtilidadMargenReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                        String modo) {
        String modoNormalizado = normalizarModo(modo);
        UtilidadMargenReporte reporte = new UtilidadMargenReporte();
        reporte.setModo(modoNormalizado);
        try {
            StringBuilder qs = new StringBuilder();
            qs.append("modo=").append(enc(modoNormalizado));
            if (desde != null) qs.append("&desde=").append(enc(desde.toString()));
            if (hasta != null) qs.append("&hasta=").append(enc(hasta.toString()));
            if (sucursalId != null && sucursalId > 0) {
                qs.append("&sucursalId=").append(sucursalId);
            }

            var resp = rest.get("/api/reportes/utilidad-margen?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            String modoResp = texto(mapa.get("modo"));
            reporte.setModo(modoResp.isEmpty() ? modoNormalizado : normalizarModo(modoResp));
            reporte.setProductos(entero(mapa.get("productos"), 0));
            reporte.setFacturas(entero(mapa.get("facturas"), 0));
            reporte.setTotalUnidades(entero(mapa.get("totalUnidades"), 0));
            reporte.setTotalVenta(decimal(mapa.get("totalVenta")));
            reporte.setTotalCosto(decimal(mapa.get("totalCosto")));
            reporte.setTotalUtilidad(decimal(mapa.get("totalUtilidad")));
            reporte.setMargenPct(decimal(mapa.get("margenPct")));

            List<UtilidadMargenItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                UtilidadMargenItem item = new UtilidadMargenItem();
                item.setPosicion(entero(m.get("posicion"), items.size() + 1));
                item.setFacturaId(entero(m.get("facturaId"), 0));
                item.setCodigo(texto(m.get("codigo")));
                item.setDescripcion(texto(m.get("descripcion")));
                item.setFecha(fecha(m.get("fecha")));
                item.setUnidades(entero(m.get("unidades"), 0));
                item.setVenta(decimal(m.get("venta")));
                item.setCosto(decimal(m.get("costo")));
                item.setUtilidad(decimal(m.get("utilidad")));
                item.setMargenPct(decimal(m.get("margenPct")));
                items.add(item);
            }
            reporte.setItems(items);
        } catch (Exception e) {
            return reporte;
        }
        return reporte;
    }

    private static String normalizarModo(String modo) {
        return modo != null && "FACTURA".equalsIgnoreCase(modo.trim())
                ? "FACTURA" : "PRODUCTO";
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

    private static LocalDate fecha(Object o) {
        if (o == null) return null;
        String valor = String.valueOf(o).trim();
        if (valor.isEmpty() || "null".equalsIgnoreCase(valor)) return null;
        try {
            return LocalDate.parse(valor.length() > 10 ? valor.substring(0, 10) : valor);
        } catch (Exception e) {
            return null;
        }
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
