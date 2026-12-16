package com.vendex.reportes;

import com.vendex.model.AnexoContador;
import com.vendex.model.CompraAnexoFila;
import com.vendex.model.RetencionReporteFila;
import com.vendex.model.SeguimientoSriItem;
import com.vendex.model.VentaAnexoFila;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Genera el Excel para el contador con cuatro hojas: Ventas, Compras,
 * Retenciones y Anulados. Cada hoja usa el encabezado común de empresa,
 * período, sucursal y usuario, y su propia fila de totales.
 */
public final class ExportadorAnexoContador {

    private ExportadorAnexoContador() {
    }

    private static final List<ColumnaReporte<VentaAnexoFila>> COLUMNAS_VENTAS = List.of(
            ColumnaReporte.fechaHora("Fecha", 130, VentaAnexoFila::getFecha),
            ColumnaReporte.texto("Comprobante", 150, VentaAnexoFila::getComprobante),
            ColumnaReporte.texto("Cliente", 190, VentaAnexoFila::getCliente),
            ColumnaReporte.texto("Identificación", 120, VentaAnexoFila::getIdentificacion),
            ColumnaReporte.moneda("Subtotal", 95, VentaAnexoFila::getSubtotal),
            ColumnaReporte.moneda("Descuento", 95, VentaAnexoFila::getDescuento),
            ColumnaReporte.moneda("Base imponible", 110, VentaAnexoFila::getBaseImponible),
            ColumnaReporte.moneda("IVA", 90, VentaAnexoFila::getIva),
            ColumnaReporte.moneda("Total", 95, VentaAnexoFila::getTotal),
            ColumnaReporte.texto("Forma de pago", 100, VentaAnexoFila::getFormaPago),
            ColumnaReporte.texto("Estado SRI", 105, VentaAnexoFila::getEstadoSri),
            ColumnaReporte.texto("Clave de acceso", 260, VentaAnexoFila::getClaveAcceso),
            ColumnaReporte.texto("Sucursal", 130, VentaAnexoFila::getSucursal));

    private static final List<ColumnaReporte<CompraAnexoFila>> COLUMNAS_COMPRAS = List.of(
            ColumnaReporte.fecha("Fecha", 110, CompraAnexoFila::getFecha),
            ColumnaReporte.texto("Número factura", 160, CompraAnexoFila::getNumeroFactura),
            ColumnaReporte.texto("Proveedor", 210, CompraAnexoFila::getProveedor),
            ColumnaReporte.texto("Identificación", 120, CompraAnexoFila::getIdentificacion),
            ColumnaReporte.moneda("Base imponible", 115, CompraAnexoFila::getBaseImponible),
            ColumnaReporte.moneda("IVA", 95, CompraAnexoFila::getIva),
            ColumnaReporte.moneda("Total", 105, CompraAnexoFila::getTotal),
            ColumnaReporte.entero("Líneas", 70, CompraAnexoFila::getLineas),
            ColumnaReporte.texto("Sucursal", 130, CompraAnexoFila::getSucursal));

    private static final List<ColumnaReporte<RetencionReporteFila>> COLUMNAS_RETENCIONES = List.of(
            ColumnaReporte.fechaHora("Fecha emisión", 130, RetencionReporteFila::getFechaEmision),
            ColumnaReporte.texto("Comprobante", 145, RetencionReporteFila::getComprobante),
            ColumnaReporte.texto("Proveedor / Sujeto", 190, RetencionReporteFila::getSujeto),
            ColumnaReporte.texto("Identificación", 120, RetencionReporteFila::getIdentificacion),
            ColumnaReporte.texto("Doc. sustento", 160, RetencionReporteFila::getDocSustentoResumen),
            ColumnaReporte.texto("Tipo", 70, RetencionReporteFila::getTipoLabel),
            ColumnaReporte.texto("Código", 80, RetencionReporteFila::getCodigoRetencion),
            ColumnaReporte.texto("Descripción", 220, RetencionReporteFila::getDescripcion),
            ColumnaReporte.moneda("Base imponible", 110, RetencionReporteFila::getBaseImponible),
            ColumnaReporte.texto("%", 70, RetencionReporteFila::getPorcentajeTexto),
            ColumnaReporte.moneda("Retenido", 100, RetencionReporteFila::getValorRetenido),
            ColumnaReporte.texto("Estado SRI", 105, RetencionReporteFila::getEstadoSri),
            ColumnaReporte.texto("Sucursal", 130, RetencionReporteFila::getSucursal));

