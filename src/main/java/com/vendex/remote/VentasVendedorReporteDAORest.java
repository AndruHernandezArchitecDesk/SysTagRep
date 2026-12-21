package com.vendex.remote;

import com.vendex.dao.VentasVendedorReporteDAO;
import com.vendex.model.MetaVentaItem;
import com.vendex.model.VentasVendedorItem;
import com.vendex.model.VentasVendedorReporte;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST de ventas por vendedor y cumplimiento de metas. */
public class VentasVendedorReporteDAORest implements VentasVendedorReporteDAO {

    private final RestClient rest;

    public VentasVendedorReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public VentasVendedorReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta) {
        VentasVendedorReporte reporte = new VentasVendedorReporte();
        try {
            StringBuilder qs = new StringBuilder();
            if (desde != null) qs.append("desde=").append(enc(desde.toString()));
            if (hasta != null) {
                if (qs.length() > 0) qs.append('&');
                qs.append("hasta=").append(enc(hasta.toString()));
            }
            if (sucursalId != null && sucursalId > 0) {
                if (qs.length() > 0) qs.append('&');
                qs.append("sucursalId=").append(sucursalId);
            }

            String url = "/api/reportes/ventas-vendedor" + (qs.length() > 0 ? "?" + qs : "");
            var resp = rest.get(url, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            reporte.setVendedores(entero(mapa.get("vendedores"), 0));
            reporte.setTotalFacturas(entero(mapa.get("totalFacturas"), 0));
            reporte.setTotalVenta(decimal(mapa.get("totalVenta")));
            reporte.setTicketPromedio(decimal(mapa.get("ticketPromedio")));
            reporte.setFechaReferenciaMetas(fecha(mapa.get("fechaReferenciaMetas")));
            reporte.setMetasCumplidas(entero(mapa.get("metasCumplidas"), 0));
            reporte.setMetasNoCumplidas(entero(mapa.get("metasNoCumplidas"), 0));

            List<VentasVendedorItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                VentasVendedorItem item = new VentasVendedorItem();
                item.setPosicion(entero(m.get("posicion"), items.size() + 1));
                item.setUsuarioId(entero(m.get("usuarioId"), 0));
                item.setVendedor(texto(m.get("vendedor")));
                item.setFacturas(entero(m.get("facturas"), 0));
                item.setVenta(decimal(m.get("venta")));
                item.setTicketPromedio(decimal(m.get("ticketPromedio")));
                items.add(item);
            }
            reporte.setItems(items);

            List<MetaVentaItem> metas = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("metas"))) {
                MetaVentaItem meta = new MetaVentaItem();
                meta.setPrestamoId(entero(m.get("prestamoId"), 0));
                meta.setEntidad(texto(m.get("entidad")));
                meta.setPeriodicidad(texto(m.get("periodicidad")));
                meta.setDesde(fecha(m.get("desde")));
                meta.setHasta(fecha(m.get("hasta")));
                meta.setVentas(decimal(m.get("ventas")));
                meta.setMeta(decimal(m.get("meta")));
                meta.setFaltante(decimal(m.get("faltante")));
                meta.setCumplimientoPct(decimal(m.get("cumplimientoPct")));
                meta.setCumplida(booleano(m.get("cumplida")));
                metas.add(meta);
            }
            reporte.setMetas(metas);
        } catch (Exception e) {
            return reporte;
        }
        return reporte;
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

    private static boolean booleano(Object o) {
        if (o instanceof Boolean b) return b;
        return o != null && Boolean.parseBoolean(String.valueOf(o));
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
