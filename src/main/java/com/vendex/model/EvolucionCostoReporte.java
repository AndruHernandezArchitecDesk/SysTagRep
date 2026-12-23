package com.vendex.model;

import java.util.ArrayList;
import java.util.List;

/** Resultado de evolución de costos por producto y de su historial de compras. */
public class EvolucionCostoReporte {

    private String modo = "RESUMEN";
    private int productos;
    private int compras;
    private int conAlza;
    private int conBaja;
    private int sinCambio;
    private int sinReferencia;
    private List<EvolucionCostoItem> items = new ArrayList<>();

    public String getModo() { return modo; }
    public void setModo(String modo) {
        this.modo = "HISTORIAL".equalsIgnoreCase(modo != null ? modo.trim() : "")
                ? "HISTORIAL" : "RESUMEN";
    }

    public int getProductos() { return productos; }
    public void setProductos(int productos) { this.productos = Math.max(0, productos); }

    public int getCompras() { return compras; }
    public void setCompras(int compras) { this.compras = Math.max(0, compras); }

    public int getConAlza() { return conAlza; }
    public void setConAlza(int conAlza) { this.conAlza = Math.max(0, conAlza); }

    public int getConBaja() { return conBaja; }
    public void setConBaja(int conBaja) { this.conBaja = Math.max(0, conBaja); }

    public int getSinCambio() { return sinCambio; }
    public void setSinCambio(int sinCambio) { this.sinCambio = Math.max(0, sinCambio); }

    public int getSinReferencia() { return sinReferencia; }
    public void setSinReferencia(int sinReferencia) {
        this.sinReferencia = Math.max(0, sinReferencia);
    }

    public List<EvolucionCostoItem> getItems() { return items; }
    public void setItems(List<EvolucionCostoItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
