package com.vendex.remote;

import com.vendex.dao.ComprasProveedorReporteDAO;
import com.vendex.model.CompraProveedorItem;
import com.vendex.model.ComprasProveedorReporte;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST de compras por proveedor. */
public class ComprasProveedorReporteDAORest implements ComprasProveedorReporteDAO {

    private final RestClient rest;

    public ComprasProveedorReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public ComprasProveedorReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta) {
        ComprasProveedorReporte reporte = new ComprasProveedorReporte();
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

            var resp = rest.get("/api/reportes/compras-proveedor?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            reporte.setProveedores(entero(mapa.get("proveedores"), 0));
            reporte.setTotalFacturas(entero(mapa.get("totalFacturas"), 0));
            reporte.setTotalMonto(decimal(mapa.get("totalMonto")));
            reporte.setTotalCreditoPendiente(decimal(mapa.get("totalCreditoPendiente")));

            List<CompraProveedorItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                CompraProveedorItem item = new CompraProveedorItem();
                item.setPosicion(entero(m.get("posicion"), items.size() + 1));
                item.setProveedorId(entero(m.get("proveedorId"), 0));
                item.setProveedor(texto(m.get("proveedor")));
                item.setIdentificacion(texto(m.get("identificacion")));
                item.setFacturas(entero(m.get("facturas"), 0));
                item.setMonto(decimal(m.get("monto")));
                item.setCreditoPendiente(decimal(m.get("creditoPendiente")));
                item.setUltimaCompra(fecha(m.get("ultimaCompra")));
                items.add(item);
            }
            reporte.setItems(items);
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
