package com.vendex.model;

import java.math.BigDecimal;

/**
 * Fila de la clasificación ABC: producto ordenado por venta o utilidad del
 * período, con su clase (A/B/C), participación y porcentaje acumulado.
 */
public class ClasificacionAbcItem {

    private String clase = "C";
    private String codigo = "";
    private String descripcion = "";
    private int unidades;
    private BigDecimal venta = BigDecimal.ZERO;
    private BigDecimal utilidad = BigDecimal.ZERO;
    private BigDecimal participacion = BigDecimal.ZERO;
    private BigDecimal acumulado = BigDecimal.ZERO;

    public String getClase() { return clase; }
    public void setClase(String clase) { this.clase = clase != null ? clase : ""; }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo != null ? codigo : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public int getUnidades() { return unidades; }
    public void setUnidades(int unidades) { this.unidades = unidades; }

    public BigDecimal getVenta() { return venta; }
    public void setVenta(BigDecimal venta) { this.venta = venta != null ? venta : BigDecimal.ZERO; }

    public BigDecimal getUtilidad() { return utilidad; }
    public void setUtilidad(BigDecimal utilidad) {
        this.utilidad = utilidad != null ? utilidad : BigDecimal.ZERO;
    }

    public BigDecimal getParticipacion() { return participacion; }
    public void setParticipacion(BigDecimal participacion) {
        this.participacion = participacion != null ? participacion : BigDecimal.ZERO;
    }

    public BigDecimal getAcumulado() { return acumulado; }
    public void setAcumulado(BigDecimal acumulado) {
        this.acumulado = acumulado != null ? acumulado : BigDecimal.ZERO;
    }
}
