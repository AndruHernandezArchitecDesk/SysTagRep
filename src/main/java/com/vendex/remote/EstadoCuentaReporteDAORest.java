package com.vendex.remote;

import com.vendex.dao.EstadoCuentaReporteDAO;
import com.vendex.model.EstadoCuenta;
import com.vendex.model.EstadoCuentaMovimiento;
import com.vendex.model.TerceroEstadoCuenta;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST del estado de cuenta por cobrar / por pagar. */
public class EstadoCuentaReporteDAORest implements EstadoCuentaReporteDAO {

    private final RestClient rest;

    public EstadoCuentaReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public List<TerceroEstadoCuenta> terceros(String tipo) {
        List<TerceroEstadoCuenta> lista = new ArrayList<>();
        try {
            String qs = "tipo=" + URLEncoder.encode(tipo != null ? tipo : "COBRAR",
                    StandardCharsets.UTF_8);
            var resp = rest.get("/api/reportes/estado-cuenta/terceros?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return lista;
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                TerceroEstadoCuenta t = new TerceroEstadoCuenta();
                t.setId(entero(m.get("id")));
                t.setNombre(texto(m.get("nombre")));
                t.setIdentificacion(texto(m.get("identificacion")));
                lista.add(t);
            }
        } catch (Exception e) {
            return lista;
        }
        return lista;
    }

    @Override
    public EstadoCuenta cargar(String tipo, int terceroId, LocalDate desde, LocalDate hasta,
                               Integer sucursalId, String filtro) {
        StringBuilder qs = new StringBuilder()
                .append("tipo=").append(URLEncoder.encode(tipo != null ? tipo : "COBRAR",
                        StandardCharsets.UTF_8))
                .append("&terceroId=").append(terceroId);
        if (desde != null) qs.append("&desde=").append(desde);
        if (hasta != null) qs.append("&hasta=").append(hasta);
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
        if (filtro != null && !filtro.trim().isEmpty()) {
            qs.append("&q=").append(URLEncoder.encode(filtro.trim(), StandardCharsets.UTF_8));
        }

        EstadoCuenta estado = new EstadoCuenta();
        estado.setTipo(tipo);
        estado.setTerceroId(terceroId);
        try {
            var resp = rest.get("/api/reportes/estado-cuenta?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return estado;
            estado.setTipo(texto(mapa.get("tipo")));
            estado.setTerceroId(entero(mapa.get("terceroId")));
            estado.setTercero(texto(mapa.get("tercero")));
            estado.setIdentificacion(texto(mapa.get("identificacion")));
            estado.setSaldoInicial(decimal(mapa.get("saldoInicial")));
            estado.setTotalCargos(decimal(mapa.get("totalCargos")));
            estado.setTotalAbonos(decimal(mapa.get("totalAbonos")));
            estado.setSaldoFinal(decimal(mapa.get("saldoFinal")));
            List<EstadoCuentaMovimiento> movimientos = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("movimientos"))) {
                EstadoCuentaMovimiento mov = new EstadoCuentaMovimiento();
                mov.setFecha(fecha(m.get("fecha")));
                mov.setTipo(texto(m.get("tipo")));
                mov.setDocumento(texto(m.get("documento")));
                mov.setDescripcion(texto(m.get("descripcion")));
                mov.setCargo(decimal(m.get("cargo")));
                mov.setAbono(decimal(m.get("abono")));
                mov.setSaldo(decimal(m.get("saldo")));
                movimientos.add(mov);
            }
            estado.setMovimientos(movimientos);
        } catch (Exception e) {
            return estado;
        }
        return estado;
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
