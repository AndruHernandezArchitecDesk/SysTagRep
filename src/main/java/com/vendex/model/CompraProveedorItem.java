package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Fila de compras agrupadas por proveedor en el período. */
public class CompraProveedorItem {

    private int posicion;
    private int proveedorId;
    private String proveedor = "";
    private String identificacion = "";
    private int facturas;
    private BigDecimal monto = BigDecimal.ZERO;
    private BigDecimal creditoPendiente = BigDecimal.ZERO;
    private LocalDate ultimaCompra;

    public int getPosicion() { return posicion; }
    public void setPosicion(int posicion) { this.posicion = Math.max(0, posicion); }

    public int getProveedorId() { return proveedorId; }
    public void setProveedorId(int proveedorId) { this.proveedorId = Math.max(0, proveedorId); }

    public String getProveedor() { return proveedor; }
    public void setProveedor(String proveedor) { this.proveedor = proveedor != null ? proveedor : ""; }

    public String getIdentificacion() { return identificacion; }
    public void setIdentificacion(String identificacion) {
        this.identificacion = identificacion != null ? identificacion : "";
    }

    public int getFacturas() { return facturas; }
    public void setFacturas(int facturas) { this.facturas = Math.max(0, facturas); }

    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto != null ? monto : BigDecimal.ZERO; }

    public BigDecimal getCreditoPendiente() { return creditoPendiente; }
    public void setCreditoPendiente(BigDecimal creditoPendiente) {
        this.creditoPendiente = creditoPendiente != null ? creditoPendiente : BigDecimal.ZERO;
    }

    public LocalDate getUltimaCompra() { return ultimaCompra; }
    public void setUltimaCompra(LocalDate ultimaCompra) { this.ultimaCompra = ultimaCompra; }
}
