package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.EstadoCuentaReporteDAO;
import com.vendex.model.EstadoCuenta;
import com.vendex.model.EstadoCuentaMovimiento;
import com.vendex.model.TerceroEstadoCuenta;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API del estado de cuenta (cliente / proveedor) para clientes en modo REST. */
public class ReporteEstadoCuentaApiController {

    private final EstadoCuentaReporteDAO dao;

    public ReporteEstadoCuentaApiController() {
        this(AppContext.getInstance());
    }

    public ReporteEstadoCuentaApiController(AppContext ctx) {
        this.dao = ctx.estadoCuentaReporteDAO;
    }

    public void terceros(Context ctx) {
        String tipo = tipo(ctx.queryParam("tipo"));
        List<Map<String, Object>> items = new ArrayList<>();
        for (TerceroEstadoCuenta t : dao.terceros(tipo)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("nombre", t.getNombre());
            m.put("identificacion", t.getIdentificacion());
            items.add(m);
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("items", items);
        ctx.json(resp);
    }

    public void cargar(Context ctx) {
        String tipo = tipo(ctx.queryParam("tipo"));
        int terceroId = entero(ctx.queryParam("terceroId"), 0);
        LocalDate desde = fecha(ctx.queryParam("desde"));
        LocalDate hasta = fecha(ctx.queryParam("hasta"));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        String filtro = ctx.queryParam("q");

        EstadoCuenta estado = dao.cargar(tipo, terceroId, desde, hasta, sucursalId, filtro);

        List<Map<String, Object>> movimientos = new ArrayList<>();
        for (EstadoCuentaMovimiento mov : estado.getMovimientos()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fecha", mov.getFecha() != null ? mov.getFecha().toString() : null);
            m.put("tipo", mov.getTipo());
            m.put("documento", mov.getDocumento());
            m.put("descripcion", mov.getDescripcion());
            m.put("cargo", decimal(mov.getCargo()));
            m.put("abono", decimal(mov.getAbono()));
            m.put("saldo", decimal(mov.getSaldo()));
            movimientos.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("tipo", estado.getTipo());
        resp.put("terceroId", estado.getTerceroId());
        resp.put("tercero", estado.getTercero());
        resp.put("identificacion", estado.getIdentificacion());
        resp.put("saldoInicial", decimal(estado.getSaldoInicial()));
        resp.put("totalCargos", decimal(estado.getTotalCargos()));
        resp.put("totalAbonos", decimal(estado.getTotalAbonos()));
        resp.put("saldoFinal", decimal(estado.getSaldoFinal()));
        resp.put("movimientos", movimientos);
        ctx.json(resp);
    }

    private static String tipo(String valor) {
        return valor != null && "PAGAR".equalsIgnoreCase(valor.trim()) ? "PAGAR" : "COBRAR";
    }

    private static String decimal(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
    }

    private static int entero(String valor, int defecto) {
        try {
            return valor != null ? Math.max(0, Integer.parseInt(valor.trim())) : defecto;
        } catch (NumberFormatException e) {
            return defecto;
        }
    }

    private static Integer enteroOpcional(String valor) {
        try {
            return valor != null && !valor.isBlank() ? Integer.valueOf(valor.trim()) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate fecha(String valor) {
        if (valor == null || valor.isBlank()) return null;
        try {
            return LocalDate.parse(valor.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
