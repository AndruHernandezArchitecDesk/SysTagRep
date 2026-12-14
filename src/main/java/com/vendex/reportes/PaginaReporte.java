package com.vendex.reportes;

import java.util.List;

/** Una página de resultados de reporte. */
public record PaginaReporte<T>(List<T> items, int total, int pagina, int tamano) {

    public PaginaReporte {
        items = items != null ? List.copyOf(items) : List.of();
    }

    public static <T> PaginaReporte<T> vacia(int pagina, int tamano) {
        return new PaginaReporte<>(List.of(), 0, pagina, tamano);
    }
}
