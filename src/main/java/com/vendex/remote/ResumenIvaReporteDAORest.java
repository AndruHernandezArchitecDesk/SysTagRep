package com.vendex.remote;

import com.vendex.dao.ResumenIvaReporteDAO;
import com.vendex.model.PaginaResumenIva;
import com.vendex.model.ResumenIvaMes;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Cliente REST del reporte mensual de IVA. */
public class ResumenIvaReporteDAORest implements ResumenIvaReporteDAO {

    private final RestClient rest;

    public ResumenIvaReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public PaginaResumenIva listar(LocalDate desde, LocalDate hasta, Integer sucursalId,
                                   String filtroMes, int page, int size) {
        StringBuilder qs = new StringBuilder()
                .append("page=").append(Math.max(1, page))
                .append("&size=").append(Math.max(1, size));
        if (desde != null) qs.append("&desde=").append(desde);
        if (hasta != null) qs.append("&hasta=").append(hasta);
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
        if (filtroMes != null && !filtroMes.trim().isEmpty()) {
            qs.append("&q=").append(URLEncoder.encode(filtroMes.trim(), StandardCharsets.UTF_8));
        }

        try {
            var resp = rest.get("/api/reportes/resumen-iva?" + qs, java.util.Map.class);
            if (!(resp instanceof java.util.Map<?, ?> mapa)) {
                return new PaginaResumenIva(List.of(), 0, page, size);
            }
            List<ResumenIvaMes> filas = new ArrayList<>();
            if (mapa.get("items") instanceof List<?> items) {
                for (Object o : items) {
                    if (!(o instanceof java.util.Map<?, ?> m)) continue;
                    ResumenIvaMes r = new ResumenIvaMes();
                    r.setMes(texto(m.get("mes")));
                    r.setVentasBaseGravada(decimal(m.get("ventasBaseGravada")));
                    r.setVentasBaseCero(decimal(m.get("ventasBaseCero")));
                    r.setVentasIva(decimal(m.get("ventasIva")));
                    r.setNcBaseGravada(decimal(m.get("ncBaseGravada")));
                    r.setNcBaseCero(decimal(m.get("ncBaseCero")));
                    r.setNcIva(decimal(m.get("ncIva")));
                    r.setComprasBase(decimal(m.get("comprasBase")));
                    r.setComprasIva(decimal(m.get("comprasIva")));
                    filas.add(r);
                }
            }
            return new PaginaResumenIva(filas, entero(mapa.get("total")),
                    entero(mapa.get("page")), entero(mapa.get("size")));
        } catch (Exception e) {
            return new PaginaResumenIva(List.of(), 0, page, size);
        }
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
