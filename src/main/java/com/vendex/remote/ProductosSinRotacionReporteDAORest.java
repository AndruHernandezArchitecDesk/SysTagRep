package com.vendex.remote;

import com.vendex.dao.ProductosSinRotacionReporteDAO;
import com.vendex.model.ProductoSinRotacion;
import com.vendex.model.ProductoSinRotacionItem;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST de productos sin rotación. */
public class ProductosSinRotacionReporteDAORest implements ProductosSinRotacionReporteDAO {

    private final RestClient rest;

    public ProductosSinRotacionReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public ProductoSinRotacion cargar(Integer sucursalId, int dias) {
        ProductoSinRotacion reporte = new ProductoSinRotacion();
        reporte.setDias(dias);
        try {
            StringBuilder qs = new StringBuilder("dias=").append(dias);
            if (sucursalId != null && sucursalId > 0) qs.append("&sucursalId=").append(sucursalId);
            var resp = rest.get("/api/reportes/productos-sin-rotacion?"
                    + URLEncoder.encode(qs.toString(), StandardCharsets.UTF_8), Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            reporte.setDias(entero(mapa.get("dias"), dias));
            reporte.setProductos(entero(mapa.get("productos"), 0));
            reporte.setUnidades(entero(mapa.get("unidades"), 0));
            reporte.setCostoInmovilizado(decimal(mapa.get("costoInmovilizado")));

            List<ProductoSinRotacionItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                ProductoSinRotacionItem item = new ProductoSinRotacionItem();
                item.setCodigo(texto(m.get("codigo")));
                item.setDescripcion(texto(m.get("descripcion")));
                item.setProveedor(texto(m.get("proveedor")));
                item.setSucursal(texto(m.get("sucursal")));
                item.setLotes(entero(m.get("lotes"), 0));
                item.setStock(entero(m.get("stock"), 0));
                item.setCostoUnitario(decimal(m.get("costoUnitario")));
                item.setCostoInmovilizado(decimal(m.get("costoInmovilizado")));
                items.add(item);
            }
            reporte.setItems(items);
        } catch (Exception e) {
            return reporte;
        }
        return reporte;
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
