package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Fila del reporte de préstamos y cuotas. El mismo tipo se usa en los dos
 * modos del reporte:
 *
 * <ul>
 *   <li><b>Préstamos:</b> identificación, entidad, principal, tasa, cuota,
 *       total de cuotas, pagadas, pendientes, saldo, próxima cuota/vencimiento,
 *       falta de la próxima cuota y conteos de cuotas vencidas y por vencer.</li>
 *   <li><b>Cuotas pendientes:</b> cuota de un préstamo activo sin pagar por
 *       completo, con monto, pagado, falta, estado y situación frente al corte
 *       (VENCIDA / POR VENCER / PENDIENTE).</li>
 * </ul>
 */
public class PrestamoCuotaReporteItem {

    private int prestamoId;
    private int cuotaId;
    private String entidad = "";
    private String periodicidad = "";
    private String estadoPrestamo = "";

    // Datos del préstamo (modo Préstamos)
    private BigDecimal principal = BigDecimal.ZERO;
    private BigDecimal tasaPct = BigDecimal.ZERO;
    private BigDecimal cuotaMonto = BigDecimal.ZERO;
    private BigDecimal totalAPagar = BigDecimal.ZERO;
    private BigDecimal totalInteres = BigDecimal.ZERO;
    private int totalCuotas;
    private int pagadas;
    private int pendientes;
    private BigDecimal saldo = BigDecimal.ZERO;
    private int proximaCuota;
    private LocalDate proximoVencimiento;
    private BigDecimal faltaProxima;
    private LocalDate fechaInicio;
    private LocalDateTime fechaRegistro;
    private int vencidas;
    private int porVencer;

    // Datos de la cuota (modo Cuotas pendientes)
    private int numeroCuota;
    private LocalDate fechaVencimiento;
    private BigDecimal monto = BigDecimal.ZERO;
    private BigDecimal montoPagado = BigDecimal.ZERO;
    private BigDecimal falta = BigDecimal.ZERO;
    private String estadoCuota = "";
    private String situacion = "";

    public int getPrestamoId() { return prestamoId; }
    public void setPrestamoId(int prestamoId) { this.prestamoId = prestamoId; }

    public int getCuotaId() { return cuotaId; }
    public void setCuotaId(int cuotaId) { this.cuotaId = cuotaId; }

    public String getEntidad() { return entidad; }
    public void setEntidad(String entidad) { this.entidad = entidad != null ? entidad : ""; }

    public String getPeriodicidad() { return periodicidad; }
    public void setPeriodicidad(String periodicidad) {
        this.periodicidad = periodicidad != null ? periodicidad : "";
    }

    public String getEstadoPrestamo() { return estadoPrestamo; }
    public void setEstadoPrestamo(String estadoPrestamo) {
        this.estadoPrestamo = estadoPrestamo != null ? estadoPrestamo : "";
    }

    public BigDecimal getPrincipal() { return principal; }
    public void setPrincipal(BigDecimal principal) { this.principal = cero(principal); }

    public BigDecimal getTasaPct() { return tasaPct; }
    public void setTasaPct(BigDecimal tasaPct) { this.tasaPct = cero(tasaPct); }

    public BigDecimal getCuotaMonto() { return cuotaMonto; }
    public void setCuotaMonto(BigDecimal cuotaMonto) { this.cuotaMonto = cero(cuotaMonto); }

    public BigDecimal getTotalAPagar() { return totalAPagar; }
    public void setTotalAPagar(BigDecimal totalAPagar) { this.totalAPagar = cero(totalAPagar); }

    public BigDecimal getTotalInteres() { return totalInteres; }
    public void setTotalInteres(BigDecimal totalInteres) { this.totalInteres = cero(totalInteres); }

    public int getTotalCuotas() { return totalCuotas; }
    public void setTotalCuotas(int totalCuotas) { this.totalCuotas = Math.max(0, totalCuotas); }

    public int getPagadas() { return pagadas; }
    public void setPagadas(int pagadas) { this.pagadas = Math.max(0, pagadas); }

    public int getPendientes() { return pendientes; }
    public void setPendientes(int pendientes) { this.pendientes = Math.max(0, pendientes); }

    public BigDecimal getSaldo() { return saldo; }
    public void setSaldo(BigDecimal saldo) { this.saldo = cero(saldo); }

    public int getProximaCuota() { return proximaCuota; }
    public void setProximaCuota(int proximaCuota) { this.proximaCuota = Math.max(0, proximaCuota); }

    public LocalDate getProximoVencimiento() { return proximoVencimiento; }
    public void setProximoVencimiento(LocalDate proximoVencimiento) {
        this.proximoVencimiento = proximoVencimiento;
    }

    public BigDecimal getFaltaProxima() { return faltaProxima; }
    public void setFaltaProxima(BigDecimal faltaProxima) { this.faltaProxima = faltaProxima; }

    public LocalDate getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDate fechaInicio) { this.fechaInicio = fechaInicio; }

    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(LocalDateTime fechaRegistro) { this.fechaRegistro = fechaRegistro; }

    public int getVencidas() { return vencidas; }
    public void setVencidas(int vencidas) { this.vencidas = Math.max(0, vencidas); }

    public int getPorVencer() { return porVencer; }
    public void setPorVencer(int porVencer) { this.porVencer = Math.max(0, porVencer); }

    public int getNumeroCuota() { return numeroCuota; }
    public void setNumeroCuota(int numeroCuota) { this.numeroCuota = Math.max(0, numeroCuota); }

    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public void setFechaVencimiento(LocalDate fechaVencimiento) {
        this.fechaVencimiento = fechaVencimiento;
    }

    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = cero(monto); }

    public BigDecimal getMontoPagado() { return montoPagado; }
    public void setMontoPagado(BigDecimal montoPagado) { this.montoPagado = cero(montoPagado); }

    public BigDecimal getFalta() { return falta; }
    public void setFalta(BigDecimal falta) { this.falta = cero(falta); }

    public String getEstadoCuota() { return estadoCuota; }
    public void setEstadoCuota(String estadoCuota) {
        this.estadoCuota = estadoCuota != null ? estadoCuota : "";
    }

    public String getSituacion() { return situacion; }
    public void setSituacion(String situacion) { this.situacion = situacion != null ? situacion : ""; }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
