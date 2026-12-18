package com.vendex.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Resultado del Kardex de un producto en una sucursal y rango de fechas.
 *
 * <p>Los totales y el saldo final corresponden a todo el período consultado,
 * aunque la tabla muestre una página o una búsqueda. {@code stockActual} es la
 * suma de las existencias activas del producto en la sucursal; cuando el rango
 * llega hasta hoy el saldo final debe coincidir con ese stock.</p>
 */
public class Kardex {

    private String codigo = "";
    private String descripcion = "";
    private int sucursalId;
    private String sucursal = "";
    private int saldoInicial;
    private int totalEntradas;
    private int totalSalidas;
    private int saldoFinal;
    private int stockActual;
    private List<KardexMovimiento> movimientos = new ArrayList<>();

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo != null ? codigo : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public int getSucursalId() { return sucursalId; }
    public void setSucursalId(int sucursalId) { this.sucursalId = sucursalId; }

    public String getSucursal() { return sucursal; }
    public void setSucursal(String sucursal) {
        this.sucursal = sucursal != null ? sucursal : "";
    }

    public int getSaldoInicial() { return saldoInicial; }
    public void setSaldoInicial(int saldoInicial) { this.saldoInicial = saldoInicial; }

    public int getTotalEntradas() { return totalEntradas; }
    public void setTotalEntradas(int totalEntradas) { this.totalEntradas = Math.max(0, totalEntradas); }

    public int getTotalSalidas() { return totalSalidas; }
    public void setTotalSalidas(int totalSalidas) { this.totalSalidas = Math.max(0, totalSalidas); }

    public int getSaldoFinal() { return saldoFinal; }
    public void setSaldoFinal(int saldoFinal) { this.saldoFinal = saldoFinal; }

    public int getStockActual() { return stockActual; }
    public void setStockActual(int stockActual) { this.stockActual = stockActual; }

    public List<KardexMovimiento> getMovimientos() { return movimientos; }
    public void setMovimientos(List<KardexMovimiento> movimientos) {
        this.movimientos = movimientos != null ? movimientos : new ArrayList<>();
    }

    public int getDiferenciaStock() {
        return saldoFinal - stockActual;
    }
}
