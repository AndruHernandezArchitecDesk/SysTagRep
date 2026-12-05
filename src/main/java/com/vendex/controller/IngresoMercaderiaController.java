package com.vendex.controller;

import com.vendex.dao.CodigoDAO;
import com.vendex.dao.FacturaProveedorDAO;
import com.vendex.dao.GrupoDAO;
import com.vendex.dao.InventarioDAO;
import com.vendex.dao.MarcaDAO;
import com.vendex.dao.ProveedorDAO;
import com.vendex.dao.UbicacionDetalleDAO;
import com.vendex.model.Codigo;
import com.vendex.model.FacturaProveedor;
import com.vendex.model.Grupo;
import com.vendex.model.Inventario;
import com.vendex.model.Marca;
import com.vendex.model.Proveedor;
import com.vendex.dao.LogDAO;
import com.vendex.remote.ApiConfig;
import com.vendex.offline.OfflineHelper;
import com.vendex.offline.LocalOperationQueue;
import com.vendex.offline.OperacionOffline;
import com.vendex.offline.OfflineUI;
import com.vendex.util.ComboFilter;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;
import com.vendex.dao.InventarioDAOPostgres;
import com.vendex.dao.ProveedorDAOPostgres;
import com.vendex.dao.FacturaProveedorDAOPostgres;
import com.vendex.dao.MarcaDAOPostgres;
import com.vendex.dao.UbicacionDetalleDAOPostgres;
import com.vendex.dao.LogDAOPostgres;
import com.vendex.dao.GrupoDAOPostgres;
import com.vendex.dao.CodigoDAOPostgres;

/**
 * Formulario de ingreso de factura de mercadería. Permite registrar varios
 * productos bajo los mismos datos de factura (Nº factura, proveedor, fecha,
 * forma de pago). Puede usarse como pantalla independiente o como modal de
 * edición desde Inventario (un solo producto).
 */
public class IngresoMercaderiaController implements Initializable {

    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger(IngresoMercaderiaController.class.getName());

    public IngresoMercaderiaController() {
        this(com.vendex.config.AppContext.getInstance());
    }

    public IngresoMercaderiaController(com.vendex.config.AppContext ctx) {
        this.dao = ctx.inventarioDAO;
        this.proveedorDAO = ctx.proveedorDAO;
        this.grupoDAO = ctx.grupoDAO;
        this.marcaDAO = ctx.marcaDAO;
        this.facturaProveedorDAO = ctx.facturaProveedorDAO;
        this.codigoDAO = ctx.codigoDAO;
        this.ubicacionDAO = ctx.ubicacionDetalleDAO;
        this.logDAO = ctx.logDAO;
    }

    @FXML private TextField txtId;
    @FXML private ComboBox<String> cmbDescripcion;
    @FXML private ComboBox<Grupo> cmbGrupo;
    @FXML private ComboBox<Marca> cmbMarca;
    @FXML private TextField txtCostoSinIVA;
    @FXML private TextField txtIVA;
    @FXML private TextField txtTotalIVA;
    @FXML private Spinner<Integer> spCantidad;
    @FXML private TextField txtPrecioVenta;
    @FXML private DatePicker dpFechaIngreso;
    @FXML private ComboBox<Integer> cmbGanancia;
    @FXML private TextField txtDescuento;
    @FXML private TextField txtCodigo;
    @FXML private ComboBox<Codigo> cmbCodigo;
    @FXML private ComboBox<Proveedor> cmbProveedor;
    @FXML private ComboBox<String> cmbFormaPago;
    @FXML private ComboBox<Integer> cmbMesesPlazo;
    @FXML private ComboBox<String> cmbInteres;
    @FXML private HBox pnlCredito;
    @FXML private TextField txtNumeroFactura;

    @FXML private Button btnAgregar;
    @FXML private Button btnGuardar;
    @FXML private TableView<FilaProducto> tblProductos;
    @FXML private TableColumn<FilaProducto, String> colCodigo;
    @FXML private TableColumn<FilaProducto, String> colDescripcion;
    @FXML private TableColumn<FilaProducto, Number> colCantidad;
    @FXML private TableColumn<FilaProducto, Number> colCosto;
    @FXML private TableColumn<FilaProducto, Number> colIva;
    @FXML private TableColumn<FilaProducto, Number> colTotalLinea;
    @FXML private TableColumn<FilaProducto, FilaProducto> colEliminar;
    @FXML private TableColumn<FilaProducto, FilaProducto> colEditar;
    @FXML private Label lblTotalFactura;
    @FXML private HBox hbTotalFactura;

    private boolean cerrarAlGuardar = false;
    private boolean modoEdicion = false;
    private boolean modoEdicionFactura = false;
    private String facturaEditadaNumero;
    private int facturaEditadaProveedorId;
    private boolean servicioLogistico = false;
    private final InventarioDAO dao;
    private final ProveedorDAO proveedorDAO;
    private final GrupoDAO grupoDAO;
    private final MarcaDAO marcaDAO;
    private final FacturaProveedorDAO facturaProveedorDAO;
    private final CodigoDAO codigoDAO;
    private final UbicacionDetalleDAO ubicacionDAO;
    private final LogDAO logDAO;

