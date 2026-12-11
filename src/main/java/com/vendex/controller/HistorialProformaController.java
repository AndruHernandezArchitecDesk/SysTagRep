package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.EmpresaDAO;
import com.vendex.dao.ProformaHistorialDAO;
import com.vendex.model.Empresa;
import com.vendex.model.PaginaProformas;
import com.vendex.model.ProformaDoc;
import com.vendex.model.ProformaResumen;
import com.vendex.util.ComboFilter;
import com.vendex.util.ProformaPdfService;
import com.vendex.util.SortTable;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.Duration;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ResourceBundle;

/** Historial de proformas con paginación y reimpresión del PDF desde la base. */
public class HistorialProformaController implements Initializable {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ProformaHistorialDAO dao;
    private final EmpresaDAO empresaDAO;

    public HistorialProformaController() {
        this(AppContext.getInstance());
    }

    public HistorialProformaController(AppContext ctx) {
        this.dao = ctx.proformaHistorialDAO;
        this.empresaDAO = ctx.empresaDAO;
    }

    @FXML private TextField txtBuscar;
    @FXML private DatePicker dpDesde;
    @FXML private DatePicker dpHasta;
    @FXML private ComboBox<Integer> cmbPageSize;
    @FXML private TableView<ProformaResumen> tblProformas;
    @FXML private TableColumn<ProformaResumen, String> colCodigo;
    @FXML private TableColumn<ProformaResumen, java.time.LocalDateTime> colFecha;
    @FXML private TableColumn<ProformaResumen, String> colCliente;
    @FXML private TableColumn<ProformaResumen, String> colIdentificacion;
    @FXML private TableColumn<ProformaResumen, String> colFormaPago;
    @FXML private TableColumn<ProformaResumen, Number> colItems;
    @FXML private TableColumn<ProformaResumen, BigDecimal> colTotal;
    @FXML private TableColumn<ProformaResumen, String> colUsuario;
    @FXML private TableColumn<ProformaResumen, String> colSucursal;
    @FXML private Label lblPaginaInfo;
    @FXML private Button btnAnterior;
    @FXML private Button btnSiguiente;
    @FXML private Button btnReimprimir;

    private final ObservableList<ProformaResumen> lista = FXCollections.observableArrayList();
    private final PauseTransition esperaBusqueda = new PauseTransition(Duration.millis(350));

    private int currentPage = 1;
    private int pageSize = 25;
    private int totalPages = 1;
    private int totalCount = 0;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        colCodigo.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().getCodigo()));
        colFecha.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue().getFecha()));
        colCliente.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().getCliente()));
        colIdentificacion.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().getIdentificacion()));
        colFormaPago.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().getFormaPago()));
        colItems.setCellValueFactory(f -> new SimpleIntegerProperty(f.getValue().getItems()));
        colTotal.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue().getTotal()));
        colUsuario.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().getUsuario()));
        colSucursal.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().getSucursal()));

        colFecha.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(java.time.LocalDateTime valor, boolean vacio) {
                super.updateItem(valor, vacio);
                setText(vacio || valor == null ? "" : valor.format(FECHA));
            }
        });
        colTotal.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(BigDecimal valor, boolean vacio) {
                super.updateItem(valor, vacio);
                setText(vacio || valor == null ? "" : "$" + valor.setScale(2, RoundingMode.HALF_UP));
            }
        });

        tblProformas.setItems(lista);
        tblProformas.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        SortTable.agregarBotones(tblProformas);
        tblProformas.getSelectionModel().selectedItemProperty().addListener(
                (obs, antes, ahora) -> btnReimprimir.setDisable(ahora == null));
        tblProformas.setRowFactory(tv -> {
            TableRow<ProformaResumen> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !fila.isEmpty()) reimprimir(fila.getItem());
            });
            return fila;
        });

        LocalDate hoy = LocalDate.now();
        dpDesde.setValue(hoy.withDayOfMonth(1));
        dpHasta.setValue(hoy);
        dpDesde.setOnAction(e -> { currentPage = 1; cargarDatos(); });
        dpHasta.setOnAction(e -> { currentPage = 1; cargarDatos(); });

        esperaBusqueda.setOnFinished(e -> { currentPage = 1; cargarDatos(); });
        txtBuscar.textProperty().addListener((obs, antes, ahora) -> {
            esperaBusqueda.stop();
            esperaBusqueda.playFromStart();
        });

        iniciarPageSize();
        cargarDatos();
    }

    private void iniciarPageSize() {
        ComboFilter.habilitarEnteros(cmbPageSize, FXCollections.observableArrayList(25, 50, 100));
        cmbPageSize.setValue(25);
        cmbPageSize.setOnAction(e -> {
            Integer valor = cmbPageSize.getValue();
            if (valor == null) {
                try { valor = Integer.parseInt(cmbPageSize.getEditor().getText().trim()); }
                catch (NumberFormatException ignored) {}
            }
            if (valor != null && valor > 0) {
                pageSize = valor;
                currentPage = 1;
                cargarDatos();
            }
        });
    }

    private void cargarDatos() {
        try {
            PaginaProformas pagina = dao.listar(texto(txtBuscar), dpDesde.getValue(), dpHasta.getValue(),
                    currentPage, pageSize);
            int solicitada = currentPage;
            totalCount = pagina.getTotal();
            totalPages = Math.max(1, (int) Math.ceil((double) totalCount / pageSize));
            if (currentPage > totalPages) currentPage = totalPages;
            if (currentPage < 1) currentPage = 1;
            if (solicitada != currentPage) {
                pagina = dao.listar(texto(txtBuscar), dpDesde.getValue(), dpHasta.getValue(),
                        currentPage, pageSize);
            }
            lista.setAll(pagina.getItems());
        } catch (Exception e) {
            lista.clear();
            totalCount = 0;
            totalPages = 1;
        }
        actualizarPaginaInfo();
    }

    private static String texto(TextField campo) {
        return campo != null ? campo.getText() : null;
    }

    private void actualizarPaginaInfo() {
        lblPaginaInfo.setText("Página " + currentPage + " de " + totalPages + " (" + totalCount + " registros)");
        btnAnterior.setDisable(currentPage <= 1);
        btnSiguiente.setDisable(currentPage >= totalPages);
    }

    @FXML
    private void irPaginaAnterior() {
        if (currentPage > 1) { currentPage--; cargarDatos(); }
    }

    @FXML
    private void irPaginaSiguiente() {
        if (currentPage < totalPages) { currentPage++; cargarDatos(); }
    }

    @FXML
    private void reimprimirSeleccion() {
        reimprimir(tblProformas.getSelectionModel().getSelectedItem());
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
                        btnReimprimir.setDisable(tblProformas.getSelectionModel().getSelectedItem() == null);
                        new Alert(Alert.AlertType.WARNING, "No se encontró la proforma seleccionada.").showAndWait();
                    });
                    return;
                }
                List<Empresa> empresas = empresaDAO.listar();
                Empresa empresa = empresas.isEmpty() ? null : empresas.get(0);
                File pdf = ProformaPdfService.generar(doc, empresa);
                boolean abierto = abrirPdf(pdf);
                Platform.runLater(() -> {
                    btnReimprimir.setDisable(tblProformas.getSelectionModel().getSelectedItem() == null);
                    if (!abierto) {
                        new Alert(Alert.AlertType.INFORMATION,
                                "PDF generado en:\n" + pdf.getAbsolutePath()).showAndWait();
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    btnReimprimir.setDisable(tblProformas.getSelectionModel().getSelectedItem() == null);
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
