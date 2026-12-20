package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.VentasClienteReporteDAO;
import com.vendex.model.VentasClienteItem;
import com.vendex.model.VentasClienteReporte;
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
 * Ventas por cliente: monto neto, número de facturas, ticket promedio, última
 * compra y días sin comprar, con ranking de mejores clientes o de quienes
 * llevan más tiempo sin comprar.
 */
public class VentasClienteController extends ReporteBaseController<VentasClienteItem> {

    private final VentasClienteReporteDAO dao;

    private ComboBox<OpcionOrden> cmbOrden;

    private volatile String ordenFiltro = "MEJORES";
    private volatile VentasClienteReporte ultimoReporte;

    private record OpcionOrden(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public VentasClienteController() {
        this(AppContext.getInstance());
    }

    public VentasClienteController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.ventasClienteReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Ventas por cliente";
    }

    @Override
    protected String icono() {
        return "fas-file-invoice-dollar";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por nombre o identificación";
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
    protected List<ColumnaReporte<VentasClienteItem>> columnas() {
        List<ColumnaReporte<VentasClienteItem>> cols = new ArrayList<>();
        cols.add(ColumnaReporte.entero("#", 45, VentasClienteItem::getPosicion));
        cols.add(ColumnaReporte.texto("Cliente", 230, VentasClienteItem::getNombre));
        cols.add(ColumnaReporte.texto("Identificación", 105, VentasClienteItem::getIdentificacion));
        cols.add(ColumnaReporte.entero("Facturas", 75, VentasClienteItem::getFacturas));
        cols.add(ColumnaReporte.moneda("Venta", 110, VentasClienteItem::getVenta));
        cols.add(ColumnaReporte.moneda("Ticket prom.", 105, VentasClienteItem::getTicketPromedio));
        cols.add(ColumnaReporte.fecha("Última compra", 100, VentasClienteItem::getUltimaCompra));
        cols.add(ColumnaReporte.texto("Días sin comprar", 110,
                i -> i.getDiasSinComprar() < 0 ? "Sin compras"
                        : String.valueOf(i.getDiasSinComprar())));
        return cols;
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbOrden = new ComboBox<>();
        cmbOrden.setPrefWidth(180);
        cmbOrden.getItems().setAll(
                new OpcionOrden("MEJORES", "Mejores clientes"),
                new OpcionOrden("INACTIVOS", "Más tiempo sin comprar"));
        cmbOrden.setValue(cmbOrden.getItems().get(0));
        cmbOrden.setOnAction(e -> {
            OpcionOrden opcion = cmbOrden.getValue();
            String nueva = opcion != null ? opcion.valor() : "MEJORES";
            if (nueva.equals(ordenFiltro) && ultimoReporte != null) return;
            ordenFiltro = nueva;
            ultimoReporte = null;
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Ordenar por:"), cmbOrden));
    }

    @Override
    protected PaginaReporte<VentasClienteItem> consultar(ReporteFiltro filtro) {
        VentasClienteReporte reporte = dao.cargar(filtro.sucursalId(), filtro.desde(),
                filtro.hasta(), ordenFiltro);
        ultimoReporte = reporte;

        List<VentasClienteItem> todos = reporte.getItems() != null
                ? reporte.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<VentasClienteItem> filtrados = new ArrayList<>();
        for (VentasClienteItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<VentasClienteItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(VentasClienteItem item, String texto) {
        return contiene(item.getNombre(), texto)
                || contiene(item.getIdentificacion(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<VentasClienteItem> items) {
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<VentasClienteItem> items) {
        return resumen(ultimoReporte);
    }

    private static String resumen(VentasClienteReporte reporte) {
        if (reporte == null) return "";
        return "Clientes: " + reporte.getClientes()
                + "  ·  Con compras: " + reporte.getClientesConCompras()
                + "  ·  Sin compras en el período: " + reporte.getClientesSinCompras()
                + "  ·  Facturas: " + reporte.getTotalFacturas()
                + "  ·  Venta neta: " + money(reporte.getTotalVenta())
                + "  ·  Ticket promedio: " + money(reporte.getTicketPromedio())
                + "  ·  Orden: " + ("INACTIVOS".equals(reporte.getOrden())
                        ? "Más tiempo sin comprar" : "Mejores clientes");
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
        return "Orden: " + ("INACTIVOS".equals(ordenFiltro)
                ? "Más tiempo sin comprar" : "Mejores clientes")
                + " · Venta sin IVA neta de notas de crédito";
    }
}
