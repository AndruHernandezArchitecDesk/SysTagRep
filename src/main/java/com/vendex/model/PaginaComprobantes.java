package com.vendex.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Página del reporte "Comprobantes por estado".
 * Incluye el conteo por estado de todo el período consultado (sin el filtro de
 * estado) para que el usuario vea de un vistazo qué falta autorizar.
 */
public class PaginaComprobantes {
    private List<SeguimientoSriItem> items = new ArrayList<>();
    private int total;
    private int page;
    private int size;
    private Map<String, Integer> porEstado = new LinkedHashMap<>();

    public PaginaComprobantes() {}

    public PaginaComprobantes(List<SeguimientoSriItem> items, int total, int page, int size,
                              Map<String, Integer> porEstado) {
        this.items = items != null ? items : new ArrayList<>();
        this.total = total;
        this.page = page;
        this.size = size;
        this.porEstado = porEstado != null ? porEstado : new LinkedHashMap<>();
    }

    public List<SeguimientoSriItem> getItems() { return items; }
    public void setItems(List<SeguimientoSriItem> items) { this.items = items; }

    public int getTotal() { return total; }
    public void setTotal(int total) { this.total = total; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }

    public Map<String, Integer> getPorEstado() { return porEstado; }
    public void setPorEstado(Map<String, Integer> porEstado) { this.porEstado = porEstado; }
}
