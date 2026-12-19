package com.vendex.remote;

import com.vendex.dao.ClasificacionAbcReporteDAO;
import com.vendex.model.ClasificacionAbc;
import com.vendex.model.ClasificacionAbcItem;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST de la clasificación ABC. */
public class ClasificacionAbcReporteDAORest implements ClasificacionAbcReporteDAO {

    private final RestClient rest;

    public ClasificacionAbcReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public ClasificacionAbc cargar(Integer sucursalId, LocalDate desde, LocalDate hasta,
                                   String metrica, int umbralA, int umbralB) {
        String modo = "UTILIDAD".equalsIgnoreCase(metrica) ? "UTILIDAD" : "VENTA";
        ClasificacionAbc reporte = new ClasificacionAbc();
        reporte.setMetrica(modo);
        reporte.setUmbralA(umbralA);
        reporte.setUmbralB(umbralB);
        try {
            StringBuilder qs = new StringBuilder();
            qs.append("metrica=").append(modo)
                    .append("&umbralA=").append(umbralA)
                    .append("&umbralB=").append(umbralB);
            if (desde != null) qs.append("&desde=").append(desde);
            if (hasta != null) qs.append("&hasta=").append(hasta);
            if (sucursalId != null && sucursalId > 0) qs.append("&sucursalId=").append(sucursalId);

            var resp = rest.get("/api/reportes/clasificacion-abc?"
                    + URLEncoder.encode(qs.toString(), StandardCharsets.UTF_8), Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            reporte.setMetrica(texto(mapa.get("metrica")).isEmpty()
                    ? modo : texto(mapa.get("metrica")));
            reporte.setUmbralA(entero(mapa.get("umbralA"), umbralA));
            reporte.setUmbralB(entero(mapa.get("umbralB"), umbralB));
            reporte.setProductos(entero(mapa.get("productos"), 0));
            reporte.setClaseA(entero(mapa.get("claseA"), 0));
            reporte.setClaseB(entero(mapa.get("claseB"), 0));
            reporte.setClaseC(entero(mapa.get("claseC"), 0));
            reporte.setTotalVenta(decimal(mapa.get("totalVenta")));
            reporte.setTotalUtilidad(decimal(mapa.get("totalUtilidad")));

            List<ClasificacionAbcItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                ClasificacionAbcItem item = new ClasificacionAbcItem();
                item.setClase(texto(m.get("clase")));
                item.setCodigo(texto(m.get("codigo")));
                item.setDescripcion(texto(m.get("descripcion")));
                item.setUnidades(entero(m.get("unidades"), 0));
                item.setVenta(decimal(m.get("venta")));
                item.setUtilidad(decimal(m.get("utilidad")));
                item.setParticipacion(decimal(m.get("participacion")));
                item.setAcumulado(decimal(m.get("acumulado")));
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
