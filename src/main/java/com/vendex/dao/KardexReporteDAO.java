package com.vendex.dao;

import com.vendex.model.Kardex;
import com.vendex.model.KardexProducto;

import java.time.LocalDate;
import java.util.List;

/**
 * Kardex de un producto: entradas, salidas y saldo acumulado por sucursal y
 * rango de fechas. Solo lectura.
 *
 * <p>El saldo final del período debe coincidir con el stock actual del
 * producto cuando el rango llega hasta hoy; para lograrlo, la diferencia entre
 * las existencias y los movimientos documentados se muestra como un ajuste de
 * carga inicial o regularización.</p>
 */
public interface KardexReporteDAO {

    /** Códigos de productos con existencias activas en cualquier sucursal. */
    List<KardexProducto> productos();

    /**
     * @param codigo      código normalizado del producto (se normaliza igualmente)
     * @param sucursalId  sucursal a consultar; {@code 0} o null consolida todas
     * @param desde       inicio del período
     * @param hasta       fin del período
     */
    Kardex cargar(String codigo, Integer sucursalId, LocalDate desde, LocalDate hasta);
}
