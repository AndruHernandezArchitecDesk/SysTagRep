package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Movimiento del estado de cuenta: un cargo (factura o compra a crédito) o un
 * crédito (abono/adelanto o nota de crédito), con el saldo acumulado luego de
 * aplicarlo.
 */
public class EstadoCuentaMovimiento {

    private LocalDate fecha;
    private String tipo = "";
    private String documento = "";
    private String descripcion = "";
    private BigDecimal cargo = BigDecimal.ZERO;
    private BigDecimal abono = BigDecimal.ZERO;
    private BigDecimal saldo = BigDecimal.ZERO;

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo != null ? tipo : ""; }

    public String getDocumento() { return documento; }
    public void setDocumento(String documento) { this.documento = documento != null ? documento : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public BigDecimal getCargo() { return cargo; }
    public void setCargo(BigDecimal cargo) { this.cargo = cero(cargo); }

    public BigDecimal getAbono() { return abono; }
    public void setAbono(BigDecimal abono) { this.abono = cero(abono); }

    public BigDecimal getSaldo() { return saldo; }
    public void setSaldo(BigDecimal saldo) { this.saldo = cero(saldo); }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
