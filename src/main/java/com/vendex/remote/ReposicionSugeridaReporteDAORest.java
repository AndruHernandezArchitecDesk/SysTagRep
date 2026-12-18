package com.vendex.remote;

import com.vendex.dao.ReposicionSugeridaReporteDAO;
import com.vendex.model.ReposicionSugerida;
import com.vendex.model.ReposicionSugeridaItem;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST de la reposición sugerida. */
public class ReposicionSugeridaReporteDAORest implements ReposicionSugeridaReporteDAO {

    private final RestClient rest;

    public ReposicionSugeridaReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public ReposicionSugerida cargar(Integer sucursalId, int minimo, int dias, String agrupacion) {
        String modo = agrupacion != null ? agrupacion : "PROVEEDOR";
        ReposicionSugerida reposicion = new ReposicionSugerida();
        reposicion.setMinimo(minimo);
        reposicion.setDias(dias);
        reposicion.setAgrupacion(modo);
        try {
            StringBuilder qs = new StringBuilder("minimo=").append(minimo)
                    .append("&dias=").append(dias)
                    .append("&agrupacion=").append(URLEncoder.encode(modo, StandardCharsets.UTF_8));
            if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);

            var resp = rest.get("/api/reportes/reposicion-sugerida?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reposicion;

            reposicion.setMinimo(entero(mapa.get("minimo"), minimo));
            reposicion.setDias(entero(mapa.get("dias"), dias));
            reposicion.setAgrupacion(texto(mapa.get("agrupacion")).isEmpty()
                    ? modo : texto(mapa.get("agrupacion")));
            reposicion.setProductos(entero(mapa.get("productos"), 0));
            reposicion.setProductosStockNegativo(entero(mapa.get("productosStockNegativo"), 0));
            reposicion.setProveedores(entero(mapa.get("proveedores"), 0));
            reposicion.setUnidadesSugeridas(entero(mapa.get("unidadesSugeridas"), 0));
            reposicion.setCostoEstimado(decimal(mapa.get("costoEstimado")));

            List<ReposicionSugeridaItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                ReposicionSugeridaItem item = new ReposicionSugeridaItem();
                item.setPrioridad(texto(m.get("prioridad")));
                item.setCodigo(texto(m.get("codigo")));
                item.setDescripcion(texto(m.get("descripcion")));
                item.setProveedor(texto(m.get("proveedor")));
                item.setSucursal(texto(m.get("sucursal")));
                item.setStock(entero(m.get("stock"), 0));
                item.setMinimo(entero(m.get("minimo"), minimo));
                item.setVentasDias(entero(m.get("ventasDias"), 0));
                item.setPromedioDiario(decimal(m.get("promedioDiario")));
                item.setSugerido(entero(m.get("sugerido"), 0));
                item.setCostoUnitario(decimal(m.get("costoUnitario")));
                item.setCostoEstimado(decimal(m.get("costoEstimado")));
                items.add(item);
            }
            reposicion.setItems(items);
        } catch (Exception e) {
            return reposicion;
        }
        return reposicion;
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
