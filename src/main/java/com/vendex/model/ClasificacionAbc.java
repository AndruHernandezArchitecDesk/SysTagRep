package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado de la clasificación ABC: productos ordenados por la métrica del
 * período (venta o utilidad), clasificados A/B/C según los umbrales
 * configurables y con el total general del período.
 */
public class ClasificacionAbc {

    private String metrica = "VENTA";
    private int umbralA = 80;
    private int umbralB = 15;
    private int productos;
    private int claseA;
    private int claseB;
    private int claseC;
    private BigDecimal totalVenta = BigDecimal.ZERO;
    private BigDecimal totalUtilidad = BigDecimal.ZERO;
    private List<ClasificacionAbcItem> items = new ArrayList<>();

    public String getMetrica() { return metrica; }
    public void setMetrica(String metrica) {
        this.metrica = metrica != null ? metrica : "VENTA";
    }

    public int getUmbralA() { return umbralA; }
    public void setUmbralA(int umbralA) { this.umbralA = umbralA; }

    public int getUmbralB() { return umbralB; }
    public void setUmbralB(int umbralB) { this.umbralB = umbralB; }

    public int getProductos() { return productos; }
    public void setProductos(int productos) { this.productos = Math.max(0, productos); }

    public int getClaseA() { return claseA; }
    public void setClaseA(int claseA) { this.claseA = Math.max(0, claseA); }

    public int getClaseB() { return claseB; }
    public void setClaseB(int claseB) { this.claseB = Math.max(0, claseB); }

    public int getClaseC() { return claseC; }
    public void setClaseC(int claseC) { this.claseC = Math.max(0, claseC); }

    public BigDecimal getTotalVenta() { return totalVenta; }
    public void setTotalVenta(BigDecimal totalVenta) {
        this.totalVenta = totalVenta != null ? totalVenta : BigDecimal.ZERO;
    }

    public BigDecimal getTotalUtilidad() { return totalUtilidad; }
    public void setTotalUtilidad(BigDecimal totalUtilidad) {
        this.totalUtilidad = totalUtilidad != null ? totalUtilidad : BigDecimal.ZERO;
    }

    public List<ClasificacionAbcItem> getItems() { return items; }
    public void setItems(List<ClasificacionAbcItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
