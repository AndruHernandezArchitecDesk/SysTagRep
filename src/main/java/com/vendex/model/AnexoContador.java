package com.vendex.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Datos completos del Excel para el contador: Ventas, Compras, Retenciones y Anulados. */
public class AnexoContador {

    private List<VentaAnexoFila> ventas = new ArrayList<>();
    private List<CompraAnexoFila> compras = new ArrayList<>();
    private List<RetencionReporteFila> retenciones = new ArrayList<>();
    private List<SeguimientoSriItem> anulados = new ArrayList<>();

    public List<VentaAnexoFila> getVentas() { return ventas; }
    public void setVentas(List<VentaAnexoFila> ventas) {
        this.ventas = ventas != null ? ventas : new ArrayList<>();
    }

    public List<CompraAnexoFila> getCompras() { return compras; }
    public void setCompras(List<CompraAnexoFila> compras) {
        this.compras = compras != null ? compras : new ArrayList<>();
    }

    public List<RetencionReporteFila> getRetenciones() { return retenciones; }
    public void setRetenciones(List<RetencionReporteFila> retenciones) {
        this.retenciones = retenciones != null ? retenciones : new ArrayList<>();
    }

    public List<SeguimientoSriItem> getAnulados() { return anulados; }
    public void setAnulados(List<SeguimientoSriItem> anulados) {
        this.anulados = anulados != null ? anulados : new ArrayList<>();
    }

    /** Resumen de las cuatro hojas para la tabla de vista previa del reporte. */
    public List<AnexoResumenFila> resumenFilas() {
        BigDecimal ventasTotal = BigDecimal.ZERO;
        BigDecimal ventasIva = BigDecimal.ZERO;
        for (VentaAnexoFila v : ventas) {
            ventasTotal = ventasTotal.add(cero(v.getTotal()));
            ventasIva = ventasIva.add(cero(v.getIva()));
        }
        String detalleVentas = "Facturas emitidas (sin anuladas) · IVA " + money(ventasIva);

        BigDecimal comprasTotal = BigDecimal.ZERO;
        BigDecimal comprasBase = BigDecimal.ZERO;
        BigDecimal comprasIva = BigDecimal.ZERO;
        int lineasCompra = 0;
        for (CompraAnexoFila c : compras) {
            comprasTotal = comprasTotal.add(cero(c.getTotal()));
            comprasBase = comprasBase.add(cero(c.getBaseImponible()));
            comprasIva = comprasIva.add(cero(c.getIva()));
            lineasCompra += c.getLineas();
        }
        String detalleCompras = "Facturas de compra agrupadas · " + lineasCompra + " líneas · Base "
                + money(comprasBase) + " · IVA " + money(comprasIva);

        BigDecimal retenidoTotal = BigDecimal.ZERO;
        BigDecimal retenidoRenta = BigDecimal.ZERO;
        BigDecimal retenidoIva = BigDecimal.ZERO;
        for (RetencionReporteFila r : retenciones) {
            BigDecimal valor = cero(r.getValorRetenido());
            retenidoTotal = retenidoTotal.add(valor);
            if ("2".equals(r.getTipo())) retenidoIva = retenidoIva.add(valor);
            else retenidoRenta = retenidoRenta.add(valor);
        }
        String detalleRetenciones = "Retenciones emitidas · Renta " + money(retenidoRenta)
                + " · IVA " + money(retenidoIva);

        BigDecimal anuladosTotal = BigDecimal.ZERO;
        for (SeguimientoSriItem a : anulados) {
            anuladosTotal = anuladosTotal.add(cero(a.getTotal()));
        }
        String detalleAnulados = "Comprobantes anulados (facturas, NC, ND, guías y retenciones)";

        return List.of(
                new AnexoResumenFila("Ventas", ventas.size(), ventasTotal, detalleVentas),
                new AnexoResumenFila("Compras", compras.size(), comprasTotal, detalleCompras),
                new AnexoResumenFila("Retenciones", retenciones.size(), retenidoTotal, detalleRetenciones),
                new AnexoResumenFila("Anulados", anulados.size(), anuladosTotal, detalleAnulados));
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
