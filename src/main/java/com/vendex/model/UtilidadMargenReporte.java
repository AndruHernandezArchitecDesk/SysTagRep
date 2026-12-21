package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado del reporte de utilidad y margen: resumen del período, filas por
 * producto o por factura (según el modo) y conteos de ambos niveles.
 */
public class UtilidadMargenReporte {

    private String modo = "PRODUCTO";
    private int productos;
    private int facturas;
    private int totalUnidades;
    private BigDecimal totalVenta = BigDecimal.ZERO;
    private BigDecimal totalCosto = BigDecimal.ZERO;
    private BigDecimal totalUtilidad = BigDecimal.ZERO;
    private BigDecimal margenPct = BigDecimal.ZERO;
    private List<UtilidadMargenItem> items = new ArrayList<>();

    public String getModo() { return modo; }
    public void setModo(String modo) {
        this.modo = "FACTURA".equalsIgnoreCase(modo != null ? modo.trim() : "") ? "FACTURA" : "PRODUCTO";
    }

    public int getProductos() { return productos; }
    public void setProductos(int productos) { this.productos = Math.max(0, productos); }

    public int getFacturas() { return facturas; }
    public void setFacturas(int facturas) { this.facturas = Math.max(0, facturas); }

    public int getTotalUnidades() { return totalUnidades; }
    public void setTotalUnidades(int totalUnidades) {
        this.totalUnidades = Math.max(0, totalUnidades);
    }

    public BigDecimal getTotalVenta() { return totalVenta; }
    public void setTotalVenta(BigDecimal totalVenta) {
        this.totalVenta = totalVenta != null ? totalVenta : BigDecimal.ZERO;
    }

    public BigDecimal getTotalCosto() { return totalCosto; }
    public void setTotalCosto(BigDecimal totalCosto) {
        this.totalCosto = totalCosto != null ? totalCosto : BigDecimal.ZERO;
    }

    public BigDecimal getTotalUtilidad() { return totalUtilidad; }
    public void setTotalUtilidad(BigDecimal totalUtilidad) {
        this.totalUtilidad = totalUtilidad != null ? totalUtilidad : BigDecimal.ZERO;
    }

    public BigDecimal getMargenPct() { return margenPct; }
    public void setMargenPct(BigDecimal margenPct) {
        this.margenPct = margenPct != null ? margenPct : BigDecimal.ZERO;
    }

    public List<UtilidadMargenItem> getItems() { return items; }
    public void setItems(List<UtilidadMargenItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
