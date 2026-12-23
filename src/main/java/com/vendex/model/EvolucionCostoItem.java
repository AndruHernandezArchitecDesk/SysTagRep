package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Fila de evolución de costos. En modo resumen representa un producto con su
 * costo actual y la compra anterior de referencia; en modo historial representa
 * una línea de compra y su variación contra la compra inmediatamente anterior.
 */
public class EvolucionCostoItem {

    private int posicion;
    private String codigo = "";
    private String descripcion = "";
    private LocalDate fecha;
    private String proveedor = "";
    private String factura = "";
    private int cantidad;
    private int compras;
    private BigDecimal costoUnitario = BigDecimal.ZERO;
    private BigDecimal costoActual = BigDecimal.ZERO;
    private BigDecimal costoAnterior;
    private BigDecimal variacion;
    private BigDecimal variacionPct;

    public int getPosicion() { return posicion; }
    public void setPosicion(int posicion) { this.posicion = Math.max(0, posicion); }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo != null ? codigo : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public String getProveedor() { return proveedor; }
    public void setProveedor(String proveedor) { this.proveedor = proveedor != null ? proveedor : ""; }

    public String getFactura() { return factura; }
    public void setFactura(String factura) { this.factura = factura != null ? factura : ""; }

    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = Math.max(0, cantidad); }

    public int getCompras() { return compras; }
    public void setCompras(int compras) { this.compras = Math.max(0, compras); }

    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public void setCostoUnitario(BigDecimal costoUnitario) {
        this.costoUnitario = costoUnitario != null ? costoUnitario : BigDecimal.ZERO;
    }

    public BigDecimal getCostoActual() { return costoActual; }
    public void setCostoActual(BigDecimal costoActual) {
        this.costoActual = costoActual != null ? costoActual : BigDecimal.ZERO;
    }

    public BigDecimal getCostoAnterior() { return costoAnterior; }
    public void setCostoAnterior(BigDecimal costoAnterior) { this.costoAnterior = costoAnterior; }

    public BigDecimal getVariacion() { return variacion; }
    public void setVariacion(BigDecimal variacion) { this.variacion = variacion; }

    public BigDecimal getVariacionPct() { return variacionPct; }
    public void setVariacionPct(BigDecimal variacionPct) { this.variacionPct = variacionPct; }
}
