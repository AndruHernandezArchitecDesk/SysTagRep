package com.vendex.dao;

import com.vendex.model.AntiguedadDocumento;
import com.vendex.model.PaginaAntiguedadSaldo;

import java.time.LocalDate;
import java.util.List;

/**
 * Antigüedad de saldos por cobrar y por pagar. Solo lectura.
 *
 * <p>El saldo de cada documento es {@code total - adelanto} y solo se toman
 * cuentas en estado {@code Pendiente}, la misma regla de las pantallas de
 * cartera. Los rangos se calculan sobre la fecha de vencimiento:</p>
 *
 * <ul>
 *   <li>Por cobrar: {@code fecha_registro + meses_plazo días} (así lo usa la
 *       pantalla de crédito de ventas).</li>
 *   <li>Por pagar: {@code fecha_registro + meses_plazo meses} (así lo usa la
 *       pantalla de crédito de compras).</li>
 * </ul>
 */
public interface AntiguedadSaldoReporteDAO {

    /** tipo: {@code COBRAR} o {@code PAGAR}. */
    PaginaAntiguedadSaldo listar(String tipo, LocalDate corte, Integer sucursalId,
                                 String filtro, int page, int size);

    /** Documentos pendientes del cliente o proveedor a la fecha de corte. */
    List<AntiguedadDocumento> detalle(String tipo, int terceroId, LocalDate corte,
                                      Integer sucursalId);
}
