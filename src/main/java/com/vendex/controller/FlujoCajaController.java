package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.FlujoCajaReporteDAO;
import com.vendex.model.FlujoCajaMovimiento;
import com.vendex.model.FlujoCajaReporte;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.util.FlujoCajaRubroUtil;
import com.vendex.util.PermisosReporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Flujo de caja por período: aperturas y movimientos de cada sesión de caja
 * clasificados por rubro (ventas en efectivo, cobros, gastos, pagos a
 * proveedores, cuotas, retiros, ajustes, etc.) con saldo acumulado. El saldo
 * final coincide con los cierres de caja del período. Solo lectura.
 */
public class FlujoCajaController extends ReporteBaseController<FlujoCajaMovimiento> {

    private final FlujoCajaReporteDAO dao;

    private volatile FlujoCajaReporte ultimoReporte;
    private volatile boolean accesoDenegado;

    public FlujoCajaController() {
        this(AppContext.getInstance());
    }

    public FlujoCajaController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.flujoCajaReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Flujo de caja";
    }

    @Override
    protected String icono() {
        return "fas-exchange-alt";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por rubro, descripción, tipo, usuario o sesión";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
    }

    @Override
    protected PresetFecha presetPorDefecto() {
        return PresetFecha.ESTE_MES;
    }

    @Override
    protected List<ColumnaReporte<FlujoCajaMovimiento>> columnas() {
        return List.of(
                ColumnaReporte.fechaHora("Fecha", 135, FlujoCajaMovimiento::getFecha),
                ColumnaReporte.entero("Sesión", 65, FlujoCajaMovimiento::getSesionId),
                ColumnaReporte.texto("Tipo", 85, FlujoCajaMovimiento::getTipo),
                ColumnaReporte.texto("Rubro", 145, FlujoCajaMovimiento::getRubro),
                ColumnaReporte.texto("Descripción", 250, FlujoCajaMovimiento::getDescripcion),
                ColumnaReporte.texto("Referencia", 115, FlujoCajaMovimiento::getReferencia),
                ColumnaReporte.moneda("Ingreso", 95, FlujoCajaMovimiento::getIngreso),
                ColumnaReporte.moneda("Egreso", 95, FlujoCajaMovimiento::getEgreso),
                ColumnaReporte.moneda("Saldo acumulado", 115, FlujoCajaMovimiento::getSaldo),
                ColumnaReporte.texto("Usuario", 140, FlujoCajaMovimiento::getUsuario)
        );
    }

    @Override
    protected PaginaReporte<FlujoCajaMovimiento> consultar(ReporteFiltro filtro) {
        if (!PermisosReporte.puedeVerFinanciero()) {
            accesoDenegado = true;
            ultimoReporte = new FlujoCajaReporte();
            return PaginaReporte.vacia(Math.max(1, filtro.pagina()),
                    Math.max(1, filtro.tamano()));
        }
        accesoDenegado = false;
        FlujoCajaReporte reporte = dao.cargar(filtro.desde(), filtro.hasta(),
                filtro.sucursalId());
        ultimoReporte = reporte;

        List<FlujoCajaMovimiento> todos = reporte.getMovimientos() != null
                ? reporte.getMovimientos() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<FlujoCajaMovimiento> filtrados = new ArrayList<>();
        for (FlujoCajaMovimiento item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<FlujoCajaMovimiento> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(FlujoCajaMovimiento item, String texto) {
        return contiene(item.getRubro(), texto)
                || contiene(item.getDescripcion(), texto)
                || contiene(item.getTipo(), texto)
                || contiene(item.getUsuario(), texto)
                || contiene(item.getSucursal(), texto)
                || contiene(item.getReferencia(), texto)
                || String.valueOf(item.getSesionId()).contains(texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<FlujoCajaMovimiento> items) {
        if (accesoDenegado) return "Se requiere el permiso REPORTE_FINANCIERO.";
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<FlujoCajaMovimiento> items) {
        if (accesoDenegado) return "Se requiere el permiso REPORTE_FINANCIERO.";
        return resumen(ultimoReporte);
    }

    private static String resumen(FlujoCajaReporte reporte) {
        if (reporte == null) return "";
        String base = "Sesiones: " + reporte.getSesiones()
                + " (cerradas " + reporte.getSesionesCerradas() + ")"
                + "  ·  Aperturas: " + money(reporte.getTotalAperturas())
                + "  ·  Ingresos: " + money(reporte.getTotalIngresos())
                + "  ·  Egresos: " + money(reporte.getTotalEgresos())
                + "  ·  Retiros: " + money(reporte.getTotalRetiros())
                + "  ·  Ajustes: " + money(reporte.getTotalAjustes())
                + "  ·  Neto movimientos: " + money(reporte.getNetoMovimientos())
                + "  ·  Saldo final: " + money(reporte.getSaldoFinal())
                + "  ·  Cierres de caja: " + money(reporte.getSaldoSegunCierres())
                + (reporte.isCuadra()
                        ? " (cuadra)"
                        : " (diferencia " + money(reporte.getDiferenciaCierres()) + ")");
        String rubros = rubrosResumen(reporte);
        return rubros.isEmpty() ? base : base + "  ·  " + rubros;
    }

    private static String rubrosResumen(FlujoCajaReporte reporte) {
        List<String> partes = new ArrayList<>();
        agregarRubro(partes, reporte, FlujoCajaRubroUtil.VENTAS_EFECTIVO, "Ventas");
        agregarRubro(partes, reporte, FlujoCajaRubroUtil.COBROS, "Cobros");
        agregarRubro(partes, reporte, FlujoCajaRubroUtil.OTROS_INGRESOS, "Otros ingresos");
        agregarRubro(partes, reporte, FlujoCajaRubroUtil.GASTOS, "Gastos");
        agregarRubro(partes, reporte, FlujoCajaRubroUtil.PAGOS_PROVEEDORES, "Proveedores");
        agregarRubro(partes, reporte, FlujoCajaRubroUtil.CUOTAS, "Cuotas");
        agregarRubro(partes, reporte, FlujoCajaRubroUtil.RETIROS, "Retiros");
        agregarRubro(partes, reporte, FlujoCajaRubroUtil.AJUSTES, "Ajustes");
        return String.join(" · ", partes);
    }

    private static void agregarRubro(List<String> partes, FlujoCajaReporte reporte,
                                     String rubro, String etiqueta) {
        BigDecimal valor = reporte.getTotalRubro(rubro);
        if (valor != null && valor.signum() != 0) {
            partes.add(etiqueta + " " + money(valor));
        }
    }

    private static String money(BigDecimal valor) {
        BigDecimal numero = (valor != null ? valor : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        return numero.signum() < 0
                ? "-$" + numero.abs().toPlainString()
                : "$" + numero.toPlainString();
    }

    @Override
    protected String descripcionFiltroExportacion() {
        return "Flujo de caja por sesiones iniciadas en el período · "
                + "Incluye apertura de cada sesión · "
                + "INGRESO suma; EGRESO, RETIRO y AJUSTE restan (regla de caja) · "
                + "Los rubros se infieren por referencia y descripción";
    }
}
