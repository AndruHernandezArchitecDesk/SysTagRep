package com.vendex.model;

import java.math.BigDecimal;

/**
 * Fila de antigüedad de saldos agrupada por cliente (por cobrar) o proveedor
 * (por pagar). Cada importe es el saldo pendiente dentro del rango de días
 * vencidos; {@link #getTotal()} es la suma de todos los rangos.
 */
public class AntiguedadSaldoFila {

    private int terceroId;
    private String identificacion = "";
    private String tercero = "";

    private BigDecimal corriente = BigDecimal.ZERO;
    private BigDecimal d1a30 = BigDecimal.ZERO;
    private BigDecimal d31a60 = BigDecimal.ZERO;
    private BigDecimal d61a90 = BigDecimal.ZERO;
    private BigDecimal mas90 = BigDecimal.ZERO;
    private BigDecimal total = BigDecimal.ZERO;

    public int getTerceroId() { return terceroId; }
    public void setTerceroId(int terceroId) { this.terceroId = terceroId; }

    public String getIdentificacion() { return identificacion; }
    public void setIdentificacion(String identificacion) {
        this.identificacion = identificacion != null ? identificacion : "";
    }

    public String getTercero() { return tercero; }
    public void setTercero(String tercero) { this.tercero = tercero != null ? tercero : ""; }

    public BigDecimal getCorriente() { return corriente; }
    public void setCorriente(BigDecimal valor) { this.corriente = cero(valor); }

    public BigDecimal getD1a30() { return d1a30; }
    public void setD1a30(BigDecimal valor) { this.d1a30 = cero(valor); }

    public BigDecimal getD31a60() { return d31a60; }
    public void setD31a60(BigDecimal valor) { this.d31a60 = cero(valor); }

    public BigDecimal getD61a90() { return d61a90; }
    public void setD61a90(BigDecimal valor) { this.d61a90 = cero(valor); }

    public BigDecimal getMas90() { return mas90; }
    public void setMas90(BigDecimal valor) { this.mas90 = cero(valor); }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal valor) { this.total = cero(valor); }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
