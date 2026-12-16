package com.vendex.controller.api;

import com.vendex.config.AppContext;
import com.vendex.dao.AnexoContadorReporteDAO;
import com.vendex.model.AnexoContador;
import com.vendex.model.CompraAnexoFila;
import com.vendex.model.RetencionReporteFila;
import com.vendex.model.SeguimientoSriItem;
import com.vendex.model.VentaAnexoFila;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API del Excel para el contador / ATS. */
public class ReporteAnexoContadorApiController {

    private final AnexoContadorReporteDAO dao;

    public ReporteAnexoContadorApiController() {
        this(AppContext.getInstance());
    }

    public ReporteAnexoContadorApiController(AppContext ctx) {
        this.dao = ctx.anexoContadorReporteDAO;
    }

    public void listar(Context ctx) {
        LocalDate desde = fecha(ctx.queryParam("desde"));
        LocalDate hasta = fecha(ctx.queryParam("hasta"));
        Integer sucursalId = enteroOpcional(ctx.queryParam("sucursalId"));
        String filtro = ctx.queryParam("q");

        AnexoContador anexo = dao.cargar(desde, hasta, sucursalId, filtro);

        List<Map<String, Object>> ventas = new ArrayList<>();
        for (VentaAnexoFila v : anexo.getVentas()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fecha", v.getFecha() != null ? v.getFecha().toString() : null);
            m.put("comprobante", v.getComprobante());
            m.put("cliente", v.getCliente());
            m.put("identificacion", v.getIdentificacion());
            m.put("subtotal", decimal(v.getSubtotal()));
            m.put("descuento", decimal(v.getDescuento()));
            m.put("baseImponible", decimal(v.getBaseImponible()));
            m.put("iva", decimal(v.getIva()));
            m.put("total", decimal(v.getTotal()));
            m.put("formaPago", v.getFormaPago());
            m.put("estadoSri", v.getEstadoSri());
            m.put("claveAcceso", v.getClaveAcceso());
            m.put("sucursal", v.getSucursal());
            ventas.add(m);
        }

        List<Map<String, Object>> compras = new ArrayList<>();
        for (CompraAnexoFila c : anexo.getCompras()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fecha", c.getFecha() != null ? c.getFecha().toString() : null);
            m.put("numeroFactura", c.getNumeroFactura());
            m.put("proveedor", c.getProveedor());
            m.put("identificacion", c.getIdentificacion());
            m.put("baseImponible", decimal(c.getBaseImponible()));
            m.put("iva", decimal(c.getIva()));
            m.put("total", decimal(c.getTotal()));
            m.put("lineas", c.getLineas());
            m.put("sucursal", c.getSucursal());
            compras.add(m);
        }

        List<Map<String, Object>> retenciones = new ArrayList<>();
        for (RetencionReporteFila r : anexo.getRetenciones()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fechaEmision", r.getFechaEmision() != null ? r.getFechaEmision().toString() : null);
            m.put("comprobante", r.getComprobante());
            m.put("sujeto", r.getSujeto());
            m.put("identificacion", r.getIdentificacion());
            m.put("numDocSustento", r.getNumDocSustento());
            m.put("fechaDocSustento", r.getFechaDocSustento() != null
                    ? r.getFechaDocSustento().toString() : null);
            m.put("tipo", r.getTipo());
            m.put("codigoRetencion", r.getCodigoRetencion());
            m.put("descripcion", r.getDescripcion());
            m.put("baseImponible", decimal(r.getBaseImponible()));
            m.put("porcentaje", decimal(r.getPorcentaje()));
            m.put("valorRetenido", decimal(r.getValorRetenido()));
            m.put("estadoSri", r.getEstadoSri());
            m.put("sucursal", r.getSucursal());
            retenciones.add(m);
        }

        List<Map<String, Object>> anulados = new ArrayList<>();
        for (SeguimientoSriItem a : anexo.getAnulados()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("tipo", a.getTipo());
            m.put("codigo", a.getCodigo());
            m.put("numComprobante", a.getNumComprobante());
            m.put("fecha", a.getFecha() != null ? a.getFecha().toString() : null);
            m.put("cliente", a.getNombreCliente());
            m.put("total", decimal(a.getTotal()));
            m.put("estadoSri", a.getEstadoSri());
            m.put("claveAcceso", a.getClaveAcceso());
            anulados.add(m);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("ventas", ventas);
        resp.put("compras", compras);
        resp.put("retenciones", retenciones);
        resp.put("anulados", anulados);
        ctx.json(resp);
    }

    private static String decimal(BigDecimal valor) {
        return valor != null ? valor.toPlainString() : "0";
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
            return LocalDate.parse(valor);
        } catch (Exception e) {
            return null;
        }
    }
}
