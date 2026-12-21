package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado del reporte de ventas por vendedor: ranking del período y metas
 * diarias/semanales activas con la misma evaluación que las alertas.
 */
public class VentasVendedorReporte {

    private int vendedores;
    private int totalFacturas;
    private BigDecimal totalVenta = BigDecimal.ZERO;
    private BigDecimal ticketPromedio = BigDecimal.ZERO;
    private LocalDate fechaReferenciaMetas;
    private int metasCumplidas;
    private int metasNoCumplidas;
    private List<VentasVendedorItem> items = new ArrayList<>();
    private List<MetaVentaItem> metas = new ArrayList<>();

    public int getVendedores() { return vendedores; }
    public void setVendedores(int vendedores) { this.vendedores = Math.max(0, vendedores); }

    public int getTotalFacturas() { return totalFacturas; }
    public void setTotalFacturas(int totalFacturas) {
        this.totalFacturas = Math.max(0, totalFacturas);
    }

    public BigDecimal getTotalVenta() { return totalVenta; }
    public void setTotalVenta(BigDecimal totalVenta) {
        this.totalVenta = totalVenta != null ? totalVenta : BigDecimal.ZERO;
    }

    public BigDecimal getTicketPromedio() { return ticketPromedio; }
    public void setTicketPromedio(BigDecimal ticketPromedio) {
        this.ticketPromedio = ticketPromedio != null ? ticketPromedio : BigDecimal.ZERO;
    }

    public LocalDate getFechaReferenciaMetas() { return fechaReferenciaMetas; }
    public void setFechaReferenciaMetas(LocalDate fechaReferenciaMetas) {
        this.fechaReferenciaMetas = fechaReferenciaMetas;
    }

    public int getMetasCumplidas() { return metasCumplidas; }
    public void setMetasCumplidas(int metasCumplidas) {
        this.metasCumplidas = Math.max(0, metasCumplidas);
    }

    public int getMetasNoCumplidas() { return metasNoCumplidas; }
    public void setMetasNoCumplidas(int metasNoCumplidas) {
        this.metasNoCumplidas = Math.max(0, metasNoCumplidas);
    }

    public List<VentasVendedorItem> getItems() { return items; }
    public void setItems(List<VentasVendedorItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public List<MetaVentaItem> getMetas() { return metas; }
    public void setMetas(List<MetaVentaItem> metas) {
        this.metas = metas != null ? metas : new ArrayList<>();
    }
}
