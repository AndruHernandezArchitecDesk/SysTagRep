package com.vendex.dao;

import com.vendex.model.StockValorizado;

/**
 * Stock valorizado: dinero en inventario por producto, marca, grupo o
 * sucursal. Solo lectura.
 *
 * <p>El valor usa el costo promedio ponderado de las existencias: cada lote se
 * valoriza con su costo de compra registrado y la cantidad que le queda, y el
 * costo unitario que se muestra es el valor total dividido para las unidades.
 * Así el total refleja las compras ingresadas menos las ventas descontadas.</p>
 */
public interface StockValorizadoReporteDAO {

    /** agrupacion: {@code PRODUCTO}, {@code MARCA}, {@code GRUPO} o {@code SUCURSAL}. */
    StockValorizado cargar(String agrupacion, Integer sucursalId);
}
