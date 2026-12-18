package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.ReposicionSugeridaReporteDAO;
import com.vendex.model.ReposicionSugerida;
import com.vendex.model.ReposicionSugeridaItem;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.layout.FlowPane;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reposición sugerida: lista de compras con los productos activos cuyo stock
 * está por debajo del mínimo configurado, priorizando los negativos y
 * calculando la cantidad sugerida con las ventas de los últimos N días.
 */
public class ReposicionSugeridaController extends ReporteBaseController<ReposicionSugeridaItem> {

    private final ReposicionSugeridaReporteDAO dao;

    private Spinner<Integer> spnMinimo;
    private ComboBox<Integer> cmbDias;
    private ComboBox<OpcionAgrupacion> cmbAgrupacion;

    private volatile int minimoFiltro = 5;
    private volatile int diasFiltro = 30;
    private volatile String agrupacionFiltro = "PROVEEDOR";
    private volatile ReposicionSugerida ultimaReposicion;

    private record OpcionAgrupacion(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public ReposicionSugeridaController() {
        this(AppContext.getInstance());
    }

    public ReposicionSugeridaController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.reposicionSugeridaReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Reposición sugerida";
    }

    @Override
    protected String icono() {
        return "fas-clipboard-list";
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
    protected List<ColumnaReporte<ReposicionSugeridaItem>> columnas() {
        return List.of(
                ColumnaReporte.texto("Prioridad", 85, ReposicionSugeridaItem::getPrioridad),
                ColumnaReporte.texto("Código", 90, ReposicionSugeridaItem::getCodigo),
                ColumnaReporte.texto("Descripción", 230, ReposicionSugeridaItem::getDescripcion),
                ColumnaReporte.texto("Proveedor", 145, ReposicionSugeridaItem::getProveedor),
                ColumnaReporte.texto("Sucursal", 95, ReposicionSugeridaItem::getSucursal),
                ColumnaReporte.entero("Stock", 60, ReposicionSugeridaItem::getStock),
                ColumnaReporte.entero("Mínimo", 60, ReposicionSugeridaItem::getMinimo),
                ColumnaReporte.entero("Ventas N días", 85, ReposicionSugeridaItem::getVentasDias),
                ColumnaReporte.entero("Sugerido", 70, ReposicionSugeridaItem::getSugerido),
                ColumnaReporte.moneda("Costo unit.", 85, ReposicionSugeridaItem::getCostoUnitario),
                ColumnaReporte.moneda("Costo estim.", 95, ReposicionSugeridaItem::getCostoEstimado)
        );
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        spnMinimo = new Spinner<>();
        spnMinimo.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 999, minimoFiltro));
        spnMinimo.setPrefWidth(85);
        spnMinimo.setEditable(true);
        spnMinimo.valueProperty().addListener((obs, antes, ahora) -> {
            if (ahora == null || ahora <= 0) return;
            if (ahora == minimoFiltro && ultimaReposicion != null) return;
            minimoFiltro = ahora;
            ultimaReposicion = null;
            recargar();
        });
        spnMinimo.getEditor().setOnAction(e -> confirmarSpinner(spnMinimo, minimoFiltro, 999));
        spnMinimo.getEditor().focusedProperty().addListener((obs, antes, ahora) -> {
            if (!ahora) confirmarSpinner(spnMinimo, minimoFiltro, 999);
        });

        cmbDias = new ComboBox<>();
        cmbDias.setPrefWidth(90);
        cmbDias.getItems().setAll(15, 30, 60, 90);
        cmbDias.setValue(diasFiltro);
        cmbDias.setOnAction(e -> {
            Integer valor = cmbDias.getValue();
            if (valor == null || valor <= 0) return;
            if (valor == diasFiltro && ultimaReposicion != null) return;
            diasFiltro = valor;
            ultimaReposicion = null;
            recargar();
        });

        cmbAgrupacion = new ComboBox<>();
        cmbAgrupacion.setPrefWidth(135);
        cmbAgrupacion.getItems().setAll(
                new OpcionAgrupacion("PROVEEDOR", "Proveedor"),
                new OpcionAgrupacion("PRIORIDAD", "Prioridad"));
        cmbAgrupacion.setValue(cmbAgrupacion.getItems().get(0));
        cmbAgrupacion.setOnAction(e -> {
            OpcionAgrupacion opcion = cmbAgrupacion.getValue();
            String nueva = opcion != null ? opcion.valor() : "PROVEEDOR";
            if (nueva.equals(agrupacionFiltro) && ultimaReposicion != null) return;
            agrupacionFiltro = nueva;
            ultimaReposicion = null;
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Mínimo:"), spnMinimo,
                new Label("Ventas últimos (días):"), cmbDias,
                new Label("Agrupar por:"), cmbAgrupacion));
    }

    private static void confirmarSpinner(Spinner<Integer> spinner, int actual, int maximo) {
        try {
            int valor = Integer.parseInt(spinner.getEditor().getText().trim());
            valor = Math.max(1, Math.min(maximo, valor));
            if (valor != spinner.getValue()) spinner.getValueFactory().setValue(valor);
            else spinner.getEditor().setText(String.valueOf(valor));
        } catch (Exception e) {
            spinner.getEditor().setText(String.valueOf(actual));
        }
    }

    @Override
    protected PaginaReporte<ReposicionSugeridaItem> consultar(ReporteFiltro filtro) {
        ReposicionSugerida reposicion = dao.cargar(filtro.sucursalId(),
                minimoFiltro, diasFiltro, agrupacionFiltro);
        ultimaReposicion = reposicion;

        List<ReposicionSugeridaItem> todos = reposicion.getItems() != null
                ? reposicion.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<ReposicionSugeridaItem> filtrados = new ArrayList<>();
        for (ReposicionSugeridaItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<ReposicionSugeridaItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(ReposicionSugeridaItem item, String texto) {
        return contiene(item.getCodigo(), texto)
                || contiene(item.getDescripcion(), texto)
                || contiene(item.getProveedor(), texto)
                || contiene(item.getSucursal(), texto)
                || contiene(item.getPrioridad(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<ReposicionSugeridaItem> items) {
        return resumen(ultimaReposicion);
    }

    @Override
    protected String resumenTotalesExportacion(List<ReposicionSugeridaItem> items) {
        return resumen(ultimaReposicion);
    }

    private static String resumen(ReposicionSugerida reposicion) {
        if (reposicion == null) return "";
        return "Productos por reponer: " + reposicion.getProductos()
                + "  ·  Stock negativo: " + reposicion.getProductosStockNegativo()
                + "  ·  Proveedores: " + reposicion.getProveedores()
                + "  ·  Unidades sugeridas: " + reposicion.getUnidadesSugeridas()
                + "  ·  Costo estimado: " + money(reposicion.getCostoEstimado())
                + "  ·  Mínimo: " + reposicion.getMinimo()
                + "  ·  Ventas: últimos " + reposicion.getDias() + " días";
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
        String agrupacion = "PRIORIDAD".equals(agrupacionFiltro) ? "Prioridad" : "Proveedor";
        return "Mínimo: " + minimoFiltro
                + " · Ventas de los últimos " + diasFiltro + " días"
                + " · Agrupación: " + agrupacion;
    }
}
