package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.UtilidadMargenReporteDAO;
import com.vendex.model.UtilidadMargenItem;
import com.vendex.model.UtilidadMargenReporte;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.MargenUtil;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.util.PermisosReporte;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Utilidad y margen por producto y por factura: venta neta (sin IVA y con
 * notas de crédito descontadas), costo de venta, utilidad y margen % con la
 * misma fórmula del asistente de IA. Restringido al dueño/administrador.
 */
public class UtilidadMargenController extends ReporteBaseController<UtilidadMargenItem> {

    private final UtilidadMargenReporteDAO dao;

    private ComboBox<OpcionModo> cmbModo;

    private volatile String modoFiltro = "PRODUCTO";
    private volatile UtilidadMargenReporte ultimoReporte;
    private volatile boolean accesoDenegado;

    private record OpcionModo(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public UtilidadMargenController() {
        this(AppContext.getInstance());
    }

    public UtilidadMargenController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.utilidadMargenReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Utilidad y margen";
    }

    @Override
    protected String icono() {
        return "fas-percentage";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por código, descripción, comprobante o cliente";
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
    protected List<ColumnaReporte<UtilidadMargenItem>> columnas() {
        List<ColumnaReporte<UtilidadMargenItem>> cols = new ArrayList<>();
        cols.add(ColumnaReporte.entero("#", 45, UtilidadMargenItem::getPosicion));
        if ("FACTURA".equals(modoFiltro)) {
            cols.add(ColumnaReporte.texto("Comprobante", 130, UtilidadMargenItem::getCodigo));
            cols.add(ColumnaReporte.fecha("Fecha", 95, UtilidadMargenItem::getFecha));
            cols.add(ColumnaReporte.texto("Cliente", 230, UtilidadMargenItem::getDescripcion));
        } else {
            cols.add(ColumnaReporte.texto("Código", 100, UtilidadMargenItem::getCodigo));
            cols.add(ColumnaReporte.texto("Descripción", 300, UtilidadMargenItem::getDescripcion));
        }
        cols.add(ColumnaReporte.entero("Unidades", 80, UtilidadMargenItem::getUnidades));
        cols.add(ColumnaReporte.moneda("Venta", 110, UtilidadMargenItem::getVenta));
        cols.add(ColumnaReporte.moneda("Costo", 110, UtilidadMargenItem::getCosto));
        cols.add(ColumnaReporte.moneda("Utilidad", 110, UtilidadMargenItem::getUtilidad));
        cols.add(ColumnaReporte.texto("Margen %", 90,
                i -> MargenUtil.formatear(i.getMargenPct())));
        return cols;
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbModo = new ComboBox<>();
        cmbModo.setPrefWidth(130);
        cmbModo.getItems().setAll(
                new OpcionModo("PRODUCTO", "Producto"),
                new OpcionModo("FACTURA", "Factura"));
        cmbModo.setValue(cmbModo.getItems().get(0));
        cmbModo.setOnAction(e -> {
            OpcionModo opcion = cmbModo.getValue();
            String nueva = opcion != null ? opcion.valor() : "PRODUCTO";
            if (nueva.equals(modoFiltro) && ultimoReporte != null) return;
            modoFiltro = nueva;
            ultimoReporte = null;
            reconstruirColumnas();
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Ver por:"), cmbModo));
    }

    @Override
    protected PaginaReporte<UtilidadMargenItem> consultar(ReporteFiltro filtro) {
        if (!PermisosReporte.puedeVerUtilidadYMargen()) {
            accesoDenegado = true;
            ultimoReporte = new UtilidadMargenReporte();
            ultimoReporte.setModo(modoFiltro);
            return PaginaReporte.vacia(Math.max(1, filtro.pagina()),
                    Math.max(1, filtro.tamano()));
        }
        accesoDenegado = false;
        UtilidadMargenReporte reporte = dao.cargar(filtro.sucursalId(), filtro.desde(),
                filtro.hasta(), modoFiltro);
        ultimoReporte = reporte;

        List<UtilidadMargenItem> todos = reporte.getItems() != null
                ? reporte.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<UtilidadMargenItem> filtrados = new ArrayList<>();
        for (UtilidadMargenItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<UtilidadMargenItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(UtilidadMargenItem item, String texto) {
        return contiene(item.getCodigo(), texto)
                || contiene(item.getDescripcion(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<UtilidadMargenItem> items) {
        if (accesoDenegado) return "Reporte restringido al dueño/administrador.";
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<UtilidadMargenItem> items) {
        if (accesoDenegado) return "Reporte restringido al dueño/administrador.";
        return resumen(ultimoReporte);
    }

    private static String resumen(UtilidadMargenReporte reporte) {
        if (reporte == null) return "";
        return "Modo: " + ("FACTURA".equals(reporte.getModo()) ? "Por factura" : "Por producto")
                + "  ·  Productos: " + reporte.getProductos()
                + "  ·  Facturas: " + reporte.getFacturas()
                + "  ·  Venta neta: " + money(reporte.getTotalVenta())
                + "  ·  Costo: " + money(reporte.getTotalCosto())
                + "  ·  Utilidad: " + money(reporte.getTotalUtilidad())
                + "  ·  Margen: " + MargenUtil.formatear(reporte.getMargenPct());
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
        return "Modo: " + ("FACTURA".equals(modoFiltro) ? "Por factura" : "Por producto")
                + " · Venta sin IVA neta de notas de crédito"
                + " · Costo al costo_sin_iva del inventario"
                + " · Margen = (venta - costo) / venta * 100";
    }
}
