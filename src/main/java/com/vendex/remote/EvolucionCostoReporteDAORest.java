package com.vendex.remote;

import com.vendex.dao.EvolucionCostoReporteDAO;
import com.vendex.model.EvolucionCostoItem;
import com.vendex.model.EvolucionCostoReporte;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST de evolución de costos por producto. */
public class EvolucionCostoReporteDAORest implements EvolucionCostoReporteDAO {

    private final RestClient rest;

    public EvolucionCostoReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public EvolucionCostoReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                        String modo) {
        String modoNormalizado = normalizarModo(modo);
        EvolucionCostoReporte reporte = new EvolucionCostoReporte();
        reporte.setModo(modoNormalizado);
        try {
            StringBuilder qs = new StringBuilder();
            qs.append("modo=").append(enc(modoNormalizado));
            if (desde != null) qs.append("&desde=").append(enc(desde.toString()));
            if (hasta != null) qs.append("&hasta=").append(enc(hasta.toString()));
            if (sucursalId != null && sucursalId > 0) {
                qs.append("&sucursalId=").append(sucursalId);
            }

            var resp = rest.get("/api/reportes/evolucion-costos?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            String modoResp = texto(mapa.get("modo"));
            reporte.setModo(modoResp.isEmpty() ? modoNormalizado : normalizarModo(modoResp));
            reporte.setProductos(entero(mapa.get("productos"), 0));
            reporte.setCompras(entero(mapa.get("compras"), 0));
            reporte.setConAlza(entero(mapa.get("conAlza"), 0));
            reporte.setConBaja(entero(mapa.get("conBaja"), 0));
            reporte.setSinCambio(entero(mapa.get("sinCambio"), 0));
            reporte.setSinReferencia(entero(mapa.get("sinReferencia"), 0));

            List<EvolucionCostoItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                EvolucionCostoItem item = new EvolucionCostoItem();
                item.setPosicion(entero(m.get("posicion"), items.size() + 1));
                item.setCodigo(texto(m.get("codigo")));
                item.setDescripcion(texto(m.get("descripcion")));
                item.setFecha(fecha(m.get("fecha")));
                item.setProveedor(texto(m.get("proveedor")));
                item.setFactura(texto(m.get("factura")));
                item.setCantidad(entero(m.get("cantidad"), 0));
                item.setCompras(entero(m.get("compras"), 0));
                item.setCostoUnitario(decimal(m.get("costoUnitario")));
                item.setCostoActual(decimal(m.get("costoActual")));
                item.setCostoAnterior(decimalOpcional(m.get("costoAnterior")));
                item.setVariacion(decimalOpcional(m.get("variacion")));
                item.setVariacionPct(decimalOpcional(m.get("variacionPct")));
                items.add(item);
            }
            reporte.setItems(items);
        } catch (Exception e) {
            return reporte;
        }
        return reporte;
    }

    private static String normalizarModo(String modo) {
        return modo != null && "HISTORIAL".equalsIgnoreCase(modo.trim())
                ? "HISTORIAL" : "RESUMEN";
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
        BigDecimal valor = decimalOpcional(o);
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static BigDecimal decimalOpcional(Object o) {
        if (o instanceof BigDecimal b) return b;
        if (o == null) return null;
        String texto = String.valueOf(o).trim();
        if (texto.isEmpty() || "null".equalsIgnoreCase(texto)) return null;
        try {
            return new BigDecimal(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
