package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Documento pendiente que compone el saldo de un cliente o proveedor. */
public class AntiguedadDocumento {

    private String codigo = "";
    private String descripcion = "";
    private LocalDate fecha;
    private LocalDate vencimiento;
    private int diasVencido;
    private BigDecimal total = BigDecimal.ZERO;
    private BigDecimal adelanto = BigDecimal.ZERO;
    private BigDecimal saldo = BigDecimal.ZERO;

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo != null ? codigo : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public LocalDate getVencimiento() { return vencimiento; }
    public void setVencimiento(LocalDate vencimiento) { this.vencimiento = vencimiento; }

    public int getDiasVencido() { return diasVencido; }
    public void setDiasVencido(int diasVencido) { this.diasVencido = diasVencido; }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal valor) { this.total = cero(valor); }

    public BigDecimal getAdelanto() { return adelanto; }
    public void setAdelanto(BigDecimal valor) { this.adelanto = cero(valor); }

    public BigDecimal getSaldo() { return saldo; }
    public void setSaldo(BigDecimal valor) { this.saldo = cero(valor); }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
