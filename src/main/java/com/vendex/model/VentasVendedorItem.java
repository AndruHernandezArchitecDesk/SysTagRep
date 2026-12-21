package com.vendex.model;

import java.math.BigDecimal;

/**
 * Fila de ventas por vendedor: posición, facturas, venta neta del período y
 * ticket promedio. El usuario {@code 0} representa ventas sin vendedor
 * asignado (registros históricos sin {@code usuario_id}).
 */
public class VentasVendedorItem {

    private int posicion;
    private int usuarioId;
    private String vendedor = "";
    private int facturas;
    private BigDecimal venta = BigDecimal.ZERO;
    private BigDecimal ticketPromedio = BigDecimal.ZERO;

    public int getPosicion() { return posicion; }
    public void setPosicion(int posicion) { this.posicion = Math.max(0, posicion); }

    public int getUsuarioId() { return usuarioId; }
    public void setUsuarioId(int usuarioId) { this.usuarioId = Math.max(0, usuarioId); }

    public String getVendedor() { return vendedor; }
    public void setVendedor(String vendedor) {
        this.vendedor = vendedor != null ? vendedor : "";
    }

    public int getFacturas() { return facturas; }
    public void setFacturas(int facturas) { this.facturas = Math.max(0, facturas); }

    public BigDecimal getVenta() { return venta; }
    public void setVenta(BigDecimal venta) {
        this.venta = venta != null ? venta : BigDecimal.ZERO;
    }

    public BigDecimal getTicketPromedio() { return ticketPromedio; }
    public void setTicketPromedio(BigDecimal ticketPromedio) {
        this.ticketPromedio = ticketPromedio != null ? ticketPromedio : BigDecimal.ZERO;
    }
}
