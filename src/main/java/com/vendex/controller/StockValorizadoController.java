package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.StockValorizadoReporteDAO;
import com.vendex.model.StockValorizado;
import com.vendex.model.StockValorizadoItem;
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
 * Stock valorizado: cuánto dinero hay en inventario.
 *
 * <p>Se valoriza cada lote con su costo de compra registrado y la cantidad que
 * le queda; el costo unitario mostrado es el promedio ponderado de las
 * existencias. El reporte se puede agrupar por producto, marca, grupo o
 * sucursal, y el total general siempre corresponde a todas las existencias
 * activas del filtro de sucursal.</p>
 */
public class StockValorizadoController extends ReporteBaseController<StockValorizadoItem> {

    private final StockValorizadoReporteDAO dao;

    private ComboBox<OpcionAgrupacion> cmbAgrupacion;

    private volatile String agrupacionFiltro = "PRODUCTO";
    private volatile StockValorizado ultimoStock;

    private record OpcionAgrupacion(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public StockValorizadoController() {
        this(AppContext.getInstance());
    }

    public StockValorizadoController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.stockValorizadoReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Stock valorizado";
    }

    @Override
    protected String icono() {
        return "fas-warehouse";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por código, descripción, marca, grupo o sucursal";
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
    protected List<ColumnaReporte<StockValorizadoItem>> columnas() {
        return List.of(
                ColumnaReporte.texto("Código", 90, StockValorizadoItem::getCodigo),
                ColumnaReporte.texto("Descripción", 280, StockValorizadoItem::getDescripcion),
                ColumnaReporte.texto("Marca", 130, StockValorizadoItem::getMarca),
                ColumnaReporte.texto("Grupo", 130, StockValorizadoItem::getGrupo),
                ColumnaReporte.texto("Sucursal", 110, StockValorizadoItem::getSucursal),
                ColumnaReporte.entero("Lotes", 60, StockValorizadoItem::getLotes),
                ColumnaReporte.entero("Stock", 80, StockValorizadoItem::getCantidad),
                ColumnaReporte.moneda("Costo prom.", 100, StockValorizadoItem::getCostoPromedio),
                ColumnaReporte.moneda("Valor", 115, StockValorizadoItem::getValor)
        );
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbAgrupacion = new ComboBox<>();
        cmbAgrupacion.setPrefWidth(140);
        cmbAgrupacion.getItems().setAll(
                new OpcionAgrupacion("PRODUCTO", "Producto"),
                new OpcionAgrupacion("MARCA", "Marca"),
                new OpcionAgrupacion("GRUPO", "Grupo"),
                new OpcionAgrupacion("SUCURSAL", "Sucursal"));
        cmbAgrupacion.setValue(cmbAgrupacion.getItems().get(0));
        cmbAgrupacion.setOnAction(e -> {
            OpcionAgrupacion opcion = cmbAgrupacion.getValue();
            String nueva = opcion != null ? opcion.valor() : "PRODUCTO";
            if (nueva.equals(agrupacionFiltro) && ultimoStock != null) return;
            agrupacionFiltro = nueva;
            ultimoStock = null;
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Agrupar por:"), cmbAgrupacion));
    }

    @Override
    protected PaginaReporte<StockValorizadoItem> consultar(ReporteFiltro filtro) {
        StockValorizado stock = dao.cargar(agrupacionFiltro, filtro.sucursalId());
        ultimoStock = stock;

        List<StockValorizadoItem> todos = stock.getItems() != null
                ? stock.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<StockValorizadoItem> filtrados = new ArrayList<>();
        for (StockValorizadoItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<StockValorizadoItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(StockValorizadoItem item, String texto) {
        return contiene(item.getCodigo(), texto)
                || contiene(item.getDescripcion(), texto)
                || contiene(item.getMarca(), texto)
                || contiene(item.getGrupo(), texto)
                || contiene(item.getSucursal(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<StockValorizadoItem> items) {
        return resumen(ultimoStock);
    }

    @Override
    protected String resumenTotalesExportacion(List<StockValorizadoItem> items) {
        return resumen(ultimoStock);
    }

    private static String resumen(StockValorizado stock) {
        if (stock == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("Productos: ").append(stock.getProductos())
                .append("  ·  Lotes: ").append(stock.getLotes())
                .append("  ·  Unidades: ").append(entero(stock.getUnidades()))
                .append("  ·  Valor total: ").append(money(stock.getValorTotal()));
        if (stock.getLotesSinCosto() > 0) {
            sb.append("  ·  Lotes sin costo: ").append(stock.getLotesSinCosto());
        }
        if (stock.getLotesNegativos() > 0) {
            sb.append("  ·  Faltantes (stock negativo): ").append(stock.getLotesNegativos())
                    .append(" lotes por ").append(money(stock.getValorLotesNegativos()));
        }
        return sb.toString();
    }

    private static String entero(BigDecimal valor) {
        return (valor != null ? valor : BigDecimal.ZERO)
                .setScale(0, RoundingMode.HALF_UP).toPlainString();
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
            case "SUCURSAL" -> "Sucursal";
            default -> "Producto";
        };
        return "Agrupación: " + etiqueta
                + " · Costo: promedio ponderado de las existencias";
    }
}