    private static final List<ColumnaReporte<SeguimientoSriItem>> COLUMNAS_ANULADOS = List.of(
            ColumnaReporte.fechaHora("Fecha", 130, SeguimientoSriItem::getFecha),
            ColumnaReporte.texto("Tipo", 90, SeguimientoSriItem::getTipoLabel),
            ColumnaReporte.texto("Número", 160, SeguimientoSriItem::getNumComprobante),
            ColumnaReporte.texto("Cliente / Sujeto", 200, SeguimientoSriItem::getNombreCliente),
            ColumnaReporte.moneda("Total", 100, SeguimientoSriItem::getTotal),
            ColumnaReporte.texto("Estado SRI", 105, SeguimientoSriItem::getEstadoSri),
            ColumnaReporte.texto("Clave de acceso", 260, SeguimientoSriItem::getClaveAcceso));

    public static void exportar(File destino, ContextoExportacion ctx, AnexoContador anexo)
            throws IOException {
        if (anexo == null) throw new IllegalArgumentException("Datos del anexo requeridos");

        List<ExportadorExcel.HojaExportacion<?>> hojas = List.of(
                new ExportadorExcel.HojaExportacion<>(
                        "Ventas", "Ventas emitidas (sin anuladas)",
                        COLUMNAS_VENTAS, anexo.getVentas(), resumenVentas(anexo.getVentas())),
                new ExportadorExcel.HojaExportacion<>(
                        "Compras", "Compras registradas",
                        COLUMNAS_COMPRAS, anexo.getCompras(), resumenCompras(anexo.getCompras())),
                new ExportadorExcel.HojaExportacion<>(
                        "Retenciones", "Retenciones emitidas",
                        COLUMNAS_RETENCIONES, anexo.getRetenciones(),
                        resumenRetenciones(anexo.getRetenciones())),
                new ExportadorExcel.HojaExportacion<>(
                        "Anulados", "Comprobantes anulados",
                        COLUMNAS_ANULADOS, anexo.getAnulados(), resumenAnulados(anexo.getAnulados())));
        ExportadorExcel.exportarLibro(destino, ctx, hojas);
    }

    static List<ColumnaReporte<VentaAnexoFila>> columnasVentas() { return COLUMNAS_VENTAS; }
    static List<ColumnaReporte<CompraAnexoFila>> columnasCompras() { return COLUMNAS_COMPRAS; }
    static List<ColumnaReporte<RetencionReporteFila>> columnasRetenciones() { return COLUMNAS_RETENCIONES; }
    static List<ColumnaReporte<SeguimientoSriItem>> columnasAnulados() { return COLUMNAS_ANULADOS; }

    private static String resumenVentas(List<VentaAnexoFila> ventas) {
        if (ventas == null || ventas.isEmpty()) return "Sin ventas en el período.";
        BigDecimal base = BigDecimal.ZERO;
        BigDecimal iva = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (VentaAnexoFila v : ventas) {
            base = base.add(v.getBaseImponible() != null ? v.getBaseImponible() : BigDecimal.ZERO);
            iva = iva.add(cero(v.getIva()));
            total = total.add(cero(v.getTotal()));
        }
        return "Ventas: " + ventas.size() + " facturas · Base imponible " + money(base)
                + " · IVA " + money(iva) + " · Total " + money(total);
    }

    private static String resumenCompras(List<CompraAnexoFila> compras) {
        if (compras == null || compras.isEmpty()) return "Sin compras en el período.";
        BigDecimal base = BigDecimal.ZERO;
        BigDecimal iva = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        int lineas = 0;
        for (CompraAnexoFila c : compras) {
            base = base.add(cero(c.getBaseImponible()));
            iva = iva.add(cero(c.getIva()));
            total = total.add(cero(c.getTotal()));
            lineas += c.getLineas();
        }
        return "Compras: " + compras.size() + " facturas (" + lineas + " líneas) · Base "
                + money(base) + " · IVA " + money(iva) + " · Total " + money(total);
    }

    private static String resumenRetenciones(List<RetencionReporteFila> retenciones) {
        if (retenciones == null || retenciones.isEmpty()) return "Sin retenciones en el período.";
        BigDecimal renta = BigDecimal.ZERO;
        BigDecimal iva = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (RetencionReporteFila r : retenciones) {
            BigDecimal valor = cero(r.getValorRetenido());
            if ("2".equals(r.getTipo())) iva = iva.add(valor);
            else renta = renta.add(valor);
            total = total.add(valor);
        }
        return "Retenciones: " + retenciones.size() + " líneas · Renta " + money(renta)
                + " · IVA " + money(iva) + " · Total retenido " + money(total);
    }

    private static String resumenAnulados(List<SeguimientoSriItem> anulados) {
        if (anulados == null || anulados.isEmpty()) return "Sin comprobantes anulados en el período.";
        BigDecimal total = BigDecimal.ZERO;
        for (SeguimientoSriItem a : anulados) {
            total = total.add(cero(a.getTotal()));
        }
        return "Anulados: " + anulados.size() + " comprobantes · Total " + money(total);
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static String money(BigDecimal valor) {
        BigDecimal numero = valor.setScale(2, RoundingMode.HALF_UP);
        return numero.signum() < 0
                ? "-$" + numero.abs().toPlainString()
                : "$" + numero.toPlainString();
    }
}
