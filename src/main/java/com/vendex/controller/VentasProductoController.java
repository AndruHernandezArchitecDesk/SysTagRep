package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.VentasProductoReporteDAO;
import com.vendex.model.VentasProductoItem;
import com.vendex.model.VentasProductoReporte;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Ventas por producto, marca y grupo: cantidad vendida y monto sin IVA neto
 * de notas de crédito, con ranking de más y menos vendidos.
 */
public class VentasProductoController extends ReporteBaseController<VentasProductoItem> {

    private final VentasProductoReporteDAO dao;

    private ComboBox<OpcionAgrupacion> cmbAgrupacion;
    private ComboBox<OpcionOrden> cmbOrden;

    private volatile String agrupacionFiltro = "PRODUCTO";
    private volatile String ordenFiltro = "DESC";
    private volatile VentasProductoReporte ultimoReporte;

    private record OpcionAgrupacion(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    private record OpcionOrden(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public VentasProductoController() {
        this(AppContext.getInstance());
    }

    public VentasProductoController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.ventasProductoReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Ventas por producto, marca y grupo";
    }

    @Override
    protected String icono() {
        return "fas-chart-bar";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por código o descripción";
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
    protected List<ColumnaReporte<VentasProductoItem>> columnas() {
        List<ColumnaReporte<VentasProductoItem>> cols = new ArrayList<>();
        cols.add(ColumnaReporte.entero("#", 45, VentasProductoItem::getPosicion));
        cols.add(ColumnaReporte.texto("Código", 100, VentasProductoItem::getCodigo));
        cols.add(ColumnaReporte.texto("Descripción", 300, VentasProductoItem::getDescripcion));
        cols.add(ColumnaReporte.entero("Unidades", 90, VentasProductoItem::getUnidades));
        cols.add(ColumnaReporte.moneda("Venta", 120, VentasProductoItem::getVenta));
        return cols;
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbAgrupacion = new ComboBox<>();
        cmbAgrupacion.setPrefWidth(130);
        cmbAgrupacion.getItems().setAll(
                new OpcionAgrupacion("PRODUCTO", "Producto"),
                new OpcionAgrupacion("MARCA", "Marca"),
                new OpcionAgrupacion("GRUPO", "Grupo"));
        cmbAgrupacion.setValue(cmbAgrupacion.getItems().get(0));
        cmbAgrupacion.setOnAction(e -> {
            OpcionAgrupacion opcion = cmbAgrupacion.getValue();
            String nueva = opcion != null ? opcion.valor() : "PRODUCTO";
            if (nueva.equals(agrupacionFiltro) && ultimoReporte != null) return;
            agrupacionFiltro = nueva;
            ultimoReporte = null;
            recargar();
        });

        cmbOrden = new ComboBox<>();
        cmbOrden.setPrefWidth(150);
        cmbOrden.getItems().setAll(
                new OpcionOrden("DESC", "Más vendidos"),
                new OpcionOrden("ASC", "Menos vendidos"));
        cmbOrden.setValue(cmbOrden.getItems().get(0));
        cmbOrden.setOnAction(e -> {
            OpcionOrden opcion = cmbOrden.getValue();
            String nueva = opcion != null ? opcion.valor() : "DESC";
            if (nueva.equals(ordenFiltro) && ultimoReporte != null) return;
            ordenFiltro = nueva;
            ultimoReporte = null;
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Agrupar por:"), cmbAgrupacion,
                new Label("Ranking:"), cmbOrden));
    }

    @Override
    protected PaginaReporte<VentasProductoItem> consultar(ReporteFiltro filtro) {
        VentasProductoReporte reporte = dao.cargar(filtro.sucursalId(), filtro.desde(),
                filtro.hasta(), agrupacionFiltro, ordenFiltro);
        ultimoReporte = reporte;

        List<VentasProductoItem> todos = reporte.getItems() != null
                ? reporte.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<VentasProductoItem> filtrados = new ArrayList<>();
        for (VentasProductoItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<VentasProductoItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(VentasProductoItem item, String texto) {
        return contiene(item.getCodigo(), texto)
                || contiene(item.getDescripcion(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<VentasProductoItem> items) {
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<VentasProductoItem> items) {
        return resumen(ultimoReporte);
    }

    private static String resumen(VentasProductoReporte reporte) {
        if (reporte == null) return "";
        String etiquetaRegistros = switch (reporte.getAgrupacion()) {
            case "MARCA" -> "Marcas";
            case "GRUPO" -> "Grupos";
            default -> "Productos";
        };
        String etiquetaAgrupacion = switch (reporte.getAgrupacion()) {
            case "MARCA" -> "Marca";
            case "GRUPO" -> "Grupo";
            default -> "Producto";
        };
        return etiquetaRegistros + ": " + reporte.getRegistros()
                + "  ·  Unidades vendidas: " + reporte.getTotalUnidades()
                + "  ·  Venta neta: " + money(reporte.getTotalVenta())
                + "  ·  Agrupación: " + etiquetaAgrupacion
                + "  ·  Ranking: " + ("ASC".equals(reporte.getOrden())
                        ? "Menos vendidos" : "Más vendidos");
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
        String etiqueta = switch (agrupacionFiltro) {
            case "MARCA" -> "Marca";
            case "GRUPO" -> "Grupo";
            default -> "Producto";
        };
        String ranking = "ASC".equals(ordenFiltro) ? "Menos vendidos" : "Más vendidos";
        return "Agrupación: " + etiqueta
                + " · Ranking: " + ranking
                + " · Venta sin IVA neta de notas de crédito";
    }
}
