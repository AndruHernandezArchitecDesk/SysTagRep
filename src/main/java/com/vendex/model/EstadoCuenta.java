package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Estado de cuenta de un cliente o proveedor para un rango de fechas. Los
 * totales y el saldo final corresponden a todo el rango consultado, aunque la
 * tabla muestre una página o una búsqueda.
 */
public class EstadoCuenta {

    private String tipo = "COBRAR";
    private int terceroId;
    private String tercero = "";
    private String identificacion = "";
    private BigDecimal saldoInicial = BigDecimal.ZERO;
    private BigDecimal totalCargos = BigDecimal.ZERO;
    private BigDecimal totalAbonos = BigDecimal.ZERO;
    private BigDecimal saldoFinal = BigDecimal.ZERO;
    private List<EstadoCuentaMovimiento> movimientos = new ArrayList<>();

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) {
        this.tipo = tipo != null && "PAGAR".equalsIgnoreCase(tipo) ? "PAGAR" : "COBRAR";
    }

    public int getTerceroId() { return terceroId; }
    public void setTerceroId(int terceroId) { this.terceroId = terceroId; }

    public String getTercero() { return tercero; }
    public void setTercero(String tercero) { this.tercero = tercero != null ? tercero : ""; }

    public String getIdentificacion() { return identificacion; }
    public void setIdentificacion(String identificacion) {
        this.identificacion = identificacion != null ? identificacion : "";
    }

    public BigDecimal getSaldoInicial() { return saldoInicial; }
    public void setSaldoInicial(BigDecimal valor) { this.saldoInicial = cero(valor); }

    public BigDecimal getTotalCargos() { return totalCargos; }
    public void setTotalCargos(BigDecimal valor) { this.totalCargos = cero(valor); }

    public BigDecimal getTotalAbonos() { return totalAbonos; }
    public void setTotalAbonos(BigDecimal valor) { this.totalAbonos = cero(valor); }

    public BigDecimal getSaldoFinal() { return saldoFinal; }
    public void setSaldoFinal(BigDecimal valor) { this.saldoFinal = cero(valor); }

    public List<EstadoCuentaMovimiento> getMovimientos() { return movimientos; }
    public void setMovimientos(List<EstadoCuentaMovimiento> movimientos) {
        this.movimientos = movimientos != null ? movimientos : new ArrayList<>();
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
