package com.vendex.remote;

import com.vendex.dao.FlujoCajaReporteDAO;
import com.vendex.model.FlujoCajaMovimiento;
import com.vendex.model.FlujoCajaReporte;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cliente REST del reporte de flujo de caja. */
public class FlujoCajaReporteDAORest implements FlujoCajaReporteDAO {

    private final RestClient rest;

    public FlujoCajaReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public FlujoCajaReporte cargar(LocalDate desde, LocalDate hasta, Integer sucursalId) {
        FlujoCajaReporte reporte = new FlujoCajaReporte();
        reporte.setDesde(desde);
        reporte.setHasta(hasta);
        reporte.setSucursalId(sucursalId);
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

            var resp = rest.get("/api/reportes/flujo-caja?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            reporte.setDesde(fecha(mapa.get("desde"), desde));
            reporte.setHasta(fecha(mapa.get("hasta"), hasta));
            reporte.setSucursalId(enteroOpcional(mapa.get("sucursalId")));
            reporte.setSesiones(entero(mapa.get("sesiones"), 0));
            reporte.setSesionesCerradas(entero(mapa.get("sesionesCerradas"), 0));
            reporte.setTotalMovimientos(entero(mapa.get("totalMovimientos"), 0));
            reporte.setTotalAperturas(decimal(mapa.get("totalAperturas")));
            reporte.setTotalIngresos(decimal(mapa.get("totalIngresos")));
            reporte.setTotalEgresos(decimal(mapa.get("totalEgresos")));
            reporte.setTotalRetiros(decimal(mapa.get("totalRetiros")));
            reporte.setTotalAjustes(decimal(mapa.get("totalAjustes")));
            reporte.setNetoMovimientos(decimal(mapa.get("netoMovimientos")));
            reporte.setSaldoFinal(decimal(mapa.get("saldoFinal")));
            reporte.setSaldoSegunCierres(decimal(mapa.get("saldoSegunCierres")));
            reporte.setCuadra(Boolean.TRUE.equals(mapa.get("cuadra"))
                    || "true".equalsIgnoreCase(String.valueOf(mapa.get("cuadra"))));

            Map<String, BigDecimal> rubros = new LinkedHashMap<>();
            for (Map<?, ?> m : mapas(mapa.get("rubros"))) {
                String nombre = texto(m.get("rubro"));
                if (!nombre.isBlank()) rubros.put(nombre, decimal(m.get("monto")));
            }
            reporte.setTotalesPorRubro(rubros);

            List<FlujoCajaMovimiento> movimientos = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                FlujoCajaMovimiento item = new FlujoCajaMovimiento();
                item.setFecha(fechaHora(m.get("fecha")));
                item.setSesionId(entero(m.get("sesionId"), 0));
                item.setSesionEstado(texto(m.get("sesionEstado")));
                item.setSucursal(texto(m.get("sucursal")));
                item.setUsuario(texto(m.get("usuario")));
                item.setTipo(texto(m.get("tipo")));
                item.setRubro(texto(m.get("rubro")));
                item.setDescripcion(texto(m.get("descripcion")));
                item.setReferenciaTipo(textoOpcional(m.get("referenciaTipo")));
                item.setReferenciaId(enteroOpcional(m.get("referenciaId")));
                item.setIngreso(decimal(m.get("ingreso")));
                item.setEgreso(decimal(m.get("egreso")));
                item.setSaldo(decimal(m.get("saldo")));
                movimientos.add(item);
            }
            reporte.setMovimientos(movimientos);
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

    private static String textoOpcional(Object o) {
        return o != null ? String.valueOf(o) : null;
    }

    private static int entero(Object o, int defecto) {
        if (o instanceof Number n) return n.intValue();
        try {
            return o != null ? Integer.parseInt(String.valueOf(o)) : defecto;
        } catch (NumberFormatException e) {
            return defecto;
        }
    }

    private static Integer enteroOpcional(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.valueOf(String.valueOf(o));
        } catch (NumberFormatException e) {
            return null;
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

    private static LocalDate fecha(Object o, LocalDate defecto) {
        if (o == null) return defecto;
        try {
            String valor = String.valueOf(o);
            return valor.isBlank() ? defecto : LocalDate.parse(valor);
        } catch (Exception e) {
            return defecto;
        }
    }

    private static LocalDateTime fechaHora(Object o) {
        if (o == null) return null;
        try {
            String valor = String.valueOf(o);
            if (valor.isBlank()) return null;
            try {
                return LocalDateTime.parse(valor);
            } catch (Exception e) {
                return LocalDate.parse(valor).atStartOfDay();
            }
        } catch (Exception e) {
            return null;
        }
    }
}
