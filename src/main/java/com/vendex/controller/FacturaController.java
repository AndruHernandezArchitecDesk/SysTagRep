package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.remote.ApiConfig;
import com.vendex.remote.RestClient;
import com.vendex.offline.OfflineHelper;
import com.vendex.offline.LocalOperationQueue;
import com.vendex.offline.OperacionOffline;
import com.vendex.offline.OfflineUI;
import com.vendex.dao.EmpresaDAO;
import com.vendex.dao.ClienteDAO;
import com.vendex.dao.InventarioDAO;
import com.vendex.dao.LogDAO;
import com.vendex.service.FacturaService;
import com.vendex.service.ProductoTemporalFactura;
import com.vendex.util.EmailService;
import com.vendex.util.ElectronicoUtil;
import com.vendex.dao.ComprobanteDAO;
import com.vendex.dao.SecuenciaDocumentoDAO;
import com.vendex.model.*;
import com.vendex.util.ConfigFirma;
import com.vendex.util.ConfigAmbiente;
import com.vendex.util.SRIWebService;
import com.vendex.util.PrecioCeldaConverter;
import com.vendex.util.SortTable;
import com.vendex.util.ComboFilter;
import com.vendex.util.AppConstants;
import com.vendex.util.LogoManager;
import com.vendex.util.ThemeManager;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.awt.Desktop;
import java.nio.file.Files;
import java.nio.file.Paths;
import javafx.util.StringConverter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import com.vendex.dao.SecuenciaDocumentoDAOPostgres;
import com.vendex.dao.ComprobanteDAOPostgres;
import com.vendex.dao.InventarioDAOPostgres;
import com.vendex.dao.ClienteDAOPostgres;
import com.vendex.dao.EmpresaDAOPostgres;
import com.vendex.dao.LogDAOPostgres;

public class FacturaController implements Initializable, DocumentoVendexi {

    public FacturaController() {
        this(com.vendex.config.AppContext.getInstance());
    }

    public FacturaController(com.vendex.config.AppContext ctx) {
        this.daoEmpresa = ctx.empresaDAO;
        this.daoCliente = ctx.clienteDAO;
        this.daoInventario = ctx.inventarioDAO;
        this.daoComprobante = ctx.comprobanteDAO;
        this.logDAO = ctx.logDAO;
        this.secuenciaDAO = ctx.secuenciaDAO;
        this.facturaService = ctx.facturaService;
    }

    private static final Logger LOGGER = Logger.getLogger(FacturaController.class.getName());

    @FXML private ImageView imgLogo;
    @FXML private Label lblRazonSocial, lblRuc, lblDireccion, lblCorreo, lblTelefono, lblNumFactura;

    @FXML private ComboBox<Cliente> cmbCliente;
    @FXML private Button btnAgregarCliente;
    @FXML private TextField txtNombre, txtIdentificacion, txtDireccion, txtCorreo, txtTelefono;
    @FXML private DatePicker dpFechaFactura;

    @FXML private TextField txtBuscarProducto;
    @FXML private TableView<Inventario> tblInventarioBusqueda;
    @FXML private TableColumn<Inventario, String> colInvCodigo, colInvDescripcion;
    @FXML private TableColumn<Inventario, String> colInvMarca;
    @FXML private TableColumn<Inventario, Integer> colInvStock;
    @FXML private TableColumn<Inventario, BigDecimal> colInvPrecio;
    @FXML private TableColumn<Inventario, String> colInvUbicacion;

    @FXML private TableView<FacturaDetalle> tblDetalle;
    @FXML private TableColumn<FacturaDetalle, String> colCodigo, colDescripcion;
    @FXML private TableColumn<FacturaDetalle, Integer> colCantidad;
    @FXML private TableColumn<FacturaDetalle, BigDecimal> colPrecioUnitario, colPrecioTotal;
    @FXML private TableColumn<FacturaDetalle, Void> colAcciones;

    @FXML private Label lblSubtotal, lblIva, lblDescuento, lblTotal;
    @FXML private TextField txtDescuento;
    @FXML private ComboBox<String> cmbFormaPago;
    @FXML private ComboBox<String> cmbDescuento;
    @FXML private HBox pnlCredito;
    @FXML private ComboBox<Integer> cmbMesesPlazo;
    @FXML private ComboBox<String> cmbInteres;
    @FXML private ComboBox<String> cmbAmbiente;
    private ChatWidgetController vendexi;
    private Button btnProductoTemporal;

    private final EmpresaDAO daoEmpresa;
    private final ClienteDAO daoCliente;
    private final InventarioDAO daoInventario;
    private final ComprobanteDAO daoComprobante;
    private final LogDAO logDAO;
    private final SecuenciaDocumentoDAO secuenciaDAO;
    private final FacturaService facturaService;

    private Empresa empresaActual;

    private ObservableList<Cliente> clientes;
    private ObservableList<Inventario> listaInventario = FXCollections.observableArrayList();
    private ObservableList<FacturaDetalle> itemsDetalle = FXCollections.observableArrayList();

    private String rutaP12Config = "";
    private String claveP12Config = "";

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        com.vendex.util.DatabaseInputLimits.limit(txtTelefono, 25);
        dpFechaFactura.setValue(LocalDate.now());
        cargarLogo();
        obtenerDatosEmpresa();
        obtenerNumFactura();

        String[] firmaConfig = ConfigFirma.cargar();
        rutaP12Config = firmaConfig[0];
        claveP12Config = firmaConfig[1];

        cargarListaClientes();
        cargarFormasPago();
        cargarCredito();
        cargarDescuento();

