package com.vendex.remote;

import com.vendex.dao.AntiguedadSaldoReporteDAO;
import com.vendex.model.AntiguedadDocumento;
import com.vendex.model.AntiguedadSaldoFila;
import com.vendex.model.PaginaAntiguedadSaldo;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST de la antigüedad de saldos. */
public class AntiguedadSaldoReporteDAORest implements AntiguedadSaldoReporteDAO {

    private final RestClient rest;

    public AntiguedadSaldoReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public PaginaAntiguedadSaldo listar(String tipo, LocalDate corte, Integer sucursalId,
                                        String filtro, int page, int size) {
        StringBuilder qs = new StringBuilder()
                .append("tipo=").append(URLEncoder.encode(tipo != null ? tipo : "COBRAR",
                        StandardCharsets.UTF_8))
                .append("&page=").append(Math.max(1, page))
                .append("&size=").append(Math.max(1, size));
        if (corte != null) qs.append("&corte=").append(corte);
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
        if (filtro != null && !filtro.trim().isEmpty()) {
            qs.append("&q=").append(URLEncoder.encode(filtro.trim(), StandardCharsets.UTF_8));
        }

        try {
            var resp = rest.get("/api/reportes/antiguedad-saldos?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) {
                return new PaginaAntiguedadSaldo(List.of(), 0, page, size);
            }
            List<AntiguedadSaldoFila> filas = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                AntiguedadSaldoFila f = new AntiguedadSaldoFila();
                f.setTerceroId(entero(m.get("terceroId")));
                f.setIdentificacion(texto(m.get("identificacion")));
                f.setTercero(texto(m.get("tercero")));
                f.setCorriente(decimal(m.get("corriente")));
                f.setD1a30(decimal(m.get("d1a30")));
                f.setD31a60(decimal(m.get("d31a60")));
                f.setD61a90(decimal(m.get("d61a90")));
                f.setMas90(decimal(m.get("mas90")));
                f.setTotal(decimal(m.get("total")));
                filas.add(f);
            }
            return new PaginaAntiguedadSaldo(filas, entero(mapa.get("total")),
                    entero(mapa.get("page")), entero(mapa.get("size")));
        } catch (Exception e) {
            return new PaginaAntiguedadSaldo(List.of(), 0, page, size);
        }
    }

    @Override
    public List<AntiguedadDocumento> detalle(String tipo, int terceroId, LocalDate corte,
                                             Integer sucursalId) {
        StringBuilder qs = new StringBuilder()
                .append("tipo=").append(URLEncoder.encode(tipo != null ? tipo : "COBRAR",
                        StandardCharsets.UTF_8))
                .append("&terceroId=").append(terceroId);
        if (corte != null) qs.append("&corte=").append(corte);
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);

        try {
            var resp = rest.get("/api/reportes/antiguedad-saldos/detalle?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return List.of();
            List<AntiguedadDocumento> documentos = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                AntiguedadDocumento d = new AntiguedadDocumento();
                d.setCodigo(texto(m.get("codigo")));
                d.setDescripcion(texto(m.get("descripcion")));
                d.setFecha(fecha(m.get("fecha")));
                d.setVencimiento(fecha(m.get("vencimiento")));
                d.setDiasVencido(entero(m.get("diasVencido")));
                d.setTotal(decimal(m.get("total")));
                d.setAdelanto(decimal(m.get("adelanto")));
                d.setSaldo(decimal(m.get("saldo")));
                documentos.add(d);
            }
            return documentos;
        } catch (Exception e) {
            return List.of();
        }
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

    private static LocalDate fecha(Object o) {
        if (o == null) return null;
        try {
            String valor = String.valueOf(o);
            return valor.isBlank() ? null : LocalDate.parse(valor);
        } catch (Exception e) {
            return null;
        }
    }
}
