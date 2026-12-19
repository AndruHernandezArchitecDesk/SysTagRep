package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado de productos sin rotación: existencias con stock positivo que no
 * tuvieron ventas netas en los últimos N días y el valor total inmovilizado.
 */
public class ProductoSinRotacion {

    private int dias = 90;
    private int productos;
    private int unidades;
    private BigDecimal costoInmovilizado = BigDecimal.ZERO;
    private List<ProductoSinRotacionItem> items = new ArrayList<>();

    public int getDias() { return dias; }
    public void setDias(int dias) { this.dias = Math.max(1, dias); }

    public int getProductos() { return productos; }
    public void setProductos(int productos) { this.productos = Math.max(0, productos); }

    public int getUnidades() { return unidades; }
    public void setUnidades(int unidades) { this.unidades = Math.max(0, unidades); }

    public BigDecimal getCostoInmovilizado() { return costoInmovilizado; }
    public void setCostoInmovilizado(BigDecimal costoInmovilizado) {
        this.costoInmovilizado = costoInmovilizado != null ? costoInmovilizado : BigDecimal.ZERO;
    }

    public List<ProductoSinRotacionItem> getItems() { return items; }
    public void setItems(List<ProductoSinRotacionItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