        iniciarTablaInventario();
        iniciarTablaDetalle();

        tblInventarioBusqueda.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        aplicarPoliticaColumnasDetalle();
        SortTable.agregarBotones(tblInventarioBusqueda);

        cargarAmbiente();
        configurarProductoTemporal();
        cmbCliente.valueProperty().addListener((o, anterior, actual) -> {
            if (vendexi != null) vendexi.documentoModificado(this);
        });
    }

    @Override
    public void conectarVendexi(ChatWidgetController asistente) {
        vendexi = asistente;
    }

    @Override
    public javafx.scene.Parent formularioGuia() {
        // El encabezado es hijo directo de la raíz; no depende del skin del ScrollPane.
        for (javafx.scene.Parent p = imgLogo.getParent(); p != null; p = p.getParent()) {
            if (p instanceof javafx.scene.layout.BorderPane) return p;
        }
        return null;
    }

    @Override
    public java.util.function.Consumer<Inventario> accionAgregarVendexi() {
        return this::agregarSugeridoVendexi;
    }

    @Override
    public com.vendex.service.VendexiSugerenciaService.Contexto contextoVendexi() {
        List<com.vendex.service.VendexiSugerenciaService.Linea> lineas = new ArrayList<>();
        for (FacturaDetalle d : itemsDetalle) {
            int stock = 0;
            for (Inventario inv : listaInventario) {
                if (inv.getId() == d.getInventarioId()) { stock = inv.getCantidad(); break; }
            }
            lineas.add(new com.vendex.service.VendexiSugerenciaService.Linea(
                    d.getInventarioId(), d.getCodigo(), d.getDescripcion(),
                    d.getCantidad(), d.getPrecioUnitario(), stock));
        }
        return new com.vendex.service.VendexiSugerenciaService.Contexto(
                "factura", cmbCliente.getValue() != null, lineas);
    }

    /** Complementarios por IA tras agregar un producto (silencioso si IA no disponible). */
    private void consultarComplementariosVendexi(Inventario agregado) {
        if (vendexi == null) return;
        vendexi.consultarComplementarios(this, agregado, new ArrayList<>(listaInventario), null);
    }

    /** Agrega un producto al aceptar explícitamente la sugerencia del capibara. */
    private void agregarSugeridoVendexi(Inventario i) {
        boolean existe = false;
        for (FacturaDetalle d : itemsDetalle) {
            if (d.getInventarioId() == i.getId()) {
                d.setCantidad(d.getCantidad() + 1);
                existe = true;
                break;
            }
        }
        if (!existe) {
            itemsDetalle.add(new FacturaDetalle(i.getId(), i.getCodigo(), i.getDescripcion(), 1, i.getPrecioVenta()));
        }
        tblDetalle.refresh();
        calcularTotales();
    }

    private void cargarAmbiente() {
        ComboFilter.habilitar(cmbAmbiente, FXCollections.observableArrayList(AppConstants.AMBIENTE_PRUEBAS, AppConstants.AMBIENTE_PRODUCCION));
        String ambiente = ConfigAmbiente.cargar();
        if (cmbAmbiente.getValue() == null || !cmbAmbiente.getValue().equals(ambiente)) {
            cmbAmbiente.setValue(ambiente);
        }
        cmbAmbiente.valueProperty().addListener((obs, old, val) -> ConfigAmbiente.guardar(val));
    }

    private File obtenerDirectorioEscritorio() {
        // Carpetas por tipo: Documentos/<Empresa>/Factura/yyyy-MM-dd/.
        return com.vendex.util.DirectorioComprobantes.dirTipoFile(com.vendex.util.DirectorioComprobantes.CARPETA_FACTURA);
    }

    private void cargarFormasPago() {
        ComboFilter.habilitar(cmbFormaPago, FXCollections.observableArrayList(
            "Efectivo", "Tarjeta de Crédito", "Tarjeta de Débito",
            "Transferencia", "Depósito", "Cheque", AppConstants.FORMA_PAGO_CREDITO
        ));
        cmbFormaPago.getSelectionModel().selectFirst();
    }

    private void cargarCredito() {
        ObservableList<Integer> meses = FXCollections.observableArrayList();
        for (int m : AppConstants.MESES_PLAZO) meses.add(m);
        ComboFilter.habilitarEnteros(cmbMesesPlazo, meses);
        cmbMesesPlazo.getSelectionModel().selectFirst();

        ComboFilter.habilitar(cmbInteres, FXCollections.observableArrayList(AppConstants.TASAS_INTERES));
        cmbInteres.getSelectionModel().selectFirst();

        cmbFormaPago.valueProperty().addListener((obs, old, valor) -> {
            boolean esCredito = AppConstants.FORMA_PAGO_CREDITO.equals(valor);
            pnlCredito.setVisible(esCredito);
            pnlCredito.setManaged(esCredito);
        });
    }

    private void cargarDescuento() {
        // Descuento en VALOR FIJO ($): combo editable sin presets de porcentaje.
        cmbDescuento.getItems().clear();
        cmbDescuento.setValue("0");
        cmbDescuento.getEditor().setPromptText("$ 0.00 valor fijo");
        cmbDescuento.valueProperty().addListener((obs, old, val) -> calcularTotales());
        cmbDescuento.getEditor().textProperty().addListener((obs, old, val) -> calcularTotales());
        cmbDescuento.getEditor().textProperty().addListener((obs, old, val) -> {
            if (val != null && !val.matches("\\d*\\.?\\d*")) cmbDescuento.getEditor().setText(old);
        });
        if (txtDescuento != null) {
            txtDescuento.setText("0.00");
            txtDescuento.textProperty().addListener((obs, old, val) -> {
                if (val != null && !val.matches("\\d*\\.?\\d*")) { txtDescuento.setText(old); return; }
                calcularTotales();
            });
        }
    }

    private BigDecimal obtenerDescuentoValor() {
        BigDecimal fijo = AppConstants.CERO;
        String txt = null;
        if (txtDescuento != null && txtDescuento.getText() != null && !txtDescuento.getText().trim().isEmpty()) txt = txtDescuento.getText().trim();
        else if (cmbDescuento.getEditor() != null) txt = cmbDescuento.getEditor().getText();
        if (txt != null && !txt.trim().isEmpty() && txt.trim().matches("[+-]?\\d+(\\.\\d+)?")) {
            fijo = new BigDecimal(txt.trim());
        } else if (cmbDescuento.getValue() != null && cmbDescuento.getValue().trim().matches("[+-]?\\d+(\\.\\d+)?")) {
            fijo = new BigDecimal(cmbDescuento.getValue().trim());
        }
        // texto a medio escribir ("", ".", "-") => 0 silencioso, sin stack en log
        if (fijo.compareTo(AppConstants.CERO) < 0) fijo = AppConstants.CERO;
        return fijo.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal obtenerDescuentoFijo(BigDecimal topeBasesSinIva) {
        BigDecimal fijo = obtenerDescuentoValor();
        BigDecimal tope = topeBasesSinIva != null ? topeBasesSinIva : AppConstants.CERO;
        if (fijo.compareTo(tope) > 0) fijo = tope;
        return fijo;
    }

    /** Suma de bases netas (tope real del descuento en $). Misma fórmula que el servicio: el precio ya es sin IVA. */
    private BigDecimal sumaBasesSinIva() {
        BigDecimal suma = BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP);
        for (FacturaDetalle d : itemsDetalle) {
            if (d == null || d.getPrecioUnitario() == null) continue;
            BigDecimal pu2 = com.vendex.util.ElectronicoUtil.precioNeto2(d.getPrecioUnitario());
            suma = suma.add(com.vendex.util.ElectronicoUtil.netoLinea(new BigDecimal(d.getCantidad()), pu2, BigDecimal.ZERO));
        }
        return suma.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private void cargarListaClientes() {
        clientes = FXCollections.observableArrayList(daoCliente.obtenerListaClientes());
        ComboFilter.habilitar(cmbCliente, clientes, new StringConverter<Cliente>() {
            @Override public String toString(Cliente c) { return c == null ? "" : c.getNombre() + " - " + c.getIdentificacion(); }
            @Override public Cliente fromString(String s) { return null; }
        });

        cmbCliente.valueProperty().addListener((obs, old, cliente) -> {
            if (cliente != null) {
                txtNombre.setText(cliente.getNombre());
                txtIdentificacion.setText(cliente.getIdentificacion());
                txtDireccion.setText(cliente.getDireccion());
                txtCorreo.setText(cliente.getCorreo());
                txtTelefono.setText(cliente.getTelefono() + " - " + (cliente.getCelular() != null && !cliente.getCelular().isEmpty() ? cliente.getCelular() : ""));
            }
        });
    }

    @FXML
    private void abrirCRUDClientes() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/ClienteView.fxml"));
            com.vendex.config.VendexControllerFactory.aplicar(loader);
            Parent vista = loader.load();
            com.vendex.util.DatabaseInputLimits.apply(vista);
            Stage stage = new Stage();
            stage.setTitle("Administración de Clientes");
            Scene scene = new Scene(vista, 900, 600);
            com.vendex.util.ThemeManager.aplicarTemaGuardado(scene);
            stage.setScene(scene);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();
            cargarListaClientes();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Error al abrir CRUD de clientes", e);
        }
    }

    private void iniciarTablaInventario() {
        colInvCodigo.setCellValueFactory(new PropertyValueFactory<>("codigo"));
        colInvDescripcion.setCellValueFactory(new PropertyValueFactory<>("descripcion"));
        colInvMarca.setCellValueFactory(new PropertyValueFactory<>("marca"));
        colInvStock.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        colInvPrecio.setCellValueFactory(new PropertyValueFactory<>("precioVenta"));
        colInvUbicacion.setCellValueFactory(new PropertyValueFactory<>("ubicacionPercha"));

        listaInventario.setAll(daoInventario.listarPorSucursal(com.vendex.util.SesionActual.getSucursalId()));
        FilteredList<Inventario> filtradosProd = new FilteredList<>(listaInventario, p -> true);

        txtBuscarProducto.textProperty().addListener((obs, old, val) -> {
            if (val == null || val.trim().isEmpty()) {
                filtradosProd.setPredicate(p -> true);
            } else {
                String texto = val.toLowerCase();
                filtradosProd.setPredicate(i -> {
                    String searchStr = (i.getCodigo() + " " + i.getDescripcion() + " " + i.getGrupo() + " " + i.getMarca()).toLowerCase();
                    return searchStr.contains(texto);
                });
            }
        });

        tblInventarioBusqueda.setItems(filtradosProd);
    }

    private void iniciarTablaDetalle() {
        colCodigo.setCellValueFactory(new PropertyValueFactory<>("codigo"));
        colCodigo.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String codigo, boolean vacio) {
                super.updateItem(codigo, vacio);
                FacturaDetalle d = getTableRow() == null ? null : getTableRow().getItem();
                boolean temporal = !vacio && d != null && d.getInventarioId() == 0;
                setText(vacio ? null : (temporal ? "[TEMPORAL] " : "") + codigo);
                setTooltip(vacio ? null : new Tooltip((temporal ? "Producto temporal: " : "") + codigo));
                setStyle(temporal ? "-fx-text-fill: #b45309; -fx-font-weight: bold;" : "");
            }
        });
        colDescripcion.setCellValueFactory(new PropertyValueFactory<>("descripcion"));
        colCantidad.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        colPrecioUnitario.setCellValueFactory(new PropertyValueFactory<>("precioUnitario"));
        colPrecioTotal.setCellValueFactory(new PropertyValueFactory<>("precioTotal"));
        // Precio unitario editable con doble clic; las demás columnas no entran en modo edición.
        tblDetalle.setEditable(true);
        colCodigo.setEditable(false);
        colDescripcion.setEditable(false);
        colCantidad.setEditable(false);
        colPrecioTotal.setEditable(false);
        colAcciones.setEditable(false);
        colPrecioUnitario.setCellFactory(TextFieldTableCell.forTableColumn(new PrecioCeldaConverter()));
        colPrecioUnitario.setOnEditCommit(event -> {
            FacturaDetalle d = event.getRowValue();
            BigDecimal nuevo = event.getNewValue();
            if (ProductoTemporalFactura.precioValido(nuevo)) {
                d.setPrecioUnitario(nuevo.setScale(2));
                calcularTotales();
            }
            // Precio inválido: se revierte (el modelo no cambió).
            tblDetalle.refresh();
        });

        colAcciones.setCellFactory(param -> new TableCell<>() {
            private final Button btn = new Button();
            {
                btn.setGraphic(new FontIcon(FontAwesomeSolid.TRASH));
                btn.setStyle("-fx-background-color: transparent; -fx-cursor: hand");
                btn.setOnAction(e -> { itemsDetalle.remove(getTableView().getItems().get(getIndex())); calcularTotales(); });
            }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) { setGraphic(null); }
                else { setGraphic(btn); setAlignment(Pos.CENTER); }
            }
        });
        colAcciones.setCellValueFactory(param -> new ReadOnlyObjectWrapper<>(null));
        tblDetalle.setItems(itemsDetalle);
        // Detalle auto-expandible: conserva 120px con <=3 filas y crece hacia abajo
        // sin scrollbar interno (el scroll lo hace la página). Sin tope.
        tblDetalle.setFixedCellSize(ALTURA_FILA_DETALLE);
        itemsDetalle.addListener((javafx.collections.ListChangeListener<FacturaDetalle>) c -> ajustarAlturaDetalle());
        ajustarAlturaDetalle();
    }

    /**
     * Descripción absorbe todo el espacio horizontal restante de la tabla;
     * las demás columnas quedan compactas a su ancho fijo. Así el detalle
     * aprovecha el ancho completo sin dejar huecos.
     */
    private void aplicarPoliticaColumnasDetalle() {
        tblDetalle.setColumnResizePolicy(rf -> {
            double total = rf.getTable().getWidth();
            if (total <= 0) return false;
            double fijas = colCodigo.getWidth() + colCantidad.getWidth()
                    + colPrecioUnitario.getWidth() + colPrecioTotal.getWidth() + colAcciones.getWidth();
            colDescripcion.setPrefWidth(Math.max(200, total - fijas));
            return true;
        });
    }

    private static final double ALTURA_FILA_DETALLE = 26;
    private static final double ALTURA_MINIMA_DETALLE = 120;

    private void ajustarAlturaDetalle() {
        int n = itemsDetalle != null ? itemsDetalle.size() : 0;
        double alto = 30 + Math.max(3, n) * ALTURA_FILA_DETALLE;
        tblDetalle.setPrefHeight(Math.max(ALTURA_MINIMA_DETALLE, alto));
    }

    @FXML
    private void agregarProducto() {
        Inventario i = tblInventarioBusqueda.getSelectionModel().getSelectedItem();
        if (i == null) return;

        int stockDisponible = calcularStockDisponible(i);

        TextInputDialog dialog = new TextInputDialog("1");
        dialog.setTitle("Cantidad");
        dialog.setHeaderText(i.getDescripcion());
        dialog.setContentText("Stock disponible: " + stockDisponible + " (puede quedar negativo)\nCantidad a facturar:");

        dialog.showAndWait().ifPresent(cantStr -> {
            try {
                int cant = Integer.parseInt(cantStr);
                if (cant <= 0) return;

                boolean existe = false;
                for (FacturaDetalle d : itemsDetalle) {
                    if (d.getInventarioId() == i.getId()) {
                        d.setCantidad(d.getCantidad() + cant);
                        existe = true;
                        break;
                    }
                }

                if (!existe) {
                    itemsDetalle.add(new FacturaDetalle(i.getId(), i.getCodigo(), i.getDescripcion(), cant, i.getPrecioVenta()));
                }

                tblDetalle.refresh();
                calcularTotales();
                consultarComplementariosVendexi(i);
            } catch (NumberFormatException ignored) {
                LOGGER.log(Level.WARNING, "Cantidad invalida ingresada", ignored);
            }
        });
    }

    private int calcularStockDisponible(Inventario inventario) {
        int stockTotal = inventario.getCantidad();
        int cantidadEnDetalle = 0;
        for (FacturaDetalle d : itemsDetalle) {
            if (d.getInventarioId() == inventario.getId()) {
                cantidadEnDetalle += d.getCantidad();
            }
        }
        return stockTotal - cantidadEnDetalle;
    }

    /** Se agrega por código para conservar el FXML compacto del formulario. */
    private void configurarProductoTemporal() {
        btnProductoTemporal = new Button("Producto temporal", new FontIcon("fas-plus"));
        btnProductoTemporal.setId("btnProductoTemporal");
        btnProductoTemporal.setTooltip(new Tooltip("Crear un código nuevo al guardar la factura, con stock negativo por las unidades vendidas"));
        btnProductoTemporal.setOnAction(e -> mostrarModalProductoTemporal());
        if (txtBuscarProducto.getParent() instanceof HBox fila) fila.getChildren().add(btnProductoTemporal);
        else if (txtBuscarProducto.getParent() instanceof javafx.scene.layout.VBox columna)
            columna.getChildren().add(columna.getChildren().indexOf(txtBuscarProducto) + 1, btnProductoTemporal);
        else throw new IllegalStateException("No se encontró la fila de búsqueda para Producto temporal");
    }

    private void validarCodigoTemporal(String codigo) {
        if (itemsDetalle.stream().anyMatch(d -> ProductoTemporalFactura.codigo(d.getCodigo()).equals(codigo)))
            throw new IllegalArgumentException("El código " + codigo + " ya está en la factura.");
        // Producto temporal es un código "fantasma": no debe validarse contra el inventario
        // existente (ni siquiera si hay stock negativo o código 0). El usuario puede usar
        // cualquier código al crear un producto temporal.
    }

    FacturaDetalle agregarTemporalFactura(String codigo, String descripcion, int cantidad, BigDecimal precio) {
        FacturaDetalle d = ProductoTemporalFactura.crear(codigo, descripcion, cantidad, precio);
        validarCodigoTemporal(d.getCodigo());
        itemsDetalle.add(d); tblDetalle.refresh(); calcularTotales();
        return d;
    }

    private void mostrarModalProductoTemporal() {
        Dialog<FacturaDetalle> dialog = new Dialog<>();
        dialog.setTitle("Producto temporal — Factura de venta");
        dialog.setHeaderText("Registrar un producto con código nuevo");
        if (tblDetalle.getScene() != null) dialog.initOwner(tblDetalle.getScene().getWindow());
        var grid = new javafx.scene.layout.GridPane(); grid.setHgap(12); grid.setVgap(10);
        var codigo = new TextField(); codigo.setPromptText("Ej: TMP-001");
        var descripcion = new TextField(); descripcion.setPromptText("Descripción del repuesto");
        com.vendex.util.UpperCaseTextFormatter.apply(codigo);
        com.vendex.util.UpperCaseTextFormatter.apply(descripcion);
        com.vendex.util.DatabaseInputLimits.limit(codigo, 50);
        com.vendex.util.DatabaseInputLimits.limit(descripcion, 500);
        var cantidad = new TextField("1"); var precio = new TextField(); precio.setPromptText("0.00");
        grid.addRow(0, new Label("Código:"), codigo);
        grid.addRow(1, new Label("Descripción:"), descripcion);
        grid.addRow(2, new Label("Cantidad:"), cantidad);
        grid.addRow(3, new Label("P. unitario (sin IVA):"), precio);
        Label detalle = new Label("Se creará en inventario al guardar. Vender 3 unidades dejará stock −3."); detalle.setWrapText(true);
        Label error = new Label(); error.setWrapText(true); error.setStyle("-fx-text-fill: #b00020;");
        var contenido = new javafx.scene.layout.VBox(12, grid, detalle, error); contenido.setStyle("-fx-padding: 14;");
        dialog.getDialogPane().setContent(contenido);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Button aceptar = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK); aceptar.setText("Añadir");
        var validado = new java.util.concurrent.atomic.AtomicReference<FacturaDetalle>();
        aceptar.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            try {
                int cant;
                BigDecimal valor;
                try { cant = Integer.parseInt(cantidad.getText().trim()); valor = new BigDecimal(precio.getText().trim()); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("Cantidad entera y precio numérico obligatorios."); }
                var d = ProductoTemporalFactura.crear(codigo.getText(), descripcion.getText(), cant, valor);
                validarCodigoTemporal(d.getCodigo()); validado.set(d);
            } catch (IllegalArgumentException ex) { error.setText(ex.getMessage()); e.consume(); }
        });
        dialog.setResultConverter(bt -> bt == ButtonType.OK ? validado.get() : null);
        dialog.showAndWait().ifPresent(d -> agregarTemporalFactura(d.getCodigo(), d.getDescripcion(), d.getCantidad(), d.getPrecioUnitario()));
    }

    private void calcularTotales() {
        // Igual que FacturaService: el precio ingresado ya es sin IVA, subtotal = S
        // (precio x cant), descuento solo cabecera, IVA 15% sobre (base - desc),
        // total = base - desc + iva.  Ej.: 3 x 11.50 => 34.50 / 5.18 / 39.68.
        BigDecimal base = sumaBasesSinIva();
        BigDecimal descuento = obtenerDescuentoFijo(base);
        // Regla SRI ImpuestoTotalizado: valor = 15% * (base - adicional).
        BigDecimal iva = base.subtract(descuento).multiply(AppConstants.IVA_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = base.subtract(descuento).add(iva).setScale(2, RoundingMode.HALF_UP);

        lblSubtotal.setText(base.setScale(2, RoundingMode.HALF_UP).toString());
        lblIva.setText(iva.toString());
        lblDescuento.setText(descuento.toString());
        lblTotal.setText(total.toString());
        if (vendexi != null) vendexi.documentoModificado(this);
    }

    private void cargarLogo() {
        if (imgLogo != null) {
            imgLogo.imageProperty().bind(LogoManager.logoProperty());
        }
    }

    private void obtenerDatosEmpresa() {
        List<Empresa> empresas = daoEmpresa.listar();
        if (!empresas.isEmpty()) {
            empresaActual = empresas.get(0);
            Empresa e = empresaActual;
            lblRazonSocial.setText(e.getRazonSocial());
            lblDireccion.setText(e.getDireccionCallePrincipal() + " y " + e.getDireccionCalleSecundaria());
            lblRuc.setText(e.getRuc());
            lblCorreo.setText(e.getCorreo());
            lblTelefono.setText(e.getTelefono() + " / " + e.getCelular());
        }
    }

    private void obtenerNumFactura() {
        SecuenciaDocumento sec = secuenciaDAO.obtener(com.vendex.util.SesionActual.getPuntoEmisionId(), "FACTURA");
        lblNumFactura.setText(sec.getProximoCodigo());
    }

    /** El cierre descarta el formulario; no hay guardado de borradores. */
    public boolean tieneCambiosPendientes() {
        if (itemsDetalle != null && !itemsDetalle.isEmpty()) return true;
        if (cmbCliente != null && cmbCliente.getValue() != null) return true;
        return contieneTexto(txtNombre) || contieneTexto(txtIdentificacion) || contieneTexto(txtDireccion)
                || contieneTexto(txtCorreo) || contieneTexto(txtTelefono);
    }

    private static boolean contieneTexto(TextField campo) {
        return campo != null && campo.getText() != null && !campo.getText().isBlank();
    }

    @FXML
    private void guardar() {
        try {
            validarCamposObligatorios();

            String codigo = lblNumFactura.getText();
            if (secuenciaDAO.existeCodigoFactura(codigo)) {
                obtenerNumFactura();
                codigo = lblNumFactura.getText();
            }

            String ambienteSri = cmbAmbiente.getValue() != null ? cmbAmbiente.getValue() : AppConstants.AMBIENTE_PRUEBAS;
            File directorioEscritorio = obtenerDirectorioEscritorio();

            if (ApiConfig.isModoRemoto()) {
                if (OfflineHelper.debeUsarModoOffline()) {
                    guardarOffline();
                } else {
                    guardarRemoto(codigo, ambienteSri, directorioEscritorio);
                }
                return;
            }

            FacturaService.ResultadoFactura resultado = facturaService.guardarFactura(
                    cmbCliente.getValue(), empresaActual, codigo, itemsDetalle,
                    cmbFormaPago.getValue(), cmbMesesPlazo.getValue(), cmbInteres.getValue(),
                    ambienteSri, rutaP12Config, claveP12Config, directorioEscritorio,
                    obtenerDescuentoValor()
            );
            listaInventario.setAll(daoInventario.listarPorSucursal(com.vendex.util.SesionActual.getSucursalId()));

            // Contingencia SRI: todo a cola — entrega inmediata sin esperar SRI (LINEAMIENTO_CONTINGENCIA_SRI §1 y §2)
            // Generar PDF provisional PENDIENTE y encolar para reintento de fondo (ServicioReintentoSri cada 2min)
            SRIWebService.SRIResponse provisional = new SRIWebService.SRIResponse();
            provisional.setEstado(AppConstants.ESTADO_PENDIENTE);
            provisional.setMensaje("Pendiente SRI - en cola contingencia (autorizacion en segundo plano)");
            try {
                facturaService.finalizarEnvioSRI(provisional, resultado, directorioEscritorio);
            } catch (Exception ex) {
                logDAO.guardar("FacturaController", "finalizarProvisional", ex.getMessage(), ex);
            }
            try {
                AppContext.getInstance().comprobantePendienteSriDAO.encolar("FACTURA", resultado.claveAcceso, resultado.numComprobante, resultado.ambienteSri);
            } catch (Exception ex) {
                logDAO.guardar("FacturaController", "encolar", ex.getMessage(), ex instanceof Exception ? (Exception)ex : new Exception(ex));
            }

            // Sin auto-apertura del provisional: impresion y correo solo con factura
            // AUTORIZADA desde Seguimiento SRI. El PDF provisional queda en disco con
            // banda PENDIENTE y se regenera solo al autorizar.
            {
                Alert alertExito = new Alert(Alert.AlertType.INFORMATION);
                alertExito.setTitle("Factura registrada — pendiente SRI");
                alertExito.setHeaderText("Aun sin validez tributaria");
                alertExito.setContentText("Factura " + resultado.numComprobante + " registrada.\nClave: " + resultado.claveAcceso +
                        "\n\nEstado SRI: PENDIENTE DE AUTORIZACION." +
                        "\nEl PDF y el correo se habilitaran en Seguimiento SRI al autorizarse." +
                        "\nNo imprima ni entregue este comprobante como valido todavia.");
                alertExito.showAndWait();
                itemsDetalle.clear();
                tblDetalle.refresh();
                if (txtDescuento != null) txtDescuento.setText("0.00");
                cmbDescuento.setValue("0");
                calcularTotales();
                cmbCliente.getSelectionModel().clearSelection();
                cmbCliente.getEditor().clear();
                txtNombre.clear(); txtIdentificacion.clear(); txtDireccion.clear(); txtCorreo.clear(); txtTelefono.clear(); txtBuscarProducto.clear();
                obtenerNumFactura();
            }
        } catch (Exception e) {
            logDAO.guardar("FacturaController", "guardar", e.getMessage(), e);
            String mensaje = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
            new Alert(Alert.AlertType.ERROR, "Error al guardar: " + mensaje).showAndWait();
        }
    }

    private void guardarRemoto(String codigo, String ambienteSri, File directorioEscritorio) {
        try {
            RestClient client = ApiConfig.client();
            java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("clienteId", cmbCliente.getValue() != null ? cmbCliente.getValue().getId() : null);
            body.put("formaPago", cmbFormaPago.getValue());
            body.put("ambienteSri", ambienteSri);
            body.put("descuentoValor", obtenerDescuentoValor());
            java.util.List<java.util.Map<String, Object>> items = new java.util.ArrayList<>();
            for (FacturaDetalle d : itemsDetalle) {
                items.add(ProductoTemporalFactura.payload(d));
            }
            body.put("items", items);

            java.util.Map<String, Object> resp = client.post("/api/facturas", body, java.util.Map.class);
            if (resp == null) throw new RuntimeException("Respuesta vacía del backend");
            listaInventario.setAll(daoInventario.listarPorSucursal(com.vendex.util.SesionActual.getSucursalId()));

            String numComprobante = (String) resp.get("numComprobante");
            String claveAcceso = (String) resp.get("claveAcceso");
            String rutaPDF = (String) resp.get("rutaPDF");
            String rutaXML = (String) resp.get("rutaXML");

            Alert alertExito = new Alert(Alert.AlertType.INFORMATION);
            alertExito.setTitle("Factura registrada — pendiente SRI");
            alertExito.setHeaderText("Aun sin validez tributaria");
            alertExito.setContentText("Factura " + numComprobante + " registrada.\nClave: " + claveAcceso +
                    "\n\nEstado SRI: PENDIENTE DE AUTORIZACION." +
                    "\nEl PDF y el correo se habilitaran en Seguimiento SRI al autorizarse." +
                    "\nNo imprima ni entregue este comprobante como valido todavia.");
            alertExito.showAndWait();
            itemsDetalle.clear();
            tblDetalle.refresh();
            if (txtDescuento != null) txtDescuento.setText("0.00");
            cmbDescuento.setValue("0");
            calcularTotales();
            cmbCliente.getSelectionModel().clearSelection();
            cmbCliente.getEditor().clear();
            txtNombre.clear(); txtIdentificacion.clear(); txtDireccion.clear(); txtCorreo.clear(); txtTelefono.clear(); txtBuscarProducto.clear();
            obtenerNumFactura();
        } catch (Exception e) {
            logDAO.guardar("FacturaController", "guardarRemoto", e.getMessage(), e);
            String mensaje = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
            new Alert(Alert.AlertType.ERROR, "Error al guardar (remoto): " + mensaje).showAndWait();
        }
    }

    private void guardarOffline() {
        try {
            java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("clienteId", cmbCliente.getValue() != null ? cmbCliente.getValue().getId() : null);
            body.put("formaPago", cmbFormaPago.getValue());
            body.put("ambienteSri", cmbAmbiente.getValue() != null ? cmbAmbiente.getValue() : AppConstants.AMBIENTE_PRUEBAS);
            body.put("descuentoValor", obtenerDescuentoValor());
            java.util.List<java.util.Map<String, Object>> items = new java.util.ArrayList<>();
            for (FacturaDetalle d : itemsDetalle) {
                items.add(ProductoTemporalFactura.payload(d));
            }
            body.put("items", items);

            OperacionOffline op = new OperacionOffline("FACTURA", OfflineHelper.generarPayload(body));
            LocalOperationQueue queue = new LocalOperationQueue();
            queue.encolar(op);

            OfflineUI.mostrarAlertaEncoladaMensaje("Modo OFFLINE\n\nFactura encolada para sincronizar cuando haya conexión.\nEl número definitivo se asignará al registrarla en el servidor.");

            itemsDetalle.clear();
            tblDetalle.refresh();
            if (txtDescuento != null) txtDescuento.setText("0.00");
            cmbDescuento.setValue("0");
            calcularTotales();
            cmbCliente.getSelectionModel().clearSelection();
            cmbCliente.getEditor().clear();
            txtNombre.clear(); txtIdentificacion.clear(); txtDireccion.clear(); txtCorreo.clear(); txtTelefono.clear(); txtBuscarProducto.clear();
            obtenerNumFactura();
        } catch (Exception e) {
            logDAO.guardar("FacturaController", "guardarOffline", e.getMessage(), e);
            new Alert(Alert.AlertType.ERROR, "Error al guardar (offline): " + e.getMessage()).showAndWait();
        }
    }

    private void validarCamposObligatorios() {
        ProductoTemporalFactura.copiarYValidar(itemsDetalle);
        if (cmbCliente.getValue() == null) {
            throw new IllegalArgumentException("Debe seleccionar un cliente.");
        }
        if (itemsDetalle.isEmpty()) {
            throw new IllegalArgumentException("Debe agregar al menos un producto.");
        }
        if (empresaActual == null) {
            throw new IllegalArgumentException("No se encontraron datos de la empresa.");
        }
        // Validacion consumidor final >50 bloquea antes de consumir secuencial
        Cliente cli = cmbCliente.getValue();
        if (AppConstants.esConsumidorFinal(cli.getIdentificacion())) {
            BigDecimal baseCf = sumaBasesSinIva();
            BigDecimal descCf = obtenerDescuentoFijo(baseCf);
            BigDecimal iva = baseCf.subtract(descCf).multiply(AppConstants.IVA_RATE).setScale(2, RoundingMode.HALF_UP);
            BigDecimal tot = baseCf.subtract(descCf).add(iva).setScale(2, RoundingMode.HALF_UP);
            if (tot.compareTo(AppConstants.LIMITE_CONSUMIDOR_FINAL) > 0) {
                throw new IllegalArgumentException("Consumidor Final (9999999999999 / tipo 07) solo permite facturas hasta $50.00. Total actual: $" + tot + ". Use identificación válida (cédula/RUC/pasaporte).");
            }
        }
    }

    private void finalizarGuardado(SRIWebService.SRIResponse sriResp, FacturaService.ResultadoFactura resultado) {
        String estadoSri = sriResp.getEstado();
        String numeroAutorizacion = sriResp.getNumeroAutorizacion();
        String fechaAutorizacion = sriResp.getFechaAutorizacion();

        if (AppConstants.ESTADO_RECHAZADA.equals(estadoSri) || AppConstants.ESTADO_DEVUELTA.equals(estadoSri)) {
            new Alert(Alert.AlertType.ERROR, "El SRI " + (AppConstants.ESTADO_RECHAZADA.equals(estadoSri) ? "rechazó" : "devolvió")
                    + " el comprobante:\n" + sriResp.getMensaje()).showAndWait();
        }

        if (AppConstants.ESTADO_AUTORIZADO.equals(estadoSri) || AppConstants.ESTADO_RECHAZADA.equals(estadoSri) || AppConstants.ESTADO_DEVUELTA.equals(estadoSri)) {
            facturaService.finalizarEnvioSRI(sriResp, resultado, obtenerDirectorioEscritorio());
        } else if (!resultado.firmaOk) {
            daoComprobante.actualizarEstado(resultado.claveAcceso, AppConstants.ESTADO_PENDIENTE, "Sin envío: firma no configurada", resultado.xmlFirmado, null, null);
        } else {
            facturaService.finalizarEnvioSRI(sriResp, resultado, obtenerDirectorioEscritorio());
        }

        Alert alertExito = new Alert(Alert.AlertType.INFORMATION);
        alertExito.setTitle("Factura Electrónica registrada");
        alertExito.setHeaderText(null);
        String txtAutorizacion = (numeroAutorizacion != null && !numeroAutorizacion.isEmpty())
                ? "\nNúmero de autorización: " + numeroAutorizacion : "";
        alertExito.setContentText("Factura " + resultado.numComprobante + " registrada exitosamente.\nClave de acceso: " + resultado.claveAcceso
                + txtAutorizacion + "\nPDF guardado en: " + resultado.rutaPDF);
        alertExito.showAndWait();

        try {
            if (Desktop.isDesktopSupported()) {
                final File pdfFinal = new File(resultado.rutaPDF);
                new Thread(() -> {
                    try {
                        Desktop.getDesktop().open(pdfFinal);
                    } catch (Exception ignored) {
                        LOGGER.log(Level.WARNING, "No se pudo abrir el PDF", ignored);
                    }
                }, "Abrir-PDF").start();
            }
        } catch (Exception ignored) {
            LOGGER.log(Level.WARNING, "Desktop no soportado para abrir PDF", ignored);
        }

        String correoCliente = txtCorreo.getText();
        if (correoCliente != null && !correoCliente.trim().isEmpty()) {
            final String destCorreo = correoCliente.trim();
            if (ElectronicoUtil.debeEnviarNotificacion(estadoSri, numeroAutorizacion, fechaAutorizacion)) {
                final String nombreClienteCorreo = cmbCliente.getValue().getNombre();
                final String codigoCorreo = resultado.numComprobante;
                logDAO.guardar("FacturaController", "enviarCorreo", "Iniciando envío a " + destCorreo);
                Task<String> tareaCorreo = new Task<>() {
                    @Override
                    protected String call() {
                        return facturaService.enviarCorreoAutorizacion(destCorreo, nombreClienteCorreo, codigoCorreo, resultado.rutaPDF, resultado.rutaXML)
                                ? null : "Error enviando correo";
                    }
                };
                tareaCorreo.setOnSucceeded(ev -> {
                    String errorCorreo = tareaCorreo.getValue();
                    if (errorCorreo == null) {
                        logDAO.guardar("FacturaController", "enviarCorreo", "Enviado exitosamente a " + destCorreo);
                        new Alert(Alert.AlertType.INFORMATION, "Correo enviado exitosamente a " + destCorreo).showAndWait();
                    } else {
                        new Alert(Alert.AlertType.WARNING, "No se pudo enviar el correo a " + destCorreo
                                + ".\nDetalle: " + errorCorreo).showAndWait();
                    }
                });
                tareaCorreo.setOnFailed(ev -> {
                    Throwable exCorreo = tareaCorreo.getException();
                    logDAO.guardar("FacturaController", "enviarCorreo", String.valueOf(exCorreo));
                    new Alert(Alert.AlertType.WARNING, "Error al enviar correo: "
                            + (exCorreo != null ? exCorreo.getMessage() : "desconocido")).showAndWait();
                });
                new Thread(tareaCorreo, "Hilo-Correo").start();
            } else {
                new Alert(Alert.AlertType.INFORMATION, "La factura está pendiente de autorización. "
                        + "El correo se enviará cuando se autorice.").showAndWait();
            }
        }

        itemsDetalle.clear();
        tblDetalle.refresh();
        if (txtDescuento != null) txtDescuento.setText("0.00");
        cmbDescuento.setValue("0");
        calcularTotales();
        cmbCliente.getSelectionModel().clearSelection();
        cmbCliente.getEditor().clear();
        txtNombre.clear();
        txtIdentificacion.clear();
        txtDireccion.clear();
        txtCorreo.clear();
        txtTelefono.clear();
        txtBuscarProducto.clear();
        obtenerNumFactura();
    }
}
