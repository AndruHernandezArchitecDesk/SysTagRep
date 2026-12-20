package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Fila de ventas por cliente: posición en el ranking, facturas y monto neto
 * del período, ticket promedio, última compra y días transcurridos desde ella.
 */
public class VentasClienteItem {

    private int posicion;
    private int clienteId;
    private String nombre = "";
    private String identificacion = "";
    private int facturas;
    private BigDecimal venta = BigDecimal.ZERO;
    private BigDecimal ticketPromedio = BigDecimal.ZERO;
    private LocalDate ultimaCompra;
    private int diasSinComprar = -1;

    public int getPosicion() { return posicion; }
    public void setPosicion(int posicion) { this.posicion = Math.max(0, posicion); }

    public int getClienteId() { return clienteId; }
    public void setClienteId(int clienteId) { this.clienteId = clienteId; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre != null ? nombre : ""; }

    public String getIdentificacion() { return identificacion; }
    public void setIdentificacion(String identificacion) {
        this.identificacion = identificacion != null ? identificacion : "";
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

    public LocalDate getUltimaCompra() { return ultimaCompra; }
    public void setUltimaCompra(LocalDate ultimaCompra) { this.ultimaCompra = ultimaCompra; }

    /** Días entre la última compra y el fin del período; {@code -1} si nunca compró. */
    public int getDiasSinComprar() { return diasSinComprar; }
    public void setDiasSinComprar(int diasSinComprar) {
        this.diasSinComprar = diasSinComprar < 0 ? -1 : diasSinComprar;
    }
}
