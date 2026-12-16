package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.RetencionReporteDAO;
import com.vendex.model.PaginaRetenciones;
import com.vendex.model.RetencionReporteFila;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reporte tributario "Retenciones emitidas": detalle por proveedor,
 * documento de sustento, código, porcentaje y valor retenido. Resume los
 * totales por tipo de impuesto y porcentaje. Solo consulta y exporta.
 */
public class RetencionReporteController extends ReporteBaseController<RetencionReporteFila> {

    private final RetencionReporteDAO dao;

    private ComboBox<Opcion> cmbTipo;
    private volatile String tipoFiltro = "TODOS";

    private record Opcion(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public RetencionReporteController() {
        this(AppContext.getInstance());
    }

    public RetencionReporteController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.retencionReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Retenciones emitidas";
    }

    @Override
    protected String icono() {
        return "fas-file-contract";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Proveedor, RUC, comprobante, documento o código";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
    }

    @Override
    protected List<ColumnaReporte<RetencionReporteFila>> columnas() {
        return List.of(
                ColumnaReporte.fechaHora("Fecha", 115, RetencionReporteFila::getFechaEmision),
                ColumnaReporte.texto("Comprobante", 140, RetencionReporteFila::getComprobante),
                ColumnaReporte.texto("Proveedor / Sujeto", 180, RetencionReporteFila::getSujeto),
                ColumnaReporte.texto("Doc. sustento", 155, RetencionReporteFila::getDocSustentoResumen),
                ColumnaReporte.texto("Código", 215, RetencionReporteFila::getCodigoResumen),
                ColumnaReporte.moneda("Base", 90, RetencionReporteFila::getBaseImponible),
                ColumnaReporte.texto("%", 65, RetencionReporteFila::getPorcentajeTexto),
                ColumnaReporte.moneda("Retenido", 95, RetencionReporteFila::getValorRetenido),
                ColumnaReporte.texto("Estado SRI", 95, RetencionReporteFila::getEstadoSri)
        );
    }

    @Override
    protected PaginaReporte<RetencionReporteFila> consultar(ReporteFiltro filtro) {
        PaginaRetenciones pagina = dao.listar(filtro.desde(), filtro.hasta(), tipoFiltro,
                filtro.sucursalId(), filtro.texto(), filtro.pagina(), filtro.tamano());
        return new PaginaReporte<>(pagina.getItems(), pagina.getTotal(),
                pagina.getPage(), pagina.getSize());
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbTipo = new ComboBox<>();
        cmbTipo.setPrefWidth(140);
        cmbTipo.getItems().setAll(
                new Opcion("TODOS", "Todos los tipos"),
                new Opcion("1", "Renta"),
                new Opcion("2", "IVA"));
        cmbTipo.setValue(cmbTipo.getItems().get(0));
        cmbTipo.setOnAction(e -> {
            Opcion opcion = cmbTipo.getValue();
            tipoFiltro = opcion != null ? opcion.valor() : "TODOS";
            recargar();
        });
        filtros.getChildren().addAll(new Label("Impuesto:"), cmbTipo);
    }

    @Override
    protected String resumenTotales(List<RetencionReporteFila> items) {
        return resumen(items, "de la página");
    }

    @Override
    protected String resumenTotalesExportacion(List<RetencionReporteFila> items) {
        return resumen(items, "del período");
    }

    private static String resumen(List<RetencionReporteFila> items, String alcance) {
        if (items == null || items.isEmpty()) return "Sin retenciones " + alcance + ".";

        Map<BigDecimal, BigDecimal> renta = new TreeMap<>();
        Map<BigDecimal, BigDecimal> iva = new TreeMap<>();
        BigDecimal total = BigDecimal.ZERO;

        for (RetencionReporteFila f : items) {
            BigDecimal porcentaje = f.getPorcentaje() != null ? f.getPorcentaje() : BigDecimal.ZERO;
            BigDecimal valor = f.getValorRetenido() != null ? f.getValorRetenido() : BigDecimal.ZERO;
            Map<BigDecimal, BigDecimal> destino = "2".equals(f.getTipo()) ? iva : renta;
            destino.merge(porcentaje, valor, BigDecimal::add);
            total = total.add(valor);
        }

        List<String> partes = new ArrayList<>();
        agregarPartes(partes, "Renta", renta);
        agregarPartes(partes, "IVA", iva);
        return "Totales " + alcance + ": " + String.join(" · ", partes)
                + "  ·  Total retenido " + money(total);
    }

    private static void agregarPartes(List<String> partes, String tipo,
                                      Map<BigDecimal, BigDecimal> valores) {
        for (Map.Entry<BigDecimal, BigDecimal> e : valores.entrySet()) {
            String pct = e.getKey().stripTrailingZeros().toPlainString();
            partes.add(tipo + " " + pct + " %: " + money(e.getValue()));
        }
    }

    private static String money(BigDecimal valor) {
        BigDecimal numero = valor.setScale(2, RoundingMode.HALF_UP);
        return numero.signum() < 0
                ? "-$" + numero.abs().toPlainString()
                : "$" + numero.toPlainString();
    }
}
