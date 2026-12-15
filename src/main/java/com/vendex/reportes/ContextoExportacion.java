package com.vendex.reportes;

import com.vendex.model.Empresa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Datos de contexto que acompañan a cualquier exportación de reporte:
 * encabezado de empresa, período, sucursal, filtro aplicado y usuario.
 */
public record ContextoExportacion(
        String titulo,
        LocalDate desde,
        LocalDate hasta,
        String sucursal,
        String filtro,
        String usuario,
        LocalDateTime generadoEn,
        Empresa empresa) {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public ContextoExportacion {
        generadoEn = generadoEn != null ? generadoEn : LocalDateTime.now();
    }

    public String periodo() {
        if (desde == null && hasta == null) return "Todos los registros";
        if (desde != null && hasta != null && desde.equals(hasta)) return FECHA.format(desde);
        String inicio = desde != null ? FECHA.format(desde) : "inicio";
        String fin = hasta != null ? FECHA.format(hasta) : "hoy";
        return inicio + " al " + fin;
    }

    public String generado() {
        return usuario != null && !usuario.isBlank()
                ? usuario + " · " + FECHA_HORA.format(generadoEn)
                : FECHA_HORA.format(generadoEn);
    }

    /** Línea de filtros: período, sucursal y búsqueda libre cuando existen. */
    public String filtros() {
        StringBuilder sb = new StringBuilder("Período: ").append(periodo());
        if (sucursal != null && !sucursal.isBlank()) sb.append("   ·   Sucursal: ").append(sucursal);
        if (filtro != null && !filtro.isBlank()) sb.append("   ·   Filtro: ").append(filtro.trim());
        return sb.toString();
    }
}
