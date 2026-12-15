package com.vendex.model;

import java.util.ArrayList;
import java.util.List;

/** Página del reporte de cierres de caja. */
public class PaginaCierres {
    private List<CierreCajaResumen> items = new ArrayList<>();
    private int total;
    private int page;
    private int size;

    public PaginaCierres() {}

    public PaginaCierres(List<CierreCajaResumen> items, int total, int page, int size) {
        this.items = items != null ? items : new ArrayList<>();
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<CierreCajaResumen> getItems() { return items; }
    public void setItems(List<CierreCajaResumen> items) { this.items = items; }

    public int getTotal() { return total; }
    public void setTotal(int total) { this.total = total; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }
}
