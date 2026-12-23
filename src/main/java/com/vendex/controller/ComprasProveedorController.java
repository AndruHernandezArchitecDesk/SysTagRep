package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.ComprasProveedorReporteDAO;
import com.vendex.model.CompraProveedorItem;
import com.vendex.model.ComprasProveedorReporte;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.util.PermisosReporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Compras por proveedor: monto comprado con IVA, número de facturas distintas,
 * crédito pendiente y última compra. Solo lectura.
 */
public class ComprasProveedorController extends ReporteBaseController<CompraProveedorItem> {

    private final ComprasProveedorReporteDAO dao;

    private volatile ComprasProveedorReporte ultimoReporte;
    private volatile boolean accesoDenegado;

    public ComprasProveedorController() {
        this(AppContext.getInstance());
    }

    public ComprasProveedorController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.comprasProveedorReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Compras por proveedor";
    }

    @Override
    protected String icono() {
        return "fas-truck-loading";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por proveedor o identificación";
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
    protected List<ColumnaReporte<CompraProveedorItem>> columnas() {
        List<ColumnaReporte<CompraProveedorItem>> cols = new ArrayList<>();
        cols.add(ColumnaReporte.entero("#", 45, CompraProveedorItem::getPosicion));
        cols.add(ColumnaReporte.texto("Proveedor", 240, CompraProveedorItem::getProveedor));
        cols.add(ColumnaReporte.texto("Identificación", 115, CompraProveedorItem::getIdentificacion));
        cols.add(ColumnaReporte.entero("Facturas", 80, CompraProveedorItem::getFacturas));
        cols.add(ColumnaReporte.moneda("Monto compras", 125, CompraProveedorItem::getMonto));
        cols.add(ColumnaReporte.moneda("Crédito pendiente", 135,
                CompraProveedorItem::getCreditoPendiente));
        cols.add(ColumnaReporte.fecha("Última compra", 105, CompraProveedorItem::getUltimaCompra));
        return cols;
    }

    @Override
    protected PaginaReporte<CompraProveedorItem> consultar(ReporteFiltro filtro) {
        if (!PermisosReporte.puedeVerCompras()) {
            accesoDenegado = true;
            ultimoReporte = new ComprasProveedorReporte();
            return PaginaReporte.vacia(Math.max(1, filtro.pagina()),
                    Math.max(1, filtro.tamano()));
        }
        accesoDenegado = false;
        ComprasProveedorReporte reporte = dao.cargar(filtro.sucursalId(), filtro.desde(),
                filtro.hasta());
        ultimoReporte = reporte;

        List<CompraProveedorItem> todos = reporte.getItems() != null
                ? reporte.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<CompraProveedorItem> filtrados = new ArrayList<>();
        for (CompraProveedorItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<CompraProveedorItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(CompraProveedorItem item, String texto) {
        return contiene(item.getProveedor(), texto)
                || contiene(item.getIdentificacion(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<CompraProveedorItem> items) {
        if (accesoDenegado) return "Se requiere el permiso REPORTE_COMPRAS.";
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<CompraProveedorItem> items) {
        if (accesoDenegado) return "Se requiere el permiso REPORTE_COMPRAS.";
        return resumen(ultimoReporte);
    }

    private static String resumen(ComprasProveedorReporte reporte) {
        if (reporte == null) return "";
        return "Proveedores: " + reporte.getProveedores()
                + "  ·  Facturas: " + reporte.getTotalFacturas()
                + "  ·  Monto compras: " + money(reporte.getTotalMonto())
                + "  ·  Crédito pendiente: " + money(reporte.getTotalCreditoPendiente());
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
        return "Monto de compras con IVA (total_linea) · Facturas distintas por proveedor"
                + " · Crédito pendiente = cuentas por pagar Pendiente (total - adelanto)"
                + " registradas hasta la fecha de corte";
    }
}
