package com.vendex.remote;

import com.vendex.dao.KardexReporteDAO;
import com.vendex.model.Kardex;
import com.vendex.model.KardexMovimiento;
import com.vendex.model.KardexProducto;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST del Kardex por producto y sucursal. */
public class KardexReporteDAORest implements KardexReporteDAO {

    private final RestClient rest;

    public KardexReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public List<KardexProducto> productos() {
        List<KardexProducto> lista = new ArrayList<>();
        try {
            var resp = rest.get("/api/reportes/kardex/productos", Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return lista;
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                KardexProducto producto = new KardexProducto();
                producto.setCodigo(texto(m.get("codigo")));
                producto.setDescripcion(texto(m.get("descripcion")));
                lista.add(producto);
            }
        } catch (Exception e) {
            return lista;
        }
        return lista;
    }

    @Override
    public Kardex cargar(String codigo, Integer sucursalId, LocalDate desde, LocalDate hasta) {
        String cod = codigo != null ? codigo : "";
        Kardex kardex = new Kardex();
        kardex.setCodigo(cod);
        kardex.setSucursalId(sucursalId != null ? sucursalId : 0);
        try {
            StringBuilder qs = new StringBuilder("codigo=")
                    .append(URLEncoder.encode(cod, StandardCharsets.UTF_8));
            if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
            if (desde != null) qs.append("&desde=").append(desde);
            if (hasta != null) qs.append("&hasta=").append(hasta);

            var resp = rest.get("/api/reportes/kardex?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return kardex;

            kardex.setCodigo(texto(mapa.get("codigo")));
            kardex.setDescripcion(texto(mapa.get("descripcion")));
            kardex.setSucursalId(entero(mapa.get("sucursalId")));
            kardex.setSucursal(texto(mapa.get("sucursal")));
            kardex.setSaldoInicial(entero(mapa.get("saldoInicial")));
            kardex.setTotalEntradas(entero(mapa.get("totalEntradas")));
            kardex.setTotalSalidas(entero(mapa.get("totalSalidas")));
            kardex.setSaldoFinal(entero(mapa.get("saldoFinal")));
            kardex.setStockActual(entero(mapa.get("stockActual")));

            List<KardexMovimiento> movimientos = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("movimientos"))) {
                KardexMovimiento mov = new KardexMovimiento();
                mov.setFecha(fechaHora(m.get("fecha")));
                mov.setTipo(texto(m.get("tipo")));
                mov.setDocumento(texto(m.get("documento")));
                mov.setDescripcion(texto(m.get("descripcion")));
                mov.setEntrada(entero(m.get("entrada")));
                mov.setSalida(entero(m.get("salida")));
                mov.setSaldo(entero(m.get("saldo")));
                movimientos.add(mov);
            }
            kardex.setMovimientos(movimientos);
        } catch (Exception e) {
            return kardex;
        }
        return kardex;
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

    private static LocalDateTime fechaHora(Object o) {
        if (o == null) return null;
        String valor = String.valueOf(o);
        if (valor.isBlank()) return null;
        try {
            return LocalDateTime.parse(valor);
        } catch (Exception e) {
            try {
                return LocalDate.parse(valor).atStartOfDay();
            } catch (Exception ignored) {
                return null;
            }
        }
    }
}
