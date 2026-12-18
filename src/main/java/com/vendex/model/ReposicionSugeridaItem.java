package com.vendex.model;

import java.math.BigDecimal;

/**
 * Fila de la reposición sugerida: un producto activo cuyo stock está por
 * debajo del mínimo configurado, con las ventas recientes que determinan la
 * cantidad sugerida de compra.
 */
public class ReposicionSugeridaItem {

    private String prioridad = "Normal";
    private String codigo = "";
    private String descripcion = "";
    private String proveedor = "";
    private String sucursal = "";
    private int stock;
    private int minimo;
    private int ventasDias;
    private BigDecimal promedioDiario = BigDecimal.ZERO;
    private int sugerido;
    private BigDecimal costoUnitario = BigDecimal.ZERO;
    private BigDecimal costoEstimado = BigDecimal.ZERO;

    public String getPrioridad() { return prioridad; }
    public void setPrioridad(String prioridad) {
        this.prioridad = prioridad != null ? prioridad : "";
    }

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
    public void setSucursal(String sucursal) {
        this.sucursal = sucursal != null ? sucursal : "";
    }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public int getMinimo() { return minimo; }
    public void setMinimo(int minimo) { this.minimo = Math.max(0, minimo); }

    public int getVentasDias() { return ventasDias; }
    public void setVentasDias(int ventasDias) { this.ventasDias = Math.max(0, ventasDias); }

    public BigDecimal getPromedioDiario() { return promedioDiario; }
    public void setPromedioDiario(BigDecimal promedioDiario) {
        this.promedioDiario = promedioDiario != null ? promedioDiario : BigDecimal.ZERO;
    }

    public int getSugerido() { return sugerido; }
    public void setSugerido(int sugerido) { this.sugerido = Math.max(0, sugerido); }

    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public void setCostoUnitario(BigDecimal costoUnitario) {
        this.costoUnitario = costoUnitario != null ? costoUnitario : BigDecimal.ZERO;
    }

    public BigDecimal getCostoEstimado() { return costoEstimado; }
    public void setCostoEstimado(BigDecimal costoEstimado) {
        this.costoEstimado = costoEstimado != null ? costoEstimado : BigDecimal.ZERO;
    }
}