    private ObservableList<Proveedor> listaProveedores = FXCollections.observableArrayList();
    private ObservableList<Grupo> listaGrupos = FXCollections.observableArrayList();
    private ObservableList<Marca> listaMarcas = FXCollections.observableArrayList();
    private ObservableList<Codigo> listaCodigos = FXCollections.observableArrayList();
    private final ObservableList<String> listaDescripciones = FXCollections.observableArrayList();
    private final ObservableList<FilaProducto> listaProductos = FXCollections.observableArrayList();
    private Timeline debounceDescripciones;
    private boolean actualizandoFiltroDescripcion;
    private StockNegativoPane stockNegativo;
    private SplitPane divisorioStock;
    private javafx.scene.layout.BorderPane raizPanelStock;
    private javafx.scene.Node centroOriginalStock;
    private boolean preparandoPanelStock;
    @FXML private Button btnTogglePanelStock;
    private boolean panelStockOculto;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        iniciarCbGrupos();
        iniciarCbMarcas();
        iniciarCbProveedores();
        iniciarCbCodigos();
        iniciarCbDescripciones();
        iniciarSpCantidad();
        iniciarCbMargen();
        configurarDescuento();
        iniciarCbFormaPago();
        configurarCalculoPrecio();
        validarSoloNumeros();
        configurarCodigoAuto();
        configurarTablaProductos();
        limpiarFrm();
        btnGuardar.sceneProperty().addListener((o, anterior, escena) -> {
            if (anterior != null && escena == null && !preparandoPanelStock) desmontarPanelStock();
            if (escena != null && !preparandoPanelStock) javafx.application.Platform.runLater(this::configurarStockNegativo);
        });
        if (btnGuardar.getScene() != null) javafx.application.Platform.runLater(this::configurarStockNegativo);
    }

    private void configurarStockNegativo() {
        if (stockNegativo != null || preparandoPanelStock || btnGuardar.getScene() == null) return;
        javafx.scene.layout.BorderPane raiz = encontrarRaizIngreso(btnGuardar);
        if (raiz == null) { LOG.warning("No se encontró un BorderPane ancestro para el formulario de Ingreso de Facturas; nodo="
                + btnGuardar.getClass().getName()); return; }
        raizPanelStock = raiz;
        centroOriginalStock = raiz.getCenter();
        preparandoPanelStock = true;
        raiz.setCenter(null);
        javafx.application.Platform.runLater(this::montarPanelStockNegativo);
    }

    private void montarPanelStockNegativo() {
        if (raizPanelStock == null || centroOriginalStock == null) { desmontarPanelStock(); return; }
        javafx.scene.Node formulario = centroOriginalStock;
        if (formulario instanceof javafx.scene.layout.Region region) region.setMinWidth(0);
        stockNegativo = new StockNegativoPane(dao::listarStockNegativoPorFecha,
                com.vendex.util.SesionActual::getSucursalId, () -> {
                    var usuario = com.vendex.util.SesionActual.getUsuario();
                    return usuario == null ? null : usuario.getId();
                });
        stockNegativo.alAgregar(this::agregarProductoStockNegativo);
        divisorioStock = new SplitPane(formulario, stockNegativo);
        divisorioStock.setDividerPositions(0.68);
        raizPanelStock.setCenter(divisorioStock);
        configurarDestinoArrastreProductos();
        actualizarModoPanelStock();
        // La salida/entrada del contenido de BorderPane puede entregar los eventos
        // scene=null/scene!=null en el siguiente pulso; no confundirlos con navegación.
        javafx.application.Platform.runLater(() -> preparandoPanelStock = false);
    }

    static javafx.scene.layout.BorderPane encontrarRaizIngreso(javafx.scene.Node objetivo) {
        // Subir desde el control elige el BorderPane del formulario, no el BorderPane
        // general de MainView que también lo contiene dentro del StackPane central.
        for (javafx.scene.Node actual = objetivo; actual != null; actual = actual.getParent()) {
            if (actual instanceof javafx.scene.layout.BorderPane border) return border;
        }
        return null;
    }

    private void desmontarPanelStock() {
        if (stockNegativo != null) stockNegativo.cancelar();
        if (raizPanelStock != null && raizPanelStock.getCenter() == divisorioStock)
            raizPanelStock.setCenter(centroOriginalStock);
        stockNegativo = null;
        divisorioStock = null;
        raizPanelStock = null;
        centroOriginalStock = null;
        preparandoPanelStock = false;
    }

    private void actualizarModoPanelStock() {
        if (stockNegativo == null) return;
        boolean mostrar = !modoEdicion && !modoEdicionFactura && !cerrarAlGuardar && !panelStockOculto;
        if (!mostrar) {
            stockNegativo.cancelar();
            if (divisorioStock.getItems().contains(stockNegativo)) divisorioStock.getItems().remove(stockNegativo);
        } else if (!divisorioStock.getItems().contains(stockNegativo)) {
            divisorioStock.getItems().add(stockNegativo);
            divisorioStock.setDividerPositions(0.68);
        }
        actualizarIconoPanelStock();
    }

    @FXML
    private void togglePanelStock() {
        panelStockOculto = !panelStockOculto;
        actualizarIconoPanelStock();
        actualizarModoPanelStock();
        if (!panelStockOculto && divisorioStock != null && stockNegativo != null
                && divisorioStock.getItems().contains(stockNegativo))
            stockNegativo.actualizar();
    }

    private void actualizarIconoPanelStock() {
        if (btnTogglePanelStock == null) return;
        boolean oculto = panelStockOculto || modoEdicion || modoEdicionFactura || cerrarAlGuardar;
        if (btnTogglePanelStock.getGraphic() instanceof FontIcon icono)
            icono.setIconLiteral(oculto ? "fas-chevron-left" : "fas-chevron-right");
        String texto = oculto ? "Mostrar el panel de stock negativo" : "Ocultar el panel de stock negativo";
        if (btnTogglePanelStock.getTooltip() == null) btnTogglePanelStock.setTooltip(new Tooltip(texto));
        else btnTogglePanelStock.getTooltip().setText(texto);
    }


    private void iniciarCbDescripciones() {
        cmbDescripcion.setEditable(true);
        cmbDescripcion.setItems(listaDescripciones);
        cmbDescripcion.setConverter(new StringConverter<>() {
            @Override public String toString(String s) { return s == null ? "" : s; }
            @Override public String fromString(String s) { return s; }
        });
        // Mantener uppercase como txtDescripcion original
        cmbDescripcion.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            if (actualizandoFiltroDescripcion) return;
            if (newText != null && !newText.equals(newText.toUpperCase())) {
                int pos = cmbDescripcion.getEditor().getCaretPosition();
                actualizandoFiltroDescripcion = true;
                try {
                    cmbDescripcion.getEditor().setText(newText.toUpperCase());
                    cmbDescripcion.getEditor().positionCaret(Math.min(pos, newText.length()));
                } finally {
                    actualizandoFiltroDescripcion = false;
                }
            }
        });
        // ILIKE dinámico: MIN 2 chars, LIMIT 50, debounce 300ms, '%texto%'
        cmbDescripcion.getEditor().textProperty().addListener((obs, oldVal, newVal) -> {
            if (actualizandoFiltroDescripcion) return;
            if (debounceDescripciones != null) debounceDescripciones.stop();
            String filtro = newVal == null ? "" : newVal.trim();
            if (filtro.length() < 2) {
                actualizandoFiltroDescripcion = true;
                try {
                    listaDescripciones.clear();
                    cmbDescripcion.getSelectionModel().clearSelection();
                    cmbDescripcion.setValue(null);
                } finally {
                    actualizandoFiltroDescripcion = false;
                }
                Platform.runLater(() -> cmbDescripcion.hide());
                return;
            }
            debounceDescripciones = new Timeline(new KeyFrame(Duration.millis(300), ev -> {
                List<String> res = dao.buscarDescripciones(filtro, 50);
                Platform.runLater(() -> {
                    String editorTxt = cmbDescripcion.getEditor().getText();
                    if (editorTxt == null) editorTxt = "";
                    // Evitar loop si el usuario cambió texto mientras se consultaba
                    if (!editorTxt.trim().equalsIgnoreCase(filtro.trim())) return;
                    int caret = cmbDescripcion.getEditor().getCaretPosition();
                    actualizandoFiltroDescripcion = true;
                    try {
                        listaDescripciones.setAll(res);
                        cmbDescripcion.getSelectionModel().clearSelection();
                        cmbDescripcion.setValue(null);
                        if (!editorTxt.equals(cmbDescripcion.getEditor().getText())) {
                            cmbDescripcion.getEditor().setText(editorTxt);
                        }
                        cmbDescripcion.getEditor().positionCaret(Math.min(Math.max(caret, 0), editorTxt.length()));
                    } finally {
                        actualizandoFiltroDescripcion = false;
                    }
                    if (!res.isEmpty() && cmbDescripcion.getEditor().isFocused()) {
                        cmbDescripcion.show();
                    } else {
                        cmbDescripcion.hide();
                    }
                });
            }));
            debounceDescripciones.play();
        });
    }

    private String descripcionIngresada() {
        String ed = cmbDescripcion.getEditor().getText();
        if (ed != null && !ed.trim().isEmpty()) return ed.trim().toUpperCase();
        String sel = cmbDescripcion.getValue();
        return sel == null ? "" : sel.trim().toUpperCase();
    }

    private void iniciarCbGrupos() {
        listaGrupos.setAll(grupoDAO.listar());
        ComboFilter.habilitar(cmbGrupo, listaGrupos, new StringConverter<>() {
            @Override public String toString(Grupo g) { return (g == null) ? "" : g.getNombre(); }
            @Override public Grupo fromString(String s) { return null; }
        });
    }

    private void iniciarCbMarcas() {
        listaMarcas.setAll(marcaDAO.listar());
        ComboFilter.habilitar(cmbMarca, listaMarcas, new StringConverter<>() {
            @Override public String toString(Marca m) { return (m == null) ? "" : m.getNombre(); }
            @Override public Marca fromString(String s) { return null; }
        });
    }

    private void iniciarCbProveedores() {
        listaProveedores.setAll(proveedorDAO.listar());
        ComboFilter.habilitar(cmbProveedor, listaProveedores, new StringConverter<>() {
            @Override public String toString(Proveedor p) { return (p == null) ? "" : p.getNombre(); }
            @Override public Proveedor fromString(String string) {
                return listaProveedores.stream()
                        .filter(p -> p.getNombre().equalsIgnoreCase(string))
                        .findFirst().orElse(null);
            }
        });
    }

    private void iniciarCbCodigos() {
        listaCodigos.setAll(codigoDAO.listar());
        ComboFilter.habilitar(cmbCodigo, listaCodigos, new StringConverter<>() {
            @Override public String toString(Codigo c) { return (c == null) ? "" : c.getNombre(); }
            @Override public Codigo fromString(String string) {
                return listaCodigos.stream()
                        .filter(c -> c.getNombre().equalsIgnoreCase(string))
                        .findFirst().orElse(null);
            }
        });
    }

    private String codigoSeleccionado() {
        Codigo c = cmbCodigo.getValue();
        if (c != null) return c.getNombre();
        String texto = cmbCodigo.getEditor().getText();
        return texto != null ? texto.trim() : "";
    }

    private void registrarCodigoNuevo(String codigo) {
        if (codigo == null || codigo.isEmpty()) return;
        if (listaCodigos.stream().noneMatch(c -> c.getNombre().equalsIgnoreCase(codigo)) && !codigoDAO.existe(codigo)) {
            Codigo nuevo = new Codigo();
            nuevo.setNombre(codigo);
            nuevo.setEstado(true);
            try {
                codigoDAO.guardar(nuevo);
            } catch (java.sql.SQLException e) {
                logDAO.guardar("IngresoMercaderiaController", "registrarCodigoNuevo", e.getMessage(), e);
                new Alert(Alert.AlertType.ERROR, "Error al guardar código: " + e.getMessage()).showAndWait();
                return;
            }
            listaCodigos.setAll(codigoDAO.listar());
        }
    }

    private String generarCodigo() {
        String pv = txtPrecioVenta.getText().replace(",", ".");
        if (pv.isEmpty()) return "";
        try {
            BigDecimal precio = new BigDecimal(pv);
            return com.vendex.util.EtiquetaUtil.cifrarPrecio(precio.setScale(2, RoundingMode.HALF_UP).toString());
        } catch (NumberFormatException e) {
            return "";
        }
    }

    private Proveedor proveedorSeleccionado() {
        Proveedor p = cmbProveedor.getValue();
        if (p == null && cmbProveedor.getEditor().getText() != null) {
            String texto = cmbProveedor.getEditor().getText();
            p = listaProveedores.stream()
                    .filter(prov -> prov.getNombre().equalsIgnoreCase(texto))
                    .findFirst().orElse(null);
        }
        return p;
    }

    @FXML
    private void servicioLogistico() {
        servicioLogistico = true;
        cmbDescripcion.setValue("SERVICIO LOGISTICO");
        cmbDescripcion.getEditor().setText("SERVICIO LOGISTICO");

        Grupo transporte = listaGrupos.stream()
                .filter(g -> "TRANSPORTE".equalsIgnoreCase(g.getNombre()))
                .findFirst().orElse(null);
        if (transporte == null) {
            Grupo nuevo = new Grupo();
            nuevo.setNombre("TRANSPORTE");
            nuevo.setEstado(true);
            try {
                grupoDAO.guardar(nuevo);
            } catch (java.sql.SQLException e) {
                logDAO.guardar("IngresoMercaderiaController", "servicioLogistico", e.getMessage(), e);
                new Alert(Alert.AlertType.ERROR, "Error al guardar grupo TRANSPORTE: " + e.getMessage()).showAndWait();
                return;
            }
            listaGrupos.setAll(grupoDAO.listar());
            transporte = listaGrupos.stream()
                    .filter(g -> "TRANSPORTE".equalsIgnoreCase(g.getNombre()))
                    .findFirst().orElse(null);
        }
        cmbGrupo.setValue(transporte);

        registrarCodigoNuevo("000");
        Codigo codigo000 = listaCodigos.stream()
                .filter(c -> "000".equalsIgnoreCase(c.getNombre()))
                .findFirst().orElse(null);
        cmbCodigo.setValue(codigo000);
        cmbCodigo.getEditor().setText("000");

        cmbGanancia.setValue(0);
        txtCostoSinIVA.setText("2");
        txtPrecioVenta.setText("0.00");
    }

    @FXML
    private void agregarProducto() {
        try {
            String desc = descripcionIngresada();
            if (desc.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Ingrese la descripción del producto.").showAndWait();
                return;
            }
            if (txtCostoSinIVA.getText().isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Ingrese el costo sin IVA.").showAndWait();
                return;
            }
            BigDecimal costo = new BigDecimal(txtCostoSinIVA.getText().replace(",", "."));
            if (costo.signum() <= 0) {
                new Alert(Alert.AlertType.WARNING, "El costo sin IVA debe ser mayor a cero.").showAndWait();
                return;
            }
            int cant = spCantidad.getValue() != null ? spCantidad.getValue() : 1;
            if (cant <= 0) {
                new Alert(Alert.AlertType.WARNING, "La cantidad debe ser mayor a cero.").showAndWait();
                return;
            }
            BigDecimal iva = costo.multiply(new BigDecimal("0.15")).setScale(3, RoundingMode.HALF_UP);
            BigDecimal totalLinea = costo.add(iva).multiply(BigDecimal.valueOf(cant)).setScale(3, RoundingMode.HALF_UP);
            BigDecimal precioVenta = txtPrecioVenta.getText().isEmpty()
                    ? costo
                    : new BigDecimal(txtPrecioVenta.getText().replace(",", "."));

            Grupo g = cmbGrupo.getValue();
            Marca m = cmbMarca.getValue();
            String codigoProd = codigoSeleccionado();
            registrarCodigoNuevo(codigoProd);

            FilaProducto fp = new FilaProducto(
                    txtCodigo.getText() != null ? txtCodigo.getText() : "",
                    codigoProd,
                    desc,
                    g != null ? g.getId() : 0,
                    m != null ? m.getId() : 0,
                    costo, cant, precioVenta,
                    cmbGanancia.getValue() != null ? cmbGanancia.getValue() : 0
            );
            fp.setIva(iva.doubleValue());
            fp.setTotalLinea(totalLinea.doubleValue());
            fp.setEstado(true);
            listaProductos.add(fp);

            calcularTotalFactura();
            limpiarProducto();
        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.ERROR, "Valores numéricos inválidos.").showAndWait();
        }
    }

    private void eliminarProducto(FilaProducto fp) {
        listaProductos.remove(fp);
        calcularTotalFactura();
    }

    /** Destino de arrastre desde el panel de stock negativo hacia la tabla de productos. */
    private void configurarDestinoArrastreProductos() {
        if (tblProductos == null) return;
        tblProductos.setOnDragOver(e -> {
            if (e.getDragboard().hasContent(StockNegativoPane.FORMATO_ARRASTRE)) {
                e.acceptTransferModes(javafx.scene.input.TransferMode.COPY);
                if (!tblProductos.getStyleClass().contains("drop-destino"))
                    tblProductos.getStyleClass().add("drop-destino");
            }
            e.consume();
        });
        tblProductos.setOnDragExited(e -> {
            tblProductos.getStyleClass().remove("drop-destino");
            e.consume();
        });
        tblProductos.setOnDragDropped(e -> {
            tblProductos.getStyleClass().remove("drop-destino");
            var db = e.getDragboard();
            boolean ok = false;
            if (db.hasContent(StockNegativoPane.FORMATO_ARRASTRE)
                    && db.getContent(StockNegativoPane.FORMATO_ARRASTRE) instanceof Integer id) {
                agregarProductoStockNegativo(id);
                ok = true;
            }
            e.setDropCompleted(ok);
            e.consume();
        });
    }

    /**
     * Incorpora un producto de stock negativo a la tabla: cantidad inicial 1;
     * si ya está, suma 1 a su cantidad y recalcula IVA y total de línea.
     */
    private void agregarProductoStockNegativo(int inventarioId) {
        if (modoEdicion || modoEdicionFactura) return;
        Inventario inv = dao.obtenerPorId(inventarioId);
        if (inv == null || inv.getSucursalId() != com.vendex.util.SucursalActual.getId()) {
            new Alert(Alert.AlertType.WARNING, "El producto no pertenece a esta sucursal.").showAndWait();
            return;
        }
        String codInv = com.vendex.service.IngresoStockService.codigo(inv.getCodigo());
        String tagInv = com.vendex.service.IngresoStockService.codigo(inv.getTagCodigo());
        for (FilaProducto fp : listaProductos) {
            boolean mismo = fp.getInventarioId() == inventarioId
                    || (!codInv.isEmpty() && codInv.equals(com.vendex.service.IngresoStockService.codigo(fp.getCodigoManual())))
                    || (!tagInv.isEmpty() && tagInv.equals(com.vendex.service.IngresoStockService.codigo(fp.getCodigo())));
            if (mismo) {
                if (fp.getInventarioId() <= 0) fp.setInventarioId(inventarioId);
                fp.cantidadProperty().set(fp.getCantidad() + 1);
                recalcularLinea(fp);
                calcularTotalFactura();
                tblProductos.refresh();
                return;
            }
        }
        BigDecimal costo = inv.getCostoSinIVA() != null ? inv.getCostoSinIVA() : BigDecimal.ZERO;
        BigDecimal precioVenta = inv.getPrecioVenta() != null && inv.getPrecioVenta().signum() > 0
                ? inv.getPrecioVenta() : costo;
        FilaProducto fp = new FilaProducto(
                inv.getTagCodigo() != null ? inv.getTagCodigo() : "",
                inv.getCodigo() != null ? inv.getCodigo() : "",
                inv.getDescripcion(),
                inv.getGrupoId(),
                inv.getMarcaId(),
                costo,
                1,
                precioVenta,
                0
        );
        fp.setInventarioId(inventarioId);
        fp.setEstado(true);
        recalcularLinea(fp);
        listaProductos.add(fp);
        calcularTotalFactura();
    }

    /** IVA 15% y total de línea a partir de costo y cantidad actuales de la fila. */
    private void recalcularLinea(FilaProducto fp) {
        BigDecimal costo = BigDecimal.valueOf(fp.getCostoSinIVA());
        int cant = fp.getCantidad();
        BigDecimal iva = costo.multiply(new BigDecimal("0.15")).setScale(3, RoundingMode.HALF_UP);
        BigDecimal totalLinea = costo.add(iva).multiply(BigDecimal.valueOf(cant)).setScale(3, RoundingMode.HALF_UP);
        fp.setIva(iva.doubleValue());
        fp.setTotalLinea(totalLinea.doubleValue());
    }

    private void cargarProductoEnFormulario(FilaProducto fp) {
        cmbDescripcion.setValue(fp.getDescripcion());
        cmbDescripcion.getEditor().setText(fp.getDescripcion());
        for (Grupo g : listaGrupos) {
            if (g.getId() == fp.getGrupoId()) { cmbGrupo.setValue(g); break; }
        }
        for (Marca m : listaMarcas) {
            if (m.getId() == fp.getMarcaId()) { cmbMarca.setValue(m); break; }
        }
        txtCostoSinIVA.setText(redondearMostrar(BigDecimal.valueOf(fp.getCostoSinIVA())).toPlainString());
        spCantidad.getValueFactory().setValue(fp.getCantidad());
        txtPrecioVenta.setText(redondearMostrar(BigDecimal.valueOf(fp.getPrecioVenta())).toPlainString());
        txtCodigo.setText(fp.getCodigo());
        if (fp.getCodigoManual() != null && !fp.getCodigoManual().isEmpty()) {
            for (Codigo c : listaCodigos) {
                if (c.getNombre().equalsIgnoreCase(fp.getCodigoManual())) {
                    cmbCodigo.setValue(c);
                    break;
                }
            }
            cmbCodigo.getEditor().setText(fp.getCodigoManual());
        } else {
            cmbCodigo.setValue(null);
            cmbCodigo.getEditor().clear();
        }
        cmbGanancia.setValue(fp.getMargen());
        eliminarProducto(fp);
    }

    private BigDecimal redondearMostrar(BigDecimal v) {
        BigDecimal r = v.setScale(2, RoundingMode.HALF_UP);
        BigDecimal intOriginal = v.setScale(0, RoundingMode.DOWN);
        if (r.setScale(0, RoundingMode.DOWN).compareTo(intOriginal) != 0) {
            r = v.setScale(2, RoundingMode.DOWN);
        }
        return r;
    }

    private void calcularTotalFactura() {
        BigDecimal total = BigDecimal.ZERO;
        for (FilaProducto fp : listaProductos) {
            total = total.add(BigDecimal.valueOf(fp.getTotalLinea()));
        }
        BigDecimal desc = BigDecimal.ZERO;
        try {
            String t = txtDescuento.getText().replace(",", ".");
            if (!t.isEmpty()) desc = new BigDecimal(t);
        } catch (NumberFormatException ignored) {}
        total = total.subtract(desc);
        lblTotalFactura.setText("$ " + redondearMostrar(total).toPlainString());
    }

    private void configurarTablaProductos() {
        tblProductos.setItems(listaProductos);
        tblProductos.setColumnResizePolicy(rf -> {
            double total = rf.getTable().getWidth();
            if (total <= 0) return false;
            double datos = total - colEditar.getWidth() - colEliminar.getWidth();
            colDescripcion.setPrefWidth(datos * 0.50);
            colCodigo.setPrefWidth(datos * 0.10);
            colCantidad.setPrefWidth(datos * 0.10);
            colCosto.setPrefWidth(datos * 0.10);
            colIva.setPrefWidth(datos * 0.10);
            colTotalLinea.setPrefWidth(datos * 0.10);
            return true;
        });

        colCodigo.setCellValueFactory(cd -> new ReadOnlyStringWrapper(cd.getValue().getCodigoManual()));
        colDescripcion.setCellValueFactory(new PropertyValueFactory<>("descripcion"));
        colCantidad.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        colCosto.setCellValueFactory(new PropertyValueFactory<>("costoSinIVA"));
        colIva.setCellValueFactory(new PropertyValueFactory<>("iva"));
        colTotalLinea.setCellValueFactory(new PropertyValueFactory<>("totalLinea"));

        colCosto.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Number n, boolean empty) {
                super.updateItem(n, empty);
                setText(empty || n == null ? "" : "$ " + redondearMostrar(BigDecimal.valueOf(n.doubleValue())).toPlainString());
                setStyle("-fx-alignment: CENTER_RIGHT");
            }
        });
        colIva.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Number n, boolean empty) {
                super.updateItem(n, empty);
                setText(empty || n == null ? "" : "$ " + redondearMostrar(BigDecimal.valueOf(n.doubleValue())).toPlainString());
                setStyle("-fx-alignment: CENTER_RIGHT");
            }
        });
        colTotalLinea.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Number n, boolean empty) {
                super.updateItem(n, empty);
                setText(empty || n == null ? "" : "$ " + redondearMostrar(BigDecimal.valueOf(n.doubleValue())).toPlainString());
                setStyle("-fx-alignment: CENTER_RIGHT; -fx-font-weight: bold");
            }
        });
        colCantidad.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Number n, boolean empty) {
                super.updateItem(n, empty);
                setText(empty || n == null ? "" : String.valueOf(n.intValue()));
                setStyle("-fx-alignment: CENTER");
            }
        });
        colEliminar.setCellFactory(c -> new TableCell<>() {
            private final Button btn = new Button("✕");
            {
                btn.setStyle("");
                btn.setOnAction(e -> {
                    FilaProducto fp = getTableView().getItems().get(getIndex());
                    if (fp != null) eliminarProducto(fp);
                });
            }
            @Override protected void updateItem(FilaProducto item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
                setStyle("-fx-alignment: CENTER");
            }
        });
        colEditar.setCellFactory(c -> new TableCell<>() {
            private final Button btn = new Button("✎");
            {
                btn.setStyle("");
                btn.setOnAction(e -> {
                    FilaProducto fp = getTableView().getItems().get(getIndex());
                    if (fp != null) cargarProductoEnFormulario(fp);
                });
            }
            @Override protected void updateItem(FilaProducto item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
                setStyle("-fx-alignment: CENTER");
            }
        });
    }

    @FXML
    private void guardar() {
        try {
            if (ApiConfig.isModoRemoto() && OfflineHelper.debeUsarModoOffline()) {
                guardarOffline();
                return;
            }

            if (modoEdicion) {
                guardarUnico();
                return;
            }
            if (listaProductos.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Agregue al menos un producto a la factura.").showAndWait();
                return;
            }
            Proveedor p = proveedorSeleccionado();
            String numFactura = txtNumeroFactura.getText() != null ? txtNumeroFactura.getText().trim() : "";

            LocalDateTime fecha = dpFechaIngreso.getValue() != null
                    ? dpFechaIngreso.getValue().atStartOfDay() : LocalDateTime.now();
            String formaPago = cmbFormaPago.getValue();
            int meses = 0;
            BigDecimal interes = BigDecimal.ZERO;
            if ("TAG Crédito".equals(formaPago)) {
                meses = cmbMesesPlazo.getValue() != null ? cmbMesesPlazo.getValue() : 0;
                interes = cmbInteres.getValue() != null ? new BigDecimal(cmbInteres.getValue()) : BigDecimal.ZERO;
            }

            List<Inventario> productosIngresados = new ArrayList<>();
            for (FilaProducto fp : listaProductos) {
                Inventario i = construirInventario(fp, p, numFactura, fecha, formaPago, meses, interes);
                productosIngresados.add(i);
            }
            if (ApiConfig.isModoRemoto()) guardarIngresoRemoto(productosIngresados);
            else new com.vendex.service.IngresoStockService().guardar(productosIngresados,
                    modoEdicionFactura ? facturaEditadaNumero : null, facturaEditadaProveedorId);
            com.vendex.util.InventarioEventos.notificar();
            if (stockNegativo != null) stockNegativo.actualizar();

            // Generar hoja A4 en background para no colgar la UI (como InventarioController)
            final String facturaNumFinal = numFactura;
            final Proveedor provFinal = p;
            final boolean esColocarPercheroFlow = !modoEdicion && !modoEdicionFactura && !cerrarAlGuardar;
            Runnable generarHojaAsync = () -> {
                Thread t = new Thread(() -> {
                    long t0 = System.currentTimeMillis();
                    LOG.fine(() -> "generarHoja INICIO factura=" + facturaNumFinal + " prov=" + (provFinal != null ? provFinal.getId() : 0));
                    try {
                        // Las etiquetas usan la cantidad comprada, no el saldo que queda
                        // después de compensar ventas anteriores del mismo código.
                        List<Inventario> recien = productosIngresados;
                        LOG.fine(() -> "generarHoja listarPorNumeroFactura OK size=" + recien.size() + " en " + (System.currentTimeMillis()-t0) + "ms");
                        if (recien.isEmpty()) {
                            javafx.application.Platform.runLater(() -> new Alert(Alert.AlertType.WARNING, "No se encontraron productos para hoja A4 (factura " + facturaNumFinal + ")").showAndWait());
                            return;
                        }
                        // Limitar total etiquetas para no colgar con cantidades enormes
                        long estEtiquetas = recien.stream().mapToLong(r -> r.getCantidad() > 0 ? r.getCantidad() : 1).sum();
                        if (estEtiquetas > 300) {
                            javafx.application.Platform.runLater(() -> new Alert(Alert.AlertType.WARNING, "Factura con " + estEtiquetas + " etiquetas, se limitará a 300 para no colgar. Productos: " + recien.size()).showAndWait());
                        }
                        File hoja = com.vendex.util.HojaEtiquetasPDF.generarHojaA4(recien, facturaNumFinal);
                        long dt = System.currentTimeMillis()-t0;
                        LOG.fine(() -> "generarHoja PDF OK " + hoja.getAbsolutePath() + " (" + hoja.length()/1024 + "KB) en " + dt + "ms");
                        // Auto-abrir PDF sin bloquear UI (background)
                        try {
                            String os2 = System.getProperty("os.name").toLowerCase();
                            if (os2.contains("win")) new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", hoja.getAbsolutePath()).start();
                            else new ProcessBuilder("xdg-open", hoja.getAbsolutePath()).start();
                        } catch (Exception exOpen) {
                            logDAO.guardar("IngresoMercaderiaController", "abrirHoja", exOpen.getMessage(), exOpen);
                        }
                        javafx.application.Platform.runLater(() -> {
                            long totalEtiquetas = Math.min(estEtiquetas, 300);
                            Alert a = new Alert(Alert.AlertType.INFORMATION);
                            a.setTitle("Hoja A4 generada");
                            a.setHeaderText("Hoja A4 generada en " + dt + "ms");
                            a.setContentText("Archivo: " + hoja.getAbsolutePath() + "\nProductos: " + recien.size() + " | Etiquetas: " + totalEtiquetas + " (incluye SERVICIO LOGISTICO)");
                            a.showAndWait();
                        });
                    } catch (Throwable ex) {
                        logDAO.guardar("IngresoMercaderiaController", "generarHoja", "ERROR " + ex.getMessage(), new Exception(ex));
                        ex.printStackTrace();
                        javafx.application.Platform.runLater(() ->
                            new Alert(Alert.AlertType.ERROR, "Error al generar hoja A4: " + ex.getMessage()).showAndWait()
                        );
                    }
                });
                t.setDaemon(true);
                t.setName("hoja-a4-" + facturaNumFinal);
                t.start();
            };

            if (esColocarPercheroFlow) {
                int porUbicar = listaProductos.size();
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Ingreso guardado");
                alert.setHeaderText("Guardado correctamente.");
                alert.setContentText("Tienes " + porUbicar + " producto(s) por colocar en el perchero. ¿Deseas ubicarlos ahora?");
                ButtonType btnPerchero = new ButtonType("Colocar en Perchero");
                ButtonType btnAhoraNo = new ButtonType("Ahora no", ButtonBar.ButtonData.CANCEL_CLOSE);
                alert.getButtonTypes().setAll(btnPerchero, btnAhoraNo);
                Optional<ButtonType> resultado = alert.showAndWait();
                if (resultado.isPresent() && resultado.get() == btnPerchero) {
                    abrirModal("/view/UbicacionPercheroView.fxml", "Ubicación Percha", 1000, 650);
                }
                // Generar hoja después (con o sin ubicar) sin bloquear UI
                limpiarFrm();
                generarHojaAsync.run();
            } else {
                new Alert(Alert.AlertType.INFORMATION, "Guardado correctamente.").showAndWait();
                if (cerrarAlGuardar) {
                    cerrarVentana();
                } else {
                    limpiarFrm();
                }
                generarHojaAsync.run();
            }
        } catch (Exception e) {
            logDAO.guardar("IngresoMercaderiaController", "guardar", e.getMessage(), e);
            new Alert(Alert.AlertType.ERROR, "Error al guardar: " + e.getMessage()).showAndWait();
        }
    }

    private void guardarIngresoRemoto(List<Inventario> productos) throws Exception {
        Inventario primero = productos.get(0);
        java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("proveedorId", primero.getProveedorId()); body.put("numeroFactura", primero.getNumeroFactura());
        body.put("fecha", primero.getFecha_ingreso().toString()); body.put("formaPago", primero.getFormaPago());
        body.put("mesesPlazo", primero.getMesesPlazo()); body.put("interes", primero.getInteres());
        if (modoEdicionFactura) {
            body.put("facturaAnterior", facturaEditadaNumero); body.put("proveedorAnterior", facturaEditadaProveedorId);
        }
        List<java.util.Map<String, Object>> lineas = new ArrayList<>();
        for (Inventario i : productos) {
            java.util.Map<String, Object> linea = new java.util.LinkedHashMap<>();
            linea.put("codigo", i.getTagCodigo()); linea.put("codigoManual", i.getCodigo());
            linea.put("descripcion", i.getDescripcion()); linea.put("grupoId", i.getGrupoId()); linea.put("marcaId", i.getMarcaId());
            linea.put("costoSinIVA", i.getCostoSinIVA()); linea.put("cantidad", i.getCantidad()); linea.put("precioVenta", i.getPrecioVenta());
            lineas.add(linea);
        }
        body.put("productos", lineas);
        var resp = new com.vendex.remote.RestClient(ApiConfig.host()).post("/api/ingreso-mercaderia", body, java.util.Map.class);
        if (!(resp.get("productos") instanceof List<?> guardados) || guardados.size() != productos.size())
            throw new IllegalStateException("El servidor debe actualizarse para confirmar ingresos por código.");
        for (int n = 0; n < guardados.size(); n++) {
            var guardado = (java.util.Map<?, ?>) guardados.get(n);
            productos.get(n).setId(((Number) guardado.get("inventarioId")).intValue());
            productos.get(n).setTagCodigo((String) guardado.get("tagCodigo"));
        }
    }

    private void guardarUnico() {
        String formaPago = cmbFormaPago.getValue();
        int meses = 0;
        BigDecimal interes = BigDecimal.ZERO;
        if ("TAG Crédito".equals(formaPago)) {
            meses = cmbMesesPlazo.getValue() != null ? cmbMesesPlazo.getValue() : 0;
            interes = cmbInteres.getValue() != null ? new BigDecimal(cmbInteres.getValue()) : BigDecimal.ZERO;
        }
        Inventario i = construirInventario(null, proveedorSeleccionado(),
                txtNumeroFactura.getText() != null ? txtNumeroFactura.getText().trim() : "",
                dpFechaIngreso.getValue() != null ? dpFechaIngreso.getValue().atStartOfDay() : LocalDateTime.now(),
                formaPago, meses, interes);
        i.setId(Integer.parseInt(txtId.getText()));
        dao.actualizar(i);
        com.vendex.util.InventarioEventos.notificar();
        new Alert(Alert.AlertType.INFORMATION, "Guardado correctamente.").showAndWait();
        if (cerrarAlGuardar) cerrarVentana();
    }

    private boolean esServicioLogistico(FilaProducto fp) {
        if (fp == null) return false;
        return "SERVICIO LOGISTICO".equalsIgnoreCase(fp.getDescripcion())
                || "000".equals(fp.getCodigoManual());
    }

    private Inventario construirInventario(FilaProducto fp, Proveedor p, String numFactura,
                                           LocalDateTime fecha, String formaPago, int meses, BigDecimal interes) {
        Inventario i = new Inventario();
        i.setSucursalId(com.vendex.util.SucursalActual.getId());
        if (fp != null) {
            i.setDescripcion(fp.getDescripcion());
            i.setGrupoId(fp.getGrupoId());
            i.setMarcaId(fp.getMarcaId());
            i.setCostoSinIVA(BigDecimal.valueOf(fp.getCostoSinIVA()));
            i.setCantidad(fp.getCantidad());
            i.setPrecioVenta(BigDecimal.valueOf(fp.getPrecioVenta()));
            i.setTagCodigo(fp.getCodigo());
            i.setCodigo(fp.getCodigoManual());
            if (fp.getInventarioId() > 0) i.setId(fp.getInventarioId());
            i.setEstado(!esServicioLogistico(fp));
        } else {
            i.setDescripcion(descripcionIngresada());
            Grupo g = cmbGrupo.getValue();
            i.setGrupoId(g != null ? g.getId() : 0);
            Marca m = cmbMarca.getValue();
            i.setMarcaId(m != null ? m.getId() : 0);
            i.setCostoSinIVA(new BigDecimal(txtCostoSinIVA.getText().replace(",", ".")));
            i.setCantidad(spCantidad.getValue());
            i.setPrecioVenta(new BigDecimal(txtPrecioVenta.getText().replace(",", ".")));
            i.setTagCodigo(txtCodigo.getText());
            i.setCodigo(codigoSeleccionado());
        }
        i.setFecha_ingreso(fecha);
        i.setNumeroFactura(numFactura);
        i.setProveedorId(p != null ? p.getId() : 0);
        i.setFormaPago(formaPago);
        if ("TAG Crédito".equals(formaPago)) {
            i.setMesesPlazo(meses);
            i.setInteres(interes);
        } else {
            i.setMesesPlazo(0);
            i.setInteres(BigDecimal.ZERO);
        }
        return i;
    }


    /**
     * Precarga el formulario con una factura de proveedor completa (modo edición de
     * factura multi-línea). Se reutiliza para editar desde "Facturas Ingresadas".
     */
    public void cargarFacturaParaEdicion(String numeroFactura, int proveedorId) {
        modoEdicion = false;
        modoEdicionFactura = true;
        actualizarModoPanelStock();
        facturaEditadaNumero = numeroFactura;
        facturaEditadaProveedorId = proveedorId;

        List<FacturaProveedor> lineas = facturaProveedorDAO.listarPorFactura(numeroFactura).stream()
                .filter(l -> l.getProveedorId() == proveedorId && (l.getSucursalId() == 0
                        || l.getSucursalId() == com.vendex.util.SucursalActual.getId())).toList();
        if (lineas.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "No se encontraron líneas para la factura seleccionada.").showAndWait();
            return;
        }

        List<Inventario> inventarios = new ArrayList<>();
        List<Inventario> legados = lineas.stream().anyMatch(l -> l.getInventarioId() == 0)
                ? dao.listarPorNumeroFactura(numeroFactura, proveedorId) : List.of();
        for (FacturaProveedor linea : lineas) {
            Inventario producto = linea.getInventarioId() > 0 ? dao.obtenerPorId(linea.getInventarioId())
                    : legados.stream().filter(i -> java.util.Objects.equals(i.getTagCodigo(), linea.getCodigo())
                            && com.vendex.service.IngresoStockService.codigo(i.getCodigo())
                            .equals(com.vendex.service.IngresoStockService.codigo(linea.getCodigoManual())))
                    .findFirst().orElse(null);
            if (producto == null || producto.getSucursalId() != com.vendex.util.SucursalActual.getId()) {
                new Alert(Alert.AlertType.ERROR, "No se encontró el producto de código " + linea.getCodigoManual()
                        + " en esta sucursal. No se puede editar la factura.").showAndWait();
                return;
            }
            inventarios.add(producto);
        }

        txtNumeroFactura.setText(numeroFactura);
        if (lineas.get(0).getFecha() != null) {
            dpFechaIngreso.setValue(lineas.get(0).getFecha().toLocalDate());
        }

        for (Proveedor p : listaProveedores) {
            if (p.getId() == proveedorId) { cmbProveedor.setValue(p); break; }
        }

        String formaPago = "Efectivo";
        int meses = 0;
        BigDecimal interes = BigDecimal.ZERO;
        if (!inventarios.isEmpty() && inventarios.get(0).getFormaPago() != null) {
            formaPago = inventarios.get(0).getFormaPago();
            meses = inventarios.get(0).getMesesPlazo();
            interes = inventarios.get(0).getInteres() != null ? inventarios.get(0).getInteres() : BigDecimal.ZERO;
        }
        if (lineas.get(0).getInventarioId() > 0) {
            formaPago = lineas.get(0).getFormaPago();
            meses = lineas.get(0).getMesesPlazo();
            interes = lineas.get(0).getInteres() == null ? BigDecimal.ZERO : lineas.get(0).getInteres();
        }
        cmbFormaPago.setValue(formaPago);
        if ("TAG Crédito".equals(formaPago)) {
            cmbMesesPlazo.setValue(meses > 0 ? meses : 1);
            cmbInteres.setValue(interes.toString());
            pnlCredito.setVisible(true);
            pnlCredito.setManaged(true);
        } else {
            cmbMesesPlazo.getSelectionModel().selectFirst();
            cmbInteres.getSelectionModel().selectFirst();
            pnlCredito.setVisible(false);
            pnlCredito.setManaged(false);
        }

        for (int i = 0; i < lineas.size(); i++) {
            FacturaProveedor l = lineas.get(i);
            Inventario inv = inventarios.get(i);
            BigDecimal costo = l.getCostoSinIVA() != null ? l.getCostoSinIVA() : BigDecimal.ZERO;
            BigDecimal iva = l.getIva() != null ? l.getIva() : BigDecimal.ZERO;
            BigDecimal precioVenta = l.getPrecioVenta() != null ? l.getPrecioVenta()
                    : inv.getPrecioVenta() != null ? inv.getPrecioVenta() : costo;
            FilaProducto fp = new FilaProducto(
                    l.getCodigo() != null ? l.getCodigo() : "",
                    l.getCodigoManual() != null ? l.getCodigoManual() : "",
                    l.getDescripcion() != null ? l.getDescripcion() : "",
                    l.getGrupoId(), l.getMarcaId(),
                    costo, l.getCantidad(),
                    precioVenta, 40
            );
            fp.setIva(iva.doubleValue());
            fp.setTotalLinea(l.getTotalLinea() != null ? l.getTotalLinea().doubleValue() : 0);
            fp.setEstado(!esServicioLogistico(fp));
            fp.setInventarioId(inv.getId());
            listaProductos.add(fp);
        }

        tblProductos.setVisible(true);
        tblProductos.setManaged(true);
        btnAgregar.setVisible(true);
        btnAgregar.setManaged(true);
        hbTotalFactura.setVisible(true);
        hbTotalFactura.setManaged(true);

        calcularTotalFactura();
    }

    /**
     * Precarga el formulario con un artículo existente (modo edición).
     */
    public void cargarParaEdicion(Inventario i) {
        modoEdicion = true;
        actualizarModoPanelStock();
        txtId.setText(String.valueOf(i.getId()));
        cmbDescripcion.setValue(i.getDescripcion());
        cmbDescripcion.getEditor().setText(i.getDescripcion() == null ? "" : i.getDescripcion());

        for (Grupo g : listaGrupos) {
            if (g.getId() == i.getGrupoId()) { cmbGrupo.setValue(g); break; }
        }
        for (Marca m : listaMarcas) {
            if (m.getId() == i.getMarcaId()) { cmbMarca.setValue(m); break; }
        }

        txtCostoSinIVA.setText(i.getCostoSinIVA().toString());
        spCantidad.getValueFactory().setValue(i.getCantidad());

        txtPrecioVenta.setText(i.getPrecioVenta().toString());
        txtCodigo.setText(i.getTagCodigo());
        if (i.getCodigo() != null && !i.getCodigo().isEmpty()) {
            for (Codigo c : listaCodigos) {
                if (c.getNombre().equalsIgnoreCase(i.getCodigo())) {
                    cmbCodigo.setValue(c);
                    break;
                }
            }
            cmbCodigo.getEditor().setText(i.getCodigo());
        }
        txtNumeroFactura.setText(i.getNumeroFactura());
        dpFechaIngreso.setValue(i.getFecha_ingreso() != null ? i.getFecha_ingreso().toLocalDate() : null);

        if (i.getProveedorId() > 0) {
            for (Proveedor p : listaProveedores) {
                if (p.getId() == i.getProveedorId()) {
                    cmbProveedor.setValue(p);
                    break;
                }
            }
        } else {
            cmbProveedor.setValue(null);
        }

        cmbFormaPago.setValue(i.getFormaPago() != null ? i.getFormaPago() : "Efectivo");
        if ("TAG Crédito".equals(i.getFormaPago())) {
            cmbMesesPlazo.setValue(i.getMesesPlazo() > 0 ? i.getMesesPlazo() : 1);
            cmbInteres.setValue(i.getInteres() != null ? i.getInteres().toString() : "0");
        } else {
            cmbMesesPlazo.getSelectionModel().selectFirst();
            cmbInteres.getSelectionModel().selectFirst();
        }

        tblProductos.setVisible(false);
        tblProductos.setManaged(false);
        btnAgregar.setVisible(false);
        btnAgregar.setManaged(false);
        hbTotalFactura.setVisible(false);
        hbTotalFactura.setManaged(false);
    }

    public void setCerrarAlGuardar(boolean cerrar) {
        this.cerrarAlGuardar = cerrar;
        actualizarModoPanelStock();
    }

    private void cerrarVentana() {
        Stage stage = (Stage) cmbDescripcion.getScene().getWindow();
        stage.close();
    }

    private void limpiarProducto() {
        servicioLogistico = false;
        cmbDescripcion.getEditor().clear();
        cmbDescripcion.setValue(null);
        listaDescripciones.clear();
        cmbGrupo.setValue(null);
        cmbMarca.setValue(null);
        txtCostoSinIVA.clear();
        txtIVA.clear();
        txtTotalIVA.clear();
        spCantidad.getValueFactory().setValue(1);
        txtPrecioVenta.clear();
        txtCodigo.clear();
        cmbCodigo.setValue(null);
        cmbCodigo.getEditor().clear();
        cmbGanancia.setValue(40);
        txtDescuento.setText("0.00");
    }

    public void limpiarFrm(){
        modoEdicion = false;
        modoEdicionFactura = false;
        txtId.clear();
        limpiarProducto();
        txtNumeroFactura.setText("001-001-00000123");
        dpFechaIngreso.setValue(LocalDate.now());
        cmbProveedor.setValue(null);
        cmbProveedor.getEditor().clear();
        cmbFormaPago.getSelectionModel().selectFirst();
        cmbMesesPlazo.getSelectionModel().selectFirst();
        cmbInteres.getSelectionModel().selectFirst();
 // NO limpiar listaProductos - los productos ya fueron guardados en BD
// solo limpiar campos de entrada para nuevo producto
        cmbDescripcion.getEditor().clear();
        cmbDescripcion.setValue(null);
        listaDescripciones.clear();
        txtCostoSinIVA.clear();
        txtPrecioVenta.clear();
        spCantidad.getValueFactory().setValue(1);
        cmbGanancia.setValue(40);
        calcularTotalFactura();
        tblProductos.setItems(listaProductos); // refrescar tabla con lo que hay
        tblProductos.setVisible(true);
        tblProductos.setManaged(true);
        btnAgregar.setVisible(true);
        btnAgregar.setManaged(true);
        hbTotalFactura.setVisible(true);
        hbTotalFactura.setManaged(true);
        actualizarModoPanelStock();
    }

    private void iniciarCbMargen(){
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 10; i <= 200; i += 10) items.add(i);
        ComboFilter.habilitarEnteros(cmbGanancia, items);
        cmbGanancia.setValue(40);
    }

    private void configurarDescuento() {
        txtDescuento.setText("0.00");
        txtDescuento.textProperty().addListener((obs, old, val) -> {
            if (!val.isEmpty() && !val.matches("\\d*(\\.\\d{0,3})?")) txtDescuento.setText(old);
        });
        txtDescuento.textProperty().addListener((obs, old, newVal) -> calcularTotalFactura());
    }

    private void configurarCalculoPrecio() {
        txtCostoSinIVA.textProperty().addListener((obs, old, newVal) -> {
            calcularPrecioVenta();
            calcularIva();
        });
        cmbGanancia.valueProperty().addListener((obs, old, newVal) -> calcularPrecioVenta());
        spCantidad.valueProperty().addListener((obs, old, newVal) -> calcularIva());
    }

    private void calcularIva() {
        if (txtCostoSinIVA.getText().isEmpty()) {
            txtIVA.clear();
            txtTotalIVA.clear();
            return;
        }
        try {
            BigDecimal costo = new BigDecimal(txtCostoSinIVA.getText().replace(",", "."));
            BigDecimal iva = costo.multiply(new BigDecimal("0.15")).setScale(3, RoundingMode.HALF_UP);
            int cant = spCantidad.getValue() != null ? spCantidad.getValue() : 1;
            txtIVA.setText(redondearMostrar(iva).toPlainString());
            txtTotalIVA.setText(redondearMostrar(costo.add(iva).multiply(BigDecimal.valueOf(cant))).toPlainString());
        } catch (Exception ignored) {}
    }

    private void calcularPrecioVenta() {
        if (txtCostoSinIVA.getText().isEmpty()) return;
        try {
            BigDecimal costo = new BigDecimal(txtCostoSinIVA.getText().replace(",", "."));
            int margen = cmbGanancia.getValue() != null ? cmbGanancia.getValue() : 0;
            // El precio de venta es base SIN IVA: costo × (1 + margen/100).
            // El IVA lo agrega la factura al emitir.
            BigDecimal precio = calcularPrecioVentaBase(costo, margen);
            txtPrecioVenta.setText(redondearMostrar(precio).toPlainString());
        } catch (Exception ignored) {}
    }

    /** Precio de venta base sin IVA: costo × (1 + margen/100). El IVA lo suma la factura al emitir. */
    static BigDecimal calcularPrecioVentaBase(BigDecimal costo, int margen) {
        if (costo == null) return BigDecimal.ZERO;
        return costo.add(costo.multiply(BigDecimal.valueOf(margen))
                .divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
    }

    private void validarSoloNumeros(){
        txtCostoSinIVA.textProperty().addListener((obs, old, val) -> {
            if (!val.isEmpty() && !val.matches("\\d*(\\.\\d{0,3})?")) txtCostoSinIVA.setText(old);
        });
    }

    private void configurarCodigoAuto() {
        txtCodigo.setEditable(false);
        Runnable actualizarCodigo = () -> {
            if (txtPrecioVenta.getText() != null && !txtPrecioVenta.getText().isEmpty()) {
                txtCodigo.setText(generarCodigo());
            } else {
                txtCodigo.clear();
            }
        };
        cmbDescripcion.getEditor().textProperty().addListener((obs, o, n) -> actualizarCodigo.run());
        cmbDescripcion.valueProperty().addListener((obs, o, n) -> actualizarCodigo.run());
        txtCostoSinIVA.textProperty().addListener((obs, o, n) -> actualizarCodigo.run());
        txtPrecioVenta.textProperty().addListener((obs, o, n) -> actualizarCodigo.run());
        cmbGrupo.setOnAction(e -> actualizarCodigo.run());
        cmbMarca.setOnAction(e -> actualizarCodigo.run());
    }

    private void iniciarSpCantidad(){
        spCantidad.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 9999, 1));
        spCantidad.setEditable(true);
    }

    private void iniciarCbFormaPago() {
        ComboFilter.habilitar(cmbFormaPago, FXCollections.observableArrayList(
            "Efectivo", "Tarjeta de Crédito", "Tarjeta de Débito",
            "Transferencia", "Depósito", "Cheque", "TAG Crédito"
        ));
        cmbFormaPago.getSelectionModel().selectFirst();

        ComboFilter.habilitarEnteros(cmbMesesPlazo, FXCollections.observableArrayList(1, 2, 3, 4, 5, 6));
        cmbMesesPlazo.getSelectionModel().selectFirst();

        ComboFilter.habilitar(cmbInteres, FXCollections.observableArrayList("0", "3", "6", "9", "12", "15"));
        cmbInteres.getSelectionModel().selectFirst();

        cmbFormaPago.valueProperty().addListener((obs, old, valor) -> {
            boolean esCredito = "TAG Crédito".equals(valor);
            pnlCredito.setVisible(esCredito);
            pnlCredito.setManaged(esCredito);
        });
    }

    @FXML
    private void irAGrupo() {
        abrirModal("/view/GrupoView.fxml", "Gestión de Grupos", 700, 500);
    }

    @FXML
    private void irAMarca() {
        abrirModal("/view/MarcaView.fxml", "Gestión de Marcas", 700, 500);
    }

    @FXML
    private void irAProveedor() {
        abrirModal("/view/ProveedorView.fxml", "Gestión de Proveedores", 800, 600);
    }

    @FXML
    private void irACodigo() {
        abrirModal("/view/CodigoView.fxml", "Gestión de Códigos", 700, 500);
    }

    private void abrirModal(String fxml, String titulo, double ancho, double alto) {
        try {
            com.vendex.util.ComboPopupGuard.ocultarAntesDeModal();
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxml));
            com.vendex.config.VendexControllerFactory.aplicar(loader);
            Parent vista = loader.load();
            com.vendex.util.DatabaseInputLimits.apply(vista);
            Stage modal = new Stage();
            modal.initModality(Modality.APPLICATION_MODAL);
            modal.setTitle(titulo);
            Scene scene = new Scene(vista, ancho, alto);
            com.vendex.util.ThemeManager.aplicarTemaGuardado(scene);
            modal.setScene(scene);
            modal.showAndWait();
            recargarCatalogos();
        } catch (Exception e) {
            logDAO.guardar("IngresoMercaderiaController", "abrirModal", e.getMessage(), e);
        }
    }

    private void recargarCatalogos() {
        listaGrupos.setAll(grupoDAO.listar());
        listaMarcas.setAll(marcaDAO.listar());
        listaProveedores.setAll(proveedorDAO.listar());
        listaCodigos.setAll(codigoDAO.listar());
    }

    private void guardarOffline() {
        try {
            if (modoEdicion) {
                guardarUnicoOffline();
                return;
            }
            if (listaProductos.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Agregue al menos un producto a la factura.").showAndWait();
                return;
            }
            Proveedor p = proveedorSeleccionado();
            String numFactura = txtNumeroFactura.getText() != null ? txtNumeroFactura.getText().trim() : "";

            LocalDateTime fecha = dpFechaIngreso.getValue() != null
                    ? dpFechaIngreso.getValue().atStartOfDay() : LocalDateTime.now();
            String formaPago = cmbFormaPago.getValue();
            int meses = 0;
            BigDecimal interes = BigDecimal.ZERO;
            if ("TAG Crédito".equals(formaPago)) {
                meses = cmbMesesPlazo.getValue() != null ? cmbMesesPlazo.getValue() : 0;
                interes = cmbInteres.getValue() != null ? new BigDecimal(cmbInteres.getValue()) : BigDecimal.ZERO;
            }

            java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("proveedorId", p != null ? p.getId() : null);
            body.put("numeroFactura", numFactura);
            body.put("fecha", fecha.toString());
            body.put("formaPago", formaPago);
            body.put("mesesPlazo", meses);
            body.put("interes", interes.toString());
            if (modoEdicionFactura) {
                body.put("facturaAnterior", facturaEditadaNumero);
                body.put("proveedorAnterior", facturaEditadaProveedorId);
            }
            java.util.List<java.util.Map<String, Object>> productos = new java.util.ArrayList<>();
            for (FilaProducto fp : listaProductos) {
                java.util.Map<String, Object> prod = new java.util.LinkedHashMap<>();
                prod.put("codigo", fp.getCodigo());
                prod.put("codigoManual", fp.getCodigoManual());
                prod.put("descripcion", fp.getDescripcion());
                prod.put("grupoId", fp.getGrupoId());
                prod.put("marcaId", fp.getMarcaId());
                prod.put("costoSinIVA", fp.getCostoSinIVA());
                prod.put("cantidad", fp.getCantidad());
                prod.put("precioVenta", fp.getPrecioVenta());
                productos.add(prod);
            }
            body.put("productos", productos);

            OperacionOffline op = new OperacionOffline("INGRESO_MERCADERIA", OfflineHelper.generarPayload(body));
            LocalOperationQueue queue = new LocalOperationQueue();
            queue.encolar(op);

            OfflineUI.mostrarAlertaEncoladaMensaje("Modo OFFLINE\n\nIngreso de mercadería encolado para sincronizar cuando haya conexión.\n\nLa factura se guardará localmente y se enviará al backend al reconectar.");
            limpiarProducto();
            limpiarFrm();
        } catch (Exception e) {
            logDAO.guardar("IngresoMercaderiaController", "guardarOffline", e.getMessage(), e);
            new Alert(Alert.AlertType.ERROR, "Error al guardar (offline): " + e.getMessage()).showAndWait();
        }
    }

    private void guardarUnicoOffline() {
        try {
            String formaPago = cmbFormaPago.getValue();
            int meses = 0;
            BigDecimal interes = BigDecimal.ZERO;
            if ("TAG Crédito".equals(formaPago)) {
                meses = cmbMesesPlazo.getValue() != null ? cmbMesesPlazo.getValue() : 0;
                interes = cmbInteres.getValue() != null ? new BigDecimal(cmbInteres.getValue()) : BigDecimal.ZERO;
            }
            Proveedor p = proveedorSeleccionado();
            String numFactura = txtNumeroFactura.getText() != null ? txtNumeroFactura.getText().trim() : "";
            LocalDateTime fecha = dpFechaIngreso.getValue() != null
                    ? dpFechaIngreso.getValue().atStartOfDay() : LocalDateTime.now();

            java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("modoEdicion", true);
            body.put("inventarioId", txtId.getText());
            body.put("proveedorId", p != null ? p.getId() : null);
            body.put("numeroFactura", numFactura);
            body.put("fecha", fecha.toString());
            body.put("formaPago", formaPago);
            body.put("mesesPlazo", meses);
            body.put("interes", interes.toString());
            body.put("descripcion", descripcionIngresada());
            body.put("grupoId", cmbGrupo.getValue() != null ? cmbGrupo.getValue().getId() : null);
            body.put("marcaId", cmbMarca.getValue() != null ? cmbMarca.getValue().getId() : null);
            body.put("costoSinIVA", txtCostoSinIVA.getText().replace(",", "."));
            body.put("cantidad", spCantidad.getValue());
            body.put("precioVenta", txtPrecioVenta.getText().replace(",", "."));
            body.put("codigo", txtCodigo.getText());
            body.put("codigoManual", codigoSeleccionado());

            OperacionOffline op = new OperacionOffline("INGRESO_MERCADERIA", OfflineHelper.generarPayload(body));
            LocalOperationQueue queue = new LocalOperationQueue();
            queue.encolar(op);

            OfflineUI.mostrarAlertaEncoladaMensaje("Modo OFFLINE\n\nIngreso de mercadería encolado para sincronizar cuando haya conexión.");
            if (cerrarAlGuardar) cerrarVentana();
        } catch (Exception e) {
            logDAO.guardar("IngresoMercaderiaController", "guardarUnicoOffline", e.getMessage(), e);
            new Alert(Alert.AlertType.ERROR, "Error al guardar (offline): " + e.getMessage()).showAndWait();
        }
    }

    public static class FilaProducto {
        private final StringProperty codigo;
        private final StringProperty codigoManual;
        private final StringProperty descripcion;
        private final IntegerProperty grupoId;
        private final IntegerProperty marcaId;
        private final DoubleProperty costoSinIVA;
        private final IntegerProperty cantidad;
        private final DoubleProperty iva = new SimpleDoubleProperty(0);
        private final DoubleProperty totalLinea = new SimpleDoubleProperty(0);
        private final DoubleProperty precioVenta;
        private final IntegerProperty margen;
        private boolean estado = true;
        private int inventarioId;

        public FilaProducto(String codigo, String codigoManual, String descripcion, int grupoId, int marcaId,
                            BigDecimal costoSinIVA, int cantidad, BigDecimal precioVenta, int margen) {
            this.codigo = new SimpleStringProperty(codigo);
            this.codigoManual = new SimpleStringProperty(codigoManual);
            this.descripcion = new SimpleStringProperty(descripcion);
            this.grupoId = new SimpleIntegerProperty(grupoId);
            this.marcaId = new SimpleIntegerProperty(marcaId);
            this.costoSinIVA = new SimpleDoubleProperty(costoSinIVA.doubleValue());
            this.cantidad = new SimpleIntegerProperty(cantidad);
            this.precioVenta = new SimpleDoubleProperty(precioVenta.doubleValue());
            this.margen = new SimpleIntegerProperty(margen);
        }

        public String getCodigo() { return codigo.get(); }
        public StringProperty codigoProperty() { return codigo; }
        public String getCodigoManual() { return codigoManual.get(); }
        public String getDescripcion() { return descripcion.get(); }
        public StringProperty descripcionProperty() { return descripcion; }
        public int getGrupoId() { return grupoId.get(); }
        public int getMarcaId() { return marcaId.get(); }
        public double getCostoSinIVA() { return costoSinIVA.get(); }
        public DoubleProperty costoSinIVAAProperty() { return costoSinIVA; }
        public int getCantidad() { return cantidad.get(); }
        public IntegerProperty cantidadProperty() { return cantidad; }
        public double getIva() { return iva.get(); }
        public DoubleProperty ivaProperty() { return iva; }
        public void setIva(double v) { iva.set(v); }
        public double getTotalLinea() { return totalLinea.get(); }
        public DoubleProperty totalLineaProperty() { return totalLinea; }
        public void setTotalLinea(double v) { totalLinea.set(v); }
        public double getPrecioVenta() { return precioVenta.get(); }
        public DoubleProperty precioVentaProperty() { return precioVenta; }
        public int getMargen() { return margen.get(); }
        public IntegerProperty margenProperty() { return margen; }
        public boolean getEstado() { return estado; }
        public void setEstado(boolean estado) { this.estado = estado; }
        public int getInventarioId() { return inventarioId; }
        public void setInventarioId(int inventarioId) { this.inventarioId = inventarioId; }
    }
}
