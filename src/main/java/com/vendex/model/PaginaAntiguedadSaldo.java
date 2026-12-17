package com.vendex.model;

import java.util.ArrayList;
import java.util.List;

/** Página del reporte de antigüedad de saldos: una fila por cliente o proveedor. */
public class PaginaAntiguedadSaldo {

    private List<AntiguedadSaldoFila> items = new ArrayList<>();
    private int total;
    private int page;
    private int size;

    public PaginaAntiguedadSaldo() {}

    public PaginaAntiguedadSaldo(List<AntiguedadSaldoFila> items, int total, int page, int size) {
        this.items = items != null ? items : new ArrayList<>();
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<AntiguedadSaldoFila> getItems() { return items; }
    public void setItems(List<AntiguedadSaldoFila> items) { this.items = items; }

    public int getTotal() { return total; }
    public void setTotal(int total) { this.total = total; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }
}
