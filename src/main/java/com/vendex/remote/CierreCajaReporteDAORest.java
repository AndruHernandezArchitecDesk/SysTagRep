package com.vendex.remote;

import com.fasterxml.jackson.core.type.TypeReference;
import com.vendex.dao.CierreCajaReporteDAO;
import com.vendex.model.CierreCajaResumen;
import com.vendex.model.PaginaCierres;
import com.vendex.model.Usuario;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CierreCajaReporteDAORest implements CierreCajaReporteDAO {

    private final RestClient rest;

    public CierreCajaReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public PaginaCierres listar(LocalDate desde, LocalDate hasta, Integer usuarioId,
                                Integer sucursalId, String filtro, int page, int size) {
        StringBuilder qs = new StringBuilder()
                .append("page=").append(Math.max(1, page))
                .append("&size=").append(Math.max(1, size));
        if (desde != null) qs.append("&desde=").append(desde);
        if (hasta != null) qs.append("&hasta=").append(hasta);
        if (usuarioId != null && usuarioId > 0) qs.append("&usuarioId=").append(usuarioId);
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
        if (filtro != null && !filtro.trim().isEmpty()) {
            qs.append("&q=").append(URLEncoder.encode(filtro.trim(), StandardCharsets.UTF_8));
        }
        try {
            Map<?, ?> resp = rest.get("/api/reportes/cierres-caja?" + qs, Map.class);
            if (resp == null) return new PaginaCierres(List.of(), 0, page, size);
            List<CierreCajaResumen> filas = new ArrayList<>();
            if (resp.get("items") instanceof List<?> items) {
                for (Object o : items) {
                    if (!(o instanceof Map<?, ?> m)) continue;
                    CierreCajaResumen c = new CierreCajaResumen();
                    c.setId(entero(m.get("id")));
                    c.setUsuario(texto(m.get("usuario")));
                    c.setSucursal(texto(m.get("sucursal")));
                    c.setFechaApertura(fecha(m.get("fechaApertura")));
                    c.setFechaCierre(fecha(m.get("fechaCierre")));
                    c.setEstado(texto(m.get("estado")));
                    c.setMontoInicial(decimal(m.get("montoInicial")));
                    c.setIngresos(decimal(m.get("ingresos")));
                    c.setEgresos(decimal(m.get("egresos")));
                    c.setMontoFisico(decimal(m.get("montoFisico")));
                    c.setDiferencia(decimal(m.get("diferencia")));
                    c.setObservaciones(texto(m.get("observaciones")));
                    filas.add(c);
                }
            }
            return new PaginaCierres(filas, entero(resp.get("total")),
                    entero(resp.get("page")), entero(resp.get("size")));
        } catch (Exception e) {
            return new PaginaCierres(List.of(), 0, page, size);
        }
    }

    @Override
    public List<Usuario> listarUsuarios() {
        try {
            List<Map<String, Object>> resp = rest.get("/api/reportes/cierres-caja/usuarios",
                    new TypeReference<List<Map<String, Object>>>() {});
            if (resp == null) return List.of();
            List<Usuario> usuarios = new ArrayList<>();
            for (Map<String, Object> m : resp) {
                Usuario u = new Usuario();
                u.setId(entero(m.get("id")));
                u.setNombre(texto(m.get("nombre")));
                u.setApellido(texto(m.get("apellido")));
                u.setUsername(texto(m.get("username")));
                usuarios.add(u);
            }
            return usuarios;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String texto(Object o) {
        return o != null ? String.valueOf(o) : "";
    }

    private static int entero(Object o) {
        if (o instanceof Number n) return n.intValue();
        try { return o != null ? Integer.parseInt(String.valueOf(o)) : 0; }
        catch (NumberFormatException e) { return 0; }
    }

    private static BigDecimal decimal(Object o) {
        if (o instanceof BigDecimal b) return b;
        if (o == null) return BigDecimal.ZERO;
        try { return new BigDecimal(String.valueOf(o)); }
        catch (NumberFormatException e) { return BigDecimal.ZERO; }
    }

    private static LocalDateTime fecha(Object o) {
        if (o == null) return null;
        try { return LocalDateTime.parse(String.valueOf(o)); }
        catch (Exception e) { return null; }
    }
}
