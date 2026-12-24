package com.vendex.remote;

import com.vendex.dao.PrestamosCuotasReporteDAO;
import com.vendex.model.PrestamoCuotaReporteItem;
import com.vendex.model.PrestamosCuotasReporte;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST del reporte de préstamos y cuotas. */
public class PrestamosCuotasReporteDAORest implements PrestamosCuotasReporteDAO {

    private final RestClient rest;

    public PrestamosCuotasReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public PrestamosCuotasReporte cargar(LocalDate fechaCorte) {
        LocalDate corte = fechaCorte != null ? fechaCorte : LocalDate.now();
        PrestamosCuotasReporte reporte = new PrestamosCuotasReporte();
        reporte.setFechaCorte(corte);
        try {
            var resp = rest.get("/api/reportes/prestamos-cuotas?corte=" + corte, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            reporte.setFechaCorte(fecha(mapa.get("fechaCorte"), corte));
            reporte.setTotalPrestamos(entero(mapa.get("totalPrestamos"), 0));
            reporte.setPrestamosActivos(entero(mapa.get("prestamosActivos"), 0));
            reporte.setCuotasVencidas(entero(mapa.get("cuotasVencidas"), 0));
            reporte.setMontoVencido(decimal(mapa.get("montoVencido")));
            reporte.setCuotasPorVencer(entero(mapa.get("cuotasPorVencer"), 0));
            reporte.setMontoPorVencer(decimal(mapa.get("montoPorVencer")));
            reporte.setSaldoPendiente(decimal(mapa.get("saldoPendiente")));

            List<PrestamoCuotaReporteItem> prestamos = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("prestamos"))) {
                PrestamoCuotaReporteItem item = new PrestamoCuotaReporteItem();
                item.setPrestamoId(entero(m.get("prestamoId"), 0));
                item.setEntidad(texto(m.get("entidad")));
                item.setEstadoPrestamo(texto(m.get("estadoPrestamo")));
                item.setPrincipal(decimal(m.get("principal")));
                item.setTasaPct(decimal(m.get("tasaPct")));
                item.setPeriodicidad(texto(m.get("periodicidad")));
                item.setCuotaMonto(decimal(m.get("cuotaMonto")));
                item.setTotalAPagar(decimal(m.get("totalAPagar")));
                item.setTotalInteres(decimal(m.get("totalInteres")));
                item.setTotalCuotas(entero(m.get("totalCuotas"), 0));
                item.setPagadas(entero(m.get("pagadas"), 0));
                item.setPendientes(entero(m.get("pendientes"), 0));
                item.setSaldo(decimal(m.get("saldo")));
                item.setProximaCuota(entero(m.get("proximaCuota"), 0));
                item.setProximoVencimiento(fecha(m.get("proximoVencimiento"), null));
                item.setFaltaProxima(decimalOpcional(m.get("faltaProxima")));
                item.setFechaInicio(fecha(m.get("fechaInicio"), null));
                item.setFechaRegistro(fechaHora(m.get("fechaRegistro")));
                item.setVencidas(entero(m.get("vencidas"), 0));
                item.setPorVencer(entero(m.get("porVencer"), 0));
                prestamos.add(item);
            }
            reporte.setPrestamos(prestamos);

            List<PrestamoCuotaReporteItem> cuotas = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("cuotas"))) {
                PrestamoCuotaReporteItem item = new PrestamoCuotaReporteItem();
                item.setCuotaId(entero(m.get("cuotaId"), 0));
                item.setPrestamoId(entero(m.get("prestamoId"), 0));
                item.setEntidad(texto(m.get("entidad")));
                item.setNumeroCuota(entero(m.get("numeroCuota"), 0));
                item.setFechaVencimiento(fecha(m.get("fechaVencimiento"), null));
                item.setMonto(decimal(m.get("monto")));
                item.setMontoPagado(decimal(m.get("montoPagado")));
                item.setFalta(decimal(m.get("falta")));
                item.setEstadoCuota(texto(m.get("estadoCuota")));
                item.setSituacion(texto(m.get("situacion")));
                cuotas.add(item);
            }
            reporte.setCuotas(cuotas);
        } catch (Exception e) {
            return reporte;
        }
        return reporte;
    }

    private static List<Map<?, ?>> mapas(Object valor) {
        List<Map<?, ?>> lista = new ArrayList<>();
        if (valor instanceof List<?> items) {
            for (Object o : items) {
                if (o instanceof Map<?, ?> m) lista.add(m);
            }
        }
        return lista;
    }

    private static String texto(Object o) {
        return o != null ? String.valueOf(o) : "";
    }

    private static int entero(Object o, int defecto) {
        if (o instanceof Number n) return n.intValue();
        try {
            return o != null ? Integer.parseInt(String.valueOf(o)) : defecto;
        } catch (NumberFormatException e) {
            return defecto;
        }
    }

    private static BigDecimal decimal(Object o) {
        if (o instanceof BigDecimal b) return b;
        if (o == null) return BigDecimal.ZERO;
        try {
            return new BigDecimal(String.valueOf(o));
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static BigDecimal decimalOpcional(Object o) {
        if (o == null) return null;
        return decimal(o);
    }

    private static LocalDate fecha(Object o, LocalDate defecto) {
        if (o == null) return defecto;
        try {
            String valor = String.valueOf(o);
            return valor.isBlank() ? defecto : LocalDate.parse(valor);
        } catch (Exception e) {
            return defecto;
        }
    }

    private static LocalDateTime fechaHora(Object o) {
        if (o == null) return null;
        try {
            String valor = String.valueOf(o);
            if (valor.isBlank()) return null;
            try {
                return LocalDateTime.parse(valor);
            } catch (Exception e) {
                return LocalDate.parse(valor).atStartOfDay();
            }
        } catch (Exception e) {
            return null;
        }
    }
}
