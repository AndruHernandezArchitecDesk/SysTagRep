package com.vendex.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado del stock valorizado: filas de la agrupación elegida y totales
 * generales de todas las existencias activas, aunque la tabla muestre una
 * página o una búsqueda.
 *
 * <p>El valor se calcula lote a lote con el costo de compra registrado
 * ({@code inventario.costo_sin_iva}) y la cantidad que queda en cada lote. Por
 * eso el total refleja las compras ingresadas menos las ventas descontadas.</p>
 */
public class StockValorizado {

    private String agrupacion = "PRODUCTO";
    private int productos;
    private int lotes;
    private int lotesSinCosto;
    private int lotesNegativos;
    private BigDecimal unidades = BigDecimal.ZERO;
    private BigDecimal valorTotal = BigDecimal.ZERO;
    private BigDecimal valorLotesNegativos = BigDecimal.ZERO;
    private List<StockValorizadoItem> items = new ArrayList<>();

    public String getAgrupacion() { return agrupacion; }
    public void setAgrupacion(String agrupacion) {
        this.agrupacion = agrupacion != null ? agrupacion.toUpperCase() : "PRODUCTO";
    }

    public int getProductos() { return productos; }
    public void setProductos(int productos) { this.productos = Math.max(0, productos); }

    public int getLotes() { return lotes; }
    public void setLotes(int lotes) { this.lotes = Math.max(0, lotes); }

    public int getLotesSinCosto() { return lotesSinCosto; }
    public void setLotesSinCosto(int lotesSinCosto) { this.lotesSinCosto = Math.max(0, lotesSinCosto); }

    public int getLotesNegativos() { return lotesNegativos; }
    public void setLotesNegativos(int lotesNegativos) {
        this.lotesNegativos = Math.max(0, lotesNegativos);
    }

    public BigDecimal getUnidades() { return unidades; }
    public void setUnidades(BigDecimal unidades) { this.unidades = cero(unidades); }

    public BigDecimal getValorTotal() { return valorTotal; }
    public void setValorTotal(BigDecimal valorTotal) { this.valorTotal = cero(valorTotal); }

    public BigDecimal getValorLotesNegativos() { return valorLotesNegativos; }
    public void setValorLotesNegativos(BigDecimal valor) { this.valorLotesNegativos = cero(valor); }

    public List<StockValorizadoItem> getItems() { return items; }
    public void setItems(List<StockValorizadoItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
