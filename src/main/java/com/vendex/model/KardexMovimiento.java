package com.vendex.model;

import java.time.LocalDateTime;

/**
 * Fila del Kardex: un movimiento de inventario con la cantidad que entra o
 * sale y el saldo acumulado después de aplicarlo.
 */
public class KardexMovimiento {

    private LocalDateTime fecha;
    private String tipo = "";
    private String documento = "";
    private String descripcion = "";
    private int entrada;
    private int salida;
    private int saldo;

    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo != null ? tipo : ""; }

    public String getDocumento() { return documento; }
    public void setDocumento(String documento) {
        this.documento = documento != null ? documento : "";
    }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    public int getEntrada() { return entrada; }
    public void setEntrada(int entrada) { this.entrada = Math.max(0, entrada); }

    public int getSalida() { return salida; }
    public void setSalida(int salida) { this.salida = Math.max(0, salida); }

    public int getSaldo() { return saldo; }
    public void setSaldo(int saldo) { this.saldo = saldo; }
}
