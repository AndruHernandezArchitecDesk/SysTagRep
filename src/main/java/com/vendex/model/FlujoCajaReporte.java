package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Resultado del reporte de flujo de caja de las sesiones abiertas en el
 * período: filas con saldo acumulado (incluye la apertura de cada sesión) y
 * totales que se contrastan contra los cierres de caja.
 */
public class FlujoCajaReporte {

    private LocalDate desde;
    private LocalDate hasta;
    private Integer sucursalId;
    private int sesiones;
    private int sesionesCerradas;
    private int totalMovimientos;

    private BigDecimal totalAperturas = BigDecimal.ZERO;
    private BigDecimal totalIngresos = BigDecimal.ZERO;
    private BigDecimal totalEgresos = BigDecimal.ZERO;
    private BigDecimal totalRetiros = BigDecimal.ZERO;
    private BigDecimal totalAjustes = BigDecimal.ZERO;
    private BigDecimal netoMovimientos = BigDecimal.ZERO;
    private BigDecimal saldoFinal = BigDecimal.ZERO;
    private BigDecimal saldoSegunCierres = BigDecimal.ZERO;
    private boolean cuadra = true;

    private Map<String, BigDecimal> totalesPorRubro = new LinkedHashMap<>();
    private java.util.List<FlujoCajaMovimiento> movimientos = new ArrayList<>();

    public LocalDate getDesde() { return desde; }
    public void setDesde(LocalDate desde) { this.desde = desde; }

    public LocalDate getHasta() { return hasta; }
    public void setHasta(LocalDate hasta) { this.hasta = hasta; }

    public Integer getSucursalId() { return sucursalId; }
    public void setSucursalId(Integer sucursalId) { this.sucursalId = sucursalId; }

    public int getSesiones() { return sesiones; }
    public void setSesiones(int sesiones) { this.sesiones = Math.max(0, sesiones); }

    public int getSesionesCerradas() { return sesionesCerradas; }
    public void setSesionesCerradas(int sesionesCerradas) {
        this.sesionesCerradas = Math.max(0, sesionesCerradas);
    }

    public int getTotalMovimientos() { return totalMovimientos; }
    public void setTotalMovimientos(int totalMovimientos) {
        this.totalMovimientos = Math.max(0, totalMovimientos);
    }

    public BigDecimal getTotalAperturas() { return totalAperturas; }
    public void setTotalAperturas(BigDecimal totalAperturas) {
        this.totalAperturas = cero(totalAperturas);
    }

    public BigDecimal getTotalIngresos() { return totalIngresos; }
    public void setTotalIngresos(BigDecimal totalIngresos) {
        this.totalIngresos = cero(totalIngresos);
    }

    public BigDecimal getTotalEgresos() { return totalEgresos; }
    public void setTotalEgresos(BigDecimal totalEgresos) {
        this.totalEgresos = cero(totalEgresos);
    }

    public BigDecimal getTotalRetiros() { return totalRetiros; }
    public void setTotalRetiros(BigDecimal totalRetiros) {
        this.totalRetiros = cero(totalRetiros);
    }

    public BigDecimal getTotalAjustes() { return totalAjustes; }
    public void setTotalAjustes(BigDecimal totalAjustes) {
        this.totalAjustes = cero(totalAjustes);
    }

    /** Suma de egresos, retiros y ajustes (todo lo que resta al saldo). */
    public BigDecimal getTotalSalidas() {
        return totalEgresos.add(totalRetiros).add(totalAjustes);
    }

    public BigDecimal getNetoMovimientos() { return netoMovimientos; }
    public void setNetoMovimientos(BigDecimal netoMovimientos) {
        this.netoMovimientos = cero(netoMovimientos);
    }

    public BigDecimal getSaldoFinal() { return saldoFinal; }
    public void setSaldoFinal(BigDecimal saldoFinal) { this.saldoFinal = cero(saldoFinal); }

    public BigDecimal getSaldoSegunCierres() { return saldoSegunCierres; }
    public void setSaldoSegunCierres(BigDecimal saldoSegunCierres) {
        this.saldoSegunCierres = cero(saldoSegunCierres);
    }

    public boolean isCuadra() { return cuadra; }
    public void setCuadra(boolean cuadra) { this.cuadra = cuadra; }

    public BigDecimal getDiferenciaCierres() {
        return saldoFinal.subtract(saldoSegunCierres);
    }

    public Map<String, BigDecimal> getTotalesPorRubro() { return totalesPorRubro; }
    public void setTotalesPorRubro(Map<String, BigDecimal> totalesPorRubro) {
        this.totalesPorRubro = totalesPorRubro != null
                ? new LinkedHashMap<>(totalesPorRubro) : new LinkedHashMap<>();
    }

    public BigDecimal getTotalRubro(String rubro) {
        BigDecimal valor = totalesPorRubro.get(rubro);
        return valor != null ? valor : BigDecimal.ZERO;
    }

    public java.util.List<FlujoCajaMovimiento> getMovimientos() { return movimientos; }
    public void setMovimientos(java.util.List<FlujoCajaMovimiento> movimientos) {
        this.movimientos = movimientos != null ? movimientos : new ArrayList<>();
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
