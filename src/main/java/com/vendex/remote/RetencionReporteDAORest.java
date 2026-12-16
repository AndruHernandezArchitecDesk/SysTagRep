package com.vendex.remote;

import com.vendex.dao.RetencionReporteDAO;
import com.vendex.model.PaginaRetenciones;
import com.vendex.model.RetencionReporteFila;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST del reporte de retenciones emitidas. */
public class RetencionReporteDAORest implements RetencionReporteDAO {

    private final RestClient rest;

    public RetencionReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public PaginaRetenciones listar(LocalDate desde, LocalDate hasta, String tipo,
                                    Integer sucursalId, String filtro, int page, int size) {
        StringBuilder qs = new StringBuilder()
                .append("page=").append(Math.max(1, page))
                .append("&size=").append(Math.max(1, size));
        if (desde != null) qs.append("&desde=").append(desde);
        if (hasta != null) qs.append("&hasta=").append(hasta);
        if (tipo != null && !tipo.isBlank()) {
            qs.append("&tipo=").append(URLEncoder.encode(tipo.trim(), StandardCharsets.UTF_8));
        }
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
        if (filtro != null && !filtro.trim().isEmpty()) {
            qs.append("&q=").append(URLEncoder.encode(filtro.trim(), StandardCharsets.UTF_8));
        }

        try {
            var resp = rest.get("/api/reportes/retenciones?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) {
                return new PaginaRetenciones(List.of(), 0, page, size);
            }
            List<RetencionReporteFila> filas = new ArrayList<>();
            if (mapa.get("items") instanceof List<?> items) {
                for (Object o : items) {
                    if (!(o instanceof Map<?, ?> m)) continue;
                    RetencionReporteFila f = new RetencionReporteFila();
                    f.setFechaEmision(fechaHora(m.get("fechaEmision")));
                    f.setComprobante(texto(m.get("comprobante")));
                    f.setSujeto(texto(m.get("sujeto")));
                    f.setIdentificacion(texto(m.get("identificacion")));
                    f.setNumDocSustento(texto(m.get("numDocSustento")));
                    f.setFechaDocSustento(fecha(m.get("fechaDocSustento")));
                    f.setTipo(texto(m.get("tipo")));
                    f.setCodigoRetencion(texto(m.get("codigoRetencion")));
                    f.setDescripcion(texto(m.get("descripcion")));
                    f.setBaseImponible(decimal(m.get("baseImponible")));
                    f.setPorcentaje(decimal(m.get("porcentaje")));
                    f.setValorRetenido(decimal(m.get("valorRetenido")));
                    f.setEstadoSri(texto(m.get("estadoSri")));
                    f.setSucursal(texto(m.get("sucursal")));
                    filas.add(f);
                }
            }
            return new PaginaRetenciones(filas, entero(mapa.get("total")),
                    entero(mapa.get("page")), entero(mapa.get("size")));
        } catch (Exception e) {
            return new PaginaRetenciones(List.of(), 0, page, size);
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

    private static LocalDateTime fechaHora(Object o) {
        if (o == null) return null;
        try {
            return LocalDateTime.parse(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }

    private static LocalDate fecha(Object o) {
        if (o == null) return null;
        try {
            return LocalDate.parse(String.valueOf(o));
        } catch (Exception e) {
            return null;
        }
    }
}
