package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.VentasVendedorReporteDAO;
import com.vendex.model.MetaVentaItem;
import com.vendex.model.VentasVendedorItem;
import com.vendex.model.VentasVendedorReporte;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Ventas por vendedor (usuario emisor de la factura) y cumplimiento de metas
 * diarias/semanales evaluadas con la misma lógica que las alertas.
 */
public class VentasVendedorController extends ReporteBaseController<VentasVendedorItem> {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final VentasVendedorReporteDAO dao;

    private TableView<MetaVentaItem> tblMetas;
    private Label lblResumenMetas;
    private final ObservableList<MetaVentaItem> datosMetas = FXCollections.observableArrayList();

    private volatile VentasVendedorReporte ultimoReporte;

    public VentasVendedorController() {
        this(AppContext.getInstance());
    }

    public VentasVendedorController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.ventasVendedorReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Ventas por vendedor y metas";
    }

    @Override
    protected String icono() {
        return "fas-user-tie";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar vendedor";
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
    protected List<ColumnaReporte<VentasVendedorItem>> columnas() {
        List<ColumnaReporte<VentasVendedorItem>> cols = new ArrayList<>();
        cols.add(ColumnaReporte.entero("#", 45, VentasVendedorItem::getPosicion));
        cols.add(ColumnaReporte.texto("Vendedor", 230, VentasVendedorItem::getVendedor));
        cols.add(ColumnaReporte.entero("Facturas", 80, VentasVendedorItem::getFacturas));
        cols.add(ColumnaReporte.moneda("Venta neta", 120, VentasVendedorItem::getVenta));
        cols.add(ColumnaReporte.moneda("Ticket prom.", 110, VentasVendedorItem::getTicketPromedio));
        return cols;
    }

    @Override
    protected void configurarCuerpo(VBox cuerpo) {
        tblMetas = new TableView<>(datosMetas);
        tblMetas.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tblMetas.setPlaceholder(new Label("No hay metas diarias o semanales activas configuradas en préstamos."));
        tblMetas.setPrefHeight(170);
        tblMetas.setMinHeight(130);

        tblMetas.getColumns().add(crearColumnaMeta("Entidad", 150,
                ColumnaReporte.Tipo.TEXTO, MetaVentaItem::getEntidad));
        tblMetas.getColumns().add(crearColumnaMeta("Tipo", 80,
                ColumnaReporte.Tipo.TEXTO, m -> "SEMANAL".equalsIgnoreCase(m.getPeriodicidad())
                        ? "Semanal" : "Diaria"));
        tblMetas.getColumns().add(crearColumnaMeta("Período", 165,
                ColumnaReporte.Tipo.TEXTO, VentasVendedorController::periodoMeta));
        tblMetas.getColumns().add(crearColumnaMeta("Ventas", 105,
                ColumnaReporte.Tipo.MONEDA, MetaVentaItem::getVentas));
        tblMetas.getColumns().add(crearColumnaMeta("Objetivo", 105,
                ColumnaReporte.Tipo.MONEDA, MetaVentaItem::getMeta));
        tblMetas.getColumns().add(crearColumnaMeta("Faltante", 105,
                ColumnaReporte.Tipo.MONEDA, MetaVentaItem::getFaltante));
        tblMetas.getColumns().add(crearColumnaMeta("Avance", 85,
                ColumnaReporte.Tipo.TEXTO,
                m -> m.getCumplimientoPct().setScale(2, RoundingMode.HALF_UP).toPlainString() + " %"));
        tblMetas.getColumns().add(crearColumnaMeta("Estado", 100,
                ColumnaReporte.Tipo.TEXTO, m -> m.isCumplida() ? "Cumplida" : "No cumplida"));

        lblResumenMetas = new Label("Metas: cargando...");
        lblResumenMetas.setStyle("-fx-font-weight: bold; -fx-padding: 4 2 4 2;");
        lblResumenMetas.setWrapText(true);

        VBox contenido = new VBox(6, lblResumenMetas, tblMetas);
        VBox.setVgrow(tblMetas, Priority.ALWAYS);
        TitledPane panel = new TitledPane("Cumplimiento de metas (misma lógica que Alertas)", contenido);
        panel.setCollapsible(false);
        panel.setPrefHeight(235);
        panel.setMinHeight(190);

        cuerpo.getChildren().add(panel);
    }

    private static <V> TableColumn<MetaVentaItem, V> crearColumnaMeta(
            String titulo, double ancho, ColumnaReporte.Tipo tipo,
            Function<MetaVentaItem, V> valor) {
        TableColumn<MetaVentaItem, V> columna = new TableColumn<>(titulo);
        columna.setPrefWidth(ancho);
        columna.setCellValueFactory(cd -> new SimpleObjectProperty<>(valor.apply(cd.getValue())));
        columna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(V item, boolean vacio) {
                super.updateItem(item, vacio);
                if (vacio || item == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                setText(ColumnaReporte.formatear(item, tipo));
                setStyle(ColumnaReporte.alineacion(tipo));
            }
        });
        return columna;
    }

    private static String periodoMeta(MetaVentaItem meta) {
        LocalDate desde = meta.getDesde();
        LocalDate hasta = meta.getHasta();
        if (desde == null && hasta == null) return "";
        if (desde == null) return hasta.format(FECHA);
        if (hasta == null || desde.equals(hasta)) return desde.format(FECHA);
        return desde.format(FECHA) + " - " + hasta.format(FECHA);
    }

    @Override
    protected PaginaReporte<VentasVendedorItem> consultar(ReporteFiltro filtro) {
        VentasVendedorReporte reporte = dao.cargar(filtro.sucursalId(), filtro.desde(),
                filtro.hasta());
        ultimoReporte = reporte;
        aplicarMetasAsync(reporte);

        List<VentasVendedorItem> todos = reporte.getItems() != null
                ? reporte.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<VentasVendedorItem> filtrados = new ArrayList<>();
        for (VentasVendedorItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<VentasVendedorItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private void aplicarMetasAsync(VentasVendedorReporte reporte) {
        Runnable aplicar = () -> aplicarMetas(reporte);
        if (Platform.isFxApplicationThread()) {
            aplicar.run();
            return;
        }
        try {
            Platform.runLater(aplicar);
        } catch (IllegalStateException e) {
            aplicar.run();
        }
    }

    private void aplicarMetas(VentasVendedorReporte reporte) {
        if (tblMetas == null) return;
        datosMetas.setAll(reporte != null && reporte.getMetas() != null
                ? reporte.getMetas() : List.of());
        if (lblResumenMetas != null) lblResumenMetas.setText(resumenMetas(reporte));
    }

    private static boolean coincide(VentasVendedorItem item, String texto) {
        return item.getVendedor() != null
                && item.getVendedor().toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<VentasVendedorItem> items) {
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<VentasVendedorItem> items) {
        String base = resumen(ultimoReporte);
        String metas = resumenMetas(ultimoReporte);
        return metas.isEmpty() ? base : base + "  ·  " + metas;
    }

    private static String resumen(VentasVendedorReporte reporte) {
        if (reporte == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("Vendedores: ").append(reporte.getVendedores())
                .append("  ·  Facturas: ").append(reporte.getTotalFacturas())
                .append("  ·  Venta neta: ").append(money(reporte.getTotalVenta()))
                .append("  ·  Ticket promedio: ").append(money(reporte.getTicketPromedio()));
        BigDecimal sinVendedor = reporte.getItems().stream()
                .filter(i -> i.getUsuarioId() == 0)
                .map(VentasVendedorItem::getVenta)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sinVendedor.signum() != 0) {
            sb.append("  ·  Sin vendedor: ").append(money(sinVendedor));
        }
        return sb.toString();
    }

    private static String resumenMetas(VentasVendedorReporte reporte) {
        if (reporte == null) return "";
        int total = reporte.getMetas().size();
        String ref = reporte.getFechaReferenciaMetas() != null
                ? reporte.getFechaReferenciaMetas().format(FECHA) : "";
        if (total == 0) {
            return "Sin metas activas configuradas en préstamos";
        }
        return "Metas activas: " + total
                + "  ·  Cumplidas: " + reporte.getMetasCumplidas()
                + "  ·  No cumplidas: " + reporte.getMetasNoCumplidas()
                + "  ·  Período anterior a " + ref
                + " (diaria = ayer; semanal = 7 días hasta ayer)"
                + "  ·  Sin filtro de sucursal, igual que Alertas";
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
        return "Venta neta sin IVA menos notas de crédito · Metas evaluadas con la lógica de Alertas";
    }
}
