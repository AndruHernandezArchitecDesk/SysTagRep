package com.vendex.model;

import java.math.BigDecimal;

/**
 * Fila del reporte de stock valorizado. Según la agrupación elegida, el código
 * y la descripción pueden representar un producto, una marca, un grupo o una
 * sucursal.
 */
public class StockValorizadoItem {

    private String codigo = "";
    private String descripcion = "";
    private String marca = "";
    private String grupo = "";
    private String sucursal = "";
    private int lotes;
    private BigDecimal cantidad = BigDecimal.ZERO;
    private BigDecimal costoPromedio = BigDecimal.ZERO;
    private BigDecimal valor = BigDecimal.ZERO;

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = texto(codigo); }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = texto(descripcion); }

    public String getMarca() { return marca; }
    public void setMarca(String marca) { this.marca = texto(marca); }

    public String getGrupo() { return grupo; }
    public void setGrupo(String grupo) { this.grupo = texto(grupo); }

    public String getSucursal() { return sucursal; }
    public void setSucursal(String sucursal) { this.sucursal = texto(sucursal); }

    public int getLotes() { return lotes; }
    public void setLotes(int lotes) { this.lotes = Math.max(0, lotes); }

    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cero(cantidad); }

    public BigDecimal getCostoPromedio() { return costoPromedio; }
    public void setCostoPromedio(BigDecimal costoPromedio) { this.costoPromedio = cero(costoPromedio); }

    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = cero(valor); }

    private static String texto(String valor) {
        return valor != null ? valor : "";
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
