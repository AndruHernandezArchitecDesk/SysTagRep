package com.vendex.remote;

import com.vendex.dao.VentasClienteReporteDAO;
import com.vendex.model.VentasClienteItem;
import com.vendex.model.VentasClienteReporte;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Cliente REST de ventas por cliente. */
public class VentasClienteReporteDAORest implements VentasClienteReporteDAO {

    private final RestClient rest;

    public VentasClienteReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public VentasClienteReporte cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                       String orden) {
        String modo = normalizarOrden(orden);
        VentasClienteReporte reporte = new VentasClienteReporte();
        reporte.setOrden(modo);
        try {
            StringBuilder qs = new StringBuilder();
            qs.append("orden=").append(enc(modo));
            if (desde != null) qs.append("&desde=").append(enc(desde.toString()));
            if (hasta != null) qs.append("&hasta=").append(enc(hasta.toString()));
            if (sucursalId != null && sucursalId > 0) qs.append("&sucursalId=").append(sucursalId);

            var resp = rest.get("/api/reportes/ventas-cliente?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            String ordenResp = texto(mapa.get("orden"));
            reporte.setOrden("INACTIVOS".equalsIgnoreCase(ordenResp) ? "INACTIVOS" : modo);
            reporte.setClientes(entero(mapa.get("clientes"), 0));
            reporte.setClientesConCompras(entero(mapa.get("clientesConCompras"), 0));
            reporte.setClientesSinCompras(entero(mapa.get("clientesSinCompras"), 0));
            reporte.setTotalFacturas(entero(mapa.get("totalFacturas"), 0));
            reporte.setTotalVenta(decimal(mapa.get("totalVenta")));
            reporte.setTicketPromedio(decimal(mapa.get("ticketPromedio")));

            List<VentasClienteItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                VentasClienteItem item = new VentasClienteItem();
                item.setPosicion(entero(m.get("posicion"), items.size() + 1));
                item.setClienteId(entero(m.get("clienteId"), 0));
                item.setNombre(texto(m.get("nombre")));
                item.setIdentificacion(texto(m.get("identificacion")));
                item.setFacturas(entero(m.get("facturas"), 0));
                item.setVenta(decimal(m.get("venta")));
                item.setTicketPromedio(decimal(m.get("ticketPromedio")));
                item.setUltimaCompra(fecha(m.get("ultimaCompra")));
                item.setDiasSinComprar(entero(m.get("diasSinComprar"), -1));
                items.add(item);
            }
            reporte.setItems(items);
        } catch (Exception e) {
            return reporte;
        }
        return reporte;
    }

    private static String normalizarOrden(String orden) {
        return orden != null && "INACTIVOS".equalsIgnoreCase(orden.trim())
                ? "INACTIVOS" : "MEJORES";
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
