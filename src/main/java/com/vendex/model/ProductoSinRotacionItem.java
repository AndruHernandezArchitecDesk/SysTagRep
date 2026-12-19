package com.vendex.model;

import java.math.BigDecimal;

/**
 * Fila de productos sin rotación: un producto activo con stock disponible que
 * no registró ventas netas en la ventana de días seleccionada, con el costo
 * inmovilizado en sus lotes.
 */
public class ProductoSinRotacionItem {

    private String codigo = "";
    private String descripcion = "";
    private String proveedor = "";
    private String sucursal = "";
    private int lotes;
    private int stock;
    private BigDecimal costoUnitario = BigDecimal.ZERO;
    private BigDecimal costoInmovilizado = BigDecimal.ZERO;

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo != null ? codigo : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public String getProveedor() { return proveedor; }
    public void setProveedor(String proveedor) {
        this.proveedor = proveedor != null ? proveedor : "";
    }

    public String getSucursal() { return sucursal; }
    public void setSucursal(String sucursal) { this.sucursal = sucursal != null ? sucursal : ""; }

    public int getLotes() { return lotes; }
    public void setLotes(int lotes) { this.lotes = Math.max(0, lotes); }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public void setCostoUnitario(BigDecimal costoUnitario) {
        this.costoUnitario = costoUnitario != null ? costoUnitario : BigDecimal.ZERO;
    }

    public BigDecimal getCostoInmovilizado() { return costoInmovilizado; }
    public void setCostoInmovilizado(BigDecimal costoInmovilizado) {
        this.costoInmovilizado = costoInmovilizado != null ? costoInmovilizado : BigDecimal.ZERO;
    }
}
