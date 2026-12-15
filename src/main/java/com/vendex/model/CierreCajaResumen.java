package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Fila resumida de un cierre de caja para Reportería (solo lectura). */
public class CierreCajaResumen {
    private int id;
    private String usuario;
    private String sucursal;
    private LocalDateTime fechaApertura;
    private LocalDateTime fechaCierre;
    private String estado;
    private BigDecimal montoInicial;
    private BigDecimal ingresos;
    private BigDecimal egresos;
    private BigDecimal montoFisico;
    private BigDecimal diferencia;
    private String observaciones;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }

    public String getSucursal() { return sucursal; }
    public void setSucursal(String sucursal) { this.sucursal = sucursal; }

    public LocalDateTime getFechaApertura() { return fechaApertura; }
    public void setFechaApertura(LocalDateTime fechaApertura) { this.fechaApertura = fechaApertura; }

    public LocalDateTime getFechaCierre() { return fechaCierre; }
    public void setFechaCierre(LocalDateTime fechaCierre) { this.fechaCierre = fechaCierre; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public BigDecimal getMontoInicial() { return montoInicial; }
    public void setMontoInicial(BigDecimal montoInicial) { this.montoInicial = montoInicial; }

    public BigDecimal getIngresos() { return ingresos; }
    public void setIngresos(BigDecimal ingresos) { this.ingresos = ingresos; }

    public BigDecimal getEgresos() { return egresos; }
    public void setEgresos(BigDecimal egresos) { this.egresos = egresos; }

    /** Efectivo que debería haber al cierre: inicial + ingresos − egresos. */
    public BigDecimal getEsperado() {
        return cero(montoInicial).add(cero(ingresos)).subtract(cero(egresos));
    }

    public BigDecimal getMontoFisico() { return montoFisico; }
    public void setMontoFisico(BigDecimal montoFisico) { this.montoFisico = montoFisico; }

    public BigDecimal getDiferencia() { return diferencia; }
    public void setDiferencia(BigDecimal diferencia) { this.diferencia = diferencia; }

    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
