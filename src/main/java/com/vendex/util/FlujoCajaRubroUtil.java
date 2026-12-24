package com.vendex.util;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Clasifica los movimientos de caja en rubros del flujo de caja. El signo del
 * movimiento sigue la regla de {@code CajaService}: solo {@code INGRESO} suma;
 * {@code EGRESO}, {@code RETIRO}, {@code AJUSTE} y cualquier otro tipo restan.
 *
 * <p>Los movimientos manuales no guardan referencias estructuradas en las
 * bases reales, por eso el rubro se apoya primero en {@code referencia_tipo} y
 * luego en palabras clave de la descripción. La suma de ingresos y egresos no
 * depende del rubro, así el saldo siempre cuadra con los cierres de caja.</p>
 */
public final class FlujoCajaRubroUtil {

    public static final String APERTURA = "Apertura de caja";
    public static final String VENTAS_EFECTIVO = "Ventas en efectivo";
    public static final String COBROS = "Cobros";
    public static final String OTROS_INGRESOS = "Otros ingresos";
    public static final String GASTOS = "Gastos";
    public static final String PAGOS_PROVEEDORES = "Pagos a proveedores";
    public static final String CUOTAS = "Cuotas";
    public static final String NOTAS_CREDITO = "Notas de crédito";
    public static final String NOTAS_DEBITO = "Notas de débito";
    public static final String RETIROS = "Retiros";
    public static final String AJUSTES = "Ajustes";

    /** Orden de presentación de rubros en totales y exportaciones. */
    public static final List<String> ORDEN = List.of(
            APERTURA, VENTAS_EFECTIVO, COBROS, OTROS_INGRESOS, NOTAS_DEBITO,
            GASTOS, PAGOS_PROVEEDORES, CUOTAS, NOTAS_CREDITO, RETIROS, AJUSTES);

    private FlujoCajaRubroUtil() {
    }

    /** Indica si el tipo suma al saldo (regla del arqueo de caja). */
    public static boolean esIngreso(String tipo) {
        return "INGRESO".equals(texto(tipo));
    }

    /** Rubro del movimiento según tipo, referencia y descripción. */
    public static String clasificar(String tipo, String descripcion, String referenciaTipo) {
        String t = texto(tipo);
        String ref = texto(referenciaTipo);
        if ("RETIRO".equals(t)) return RETIROS;
        if ("AJUSTE".equals(t)) return AJUSTES;
        if ("NOTA_CREDITO".equals(ref)) return NOTAS_CREDITO;
        if ("NOTA_DEBITO".equals(ref)) return NOTAS_DEBITO;

        String d = normalizar(descripcion);
        if (d.startsWith("NC ") || d.startsWith("NOTA DE CREDITO")) return NOTAS_CREDITO;
        if (d.startsWith("ND ") || d.startsWith("NOTA DE DEBITO")) return NOTAS_DEBITO;

        if ("INGRESO".equals(t)) {
            if (contiene(d, "COBRO", "ABONO", "RECIBO", "ADELANTO", "PAGO CLIENTE", "CUOTA")) {
                return COBROS;
            }
            if (contiene(d, "INICIO", "APERTURA", "FONDO", "APORTE")) {
                return OTROS_INGRESOS;
            }
            return VENTAS_EFECTIVO;
        }

        // EGRESO (o tipo legado que resta): primero cuotas de préstamo y luego
        // pagos a proveedores; el resto son gastos operativos.
        if (contiene(d, "PRESTAMO", "CUOTA")) return CUOTAS;
        if (contiene(d, "PROVEEDOR", "DISTRIBUIDOR", "FACTURA", "COMPRA", "ABONO")) {
            return PAGOS_PROVEEDORES;
        }
        return GASTOS;
    }

    private static String texto(String valor) {
        return valor != null ? valor.trim().toUpperCase(Locale.ROOT) : "";
    }

    private static String normalizar(String valor) {
        if (valor == null) return "";
        String sinAcentos = Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return sinAcentos.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean contiene(String texto, String... claves) {
        for (String clave : claves) {
            if (texto.contains(clave)) return true;
        }
        return false;
    }
}
