package com.vendex.model;

import java.math.BigDecimal;

/** Fila mensual del reporte de IVA. Todos los importes son del mes consultado. */
public class ResumenIvaMes {

    private String mes; // YYYY-MM

    private BigDecimal ventasBaseGravada = BigDecimal.ZERO;
    private BigDecimal ventasBaseCero = BigDecimal.ZERO;
    private BigDecimal ventasIva = BigDecimal.ZERO;

    private BigDecimal ncBaseGravada = BigDecimal.ZERO;
    private BigDecimal ncBaseCero = BigDecimal.ZERO;
    private BigDecimal ncIva = BigDecimal.ZERO;

    private BigDecimal comprasBase = BigDecimal.ZERO;
    private BigDecimal comprasIva = BigDecimal.ZERO;

    public String getMes() { return mes; }
    public void setMes(String mes) { this.mes = mes; }

    public BigDecimal getVentasBaseGravada() { return ventasBaseGravada; }
    public void setVentasBaseGravada(BigDecimal valor) { this.ventasBaseGravada = cero(valor); }

    public BigDecimal getVentasBaseCero() { return ventasBaseCero; }
    public void setVentasBaseCero(BigDecimal valor) { this.ventasBaseCero = cero(valor); }

    public BigDecimal getVentasIva() { return ventasIva; }
    public void setVentasIva(BigDecimal valor) { this.ventasIva = cero(valor); }

    public BigDecimal getNcBaseGravada() { return ncBaseGravada; }
    public void setNcBaseGravada(BigDecimal valor) { this.ncBaseGravada = cero(valor); }

    public BigDecimal getNcBaseCero() { return ncBaseCero; }
    public void setNcBaseCero(BigDecimal valor) { this.ncBaseCero = cero(valor); }

    public BigDecimal getNcIva() { return ncIva; }
    public void setNcIva(BigDecimal valor) { this.ncIva = cero(valor); }

    public BigDecimal getComprasBase() { return comprasBase; }
    public void setComprasBase(BigDecimal valor) { this.comprasBase = cero(valor); }

    public BigDecimal getComprasIva() { return comprasIva; }
    public void setComprasIva(BigDecimal valor) { this.comprasIva = cero(valor); }

    /** IVA del período: ventas − notas de crédito − IVA de compras. */
    public BigDecimal getIvaAPagar() {
        return ventasIva.subtract(ncIva).subtract(comprasIva);
    }

    public BigDecimal getBaseNetaGravada() {
        return ventasBaseGravada.subtract(ncBaseGravada);
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
