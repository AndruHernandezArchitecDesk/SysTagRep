package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Resultado del reporte de compras por proveedor y su resumen del período. */
public class ComprasProveedorReporte {

    private int proveedores;
    private int totalFacturas;
    private BigDecimal totalMonto = BigDecimal.ZERO;
    private BigDecimal totalCreditoPendiente = BigDecimal.ZERO;
    private List<CompraProveedorItem> items = new ArrayList<>();

    public int getProveedores() { return proveedores; }
    public void setProveedores(int proveedores) { this.proveedores = Math.max(0, proveedores); }

    public int getTotalFacturas() { return totalFacturas; }
    public void setTotalFacturas(int totalFacturas) { this.totalFacturas = Math.max(0, totalFacturas); }

    public BigDecimal getTotalMonto() { return totalMonto; }
    public void setTotalMonto(BigDecimal totalMonto) {
        this.totalMonto = totalMonto != null ? totalMonto : BigDecimal.ZERO;
    }

    public BigDecimal getTotalCreditoPendiente() { return totalCreditoPendiente; }
    public void setTotalCreditoPendiente(BigDecimal totalCreditoPendiente) {
        this.totalCreditoPendiente = totalCreditoPendiente != null
                ? totalCreditoPendiente : BigDecimal.ZERO;
    }

    public List<CompraProveedorItem> getItems() { return items; }
    public void setItems(List<CompraProveedorItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
