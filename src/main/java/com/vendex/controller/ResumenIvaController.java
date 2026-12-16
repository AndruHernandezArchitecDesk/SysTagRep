package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.ResumenIvaReporteDAO;
import com.vendex.model.PaginaResumenIva;
import com.vendex.model.ResumenIvaMes;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Reporte tributario "Resumen de IVA": una fila por mes con la base gravada y
 * 0 % de ventas, el IVA de las notas de crédito que restan y el IVA de las
 * compras. El resultado es el IVA del período.
 */
public class ResumenIvaController extends ReporteBaseController<ResumenIvaMes> {

    private final ResumenIvaReporteDAO dao;

    public ResumenIvaController() {
        this(AppContext.getInstance());
    }

    public ResumenIvaController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.resumenIvaReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Resumen de IVA";
    }

    @Override
    protected String icono() {
        return "fas-percent";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Mes (por ejemplo 2026-11)";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
    }

    @Override
    protected PresetFecha presetPorDefecto() {
        return PresetFecha.ESTE_ANO;
    }

    @Override
    protected List<ColumnaReporte<ResumenIvaMes>> columnas() {
        return List.of(
                ColumnaReporte.texto("Mes", 90, ResumenIvaMes::getMes),
                ColumnaReporte.moneda("Base 15 % ventas", 120, ResumenIvaMes::getVentasBaseGravada),
                ColumnaReporte.moneda("Base 0 % ventas", 110, ResumenIvaMes::getVentasBaseCero),
                ColumnaReporte.moneda("IVA ventas", 105, ResumenIvaMes::getVentasIva),
                ColumnaReporte.moneda("Base NC (−)", 100, ResumenIvaMes::getNcBaseGravada),
                ColumnaReporte.moneda("IVA NC (−)", 95, ResumenIvaMes::getNcIva),
                ColumnaReporte.moneda("Base compras", 110, ResumenIvaMes::getComprasBase),
                ColumnaReporte.moneda("IVA compras (−)", 110, ResumenIvaMes::getComprasIva),
                ColumnaReporte.moneda("IVA a pagar", 110, ResumenIvaMes::getIvaAPagar)
        );
    }

    @Override
    protected PaginaReporte<ResumenIvaMes> consultar(ReporteFiltro filtro) {
        PaginaResumenIva pagina = dao.listar(filtro.desde(), filtro.hasta(),
                filtro.sucursalId(), filtro.texto(), filtro.pagina(), filtro.tamano());
        return new PaginaReporte<>(pagina.getItems(), pagina.getTotal(),
                pagina.getPage(), pagina.getSize());
    }

    @Override
    protected String resumenTotales(List<ResumenIvaMes> items) {
        return resumen(items, "de la página");
    }

    @Override
    protected String resumenTotalesExportacion(List<ResumenIvaMes> items) {
        return resumen(items, "del período");
    }

    private static String resumen(List<ResumenIvaMes> items, String alcance) {
        if (items == null || items.isEmpty()) return "Sin movimientos de IVA " + alcance + ".";
        BigDecimal ventasIva = BigDecimal.ZERO;
        BigDecimal ncIva = BigDecimal.ZERO;
        BigDecimal comprasIva = BigDecimal.ZERO;
        BigDecimal ventasBase = BigDecimal.ZERO;
        BigDecimal comprasBase = BigDecimal.ZERO;
        for (ResumenIvaMes r : items) {
            ventasIva = ventasIva.add(cero(r.getVentasIva()));
            ncIva = ncIva.add(cero(r.getNcIva()));
            comprasIva = comprasIva.add(cero(r.getComprasIva()));
            ventasBase = ventasBase.add(cero(r.getVentasBaseGravada()));
            comprasBase = comprasBase.add(cero(r.getComprasBase()));
        }
        BigDecimal resultado = ventasIva.subtract(ncIva).subtract(comprasIva);
        return "Totales " + alcance + ": IVA ventas " + money(ventasIva)
                + " − NC " + money(ncIva)
                + " − compras " + money(comprasIva)
                + " = IVA a pagar " + money(resultado)
                + "  ·  base ventas " + money(ventasBase)
                + "  ·  base compras " + money(comprasBase);
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static String money(BigDecimal valor) {
        BigDecimal numero = valor.setScale(2, RoundingMode.HALF_UP);
        return numero.signum() < 0
                ? "-$" + numero.abs().toPlainString()
                : "$" + numero.toPlainString();
    }
}
