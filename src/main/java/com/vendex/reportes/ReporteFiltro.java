package com.vendex.reportes;

import java.time.LocalDate;

/** Filtros comunes de un reporte. La sucursal se incluye desde el inicio para multisucursal. */
public record ReporteFiltro(
        LocalDate desde,
        LocalDate hasta,
        String texto,
        Integer sucursalId,
        int pagina,
        int tamano) {
}
