package com.vendex.dao;

import com.vendex.model.EstadoCuenta;
import com.vendex.model.TerceroEstadoCuenta;

import java.time.LocalDate;
import java.util.List;

/**
 * Estado de cuenta de un cliente (cuentas por cobrar) o proveedor (cuentas por
 * pagar): cargos, abonos/adelantos y notas de crédito con saldo acumulado.
 * Solo lectura.
 */
public interface EstadoCuentaReporteDAO {

    /** Clientes o proveedores que tienen al menos una cuenta registrada. */
    List<TerceroEstadoCuenta> terceros(String tipo);

    /** tipo: {@code COBRAR} o {@code PAGAR}. */
    EstadoCuenta cargar(String tipo, int terceroId, LocalDate desde, LocalDate hasta,
                        Integer sucursalId, String filtro);
}
