package com.vendex.model;

import java.math.BigDecimal;

/**
 * Fila de ventas por producto, marca o grupo: posición en el ranking,
 * unidades netas vendidas y monto de venta sin IVA del período.
 */
public class VentasProductoItem {

    private int posicion;
    private String codigo = "";
    private String descripcion = "";
    private int unidades;
    private BigDecimal venta = BigDecimal.ZERO;

    public int getPosicion() { return posicion; }
    public void setPosicion(int posicion) { this.posicion = Math.max(0, posicion); }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo != null ? codigo : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public int getUnidades() { return unidades; }
    public void setUnidades(int unidades) { this.unidades = unidades; }

    public BigDecimal getVenta() { return venta; }
    public void setVenta(BigDecimal venta) {
        this.venta = venta != null ? venta : BigDecimal.ZERO;
    }
}
