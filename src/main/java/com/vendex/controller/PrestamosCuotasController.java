package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.PrestamosCuotasReporteDAO;
import com.vendex.model.PrestamoCuotaReporteItem;
import com.vendex.model.PrestamosCuotasReporte;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.util.PermisosReporte;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reporte financiero de préstamos y cuotas (solo lectura). Muestra los
 * préstamos no eliminados con cuotas pagadas/pendientes, saldo y próximo
 * vencimiento, y permite ver el detalle de cuotas pendientes de préstamos
 * activos clasificadas como vencidas o por vencer (hasta 2 días) con la misma
 * regla que las alertas de cuotas.
 */
public class PrestamosCuotasController extends ReporteBaseController<PrestamoCuotaReporteItem> {

    private final PrestamosCuotasReporteDAO dao;

    private ComboBox<OpcionModo> cmbModo;
    private DatePicker dpCorte;

    private volatile String modoFiltro = "PRESTAMOS";
    private volatile PrestamosCuotasReporte ultimoReporte;
    private volatile boolean accesoDenegado;

    private record OpcionModo(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public PrestamosCuotasController() {
        this(AppContext.getInstance());
    }

    public PrestamosCuotasController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.prestamosCuotasReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Préstamos y cuotas";
    }

    @Override
    protected String icono() {
        return "fas-coins";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por entidad, estado o situación";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return false;
    }

    @Override
    protected boolean usaRangoFechas() {
        return false;
    }

    @Override
    protected PresetFecha presetPorDefecto() {
        return PresetFecha.HOY;
    }

    @Override
    protected List<ColumnaReporte<PrestamoCuotaReporteItem>> columnas() {
        List<ColumnaReporte<PrestamoCuotaReporteItem>> cols = new ArrayList<>();
        if ("CUOTAS".equals(modoFiltro)) {
            cols.add(ColumnaReporte.texto("Entidad", 185, PrestamoCuotaReporteItem::getEntidad));
            cols.add(ColumnaReporte.entero("Préstamo", 80, PrestamoCuotaReporteItem::getPrestamoId));
            cols.add(ColumnaReporte.entero("Cuota", 65, PrestamoCuotaReporteItem::getNumeroCuota));
            cols.add(ColumnaReporte.fecha("Vencimiento", 100,
                    PrestamoCuotaReporteItem::getFechaVencimiento));
            cols.add(ColumnaReporte.moneda("Monto", 105, PrestamoCuotaReporteItem::getMonto));
            cols.add(ColumnaReporte.moneda("Pagado", 105, PrestamoCuotaReporteItem::getMontoPagado));
            cols.add(ColumnaReporte.moneda("Falta", 105, PrestamoCuotaReporteItem::getFalta));
            cols.add(ColumnaReporte.texto("Estado", 95, PrestamoCuotaReporteItem::getEstadoCuota));
            cols.add(ColumnaReporte.texto("Situación", 100, PrestamoCuotaReporteItem::getSituacion));
        } else {
            cols.add(ColumnaReporte.texto("Entidad", 170, PrestamoCuotaReporteItem::getEntidad));
            cols.add(ColumnaReporte.texto("Estado", 80, PrestamoCuotaReporteItem::getEstadoPrestamo));
            cols.add(ColumnaReporte.moneda("Principal", 105, PrestamoCuotaReporteItem::getPrincipal));
            cols.add(ColumnaReporte.texto("Tasa %", 75,
                    i -> i.getTasaPct().stripTrailingZeros().toPlainString() + "%"));
            cols.add(ColumnaReporte.texto("Periodicidad", 95,
                    PrestamoCuotaReporteItem::getPeriodicidad));
            cols.add(ColumnaReporte.moneda("Cuota", 105, PrestamoCuotaReporteItem::getCuotaMonto));
            cols.add(ColumnaReporte.entero("Pagadas", 70, PrestamoCuotaReporteItem::getPagadas));
            cols.add(ColumnaReporte.entero("Pendientes", 80, PrestamoCuotaReporteItem::getPendientes));
            cols.add(ColumnaReporte.moneda("Saldo", 110, PrestamoCuotaReporteItem::getSaldo));
            cols.add(ColumnaReporte.texto("Próx. cuota", 85,
                    i -> i.getProximaCuota() > 0 ? String.valueOf(i.getProximaCuota()) : "-"));
            cols.add(ColumnaReporte.fecha("Próx. vencimiento", 115,
                    PrestamoCuotaReporteItem::getProximoVencimiento));
            cols.add(ColumnaReporte.moneda("Falta próx.", 100,
                    PrestamoCuotaReporteItem::getFaltaProxima));
            cols.add(ColumnaReporte.entero("Vencidas", 75,
                    PrestamoCuotaReporteItem::getVencidas));
            cols.add(ColumnaReporte.entero("Por vencer", 85,
                    PrestamoCuotaReporteItem::getPorVencer));
        }
        return cols;
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbModo = new ComboBox<>();
        cmbModo.setPrefWidth(170);
        cmbModo.getItems().setAll(
                new OpcionModo("PRESTAMOS", "Préstamos"),
                new OpcionModo("CUOTAS", "Cuotas pendientes"));
        cmbModo.setValue(cmbModo.getItems().get(0));
        cmbModo.setOnAction(e -> {
            OpcionModo opcion = cmbModo.getValue();
            String nueva = opcion != null ? opcion.valor() : "PRESTAMOS";
            if (nueva.equals(modoFiltro) && ultimoReporte != null) return;
            modoFiltro = nueva;
            ultimoReporte = null;
            reconstruirColumnas();
            recargar();
        });

        dpCorte = new DatePicker();
        dpCorte.setPrefWidth(140);
        dpCorte.setValue(dpHasta.getValue() != null ? dpHasta.getValue() : LocalDate.now());
        dpCorte.setOnAction(e -> {
            sincronizarCorte();
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Ver:"), cmbModo,
                new Label("Fecha de corte:"), dpCorte));
    }

