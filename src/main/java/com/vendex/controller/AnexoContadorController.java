package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.AnexoContadorReporteDAO;
import com.vendex.model.AnexoContador;
import com.vendex.model.AnexoResumenFila;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.ContextoExportacion;
import com.vendex.reportes.ExportadorAnexoContador;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Exportación para el contador / ATS. Vista previa de las cuatro hojas del
 * Excel (Ventas, Compras, Retenciones y Anulados) y generación del libro en
 * segundo plano con los filtros de período, sucursal y texto.
 */
public class AnexoContadorController extends ReporteBaseController<AnexoResumenFila> {

    private final AnexoContadorReporteDAO dao;

    private Button btnExportarContador;
    private boolean exportandoContador;

    public AnexoContadorController() {
        this(AppContext.getInstance());
    }

    public AnexoContadorController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.anexoContadorReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Exportación para contador / ATS";
    }

    @Override
    protected String icono() {
        return "fas-file-excel";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Cliente, proveedor, número, estado o clave (aplica a las 4 hojas)";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
    }

    @Override
    protected List<ColumnaReporte<AnexoResumenFila>> columnas() {
        return List.of(
                ColumnaReporte.texto("Hoja", 140, AnexoResumenFila::getHoja),
                ColumnaReporte.entero("Registros", 90, AnexoResumenFila::getRegistros),
                ColumnaReporte.moneda("Total", 120, AnexoResumenFila::getTotal),
                ColumnaReporte.texto("Contenido", 480, AnexoResumenFila::getDetalle));
    }

    @Override
    protected PaginaReporte<AnexoResumenFila> consultar(ReporteFiltro filtro) {
        AnexoContador anexo = dao.cargar(filtro.desde(), filtro.hasta(),
                filtro.sucursalId(), filtro.texto());
        List<AnexoResumenFila> filas = anexo.resumenFilas();
        return new PaginaReporte<>(filas, filas.size(), 1, Math.max(1, filtro.tamano()));
    }

    @Override
    protected void configurarAcciones(HBox acciones) {
        btnExportarContador = new Button("Excel contador (4 hojas)", new FontIcon("fas-file-excel"));
        btnExportarContador.setOnAction(e -> exportarContador());
        acciones.getChildren().add(btnExportarContador);
    }

    @Override
    protected String resumenTotales(List<AnexoResumenFila> items) {
        return resumen(items, "del período");
    }

    @Override
    protected String resumenTotalesExportacion(List<AnexoResumenFila> items) {
        return resumen(items, "del período");
    }

    private static String resumen(List<AnexoResumenFila> items, String alcance) {
        if (items == null || items.isEmpty()) return "Sin información para exportar " + alcance + ".";
        StringBuilder sb = new StringBuilder();
        for (AnexoResumenFila r : items) {
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append(r.getHoja()).append(": ").append(r.getRegistros())
                    .append(" (").append(money(r.getTotal())).append(")");
        }
        return sb.toString();
    }

    private void exportarContador() {
        if (exportandoContador) return;
        File destino = elegirDestino(false);
        if (destino == null) return;

        final LocalDate desde = dpDesde.getValue();
        final LocalDate hasta = dpHasta.getValue();
        final String texto = txtBuscar.getText();
        final Integer sucursal = sucursalId();
        final String sucursalNombre = cmbSucursal.getValue() != null
                ? cmbSucursal.getValue().toString() : "";
        final String usuario = usuarioActual();
        final String titulo = titulo();

        exportandoContador = true;
        mostrarCargando(true);
        deshabilitarBotonesExportacion(true);

        Task<AnexoContador> tarea = new Task<>() {
            @Override
            protected AnexoContador call() throws Exception {
                AnexoContador anexo = dao.cargar(desde, hasta, sucursal, texto);
                ContextoExportacion contexto = new ContextoExportacion(
                        titulo, desde, hasta, sucursalNombre, texto, usuario,
                        LocalDateTime.now(), empresa());
                ExportadorAnexoContador.exportar(destino, contexto, anexo);
                return anexo;
            }
        };

        tarea.setOnSucceeded(e -> {
            terminarExportacionContador();
            AnexoContador anexo = tarea.getValue();
            String detalle = anexo != null
                    ? "\nHojas: Ventas (" + anexo.getVentas().size()
                        + "), Compras (" + anexo.getCompras().size()
                        + "), Retenciones (" + anexo.getRetenciones().size()
                        + "), Anulados (" + anexo.getAnulados().size() + ")"
                    : "";
            Alert alerta = new Alert(Alert.AlertType.INFORMATION);
            alerta.setTitle("Exportación completada");
            alerta.setHeaderText("Excel para el contador generado");
            alerta.setContentText("Archivo generado:\n" + destino.getAbsolutePath() + detalle);
            alerta.showAndWait();
        });

        tarea.setOnFailed(e -> {
            terminarExportacionContador();
            Throwable error = tarea.getException();
            Alert alerta = new Alert(Alert.AlertType.ERROR);
            alerta.setTitle("Error al exportar");
            alerta.setHeaderText("No se pudo generar el Excel para el contador");
            alerta.setContentText(error != null && error.getMessage() != null
                    ? error.getMessage() : "Error desconocido");
            alerta.showAndWait();
        });

        Thread hilo = new Thread(tarea, "reporte-anexo-contador");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void terminarExportacionContador() {
        exportandoContador = false;
        mostrarCargando(false);
        deshabilitarBotonesExportacion(false);
    }

    private void deshabilitarBotonesExportacion(boolean deshabilitar) {
        if (btnExportarContador != null) btnExportarContador.setDisable(deshabilitar);
        if (btnExportarExcel != null) btnExportarExcel.setDisable(deshabilitar);
        if (btnExportarPdf != null) btnExportarPdf.setDisable(deshabilitar);
    }

    private static String money(BigDecimal valor) {
        BigDecimal numero = (valor != null ? valor : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        return numero.signum() < 0
                ? "-$" + numero.abs().toPlainString()
                : "$" + numero.toPlainString();
    }
}
