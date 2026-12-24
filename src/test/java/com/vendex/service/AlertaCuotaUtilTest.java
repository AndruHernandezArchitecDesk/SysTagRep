package com.vendex.service;

import com.vendex.dao.AlertaDAO;
import com.vendex.dao.CuentaPorCobrarDAO;
import com.vendex.dao.InventarioDAO;
import com.vendex.dao.PrestamoDAO;
import com.vendex.model.Alerta;
import com.vendex.util.AlertaCuotaUtil;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertaCuotaUtilTest {

    @Test
    void clasificaFronterasDeVencidaYPorVencer() {
        LocalDate hoy = LocalDate.of(2026, 12, 23);

        assertTrue(AlertaCuotaUtil.esVencida(hoy.minusDays(1), hoy));
        assertFalse(AlertaCuotaUtil.esVencida(hoy, hoy));
        assertTrue(AlertaCuotaUtil.esPorVencer(hoy, hoy));
        assertTrue(AlertaCuotaUtil.esPorVencer(hoy.plusDays(1), hoy));
        assertTrue(AlertaCuotaUtil.esPorVencer(hoy.plusDays(2), hoy));
        assertFalse(AlertaCuotaUtil.esPorVencer(hoy.plusDays(3), hoy));

        assertEquals(AlertaCuotaUtil.SITUACION_VENCIDA,
                AlertaCuotaUtil.situacion(hoy.minusDays(1), hoy));
        assertEquals(AlertaCuotaUtil.SITUACION_POR_VENCER,
                AlertaCuotaUtil.situacion(hoy.plusDays(2), hoy));
        assertEquals(AlertaCuotaUtil.SITUACION_PENDIENTE,
                AlertaCuotaUtil.situacion(hoy.plusDays(3), hoy));
        assertEquals(4, AlertaCuotaUtil.diasVencida(hoy.minusDays(4), hoy));
        assertEquals(2, AlertaCuotaUtil.diasParaVencer(hoy.plusDays(2), hoy));
        assertEquals(2, AlertaCuotaUtil.DIAS_PROXIMA);
    }

    @Test
    void alertasDeCuotasUsanLaMismaReglaQueElReporte() {
        LocalDate hoy = LocalDate.now();
        List<Object[]> cuotas = List.of(
                fila(1, hoy.minusDays(3), "10.00"),
                fila(2, hoy, "20.00"),
                fila(3, hoy.plusDays(2), "30.00"),
                fila(4, hoy.plusDays(3), "40.00"),
                new Object[]{5, 1, "Banco", 5, null, new BigDecimal("50.00"),
                        BigDecimal.ZERO, new BigDecimal("50.00")}
        );
        List<Alerta> insertadas = new ArrayList<>();

        AlertaDAO alertaDAO = (AlertaDAO) Proxy.newProxyInstance(
                AlertaDAO.class.getClassLoader(), new Class[]{AlertaDAO.class},
                (proxy, metodo, args) -> {
                    if ("insertar".equals(metodo.getName()) && args != null && args.length == 1) {
                        insertadas.add((Alerta) args[0]);
                        return 1;
                    }
                    if (metodo.getReturnType() == List.class) return List.of();
                    if (metodo.getReturnType() == int.class) return 0;
                    return null;
                });
        InventarioDAO inventarioDAO = (InventarioDAO) Proxy.newProxyInstance(
                InventarioDAO.class.getClassLoader(), new Class[]{InventarioDAO.class},
                (proxy, metodo, args) -> metodo.getReturnType() == List.class ? List.of() : null);
        CuentaPorCobrarDAO cuentaDAO = (CuentaPorCobrarDAO) Proxy.newProxyInstance(
                CuentaPorCobrarDAO.class.getClassLoader(), new Class[]{CuentaPorCobrarDAO.class},
                (proxy, metodo, args) -> metodo.getReturnType() == List.class ? List.of() : null);
        PrestamoDAO prestamoDAO = (PrestamoDAO) Proxy.newProxyInstance(
                PrestamoDAO.class.getClassLoader(), new Class[]{PrestamoDAO.class},
                (proxy, metodo, args) -> {
                    if ("listarCuotasPendientes".equals(metodo.getName())) return cuotas;
                    if (metodo.getReturnType() == List.class) return List.of();
                    if (metodo.getReturnType() == int.class) return 0;
                    return null;
                });

        new AlertaService(alertaDAO, inventarioDAO, cuentaDAO, prestamoDAO, null)
                .regenerarAlertas();

        assertEquals(3, insertadas.size(), "una vencida y dos por vencer");
        assertEquals(1, insertadas.stream()
                .filter(a -> "PRESTAMO_CUOTA_VENCIDA".equals(a.getTipo())).count());
        assertEquals(2, insertadas.stream()
                .filter(a -> "PRESTAMO_CUOTA_PROXIMA".equals(a.getTipo())).count());
        assertTrue(insertadas.stream().anyMatch(a -> a.getReferenciaId() == 1));
        assertTrue(insertadas.stream().anyMatch(a -> a.getReferenciaId() == 2));
        assertTrue(insertadas.stream().anyMatch(a -> a.getReferenciaId() == 3));
        assertFalse(insertadas.stream().anyMatch(a -> a.getReferenciaId() == 4));
        assertFalse(insertadas.stream().anyMatch(a -> a.getReferenciaId() == 5));
    }

    private static Object[] fila(int id, LocalDate vencimiento, String falta) {
        BigDecimal monto = new BigDecimal(falta);
        return new Object[]{id, 1, "Banco", id, vencimiento, monto,
                BigDecimal.ZERO, monto};
    }
}
