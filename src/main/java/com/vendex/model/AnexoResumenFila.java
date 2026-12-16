package com.vendex.model;

import java.math.BigDecimal;

/** Fila de vista previa del exportable para el contador (una por hoja). */
public class AnexoResumenFila {

    private String hoja;
    private int registros;
    private BigDecimal total;
    private String detalle;

    public AnexoResumenFila() {}

    public AnexoResumenFila(String hoja, int registros, BigDecimal total, String detalle) {
        this.hoja = hoja;
        this.registros = registros;
        this.total = total;
        this.detalle = detalle;
    }

    public String getHoja() { return hoja; }
    public void setHoja(String hoja) { this.hoja = hoja; }

    public int getRegistros() { return registros; }
    public void setRegistros(int registros) { this.registros = registros; }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }

    public String getDetalle() { return detalle; }
    public void setDetalle(String detalle) { this.detalle = detalle; }
}
