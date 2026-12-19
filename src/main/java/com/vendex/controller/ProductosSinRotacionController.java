package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.ProductosSinRotacionReporteDAO;
import com.vendex.model.ProductoSinRotacion;
import com.vendex.model.ProductoSinRotacionItem;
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
 * Productos sin rotación: detecta dinero parado listando las existencias con
 * stock positivo que no tuvieron ventas netas en los últimos N días (60, 90 o
 * 180), con el costo inmovilizado en cada producto y su total.
 */
public class ProductosSinRotacionController extends ReporteBaseController<ProductoSinRotacionItem> {

    private final ProductosSinRotacionReporteDAO dao;

    private ComboBox<Integer> cmbDias;

    private volatile int diasFiltro = 90;
    private volatile ProductoSinRotacion ultimoReporte;

    public ProductosSinRotacionController() {
        this(AppContext.getInstance());
    }

    public ProductosSinRotacionController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.productosSinRotacionReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Productos sin rotación";
    }

    @Override
    protected String icono() {
        return "fas-history";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por código, descripción, proveedor o sucursal";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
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
    protected List<ColumnaReporte<ProductoSinRotacionItem>> columnas() {
        return List.of(
                ColumnaReporte.texto("Código", 90, ProductoSinRotacionItem::getCodigo),
                ColumnaReporte.texto("Descripción", 250, ProductoSinRotacionItem::getDescripcion),
                ColumnaReporte.texto("Proveedor", 150, ProductoSinRotacionItem::getProveedor),
                ColumnaReporte.texto("Sucursal", 100, ProductoSinRotacionItem::getSucursal),
                ColumnaReporte.entero("Lotes", 60, ProductoSinRotacionItem::getLotes),
                ColumnaReporte.entero("Stock", 65, ProductoSinRotacionItem::getStock),
                ColumnaReporte.moneda("Costo unit.", 90, ProductoSinRotacionItem::getCostoUnitario),
                ColumnaReporte.moneda("Costo inmovilizado", 125,
                        ProductoSinRotacionItem::getCostoInmovilizado)
        );
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbDias = new ComboBox<>();
        cmbDias.setPrefWidth(90);
        cmbDias.getItems().setAll(60, 90, 180);
        cmbDias.setValue(diasFiltro);
        cmbDias.setOnAction(e -> {
            Integer valor = cmbDias.getValue();
            if (valor == null || valor <= 0) return;
            if (valor == diasFiltro && ultimoReporte != null) return;
            diasFiltro = valor;
            ultimoReporte = null;
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Sin ventas en (días):"), cmbDias));
    }

    @Override
    protected PaginaReporte<ProductoSinRotacionItem> consultar(ReporteFiltro filtro) {
        ProductoSinRotacion reporte = dao.cargar(filtro.sucursalId(), diasFiltro);
        ultimoReporte = reporte;

        List<ProductoSinRotacionItem> todos = reporte.getItems() != null
                ? reporte.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<ProductoSinRotacionItem> filtrados = new ArrayList<>();
        for (ProductoSinRotacionItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<ProductoSinRotacionItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(ProductoSinRotacionItem item, String texto) {
        return contiene(item.getCodigo(), texto)
                || contiene(item.getDescripcion(), texto)
                || contiene(item.getProveedor(), texto)
                || contiene(item.getSucursal(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<ProductoSinRotacionItem> items) {
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<ProductoSinRotacionItem> items) {
        return resumen(ultimoReporte);
    }

    private static String resumen(ProductoSinRotacion reporte) {
        if (reporte == null) return "";
        return "Productos sin rotación: " + reporte.getProductos()
                + "  ·  Unidades inmovilizadas: " + reporte.getUnidades()
                + "  ·  Costo inmovilizado: " + money(reporte.getCostoInmovilizado())
                + "  ·  Sin ventas en los últimos " + reporte.getDias() + " días";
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
        return "Sin ventas netas en los últimos " + diasFiltro + " días";
    }
}