    private void sincronizarCorte() {
        LocalDate corte = dpCorte.getValue();
        if (corte == null) return;
        dpDesde.setValue(corte);
        dpHasta.setValue(corte);
    }

    @Override
    protected PaginaReporte<PrestamoCuotaReporteItem> consultar(ReporteFiltro filtro) {
        if (!PermisosReporte.puedeVerFinanciero()) {
            accesoDenegado = true;
            ultimoReporte = new PrestamosCuotasReporte();
            ultimoReporte.setModo(modoFiltro);
            return PaginaReporte.vacia(Math.max(1, filtro.pagina()),
                    Math.max(1, filtro.tamano()));
        }
        accesoDenegado = false;
        LocalDate corte = filtro.hasta() != null ? filtro.hasta()
                : (dpCorte != null && dpCorte.getValue() != null
                        ? dpCorte.getValue() : LocalDate.now());
        PrestamosCuotasReporte reporte = dao.cargar(corte);
        ultimoReporte = reporte;

        boolean porCuotas = "CUOTAS".equals(modoFiltro);
        List<PrestamoCuotaReporteItem> todos = porCuotas
                ? reporte.getCuotas() : reporte.getPrestamos();
        if (todos == null) todos = List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<PrestamoCuotaReporteItem> filtrados = new ArrayList<>();
        for (PrestamoCuotaReporteItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto, porCuotas)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<PrestamoCuotaReporteItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(PrestamoCuotaReporteItem item, String texto,
                                    boolean porCuotas) {
        if (contiene(item.getEntidad(), texto)) return true;
        if (porCuotas) {
            return contiene(item.getEstadoCuota(), texto)
                    || contiene(item.getSituacion(), texto)
                    || String.valueOf(item.getNumeroCuota()).contains(texto)
                    || String.valueOf(item.getPrestamoId()).contains(texto);
        }
        return contiene(item.getEstadoPrestamo(), texto)
                || contiene(item.getPeriodicidad(), texto)
                || String.valueOf(item.getPrestamoId()).contains(texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<PrestamoCuotaReporteItem> items) {
        if (accesoDenegado) return "Se requiere el permiso REPORTE_FINANCIERO.";
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<PrestamoCuotaReporteItem> items) {
        if (accesoDenegado) return "Se requiere el permiso REPORTE_FINANCIERO.";
        return resumen(ultimoReporte);
    }

    private String resumen(PrestamosCuotasReporte reporte) {
        if (reporte == null) return "";
        String base = "Préstamos: " + reporte.getTotalPrestamos()
                + " (activos " + reporte.getPrestamosActivos() + ")"
                + "  ·  Saldo pendiente: " + money(reporte.getSaldoPendiente())
                + "  ·  Cuotas vencidas: " + reporte.getCuotasVencidas()
                + " (" + money(reporte.getMontoVencido()) + ")"
                + "  ·  Cuotas por vencer (≤ " + com.vendex.util.AlertaCuotaUtil.DIAS_PROXIMA
                + " días): " + reporte.getCuotasPorVencer()
                + " (" + money(reporte.getMontoPorVencer()) + ")";
        if ("CUOTAS".equals(modoFiltro)) {
            base += "  ·  Cuotas pendientes de préstamos activos: " + reporte.getCuotas().size();
        }
        return base;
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
        return "Modo: " + ("CUOTAS".equals(modoFiltro)
                ? "Cuotas pendientes de préstamos activos" : "Préstamos")
                + " · Cuotas vencidas si vencen antes del corte;"
                + " por vencer si vencen dentro de "
                + com.vendex.util.AlertaCuotaUtil.DIAS_PROXIMA + " días (igual que alertas)";
    }
}
