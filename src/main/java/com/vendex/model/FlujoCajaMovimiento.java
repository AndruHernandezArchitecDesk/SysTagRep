package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Fila del flujo de caja: apertura de una sesión o movimiento de caja con su
 * rubro, importe en la columna de ingreso o egreso y saldo acumulado.
 */
public class FlujoCajaMovimiento {

    private LocalDateTime fecha;
    private int sesionId;
    private String sesionEstado = "";
    private String sucursal = "";
    private String usuario = "";
    private String tipo = "";
    private String rubro = "";
    private String descripcion = "";
    private String referenciaTipo;
    private Integer referenciaId;
    private BigDecimal ingreso = BigDecimal.ZERO;
    private BigDecimal egreso = BigDecimal.ZERO;
    private BigDecimal saldo = BigDecimal.ZERO;

    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }

    public int getSesionId() { return sesionId; }
    public void setSesionId(int sesionId) { this.sesionId = sesionId; }

    public String getSesionEstado() { return sesionEstado; }
    public void setSesionEstado(String sesionEstado) {
        this.sesionEstado = sesionEstado != null ? sesionEstado : "";
    }

    public String getSucursal() { return sucursal; }
    public void setSucursal(String sucursal) {
        this.sucursal = sucursal != null ? sucursal : "";
    }

    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) {
        this.usuario = usuario != null ? usuario : "";
    }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo != null ? tipo : ""; }

    public String getRubro() { return rubro; }
    public void setRubro(String rubro) { this.rubro = rubro != null ? rubro : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public String getReferenciaTipo() { return referenciaTipo; }
    public void setReferenciaTipo(String referenciaTipo) { this.referenciaTipo = referenciaTipo; }

    public Integer getReferenciaId() { return referenciaId; }
    public void setReferenciaId(Integer referenciaId) { this.referenciaId = referenciaId; }

    /** Texto de la columna Referencia (por ejemplo {@code NOTA_CREDITO #12}). */
    public String getReferencia() {
        if (referenciaTipo != null && !referenciaTipo.isBlank()) {
            return referenciaId != null
                    ? referenciaTipo + " #" + referenciaId
                    : referenciaTipo;
        }
        return referenciaId != null ? "#" + referenciaId : "";
    }

    public BigDecimal getIngreso() { return ingreso; }
    public void setIngreso(BigDecimal ingreso) { this.ingreso = cero(ingreso); }

    public BigDecimal getEgreso() { return egreso; }
    public void setEgreso(BigDecimal egreso) { this.egreso = cero(egreso); }

    public BigDecimal getSaldo() { return saldo; }
    public void setSaldo(BigDecimal saldo) { this.saldo = cero(saldo); }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
