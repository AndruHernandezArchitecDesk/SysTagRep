package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Fila del reporte de utilidad y margen: sirve para la vista por producto
 * (código/descripción) y por factura (comprobante/fecha/cliente).
 */
public class UtilidadMargenItem {

    private int posicion;
    private int facturaId;
    private String codigo = "";
    private String descripcion = "";
    private LocalDate fecha;
    private int unidades;
    private BigDecimal venta = BigDecimal.ZERO;
    private BigDecimal costo = BigDecimal.ZERO;
    private BigDecimal utilidad = BigDecimal.ZERO;
    private BigDecimal margenPct = BigDecimal.ZERO;

    public int getPosicion() { return posicion; }
    public void setPosicion(int posicion) { this.posicion = Math.max(0, posicion); }

    public int getFacturaId() { return facturaId; }
    public void setFacturaId(int facturaId) { this.facturaId = Math.max(0, facturaId); }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo != null ? codigo : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public int getUnidades() { return unidades; }
    public void setUnidades(int unidades) { this.unidades = unidades; }

    public BigDecimal getVenta() { return venta; }
    public void setVenta(BigDecimal venta) { this.venta = venta != null ? venta : BigDecimal.ZERO; }

    public BigDecimal getCosto() { return costo; }
    public void setCosto(BigDecimal costo) { this.costo = costo != null ? costo : BigDecimal.ZERO; }

    public BigDecimal getUtilidad() { return utilidad; }
    public void setUtilidad(BigDecimal utilidad) {
        this.utilidad = utilidad != null ? utilidad : BigDecimal.ZERO;
    }

    public BigDecimal getMargenPct() { return margenPct; }
    public void setMargenPct(BigDecimal margenPct) {
        this.margenPct = margenPct != null ? margenPct : BigDecimal.ZERO;
    }
}
