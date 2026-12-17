package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.AntiguedadSaldoReporteDAO;
import com.vendex.model.AntiguedadDocumento;
import com.vendex.model.AntiguedadSaldoFila;
import com.vendex.model.PaginaAntiguedadSaldo;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.util.ThemeManager;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Reporte financiero "Antigüedad de saldos": agrupa las cuentas pendientes por
 * cliente (por cobrar) o proveedor (por pagar) en los rangos corriente, 1–30,
 * 31–60, 61–90 y más de 90 días. El saldo usa la misma regla que las vistas de
 * cartera ({@code total - adelanto}) y el doble clic abre el detalle de
 * documentos que componen la fila.
 */
public class AntiguedadSaldoController extends ReporteBaseController<AntiguedadSaldoFila> {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AntiguedadSaldoReporteDAO dao;

    private ComboBox<Opcion> cmbTipo;
    private DatePicker dpCorte;
    private volatile String tipoFiltro = "COBRAR";

    private record Opcion(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public AntiguedadSaldoController() {
        this(AppContext.getInstance());
    }

    public AntiguedadSaldoController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.antiguedadSaldoReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Antigüedad de saldos";
    }

    @Override
    protected String icono() {
        return "fas-clock";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Cliente (nombre o identificación)";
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
    protected List<ColumnaReporte<AntiguedadSaldoFila>> columnas() {
        return List.of(
                ColumnaReporte.texto("Identificación", 110, AntiguedadSaldoFila::getIdentificacion),
                ColumnaReporte.texto("Cliente / Proveedor", 230, AntiguedadSaldoFila::getTercero),
                ColumnaReporte.moneda("Corriente", 100, AntiguedadSaldoFila::getCorriente),
                ColumnaReporte.moneda("1–30 días", 100, AntiguedadSaldoFila::getD1a30),
                ColumnaReporte.moneda("31–60 días", 100, AntiguedadSaldoFila::getD31a60),
                ColumnaReporte.moneda("61–90 días", 100, AntiguedadSaldoFila::getD61a90),
                ColumnaReporte.moneda("Más de 90", 100, AntiguedadSaldoFila::getMas90),
                ColumnaReporte.moneda("Total", 110, AntiguedadSaldoFila::getTotal)
        );
    }

    @Override
    protected PaginaReporte<AntiguedadSaldoFila> consultar(ReporteFiltro filtro) {
        PaginaAntiguedadSaldo pagina = dao.listar(tipoFiltro, corte(filtro),
                filtro.sucursalId(), filtro.texto(), filtro.pagina(), filtro.tamano());
        return new PaginaReporte<>(pagina.getItems(), pagina.getTotal(),
                pagina.getPage(), pagina.getSize());
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbTipo = new ComboBox<>();
        cmbTipo.setPrefWidth(140);
        cmbTipo.getItems().setAll(
                new Opcion("COBRAR", "Por cobrar"),
                new Opcion("PAGAR", "Por pagar"));
        cmbTipo.setValue(cmbTipo.getItems().get(0));
        cmbTipo.setOnAction(e -> {
            Opcion opcion = cmbTipo.getValue();
            tipoFiltro = opcion != null ? opcion.valor() : "COBRAR";
            txtBuscar.setPromptText("COBRAR".equals(tipoFiltro)
                    ? "Cliente (nombre o identificación)"
                    : "Proveedor (nombre o identificación)");
            recargar();
        });

        dpCorte = new DatePicker();
        dpCorte.setPrefWidth(140);
        dpCorte.setValue(dpHasta.getValue() != null ? dpHasta.getValue() : LocalDate.now());
        dpCorte.setOnAction(e -> {
            sincronizarCorte();
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Tipo:"), cmbTipo,
                new Label("Fecha de corte:"), dpCorte));
    }

    private void sincronizarCorte() {
        LocalDate corte = dpCorte.getValue();
        if (corte == null) return;
        dpDesde.setValue(corte);
        dpHasta.setValue(corte);
    }

    private static LocalDate corte(ReporteFiltro filtro) {
        return filtro.hasta() != null ? filtro.hasta() : LocalDate.now();
    }

    @Override
    protected String resumenTotales(List<AntiguedadSaldoFila> items) {
        return resumen(items, "de la página");
    }

    @Override
    protected String resumenTotalesExportacion(List<AntiguedadSaldoFila> items) {
        return resumen(items, "generales al corte");
    }

    private static String resumen(List<AntiguedadSaldoFila> items, String alcance) {
        if (items == null || items.isEmpty()) {
            return "Sin saldos pendientes " + alcance + ".";
        }
        BigDecimal corriente = BigDecimal.ZERO;
        BigDecimal d1a30 = BigDecimal.ZERO;
        BigDecimal d31a60 = BigDecimal.ZERO;
        BigDecimal d61a90 = BigDecimal.ZERO;
        BigDecimal mas90 = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (AntiguedadSaldoFila f : items) {
            corriente = corriente.add(cero(f.getCorriente()));
            d1a30 = d1a30.add(cero(f.getD1a30()));
            d31a60 = d31a60.add(cero(f.getD31a60()));
            d61a90 = d61a90.add(cero(f.getD61a90()));
            mas90 = mas90.add(cero(f.getMas90()));
            total = total.add(cero(f.getTotal()));
        }
        return "Totales " + alcance + ": Corriente " + money(corriente)
                + "  ·  1–30 " + money(d1a30)
                + "  ·  31–60 " + money(d31a60)
                + "  ·  61–90 " + money(d61a90)
                + "  ·  +90 " + money(mas90)
                + "  ·  Total " + money(total);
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

    @Override
    protected void alDobleClic(AntiguedadSaldoFila fila) {
        if (fila == null) return;
        boolean porCobrar = !"PAGAR".equals(tipoFiltro);
        LocalDate corte = dpCorte.getValue() != null ? dpCorte.getValue() : LocalDate.now();
        List<AntiguedadDocumento> documentos =
                dao.detalle(tipoFiltro, fila.getTerceroId(), corte, sucursalId());
        if (documentos.isEmpty()) {
            Alert alerta = new Alert(Alert.AlertType.INFORMATION);
            alerta.setTitle("Sin documentos");
            alerta.setHeaderText("No hay documentos pendientes");
            alerta.setContentText(fila.getTercero() + " no tiene saldo pendiente al corte.");
            alerta.showAndWait();
            return;
        }

        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        if (tblReporte.getScene() != null) modal.initOwner(tblReporte.getScene().getWindow());
        modal.setTitle("Detalle de " + (porCobrar ? "cuentas por cobrar" : "cuentas por pagar"));

        Label titulo = new Label((porCobrar ? "Por cobrar — " : "Por pagar — ") + fila.getTercero());
        titulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        Label subtitulo = new Label("Identificación: " + fila.getIdentificacion()
                + "    ·    Fecha de corte: " + corte.format(FECHA));
        subtitulo.setStyle("-fx-font-size: 12px;");

        TableView<AntiguedadDocumento> tabla = new TableView<>();
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.getColumns().add(columna("Documento", 130,
                d -> d.getCodigo() != null ? d.getCodigo() : ""));
        if (!porCobrar) {
            tabla.getColumns().add(columna("Descripción", 240,
                    d -> d.getDescripcion() != null ? d.getDescripcion() : ""));
        }
        tabla.getColumns().add(columna("Fecha", 95,
                d -> d.getFecha() != null ? d.getFecha().format(FECHA) : ""));
        tabla.getColumns().add(columna("Vencimiento", 95,
                d -> d.getVencimiento() != null ? d.getVencimiento().format(FECHA) : ""));
        tabla.getColumns().add(columna("Días vencidos", 95,
                d -> String.valueOf(Math.max(0, d.getDiasVencido()))));
        tabla.getColumns().add(columna("Total", 95, d -> money(d.getTotal())));
        tabla.getColumns().add(columna("Adelanto", 95, d -> money(d.getAdelanto())));
        tabla.getColumns().add(columna("Saldo", 95, d -> money(d.getSaldo())));
        tabla.getItems().setAll(documentos);
        tabla.setPrefHeight(360);
        VBox.setVgrow(tabla, javafx.scene.layout.Priority.ALWAYS);

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal adelanto = BigDecimal.ZERO;
        BigDecimal saldo = BigDecimal.ZERO;
        for (AntiguedadDocumento d : documentos) {
            total = total.add(cero(d.getTotal()));
            adelanto = adelanto.add(cero(d.getAdelanto()));
            saldo = saldo.add(cero(d.getSaldo()));
        }
        Label totales = new Label("Total " + money(total)
                + "   ·   Adelantos " + money(adelanto)
                + "   ·   Saldo pendiente " + money(saldo));
        totales.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");
        HBox pie = new HBox(10, totales);
        pie.setAlignment(Pos.CENTER_RIGHT);

        Button cerrar = new Button("Cerrar");
        cerrar.setOnAction(e -> modal.close());
        HBox acciones = new HBox(10, cerrar);
        acciones.setAlignment(Pos.CENTER_RIGHT);

        VBox contenido = new VBox(12, titulo, subtitulo, tabla, pie, acciones);
        contenido.setPadding(new Insets(18));

        Scene escena = new Scene(contenido, porCobrar ? 760 : 920, 540);
        ThemeManager.aplicarTemaGuardado(escena);
        modal.setScene(escena);
        modal.showAndWait();
    }

    private static TableColumn<AntiguedadDocumento, String> columna(
            String titulo, double ancho, java.util.function.Function<AntiguedadDocumento, String> valor) {
        TableColumn<AntiguedadDocumento, String> columna = new TableColumn<>(titulo);
        columna.setPrefWidth(ancho);
        columna.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(valor.apply(cd.getValue())));
        return columna;
    }
}
