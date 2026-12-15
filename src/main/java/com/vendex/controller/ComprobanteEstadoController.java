package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.ComprobanteEstadoReporteDAO;
import com.vendex.model.PaginaComprobantes;
import com.vendex.model.SeguimientoSriItem;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reporte tributario "Comprobantes por estado": unifica facturas, notas de
 * crédito, notas de débito, guías y retenciones para detectar de un vistazo
 * qué documentos siguen sin autorizar. Solo consulta y exporta.
 */
public class ComprobanteEstadoController extends ReporteBaseController<SeguimientoSriItem> {

    private final ComprobanteEstadoReporteDAO dao;

    private ComboBox<Opcion> cmbTipo;
    private ComboBox<Opcion> cmbEstado;
    private volatile String tipoFiltro = "TODOS";
    private volatile String estadoFiltro = "TODOS";
    private volatile Map<String, Integer> porEstadoPeriodo = Map.of();

    private record Opcion(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public ComprobanteEstadoController() {
        this(AppContext.getInstance());
    }

    public ComprobanteEstadoController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.comprobanteEstadoReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Comprobantes por estado";
    }

    @Override
    protected String icono() {
        return "fas-file-invoice";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Número, cliente, estado, clave o tipo";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
    }

    @Override
    protected List<ColumnaReporte<SeguimientoSriItem>> columnas() {
        return List.of(
                ColumnaReporte.fechaHora("Fecha", 130, SeguimientoSriItem::getFecha),
                ColumnaReporte.texto("Tipo", 90, SeguimientoSriItem::getTipoLabel),
                ColumnaReporte.texto("Número", 150, SeguimientoSriItem::getNumComprobante),
                ColumnaReporte.texto("Cliente / Sujeto", 190, SeguimientoSriItem::getNombreCliente),
                ColumnaReporte.moneda("Total", 95, SeguimientoSriItem::getTotal),
                ColumnaReporte.texto("Estado SRI", 115, SeguimientoSriItem::getEstadoSri),
                ColumnaReporte.texto("Clave de acceso", 260, SeguimientoSriItem::getClaveAcceso)
        );
    }

    @Override
    protected PaginaReporte<SeguimientoSriItem> consultar(ReporteFiltro filtro) {
        PaginaComprobantes pagina = dao.listar(filtro.desde(), filtro.hasta(),
                tipoFiltro, estadoFiltro, filtro.sucursalId(), filtro.texto(),
                filtro.pagina(), filtro.tamano());
        porEstadoPeriodo = pagina.getPorEstado() != null ? pagina.getPorEstado() : Map.of();
        return new PaginaReporte<>(pagina.getItems(), pagina.getTotal(),
                pagina.getPage(), pagina.getSize());
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbTipo = new ComboBox<>();
        cmbTipo.setPrefWidth(160);
        cmbTipo.getItems().setAll(
                new Opcion("TODOS", "Todos los tipos"),
                new Opcion("FACTURA", "Facturas"),
                new Opcion("NC", "Notas de crédito"),
                new Opcion("ND", "Notas de débito"),
                new Opcion("GUIA", "Guías de remisión"),
                new Opcion("RETENCION", "Retenciones"));
        cmbTipo.setValue(cmbTipo.getItems().get(0));
        cmbTipo.setOnAction(e -> {
            Opcion opcion = cmbTipo.getValue();
            tipoFiltro = opcion != null ? opcion.valor() : "TODOS";
            recargar();
        });

        cmbEstado = new ComboBox<>();
        cmbEstado.setPrefWidth(200);
        cmbEstado.getItems().setAll(
                new Opcion("TODOS", "Todos los estados"),
                new Opcion("SIN AUTORIZAR", "Sin autorizar (por revisar)"),
                new Opcion("AUTORIZADO", "Autorizados"),
                new Opcion("PENDIENTE", "Pendientes de envío"),
                new Opcion("RECIBIDA", "Recibidos por el SRI"),
                new Opcion("RECHAZADA", "Rechazados"),
                new Opcion("DEVUELTA", "Devueltos"),
                new Opcion("ANULADO", "Anulados"),
                new Opcion("ERROR", "Con error"),
                new Opcion("NO ENVIADO", "No enviados"),
                new Opcion("AGOTADA", "Agotados"));
        cmbEstado.setValue(cmbEstado.getItems().get(0));
        cmbEstado.setOnAction(e -> {
            Opcion opcion = cmbEstado.getValue();
            estadoFiltro = opcion != null ? opcion.valor() : "TODOS";
            recargar();
        });

        filtros.getChildren().addAll(new Label("Tipo:"), cmbTipo,
                new Label("Estado SRI:"), cmbEstado);
    }

    @Override
    protected String resumenTotales(List<SeguimientoSriItem> items) {
        return resumen(porEstadoPeriodo, "del período");
    }

    @Override
    protected String resumenTotalesExportacion(List<SeguimientoSriItem> items) {
        Map<String, Integer> conteo = new LinkedHashMap<>();
        if (items != null) {
            for (SeguimientoSriItem item : items) {
                conteo.merge(normalizarEstado(item.getEstadoSri()), 1, Integer::sum);
            }
        }
        return resumen(conteo, "del período exportado");
    }

    /** Unifica masculino/femenino de los estados históricos del SRI. */
    private static String normalizarEstado(String estado) {
        String e = estado != null ? estado.trim().toUpperCase() : "";
        return switch (e) {
            case "AUTORIZADO", "AUTORIZADA" -> "AUTORIZADO";
            case "ANULADO", "ANULADA" -> "ANULADO";
            case "RECHAZADO", "RECHAZADA" -> "RECHAZADA";
            case "DEVUELTO", "DEVUELTA" -> "DEVUELTA";
            case "NO AUTORIZADO", "NO AUTORIZADA" -> "NO AUTORIZADO";
            default -> e;
        };
    }

    private static String resumen(Map<String, Integer> conteo, String alcance) {
        if (conteo == null) conteo = Map.of();
        int total = 0;
        int autorizados = 0;
        int anulados = 0;
        int rechazados = 0;
        for (Map.Entry<String, Integer> e : conteo.entrySet()) {
            int cantidad = e.getValue() != null ? e.getValue() : 0;
            total += cantidad;
            switch (e.getKey() != null ? e.getKey().toUpperCase() : "") {
                case "AUTORIZADO" -> autorizados += cantidad;
                case "ANULADO" -> anulados += cantidad;
                case "RECHAZADA", "DEVUELTA", "NO AUTORIZADO" -> rechazados += cantidad;
                default -> { }
            }
        }
        if (total == 0) return "Sin comprobantes " + alcance + ".";
        int pendientes = Math.max(0, total - autorizados - anulados - rechazados);
        return "Comprobantes " + alcance + ": " + total
                + "  ·  Autorizados: " + autorizados
                + "  ·  Pendientes: " + pendientes
                + "  ·  Rechazados: " + rechazados
                + "  ·  Anulados: " + anulados;
    }
}
