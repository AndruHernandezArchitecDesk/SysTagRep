package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado del reporte de préstamos y cuotas: lista de préstamos no
 * eliminados, cuotas pendientes de préstamos activos y conteos que coinciden
 * con las alertas de cuotas (vencidas y por vencer dentro de 2 días).
 */
public class PrestamosCuotasReporte {

    private LocalDate fechaCorte = LocalDate.now();
    private String modo = "PRESTAMOS";
    private int totalPrestamos;
    private int prestamosActivos;
    private int cuotasVencidas;
    private BigDecimal montoVencido = BigDecimal.ZERO;
    private int cuotasPorVencer;
    private BigDecimal montoPorVencer = BigDecimal.ZERO;
    private BigDecimal saldoPendiente = BigDecimal.ZERO;
    private List<PrestamoCuotaReporteItem> prestamos = new ArrayList<>();
    private List<PrestamoCuotaReporteItem> cuotas = new ArrayList<>();

    public LocalDate getFechaCorte() { return fechaCorte; }
    public void setFechaCorte(LocalDate fechaCorte) {
        this.fechaCorte = fechaCorte != null ? fechaCorte : LocalDate.now();
    }

    public String getModo() { return modo; }
    public void setModo(String modo) {
        this.modo = "CUOTAS".equalsIgnoreCase(modo != null ? modo.trim() : "")
                ? "CUOTAS" : "PRESTAMOS";
    }

    public int getTotalPrestamos() { return totalPrestamos; }
    public void setTotalPrestamos(int totalPrestamos) {
        this.totalPrestamos = Math.max(0, totalPrestamos);
    }

    public int getPrestamosActivos() { return prestamosActivos; }
    public void setPrestamosActivos(int prestamosActivos) {
        this.prestamosActivos = Math.max(0, prestamosActivos);
    }

    public int getCuotasVencidas() { return cuotasVencidas; }
    public void setCuotasVencidas(int cuotasVencidas) {
        this.cuotasVencidas = Math.max(0, cuotasVencidas);
    }

    public BigDecimal getMontoVencido() { return montoVencido; }
    public void setMontoVencido(BigDecimal montoVencido) {
        this.montoVencido = montoVencido != null ? montoVencido : BigDecimal.ZERO;
    }

    public int getCuotasPorVencer() { return cuotasPorVencer; }
    public void setCuotasPorVencer(int cuotasPorVencer) {
        this.cuotasPorVencer = Math.max(0, cuotasPorVencer);
    }

    public BigDecimal getMontoPorVencer() { return montoPorVencer; }
    public void setMontoPorVencer(BigDecimal montoPorVencer) {
        this.montoPorVencer = montoPorVencer != null ? montoPorVencer : BigDecimal.ZERO;
    }

    public BigDecimal getSaldoPendiente() { return saldoPendiente; }
    public void setSaldoPendiente(BigDecimal saldoPendiente) {
        this.saldoPendiente = saldoPendiente != null ? saldoPendiente : BigDecimal.ZERO;
    }

    public List<PrestamoCuotaReporteItem> getPrestamos() { return prestamos; }
    public void setPrestamos(List<PrestamoCuotaReporteItem> prestamos) {
        this.prestamos = prestamos != null ? prestamos : new ArrayList<>();
    }

    public List<PrestamoCuotaReporteItem> getCuotas() { return cuotas; }
    public void setCuotas(List<PrestamoCuotaReporteItem> cuotas) {
        this.cuotas = cuotas != null ? cuotas : new ArrayList<>();
    }
}
