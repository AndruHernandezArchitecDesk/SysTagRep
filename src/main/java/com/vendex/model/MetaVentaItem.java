package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Cumplimiento de una meta diaria o semanal configurada en un préstamo activo.
 * El período y el total de ventas se calculan con la misma lógica que usan las
 * alertas de metas del sistema.
 */
public class MetaVentaItem {

    private int prestamoId;
    private String entidad = "";
    private String periodicidad = "";
    private LocalDate desde;
    private LocalDate hasta;
    private BigDecimal ventas = BigDecimal.ZERO;
    private BigDecimal meta = BigDecimal.ZERO;
    private BigDecimal faltante = BigDecimal.ZERO;
    private BigDecimal cumplimientoPct = BigDecimal.ZERO;
    private boolean cumplida;

    public int getPrestamoId() { return prestamoId; }
    public void setPrestamoId(int prestamoId) { this.prestamoId = prestamoId; }

    public String getEntidad() { return entidad; }
    public void setEntidad(String entidad) { this.entidad = entidad != null ? entidad : ""; }

    public String getPeriodicidad() { return periodicidad; }
    public void setPeriodicidad(String periodicidad) {
        this.periodicidad = periodicidad != null ? periodicidad : "";
    }

    public LocalDate getDesde() { return desde; }
    public void setDesde(LocalDate desde) { this.desde = desde; }

    public LocalDate getHasta() { return hasta; }
    public void setHasta(LocalDate hasta) { this.hasta = hasta; }

    public BigDecimal getVentas() { return ventas; }
    public void setVentas(BigDecimal ventas) {
        this.ventas = ventas != null ? ventas : BigDecimal.ZERO;
    }

    public BigDecimal getMeta() { return meta; }
    public void setMeta(BigDecimal meta) {
        this.meta = meta != null ? meta : BigDecimal.ZERO;
    }

    public BigDecimal getFaltante() { return faltante; }
    public void setFaltante(BigDecimal faltante) {
        this.faltante = faltante != null ? faltante : BigDecimal.ZERO;
    }

    public BigDecimal getCumplimientoPct() { return cumplimientoPct; }
    public void setCumplimientoPct(BigDecimal cumplimientoPct) {
        this.cumplimientoPct = cumplimientoPct != null ? cumplimientoPct : BigDecimal.ZERO;
    }

    public boolean isCumplida() { return cumplida; }
    public void setCumplida(boolean cumplida) { this.cumplida = cumplida; }
}
