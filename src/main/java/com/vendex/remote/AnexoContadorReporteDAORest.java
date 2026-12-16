package com.vendex.remote;

import com.vendex.dao.AnexoContadorReporteDAO;
import com.vendex.model.AnexoContador;
import com.vendex.model.CompraAnexoFila;
import com.vendex.model.RetencionReporteFila;
import com.vendex.model.SeguimientoSriItem;
import com.vendex.model.VentaAnexoFila;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST del Excel para el contador / ATS. */
public class AnexoContadorReporteDAORest implements AnexoContadorReporteDAO {

    private final RestClient rest;

    public AnexoContadorReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public AnexoContador cargar(LocalDate desde, LocalDate hasta, Integer sucursalId, String filtro) {
        StringBuilder qs = new StringBuilder();
        if (desde != null) qs.append("&desde=").append(desde);
        if (hasta != null) qs.append("&hasta=").append(hasta);
        if (sucursalId != null) qs.append("&sucursalId=").append(sucursalId);
        if (filtro != null && !filtro.trim().isEmpty()) {
            qs.append("&q=").append(URLEncoder.encode(filtro.trim(), StandardCharsets.UTF_8));
        }
        String query = qs.length() > 0 ? "?" + qs.substring(1) : "";

        try {
            var resp = rest.get("/api/reportes/anexo-contador" + query, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return new AnexoContador();
            AnexoContador anexo = new AnexoContador();

            List<VentaAnexoFila> ventas = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("ventas"))) {
                VentaAnexoFila f = new VentaAnexoFila();
                f.setFecha(fechaHora(m.get("fecha")));
                f.setComprobante(texto(m.get("comprobante")));
                f.setCliente(texto(m.get("cliente")));
                f.setIdentificacion(texto(m.get("identificacion")));
                f.setSubtotal(decimal(m.get("subtotal")));
                f.setDescuento(decimal(m.get("descuento")));
                f.setIva(decimal(m.get("iva")));
                f.setTotal(decimal(m.get("total")));
                f.setFormaPago(texto(m.get("formaPago")));
                f.setEstadoSri(texto(m.get("estadoSri")));
                f.setClaveAcceso(texto(m.get("claveAcceso")));
                f.setSucursal(texto(m.get("sucursal")));
                ventas.add(f);
            }
            anexo.setVentas(ventas);

            List<CompraAnexoFila> compras = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("compras"))) {
                CompraAnexoFila f = new CompraAnexoFila();
                f.setFecha(fecha(m.get("fecha")));
                f.setNumeroFactura(texto(m.get("numeroFactura")));
                f.setProveedor(texto(m.get("proveedor")));
                f.setIdentificacion(texto(m.get("identificacion")));
                f.setBaseImponible(decimal(m.get("baseImponible")));
                f.setIva(decimal(m.get("iva")));
                f.setTotal(decimal(m.get("total")));
                f.setLineas(entero(m.get("lineas")));
                f.setSucursal(texto(m.get("sucursal")));
                compras.add(f);
            }
            anexo.setCompras(compras);

            List<RetencionReporteFila> retenciones = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("retenciones"))) {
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
                retenciones.add(f);
            }
            anexo.setRetenciones(retenciones);

            List<SeguimientoSriItem> anulados = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("anulados"))) {
                SeguimientoSriItem f = new SeguimientoSriItem();
                f.setTipo(texto(m.get("tipo")));
                f.setCodigo(texto(m.get("codigo")));
                f.setNumComprobante(texto(m.get("numComprobante")));
                f.setFecha(fechaHora(m.get("fecha")));
                f.setNombreCliente(texto(m.get("cliente")));
                f.setTotal(decimal(m.get("total")));
                f.setEstadoSri(texto(m.get("estadoSri")));
                f.setClaveAcceso(texto(m.get("claveAcceso")));
                anulados.add(f);
            }
            anexo.setAnulados(anulados);
            return anexo;
        } catch (Exception e) {
            return new AnexoContador();
        }
    }

    private static List<Map<?, ?>> mapas(Object o) {
        List<Map<?, ?>> lista = new ArrayList<>();
        if (o instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Map<?, ?> m) lista.add(m);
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
