package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado del reporte de ventas por producto, marca o grupo: filas
 * ordenadas como ranking de más o menos vendidos y totales netos del período.
 */
public class VentasProductoReporte {

    private String agrupacion = "PRODUCTO";
    private String orden = "DESC";
    private int registros;
    private int totalUnidades;
    private BigDecimal totalVenta = BigDecimal.ZERO;
    private List<VentasProductoItem> items = new ArrayList<>();

    public String getAgrupacion() { return agrupacion; }
    public void setAgrupacion(String agrupacion) {
        this.agrupacion = agrupacion != null ? agrupacion : "PRODUCTO";
    }

    public String getOrden() { return orden; }
    public void setOrden(String orden) { this.orden = orden != null ? orden : "DESC"; }

    public int getRegistros() { return registros; }
    public void setRegistros(int registros) { this.registros = Math.max(0, registros); }

    public int getTotalUnidades() { return totalUnidades; }
    public void setTotalUnidades(int totalUnidades) { this.totalUnidades = totalUnidades; }

    public BigDecimal getTotalVenta() { return totalVenta; }
    public void setTotalVenta(BigDecimal totalVenta) {
        this.totalVenta = totalVenta != null ? totalVenta : BigDecimal.ZERO;
    }

    public List<VentasProductoItem> getItems() { return items; }
    public void setItems(List<VentasProductoItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
