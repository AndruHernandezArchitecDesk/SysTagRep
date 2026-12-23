package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.EvolucionCostoReporteDAO;
import com.vendex.model.EvolucionCostoItem;
import com.vendex.model.EvolucionCostoReporte;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.reportes.VariacionCostoUtil;
import com.vendex.util.PermisosReporte;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Evolución de costos: compara el costo actual de cada producto con sus compras
 * anteriores y permite ver el historial cronológico de compras con la variación
 * contra la compra previa. Solo lectura.
 */
public class EvolucionCostosController extends ReporteBaseController<EvolucionCostoItem> {

    private final EvolucionCostoReporteDAO dao;

    private ComboBox<OpcionModo> cmbModo;

    private volatile String modoFiltro = "RESUMEN";
    private volatile EvolucionCostoReporte ultimoReporte;
    private volatile boolean accesoDenegado;

    private record OpcionModo(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public EvolucionCostosController() {
        this(AppContext.getInstance());
    }

    public EvolucionCostosController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.evolucionCostoReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Evolución de costos";
    }

    @Override
    protected String icono() {
        return "fas-chart-line";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por código, descripción, proveedor o factura";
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
    protected List<ColumnaReporte<EvolucionCostoItem>> columnas() {
        List<ColumnaReporte<EvolucionCostoItem>> cols = new ArrayList<>();
        cols.add(ColumnaReporte.entero("#", 45, EvolucionCostoItem::getPosicion));
        if ("HISTORIAL".equals(modoFiltro)) {
            cols.add(ColumnaReporte.fecha("Fecha", 90, EvolucionCostoItem::getFecha));
            cols.add(ColumnaReporte.texto("Código", 95, EvolucionCostoItem::getCodigo));
            cols.add(ColumnaReporte.texto("Descripción", 230, EvolucionCostoItem::getDescripcion));
            cols.add(ColumnaReporte.texto("Proveedor", 150, EvolucionCostoItem::getProveedor));
            cols.add(ColumnaReporte.texto("Factura", 125, EvolucionCostoItem::getFactura));
            cols.add(ColumnaReporte.entero("Cantidad", 70, EvolucionCostoItem::getCantidad));
            cols.add(ColumnaReporte.moneda("Costo unitario", 100,
                    EvolucionCostoItem::getCostoUnitario));
            cols.add(ColumnaReporte.moneda("Costo anterior", 100,
                    EvolucionCostoItem::getCostoAnterior));
            cols.add(ColumnaReporte.texto("Variación $", 95,
                    i -> VariacionCostoUtil.formatearDiferencia(i.getVariacion())));
            cols.add(ColumnaReporte.texto("Variación %", 85,
                    i -> VariacionCostoUtil.formatearPct(i.getVariacionPct())));
        } else {
            cols.add(ColumnaReporte.texto("Código", 100, EvolucionCostoItem::getCodigo));
            cols.add(ColumnaReporte.texto("Descripción", 280, EvolucionCostoItem::getDescripcion));
            cols.add(ColumnaReporte.moneda("Costo actual", 110,
                    EvolucionCostoItem::getCostoActual));
            cols.add(ColumnaReporte.moneda("Costo anterior", 110,
                    EvolucionCostoItem::getCostoAnterior));
            cols.add(ColumnaReporte.texto("Variación $", 100,
                    i -> VariacionCostoUtil.formatearDiferencia(i.getVariacion())));
            cols.add(ColumnaReporte.texto("Variación %", 90,
                    i -> VariacionCostoUtil.formatearPct(i.getVariacionPct())));
            cols.add(ColumnaReporte.fecha("Últ. compra", 90, EvolucionCostoItem::getFecha));
            cols.add(ColumnaReporte.moneda("Últ. costo", 90,
                    EvolucionCostoItem::getCostoUnitario));
            cols.add(ColumnaReporte.entero("Compras", 70, EvolucionCostoItem::getCompras));
        }
        return cols;
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbModo = new ComboBox<>();
        cmbModo.setPrefWidth(180);
        cmbModo.getItems().setAll(
                new OpcionModo("RESUMEN", "Resumen por producto"),
                new OpcionModo("HISTORIAL", "Historial de compras"));
        cmbModo.setValue(cmbModo.getItems().get(0));
        cmbModo.setOnAction(e -> {
            OpcionModo opcion = cmbModo.getValue();
            String nueva = opcion != null ? opcion.valor() : "RESUMEN";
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
    protected PaginaReporte<EvolucionCostoItem> consultar(ReporteFiltro filtro) {
        if (!PermisosReporte.puedeVerCompras()) {
            accesoDenegado = true;
            ultimoReporte = new EvolucionCostoReporte();
            ultimoReporte.setModo(modoFiltro);
            return PaginaReporte.vacia(Math.max(1, filtro.pagina()),
                    Math.max(1, filtro.tamano()));
        }
        accesoDenegado = false;
        EvolucionCostoReporte reporte = dao.cargar(filtro.sucursalId(), filtro.desde(),
                filtro.hasta(), modoFiltro);
        ultimoReporte = reporte;

        List<EvolucionCostoItem> todos = reporte.getItems() != null
                ? reporte.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<EvolucionCostoItem> filtrados = new ArrayList<>();
        for (EvolucionCostoItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<EvolucionCostoItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(EvolucionCostoItem item, String texto) {
        return contiene(item.getCodigo(), texto)
                || contiene(item.getDescripcion(), texto)
                || contiene(item.getProveedor(), texto)
                || contiene(item.getFactura(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<EvolucionCostoItem> items) {
        if (accesoDenegado) return "Se requiere el permiso REPORTE_COMPRAS.";
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<EvolucionCostoItem> items) {
        if (accesoDenegado) return "Se requiere el permiso REPORTE_COMPRAS.";
        return resumen(ultimoReporte);
    }

    private static String resumen(EvolucionCostoReporte reporte) {
        if (reporte == null) return "";
        String base = "Modo: " + ("HISTORIAL".equals(reporte.getModo())
                ? "Historial de compras" : "Resumen por producto")
                + "  ·  Productos: " + reporte.getProductos()
                + "  ·  Compras: " + reporte.getCompras()
                + "  ·  Con alza: " + reporte.getConAlza()
                + "  ·  Con baja: " + reporte.getConBaja()
                + "  ·  Sin cambio: " + reporte.getSinCambio();
        if (reporte.getSinReferencia() > 0) {
            base += "  ·  Sin referencia: " + reporte.getSinReferencia();
        }
        return base;
    }

    @Override
    protected String descripcionFiltroExportacion() {
        return "Modo: " + ("HISTORIAL".equals(modoFiltro)
                ? "Historial de compras" : "Resumen por producto")
                + " · Costo actual = lote activo más reciente con stock en inventario"
                + " (respaldo: último lote activo o última compra)"
                + " · Anterior = compra previa de referencia"
                + " · Variación = actual - anterior";
    }
}
