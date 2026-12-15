package com.vendex.reportes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;

/**
 * Definición de una columna de reporte. Con esto un reporte nuevo solo declara
 * su consulta y la lista de columnas; la tabla, el formato y la exportación los
 * arma {@link ReporteBaseController}.
 */
public record ColumnaReporte<T>(String titulo, double ancho, Tipo tipo, Function<T, ?> valor) {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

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

    /** Texto de presentación de un valor según el tipo de columna. */
    public static String formatear(Object valor, Tipo tipo) {
        if (valor == null) return "";
        return switch (tipo) {
            case MONEDA -> {
                BigDecimal numero = valor instanceof BigDecimal b
                        ? b : BigDecimal.valueOf(((Number) valor).doubleValue());
                yield "$" + numero.setScale(2, RoundingMode.HALF_UP);
            }
            case ENTERO -> valor instanceof Number n ? String.valueOf(n.longValue()) : String.valueOf(valor);
            case FECHA -> valor instanceof LocalDateTime f
                    ? f.toLocalDate().format(FECHA) : ((LocalDate) valor).format(FECHA);
            case FECHA_HORA -> valor instanceof LocalDateTime f
                    ? f.format(FECHA_HORA) : ((LocalDate) valor).atStartOfDay().format(FECHA_HORA);
            case TEXTO -> String.valueOf(valor);
        };
    }

    /** Alineación CSS para la celda de la tabla JavaFX. */
    public static String alineacion(Tipo tipo) {
        return switch (tipo) {
            case MONEDA, ENTERO -> "-fx-alignment: CENTER_RIGHT;";
            case FECHA, FECHA_HORA -> "-fx-alignment: CENTER;";
            case TEXTO -> "-fx-alignment: CENTER_LEFT;";
        };
    }
}
