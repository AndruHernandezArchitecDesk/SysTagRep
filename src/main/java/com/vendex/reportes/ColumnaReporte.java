package com.vendex.reportes;

import java.util.function.Function;

/**
 * Definición de una columna de reporte. Con esto un reporte nuevo solo declara
 * su consulta y la lista de columnas; la tabla y el formato los arma
 * {@link ReporteBaseController}.
 */
public record ColumnaReporte<T>(String titulo, double ancho, Tipo tipo, Function<T, ?> valor) {

    public enum Tipo {
        TEXTO, ENTERO, MONEDA, FECHA, FECHA_HORA
    }

    public static <T> ColumnaReporte<T> texto(String titulo, double ancho, Function<T, ?> valor) {
        return new ColumnaReporte<>(titulo, ancho, Tipo.TEXTO, valor);
    }

    public static <T> ColumnaReporte<T> entero(String titulo, double ancho, Function<T, ?> valor) {
        return new ColumnaReporte<>(titulo, ancho, Tipo.ENTERO, valor);
    }

    public static <T> ColumnaReporte<T> moneda(String titulo, double ancho, Function<T, ?> valor) {
        return new ColumnaReporte<>(titulo, ancho, Tipo.MONEDA, valor);
    }

    public static <T> ColumnaReporte<T> fecha(String titulo, double ancho, Function<T, ?> valor) {
        return new ColumnaReporte<>(titulo, ancho, Tipo.FECHA, valor);
    }

    public static <T> ColumnaReporte<T> fechaHora(String titulo, double ancho, Function<T, ?> valor) {
        return new ColumnaReporte<>(titulo, ancho, Tipo.FECHA_HORA, valor);
    }
}
