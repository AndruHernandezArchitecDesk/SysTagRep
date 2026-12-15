package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.EmpresaDAO;
import com.vendex.dao.ProformaHistorialDAO;
import com.vendex.model.Empresa;
import com.vendex.model.PaginaProformas;
import com.vendex.model.ProformaDoc;
import com.vendex.model.ProformaResumen;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.util.ProformaPdfService;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Historial de proformas con paginación y reimpresión del PDF desde la base.
 * Usa {@link ReporteBaseController}: aquí solo se declaran columnas, consulta
 * y la acción de reimpresión.
 */
public class HistorialProformaController extends ReporteBaseController<ProformaResumen> {

    private final ProformaHistorialDAO dao;
    private final EmpresaDAO empresaDAO;
    private Button btnReimprimir;

    public HistorialProformaController() {
        this(AppContext.getInstance());
    }

    public HistorialProformaController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.proformaHistorialDAO;
        this.empresaDAO = ctx.empresaDAO;
    }

    @Override
    protected String titulo() {
        return "Historial de Proformas";
    }

    @Override
    protected String icono() {
        return "fas-file-alt";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Código, cliente, identificación o usuario";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
    }

    @Override
    protected List<ColumnaReporte<ProformaResumen>> columnas() {
        return List.of(
                ColumnaReporte.texto("Código", 130, ProformaResumen::getCodigo),
                ColumnaReporte.fechaHora("Fecha", 140, ProformaResumen::getFecha),
                ColumnaReporte.texto("Cliente", 190, ProformaResumen::getCliente),
                ColumnaReporte.texto("Identificación", 110, ProformaResumen::getIdentificacion),
                ColumnaReporte.texto("Forma de Pago", 110, ProformaResumen::getFormaPago),
                ColumnaReporte.entero("Ítems", 60, ProformaResumen::getItems),
                ColumnaReporte.moneda("Total", 100, ProformaResumen::getTotal),
                ColumnaReporte.texto("Usuario", 120, ProformaResumen::getUsuario),
                ColumnaReporte.texto("Sucursal", 100, ProformaResumen::getSucursal)
        );
    }

    @Override
    protected PaginaReporte<ProformaResumen> consultar(ReporteFiltro filtro) {
        PaginaProformas pagina = dao.listar(filtro.texto(), filtro.desde(), filtro.hasta(),
                filtro.sucursalId(), filtro.pagina(), filtro.tamano());
        return new PaginaReporte<>(pagina.getItems(), pagina.getTotal(), pagina.getPage(), pagina.getSize());
    }

    @Override
    protected void configurarAcciones(HBox acciones) {
        btnReimprimir = new Button("Reimprimir PDF", new FontIcon("fas-print"));
        btnReimprimir.getStyleClass().add("btn-guardar");
        btnReimprimir.setDisable(true);
        btnReimprimir.setOnAction(e -> reimprimir(tblReporte.getSelectionModel().getSelectedItem()));
        acciones.getChildren().add(btnReimprimir);
    }

    @Override
    protected void alSeleccionar(ProformaResumen item) {
        if (btnReimprimir != null) btnReimprimir.setDisable(item == null);
    }

    @Override
    protected void alDobleClic(ProformaResumen item) {
        reimprimir(item);
    }

    @Override
    protected String resumenTotales(List<ProformaResumen> items) {
        if (items == null || items.isEmpty()) return "Sin resultados en el período.";
        return "Total de la página: " + total(items);
    }

    @Override
    protected String resumenTotalesExportacion(List<ProformaResumen> items) {
        if (items == null || items.isEmpty()) return "Sin resultados en el período.";
        return "Total del período: " + total(items);
    }

    private static String total(List<ProformaResumen> items) {
        BigDecimal total = items.stream()
                .map(ProformaResumen::getTotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return "$" + total.setScale(2, RoundingMode.HALF_UP)
                + "  ·  " + items.size() + " proformas";
    }

    private void reimprimir(ProformaResumen seleccion) {
        if (seleccion == null) return;
        final int id = seleccion.getId();
        btnReimprimir.setDisable(true);
        // La generación del PDF y el visor pueden tardar o bloquearse (Wayland);
        // se ejecutan fuera del hilo de JavaFX para no congelar la ventana.
        Thread hilo = new Thread(() -> {
            try {
                ProformaDoc doc = dao.obtener(id);
                if (doc == null) {
                    Platform.runLater(() -> {
                        btnReimprimir.setDisable(tblReporte.getSelectionModel().getSelectedItem() == null);
                        new Alert(Alert.AlertType.WARNING, "No se encontró la proforma seleccionada.").showAndWait();
                    });
                    return;
                }
                List<Empresa> empresas = empresaDAO.listar();
                Empresa empresa = empresas.isEmpty() ? null : empresas.get(0);
                File pdf = ProformaPdfService.generar(doc, empresa);
                boolean abierto = abrirPdf(pdf);
                Platform.runLater(() -> {
                    btnReimprimir.setDisable(tblReporte.getSelectionModel().getSelectedItem() == null);
                    if (!abierto) {
                        new Alert(Alert.AlertType.INFORMATION,
                                "PDF generado en:\n" + pdf.getAbsolutePath()).showAndWait();
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    btnReimprimir.setDisable(tblReporte.getSelectionModel().getSelectedItem() == null);
                    new Alert(Alert.AlertType.ERROR,
                            "No se pudo reimprimir la proforma: " + e.getMessage()).showAndWait();
                });
            }
        }, "reimprimir-proforma");
        hilo.setDaemon(true);
        hilo.start();
    }

    /**
     * Abre el PDF con el visor del sistema. En Linux/BSD se usa siempre xdg-open:
     * {@code java.awt.Desktop.open} puede bloquear el hilo en sesiones Wayland.
     */
    private boolean abrirPdf(File pdf) {
        if (pdf == null || !pdf.exists()) return false;
        String os = System.getProperty("os.name", "").toLowerCase();
        try {
            ProcessBuilder pb;
            if (os.contains("win")) {
                pb = new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", pdf.getAbsolutePath());
            } else if (os.contains("mac")) {
                pb = new ProcessBuilder("open", pdf.getAbsolutePath());
            } else {
                pb = new ProcessBuilder("xdg-open", pdf.getAbsolutePath());
            }
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            pb.start();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
