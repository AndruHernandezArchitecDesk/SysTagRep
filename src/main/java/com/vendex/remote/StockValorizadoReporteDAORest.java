package com.vendex.remote;

import com.vendex.dao.StockValorizadoReporteDAO;
import com.vendex.model.StockValorizado;
import com.vendex.model.StockValorizadoItem;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST del stock valorizado. */
public class StockValorizadoReporteDAORest implements StockValorizadoReporteDAO {

    private final RestClient rest;

    public StockValorizadoReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public StockValorizado cargar(String agrupacion, Integer sucursalId) {
        String modo = agrupacion != null ? agrupacion : "PRODUCTO";
        StockValorizado stock = new StockValorizado();
        stock.setAgrupacion(modo);
        try {
            StringBuilder qs = new StringBuilder("agrupacion=")
                    .append(URLEncoder.encode(modo, StandardCharsets.UTF_8));
            if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);

            var resp = rest.get("/api/reportes/stock-valorizado?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return stock;

            stock.setAgrupacion(texto(mapa.get("agrupacion")).isEmpty()
                    ? modo : texto(mapa.get("agrupacion")));
            stock.setProductos(entero(mapa.get("productos")));
            stock.setLotes(entero(mapa.get("lotes")));
            stock.setLotesSinCosto(entero(mapa.get("lotesSinCosto")));
            stock.setLotesNegativos(entero(mapa.get("lotesNegativos")));
            stock.setUnidades(decimal(mapa.get("unidades")));
            stock.setValorTotal(decimal(mapa.get("valorTotal")));
            stock.setValorLotesNegativos(decimal(mapa.get("valorLotesNegativos")));

            List<StockValorizadoItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                StockValorizadoItem item = new StockValorizadoItem();
                item.setCodigo(texto(m.get("codigo")));
                item.setDescripcion(texto(m.get("descripcion")));
                item.setMarca(texto(m.get("marca")));
                item.setGrupo(texto(m.get("grupo")));
                item.setSucursal(texto(m.get("sucursal")));
                item.setLotes(entero(m.get("lotes")));
                item.setCantidad(decimal(m.get("cantidad")));
                item.setCostoPromedio(decimal(m.get("costoPromedio")));
                item.setValor(decimal(m.get("valor")));
                items.add(item);
            }
            stock.setItems(items);
        } catch (Exception e) {
            return stock;
        }
        return stock;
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
}
