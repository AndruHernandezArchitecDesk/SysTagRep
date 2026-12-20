package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado del reporte de ventas por cliente: ranking ordenado de clientes,
 * totales netos del período y cuántos dejaron de comprar en el rango.
 */
public class VentasClienteReporte {

    private String orden = "MEJORES";
    private int clientes;
    private int clientesConCompras;
    private int clientesSinCompras;
    private int totalFacturas;
    private BigDecimal totalVenta = BigDecimal.ZERO;
    private BigDecimal ticketPromedio = BigDecimal.ZERO;
    private List<VentasClienteItem> items = new ArrayList<>();

    public String getOrden() { return orden; }
    public void setOrden(String orden) {
        this.orden = orden != null ? orden : "MEJORES";
    }

    public int getClientes() { return clientes; }
    public void setClientes(int clientes) { this.clientes = Math.max(0, clientes); }

    public int getClientesConCompras() { return clientesConCompras; }
    public void setClientesConCompras(int clientesConCompras) {
        this.clientesConCompras = Math.max(0, clientesConCompras);
    }

    public int getClientesSinCompras() { return clientesSinCompras; }
    public void setClientesSinCompras(int clientesSinCompras) {
        this.clientesSinCompras = Math.max(0, clientesSinCompras);
    }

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

    public List<VentasClienteItem> getItems() { return items; }
    public void setItems(List<VentasClienteItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
