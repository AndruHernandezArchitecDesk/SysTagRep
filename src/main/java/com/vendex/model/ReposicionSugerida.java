package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado de la reposición sugerida: productos bajo el mínimo en la sucursal
 * filtrada, con la cantidad sugerida a partir de las ventas de los últimos
 * días y el costo estimado de la compra.
 */
public class ReposicionSugerida {

    private int minimo = 5;
    private int dias = 30;
    private String agrupacion = "PROVEEDOR";
    private int productos;
    private int productosStockNegativo;
    private int proveedores;
    private int unidadesSugeridas;
    private BigDecimal costoEstimado = BigDecimal.ZERO;
    private List<ReposicionSugeridaItem> items = new ArrayList<>();

    public int getMinimo() { return minimo; }
    public void setMinimo(int minimo) { this.minimo = Math.max(1, minimo); }

    public int getDias() { return dias; }
    public void setDias(int dias) { this.dias = Math.max(1, dias); }

    public String getAgrupacion() { return agrupacion; }
    public void setAgrupacion(String agrupacion) {
        this.agrupacion = agrupacion != null ? agrupacion.toUpperCase() : "PROVEEDOR";
    }

    public int getProductos() { return productos; }
    public void setProductos(int productos) { this.productos = Math.max(0, productos); }

    public int getProductosStockNegativo() { return productosStockNegativo; }
    public void setProductosStockNegativo(int productosStockNegativo) {
        this.productosStockNegativo = Math.max(0, productosStockNegativo);
    }

    public int getProveedores() { return proveedores; }
    public void setProveedores(int proveedores) { this.proveedores = Math.max(0, proveedores); }

    public int getUnidadesSugeridas() { return unidadesSugeridas; }
    public void setUnidadesSugeridas(int unidadesSugeridas) {
        this.unidadesSugeridas = Math.max(0, unidadesSugeridas);
    }

    public BigDecimal getCostoEstimado() { return costoEstimado; }
    public void setCostoEstimado(BigDecimal costoEstimado) {
        this.costoEstimado = costoEstimado != null ? costoEstimado : BigDecimal.ZERO;
    }

    public List<ReposicionSugeridaItem> getItems() { return items; }
    public void setItems(List<ReposicionSugeridaItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
