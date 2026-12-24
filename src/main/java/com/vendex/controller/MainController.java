package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.config.GeminiConfig;
import com.vendex.config.VendexControllerFactory;
import com.vendex.dao.LogDAO;
import com.vendex.dao.AccesoDirectoDAO;
import com.vendex.dao.AccesoDirectoDAOPostgres;
import com.vendex.model.AccesoDirecto;
import com.vendex.service.AlertaService;
import com.vendex.remote.ApiConfig;
import com.vendex.offline.OfflineHelper;
import com.vendex.offline.SyncService;
import com.vendex.offline.LocalOperationQueue;
import com.vendex.util.AboutDialog;
import com.vendex.util.CatalogoVistas;
import com.vendex.util.LogoManager;
import com.vendex.util.SesionActual;
import com.vendex.util.ThemeManager;
import com.vendex.util.UpperCaseTextFormatter;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.Cursor;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Tooltip;
import javafx.scene.control.MenuItem;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;
import com.vendex.dao.LogDAOPostgres;

public class MainController implements Initializable {

    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger(MainController.class.getName());

    public MainController() {
        this(com.vendex.config.AppContext.getInstance());
    }

    public MainController(com.vendex.config.AppContext ctx) {
        this.logDAO = ctx.logDAO;
        this.alertaService = ctx.alertaService;
    }

    @FXML
    private StackPane contenedor;

    @FXML private ChatWidgetController asistenteController;

    @FXML
    private Label lblUsuarioSesion;

    @FXML
    private HBox bannerCertificado;

    @FXML
    private Label lblBannerCertificado;

    @FXML
    private HBox bannerSri;

    @FXML
    private Label lblBannerSri;

    @FXML
    private HBox bannerOffline;

    @FXML
    private Label lblBannerOffline;

    @FXML
    private VBox sidebarRoot;

    @FXML
    private VBox navItemsBox;

    @FXML
    private VBox bloqueReporteria;

    @FXML
    private Button btnToggleSidebar;

    @FXML
    private ImageView imgLogoHeader;

    @FXML
    private HBox quickAccessBar;

    @FXML
    private HBox barraVentanasMinimizadas;

    @FXML
    private HBox headerBar;

    private final AccesoDirectoDAO accesoDirectoDAO = new AccesoDirectoDAOPostgres();
    private static final int MAX_ACCESOS_DIRECTOS = 8;
    private static final DataFormat FORMATO_ACCESO_NUEVO = new DataFormat("vendex/acceso-nuevo");
    private static final DataFormat FORMATO_ACCESO_MOVER = new DataFormat("vendex/acceso-mover");

    private final LogDAO logDAO;
    private final AlertaService alertaService;

    private Object controladorVistaActual;
    private static final int MAX_VENTANAS_POR_VISTA = 2;
    private final Map<String, List<Stage>> ventanasPorVista = new HashMap<>();
    private final Map<Stage, Object> controladoresVentana = new IdentityHashMap<>();
    private final Map<Stage, Integer> numeroVentana = new IdentityHashMap<>();
    private final Map<Stage, String> rutasVentana = new IdentityHashMap<>();
    private final java.util.Set<Stage> ventanasMinimizadas = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private Stage ventanaMasReciente;
    private boolean cerrarVentanasPorSesion;
    private boolean sidebarExpandido = true;
    private static final String KEY_SIDEBAR = "sidebar.collapsed";
    private static final String KEY_GRUPO_PREFIX = "sidebar.grupo.";
    private static final double SIDEBAR_ANCHO_ABIERTO = 220;
    private static final double SIDEBAR_ANCHO_CERRADO = 0;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        mostrarUsuarioSesion();
        actualizarLogoEncabezado();
        instalarCierreVentanaPrincipal();
        // El panel principal exige REPORTE_VER. Los roles que solo tienen
        // permisos de categoría (p. ej. BODEGUERO) entran por el Centro de reportes.
        cargarVistaPrincipal(tienePermisoParaRuta("/view/DashboardView.fxml")
                ? "/view/DashboardView.fxml" : "/view/ReportesHomeView.fxml");
        if (contenedor.getScene() != null) {
            ThemeManager.aplicarTemaGuardado(contenedor.getScene());
        }
        verificarCertificadoAsync();
        iniciarBannerSriPendientes();
        actualizarBannerOffline();
        iniciarBannerOffline();
        SyncService.INSTANCE.iniciar();

        // Estado del sidebar
        Preferences prefs = Preferences.userRoot().node("/com/tag/vendex");
        sidebarExpandido = !prefs.getBoolean(KEY_SIDEBAR, false);
        aplicarEstadoSidebar();
        aplicarEstadoGruposSidebar();
        configurarAccesosDirectos();
        aplicarPermisosSidebar();
    }

    public void abrirDashboard1() {
        cargarVistaPrincipal("/view/DashboardView.fxml");
        Stage principal = ventanaPrincipal();
        if (principal != null) {
            principal.toFront();
            principal.requestFocus();
        }
    }

    public void abrirDashboard2() {
        cargarVistaPrincipal("/view/Dashboard2View.fxml");
        Stage principal = ventanaPrincipal();
        if (principal != null) {
            principal.toFront();
            principal.requestFocus();
        }
    }

    public void abrirAlertas() {
        cargarVista("/view/AlertaView.fxml");
    }

    /** Abre una vista en ventana propia (modo módulo). Respeta permisos. */
    public void abrirVista(String ruta) {
        cargarVista(ruta);
    }

    /** Reemplaza el contenido del contenedor principal (modo pantalla de inicio). */
    public void abrirVistaPrincipal(String ruta) {
        cargarVistaPrincipal(ruta);
    }

    /** Cualquier permiso de Reportería habilita el Centro de reportes. */
    private boolean tieneAlgunPermisoReporte() {
        for (String permiso : new String[]{"REPORTE_VER", "REPORTE_VENTAS", "REPORTE_COMPRAS",
                "REPORTE_INVENTARIO", "REPORTE_FINANCIERO", "REPORTE_TRIBUTARIO", "REPORTE_AUDITORIA"}) {
            if (SesionActual.tienePermiso(permiso)) return true;
        }
        return false;
    }

    /** Oculta el grupo Reportería para roles sin ninguna categoría de reportes. */
    private void aplicarPermisosSidebar() {
        if (bloqueReporteria == null) return;
        boolean visible = tieneAlgunPermisoReporte();
        bloqueReporteria.setVisible(visible);
        bloqueReporteria.setManaged(visible);
    }

    private void mostrarUsuarioSesion() {
        if (LoginController.usuarioAutenticado == null) return;
        String apellido = LoginController.usuarioAutenticado.getApellido();
        String nombre = LoginController.usuarioAutenticado.getNombre();
        String nombreCompleto = (apellido != null ? apellido.trim() : "")
                + (nombre != null && !nombre.trim().isEmpty() ? " " + nombre.trim() : "");
        lblUsuarioSesion.setText("Bienvenido " + nombreCompleto);
    }

    @FXML
    private void irVendedores() {
        cargarVista("/view/VendedorView.fxml");
    }

    @FXML
    private void irAlertas() {
        abrirAlertas();
    }

    @FXML
    private void irReporteria() {
        cargarVistaPrincipal("/view/ReportesHomeView.fxml");
    }

    @FXML
    private void irCaja() {
        cargarVista("/view/CajaView.fxml");
    }

    @FXML
    private void irIngresoFactura() {
        cargarVista("/view/IngresoMercaderiaView.fxml");
    }

    @FXML
    private void irInventario() {
        cargarVista("/view/InventarioView.fxml");
    }

    @FXML
    private void irNotaVenta() {
        cargarVista("/view/NotaVentaView.fxml");
    }

    @FXML
    private void irFactura() {
        cargarVista("/view/FacturaView.fxml");
    }

    @FXML
    private void irNotaCredito() {
        cargarVista("/view/NotaCreditoView.fxml");
    }

    @FXML
    private void irNotaDebito() {
        cargarVista("/view/NotaDebitoView.fxml");
    }

    @FXML
    private void irGuiaRemision() {
        cargarVista("/view/GuiaRemisionView.fxml");
    }

    @FXML
    private void irRetencion() {
        cargarVista("/view/RetencionView.fxml");
    }

    @FXML
    private void irUsuarios() {
        cargarVista("/view/UsuariosView.fxml");
    }

    @FXML
    private void irProveedores() {
        cargarVista("/view/ProveedorView.fxml");
    }

    @FXML
    private void irClientes() {
        cargarVista("/view/ClienteView.fxml");
    }

    @FXML
    private void irMiEmpresa() {
        cargarVista("/view/EmpresaView.fxml");
    }

    @FXML
    private void irMarcaAgua() {
        cargarVista("/view/MarcaAguaView.fxml");
    }

    @FXML
    private void irCodigos() {
        cargarVista("/view/CodigoView.fxml");
    }

    @FXML
    private void irPorCobrar() {
        cargarVista("/view/PorCobrarView.fxml");
    }

    @FXML
    private void irPorPagar() {
        cargarVista("/view/PorPagarView.fxml");
    }

    @FXML
    private void irPrestamos() {
        cargarVista("/view/PrestamoView.fxml");
    }

    @FXML
    private void irGrupos() {
        cargarVista("/view/GrupoView.fxml");
    }

    @FXML
    private void irMarcas() {
        cargarVista("/view/MarcaView.fxml");
    }

    @FXML
    private void irUbicaciones() {
        cargarVista("/view/UbicacionView.fxml");
    }

    @FXML
    private void irUbicacionPerchero() {
        cargarVista("/view/UbicacionPercheroView.fxml");
    }

    @FXML
    private void irGestionStock() {
        cargarVista("/view/GestionStockView.fxml");
    }

    @FXML
    private void irHistorialProductos() {
        cargarVista("/view/HistorialProductoView.fxml");
    }

    @FXML
    private void irHistorialVentas() {
        cargarVista("/view/HistorialVentaView.fxml");
    }

    @FXML
    private void irHistorialProforma() {
        cargarVista("/view/HistorialProformaView.fxml");
    }

    @FXML
    private void irHistorialCompras() {
        cargarVista("/view/HistorialCompraView.fxml");
    }

    @FXML
    private void irSeguimientoSri() {
        cargarVista("/view/SeguimientoSriView.fxml");
    }

    @FXML
    private void irComprobanteVentaReporte() {
        cargarVista("/view/ComprobanteVentaReporteView.fxml");
    }

    @FXML
    private void irFacturasIngresadas() {
        cargarVista("/view/FacturasIngresadasView.fxml");
    }

    @FXML
    private void irNumeracion() {
        cargarVista("/view/NumeracionView.fxml");
    }

    @FXML
    private void irFirma() {
        cargarVista("/view/FirmaView.fxml");
    }

    @FXML
    private void irConfiguracionEmail() {
        cargarVista("/view/ConfiguracionEmailView.fxml");
    }

    @FXML
    private void irRespaldos() {
        cargarVista("/view/BackupView.fxml");
    }

    @FXML
    private void irApariencia() {
        cargarVista("/view/AparienciaView.fxml");
    }

    @FXML
    private void irColaOffline() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/ColaOfflineView.fxml"));
            VendexControllerFactory.aplicar(loader);
            Parent root = loader.load();
            ColaOfflineController ctrl = loader.getController();
            ctrl.cargar();
            Stage modal = new Stage();
            modal.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            modal.setTitle("Cola Offline");
            Scene scene = new Scene(root, 720, 420);
            ThemeManager.aplicarTemaGuardado(scene);
            modal.setScene(scene);
            modal.showAndWait();
            actualizarBannerOffline();
        } catch (Exception e) {
            logDAO.guardar("MainController", "irColaOffline", e.getMessage(), e);
            new Alert(Alert.AlertType.ERROR, "No se pudo abrir la cola offline: " + e.getMessage()).showAndWait();
        }
    }

    @FXML
    private void irAsistenteRepuestos() {
        if (asistenteController != null) asistenteController.abrir();
    }

    @FXML
    private void irConfigurarIA() {
        if (!com.vendex.util.LicenseManager.licenciaIncluyeIA()) {
            new Alert(Alert.AlertType.INFORMATION,
                    "La licencia de esta instalación no incluye Vetxi AI.\n" +
                    "Para habilitar el asistente inteligente, contacte al administrador de Vendex.",
                    ButtonType.OK).showAndWait();
            return;
        }
        String[] proveedores = {"Gemini (Vetxi)", "OpenAI / ChatGPT (Vetxi)", "NVIDIA (generación de código)"};
        String proveedorActual = com.vendex.config.VetxiProviderConfig.getProvider()
                == com.vendex.config.VetxiProviderConfig.Provider.OPENAI ? proveedores[1] : proveedores[0];
        javafx.scene.control.ChoiceDialog<String> tipoDlg = new javafx.scene.control.ChoiceDialog<>(proveedorActual, proveedores);
        tipoDlg.setTitle("Configurar IA");
        tipoDlg.setHeaderText("Configurar un proveedor de IA");
        tipoDlg.setContentText("Gemini y OpenAI se usan en Vetxi. NVIDIA se reserva para generación de código.");
        var tipoRes = tipoDlg.showAndWait();
        if (tipoRes.isEmpty()) return;
        boolean esNvidia = tipoRes.get().startsWith("NVIDIA");
        boolean esOpenAI = tipoRes.get().startsWith("OpenAI");
        String keyActual = esNvidia ? com.vendex.config.NvidiaConfig.obtenerApiKey()
                : esOpenAI ? com.vendex.config.OpenAIConfig.obtenerApiKey() : GeminiConfig.obtenerApiKey();
        javafx.scene.control.TextInputDialog dlg = new javafx.scene.control.TextInputDialog(keyActual != null ? keyActual : "");
        dlg.setTitle("Configurar IA - " + tipoRes.get());
        dlg.setHeaderText(tipoRes.get() + " API Key");
        dlg.setContentText("API Key" + (esNvidia ? " (https://build.nvidia.com):"
                : esOpenAI ? " (https://platform.openai.com/api-keys):" : " (https://aistudio.google.com/apikey):"));
        var result = dlg.showAndWait();
        if (result.isPresent()) {
            String key = result.get().trim();
            if (esNvidia) {
                if (key.isEmpty()) {
                    com.vendex.config.NvidiaConfig.borrarApiKey();
                    new Alert(Alert.AlertType.INFORMATION, "NVIDIA API key eliminada.", ButtonType.OK).showAndWait();
                } else {
                    com.vendex.config.NvidiaConfig.guardarApiKey(key);
                    new Alert(Alert.AlertType.INFORMATION, "NVIDIA API key guardada cifrada en ~/.vendex/nvidia.properties", ButtonType.OK).showAndWait();
                }
            } else if (esOpenAI) {
                if (key.isEmpty()) {
                    com.vendex.config.OpenAIConfig.borrarApiKey();
                    new Alert(Alert.AlertType.INFORMATION, "API key de OpenAI eliminada.", ButtonType.OK).showAndWait();
                } else {
                    com.vendex.config.OpenAIConfig.guardarApiKey(key);
                    com.vendex.config.VetxiProviderConfig.setProvider(com.vendex.config.VetxiProviderConfig.Provider.OPENAI);
                    new Alert(Alert.AlertType.INFORMATION, "API key de OpenAI guardada cifrada en ~/.vendex/openai.properties.\nOpenAI/ChatGPT quedó seleccionado para las funciones de Vetxi.", ButtonType.OK).showAndWait();
                }
            } else {
                if (key.isEmpty()) {
                    GeminiConfig.borrarApiKey();
                    new Alert(Alert.AlertType.INFORMATION, "API key de Gemini eliminada.", ButtonType.OK).showAndWait();
                } else {
                    GeminiConfig.guardarApiKey(key);
                    com.vendex.config.VetxiProviderConfig.setProvider(com.vendex.config.VetxiProviderConfig.Provider.GEMINI);
                    new Alert(Alert.AlertType.INFORMATION, "API key guardada cifrada en ~/.vendex/gemini.properties.\nVetxi usará Gemini.", ButtonType.OK).showAndWait();
                }
            }
        }
    }

    @FXML
    private void irConsumoIa() {
        cargarVista("/view/ConsumoIaView.fxml");
    }

    @FXML
    private void irAnalisisIa() {
        cargarVista("/view/AnalisisIaView.fxml");
    }

    @FXML
    private void acercaDe() {
        AboutDialog.show(contenedor.getScene().getWindow());
    }

    @FXML
    private void cerrarSesion() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "¿Cerrar sesión?", ButtonType.YES, ButtonType.NO);
        if (confirm.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
        if (!confirmarDescartarDocumentosAbiertos()) return;
        cerrarVentanasAbiertas();

        LoginController.usuarioAutenticado = null;
        com.vendex.util.SesionActual.cerrar();
        try {
            FXMLLoader loginLoader = new FXMLLoader(getClass().getResource("/view/LoginView.fxml"));
            VendexControllerFactory.aplicar(loginLoader);
            Parent login = loginLoader.load();
            com.vendex.util.DatabaseInputLimits.apply(login);
            Stage stage = (Stage) contenedor.getScene().getWindow();
            com.vendex.util.AmbientEffectManager.detach(stage.getScene());
            stage.setTitle("Vendex - Inicio de Sesión");
            stage.getIcons().add(new Image(getClass().getResourceAsStream("/img/inventario.png")));
            Scene scene = new Scene(login);
            ThemeManager.aplicarTemaGuardado(scene);
            stage.setScene(scene);
            com.vendex.util.AmbientEffectManager.attach(scene);
            controladorVistaActual = null;
            stage.setMaximized(false);
            stage.centerOnScreen();
        } catch (IOException e) {
            logDAO.guardar("MainController", "cerrarSesion", e.getMessage(), e);
        }
    }

    @FXML
    private void irHome() {
        cargarVistaPrincipal("/view/DashboardView.fxml");
    }

    private void actualizarLogoEncabezado() {
        if (imgLogoHeader != null) {
            LogoManager.recargar();
            imgLogoHeader.imageProperty().bind(LogoManager.logoProperty());
        }
    }

    @FXML
    private void toggleSidebar() {
        sidebarExpandido = !sidebarExpandido;
        Preferences.userRoot().node("/com/tag/vendex").putBoolean(KEY_SIDEBAR, !sidebarExpandido);
        aplicarEstadoSidebar();
    }
    private void aplicarEstadoSidebar() {
        if (sidebarRoot == null) return;
        double ancho = sidebarExpandido ? SIDEBAR_ANCHO_ABIERTO : SIDEBAR_ANCHO_CERRADO;
        sidebarRoot.setVisible(sidebarExpandido);
        sidebarRoot.setManaged(sidebarExpandido);
        sidebarRoot.setPrefWidth(ancho);
        sidebarRoot.setMinWidth(ancho);
        sidebarRoot.setMaxWidth(ancho);
    }

    // ========== GRUPOS DEL MENÚ LATERAL (acordeón) ==========

    private void aplicarEstadoGruposSidebar() {
        if (navItemsBox == null) return;
        Preferences prefs = Preferences.userRoot().node("/com/tag/vendex");
        for (Node nodo : navItemsBox.getChildren()) {
            if (!(nodo instanceof VBox grupo) || !grupo.getStyleClass().contains("nav-group-vbox")) continue;
            VBox items = buscarItemsGrupo(grupo);
            if (items == null || items.getId() == null) continue;
            // Sin preferencia guardada el grupo nace colapsado.
            boolean colapsado = prefs.getBoolean(KEY_GRUPO_PREFIX + items.getId(), true);
            aplicarGrupoColapsado(items, buscarChevronGrupo(grupo), colapsado);
        }
    }

    @FXML
    private void toggleGrupo(ActionEvent evento) {
        if (!(evento.getSource() instanceof Button chevron)) return;
        VBox grupo = grupoDeChevron(chevron);
        VBox items = grupo == null ? null : buscarItemsGrupo(grupo);
        if (items == null || items.getId() == null) return;
        boolean colapsado = items.isVisible(); // visible = expandido, por lo tanto ahora se colapsa
        Preferences.userRoot().node("/com/tag/vendex")
                .putBoolean(KEY_GRUPO_PREFIX + items.getId(), colapsado);
        aplicarGrupoColapsado(items, chevron, colapsado);
    }

    /** Muestra u oculta los ítems de un grupo y orienta su chevron. */
    static void aplicarGrupoColapsado(VBox items, Button chevron, boolean colapsado) {
        if (items != null) {
            items.setVisible(!colapsado);
            items.setManaged(!colapsado);
        }
        if (chevron != null) {
            if (chevron.getGraphic() instanceof FontIcon icono) {
                icono.setIconLiteral(colapsado ? "fas-chevron-down" : "fas-chevron-up");
            }
            String texto = colapsado ? "Expandir grupo" : "Contraer grupo";
            if (chevron.getTooltip() == null) chevron.setTooltip(new Tooltip(texto));
            else chevron.getTooltip().setText(texto);
        }
    }

    private static VBox buscarItemsGrupo(VBox grupo) {
        for (Node hijo : grupo.getChildren()) {
            if (hijo instanceof VBox items && items.getStyleClass().contains("nav-group-items")) return items;
        }
        return null;
    }

    private static Button buscarChevronGrupo(VBox grupo) {
        for (Node hijo : grupo.getChildren()) {
            if (hijo instanceof HBox cabecera) {
                for (Node sub : cabecera.getChildren()) {
                    if (sub instanceof Button b && b.getStyleClass().contains("nav-collapse-btn")) return b;
                }
            }
        }
        return null;
    }

    private static VBox grupoDeChevron(Button chevron) {
        Node padre = chevron.getParent();
        if (padre instanceof HBox) padre = padre.getParent();
        return padre instanceof VBox grupo ? grupo : null;
    }

    // ========== ACCESOS DIRECTOS (sidebar -> barra superior, por usuario) ==========

    /** Recolecta botones .nav-item/.nav-group bajo un contenedor, sin usar lookupAll. */
    static List<Button> recolectarBotonesSidebar(javafx.scene.Parent raiz) {
        List<Button> botones = new ArrayList<>();
        recolectarBotones(raiz, botones);
        return botones;
    }

    private static void recolectarBotones(Node nodo, List<Button> destino) {
        if (nodo instanceof Button b
                && (b.getStyleClass().contains("nav-item") || b.getStyleClass().contains("nav-group"))
                && CatalogoVistas.esArrastrable(b.getText())) {
            destino.add(b);
        }
        // El contenido de ScrollPane/TitledPane no está en getChildrenUnmodifiable (lo gestiona el skin).
        if (nodo instanceof javafx.scene.control.ScrollPane sp && sp.getContent() != null) {
            recolectarBotones(sp.getContent(), destino);
        }
        if (nodo instanceof javafx.scene.control.TitledPane tp && tp.getContent() != null) {
            recolectarBotones(tp.getContent(), destino);
        }
        if (nodo instanceof javafx.scene.Parent p) {
            for (Node hijo : p.getChildrenUnmodifiable()) recolectarBotones(hijo, destino);
        }
    }

    private int usuarioActualId() {
        try {
            if (SesionActual.getUsuario() != null) return SesionActual.getUsuario().getId();
        } catch (Exception ignored) {}
        try {
            if (LoginController.usuarioAutenticado != null) return LoginController.usuarioAutenticado.getId();
        } catch (Exception ignored) {}
        return -1;
    }

    private void configurarAccesosDirectos() {
        if (quickAccessBar == null) return;
        Tooltip.install(quickAccessBar, new Tooltip("Arrastra aquí iconos del menú lateral (máx. " + MAX_ACCESOS_DIRECTOS + "). Arrastra un acceso fuera de la barra para quitarlo."));
        if (sidebarRoot != null) {
            // Recorrido manual: no depende del motor de selectores CSS (lookupAll con
            // coma devuelve vacío y un selector simple tampoco es fiable aquí).
            List<Button> botones = recolectarBotonesSidebar(sidebarRoot);
            int cableados = 0;
            for (Button btn : botones) {
                String ruta = CatalogoVistas.rutaDe(btn.getText());
                btn.setOnDragDetected(e -> {
                    Dragboard db = btn.startDragAndDrop(TransferMode.COPY);
                    ClipboardContent cc = new ClipboardContent();
                    cc.put(FORMATO_ACCESO_NUEVO, ruta + "|" + btn.getText().trim() + "|" + iconoDe(btn));
                    db.setContent(cc);
                    e.consume();
                });
                MenuItem miAnadir = new MenuItem("Añadir a accesos directos");
                miAnadir.setOnAction(e -> agregarAcceso(ruta + "|" + btn.getText().trim() + "|" + iconoDe(btn), Double.MAX_VALUE));
                ContextMenu menuAnadir = new ContextMenu(miAnadir);
                btn.setOnContextMenuRequested(e -> {
                    menuAnadir.show(btn, e.getScreenX(), e.getScreenY());
                    e.consume();
                });
                cableados++;
            }
            // traza de exito solo a consola (FINE): la tabla logs es para errores
            LOG.fine("configurarAccesosDirectos botones sidebar cableados: " + cableados);
        }
        configurarZonaDrop(quickAccessBar, true);
        if (headerBar != null && headerBar != quickAccessBar) configurarZonaDrop(headerBar, false);
        cargarAccesosDirectos();
    }

    private boolean esDropAcceso(Dragboard db) {
        return db.hasContent(FORMATO_ACCESO_NUEVO) || db.hasContent(FORMATO_ACCESO_MOVER);
    }

    private void configurarZonaDrop(HBox zona, boolean conResaltado) {
        if (zona == null) return;
        zona.setOnDragOver(e -> {
            if (esDropAcceso(e.getDragboard())) {
                e.acceptTransferModes(TransferMode.COPY_OR_MOVE);
            }
            e.consume();
        });
        if (conResaltado) {
            zona.setOnDragEntered(e -> {
                if (esDropAcceso(e.getDragboard()) && !zona.getStyleClass().contains("drop-hint")) {
                    zona.getStyleClass().add("drop-hint");
                }
                e.consume();
            });
            zona.setOnDragExited(e -> {
                zona.getStyleClass().remove("drop-hint");
                e.consume();
            });
        }
        zona.setOnDragDropped(e -> {
            Dragboard db = e.getDragboard();
            // En el header la coordenada X no es relativa a la barra: se agrega/mueve al final.
            double x = (zona == quickAccessBar) ? e.getX() : Double.MAX_VALUE;
            boolean ok = false;
            if (db.hasContent(FORMATO_ACCESO_MOVER)) {
                ok = moverAcceso(String.valueOf(db.getContent(FORMATO_ACCESO_MOVER)), e.getX());
            } else if (db.hasContent(FORMATO_ACCESO_NUEVO)) {
                ok = agregarAcceso(String.valueOf(db.getContent(FORMATO_ACCESO_NUEVO)), e.getX());
            }
            if (quickAccessBar != null) quickAccessBar.getStyleClass().remove("drop-hint");
            e.setDropCompleted(ok);
            e.consume();
        });
    }

    private String iconoDe(Button btn) {
        if (btn.getGraphic() instanceof FontIcon fi && fi.getIconLiteral() != null && !fi.getIconLiteral().isBlank()) {
            return fi.getIconLiteral();
        }
        return "fas-link";
    }

    private int indiceInsercion(double x) {
        // Solo cuenta botones (ignora el placeholder).
        int idx = 0;
        for (Node n : quickAccessBar.getChildren()) {
            if (!(n instanceof Button)) continue;
            double mid = n.getBoundsInParent().getMinX() + n.getBoundsInParent().getWidth() / 2;
            if (x < mid) return idx;
            idx++;
        }
        return idx;
    }

    private boolean agregarAcceso(String contenido, double x) {
        int uid = usuarioActualId();
        if (uid < 0) return false;
        String[] p = contenido.split("\\|", 3);
        if (p.length < 3 || p[0].isBlank()) return false;
        String ruta = p[0], titulo = p[1], icono = p[2];
        if (!tienePermisoParaRuta(ruta)) return false;
        try {
            if (accesoDirectoDAO.existe(uid, ruta)) {
                new Alert(Alert.AlertType.INFORMATION, "\"" + titulo + "\" ya está en accesos directos.", ButtonType.OK).showAndWait();
                return false;
            }
            if (accesoDirectoDAO.contarPorUsuario(uid) >= MAX_ACCESOS_DIRECTOS) {
                new Alert(Alert.AlertType.WARNING, "Máximo " + MAX_ACCESOS_DIRECTOS + " accesos directos. Arrastra uno fuera de la barra para quitarlo.", ButtonType.OK).showAndWait();
                return false;
            }
            List<AccesoDirecto> actuales = accesoDirectoDAO.listarPorUsuario(uid);
            int idx = Math.min(Math.max(indiceInsercion(x), 0), actuales.size());
            int id = accesoDirectoDAO.agregar(new AccesoDirecto(uid, ruta, titulo, icono, idx));
            if (id < 0) return false;
            List<Integer> ids = new ArrayList<>();
            for (AccesoDirecto a : actuales) ids.add(a.getId());
            ids.add(idx, id);
            accesoDirectoDAO.reordenar(uid, ids);
            cargarAccesosDirectos();
            return true;
        } catch (Exception ex) {
            logDAO.guardar("MainController", "agregarAcceso", ex.getMessage(), ex);
            return false;
        }
    }

    private boolean moverAcceso(String contenido, double x) {
        int uid = usuarioActualId();
        if (uid < 0) return false;
        String ruta = contenido.split("\\|", 2)[0];
        Button arrastrado = null;
        for (Node n : quickAccessBar.getChildren()) {
            if (n instanceof Button b && ruta.equals(b.getProperties().get("vistaRuta"))) {
                arrastrado = b;
                break;
            }
        }
        if (arrastrado == null) {
            cargarAccesosDirectos();
            return false;
        }
        quickAccessBar.getChildren().remove(arrastrado);
        int idx = Math.min(Math.max(indiceInsercion(x), 0), quickAccessBar.getChildren().size());
        quickAccessBar.getChildren().add(idx, arrastrado);
        List<Integer> ids = new ArrayList<>();
        for (Node n : quickAccessBar.getChildren()) {
            if (n instanceof Button b && b.getProperties().get("accesoId") instanceof Integer id) ids.add(id);
        }
        try {
            accesoDirectoDAO.reordenar(uid, ids);
        } catch (Exception ex) {
            logDAO.guardar("MainController", "moverAcceso", ex.getMessage(), ex);
        }
        return true;
    }

    private void quitarAcceso(String vistaRuta) {
        int uid = usuarioActualId();
        if (uid < 0) return;
        try {
            accesoDirectoDAO.eliminarPorVista(uid, vistaRuta);
        } catch (Exception ex) {
            logDAO.guardar("MainController", "quitarAcceso", ex.getMessage(), ex);
        }
        cargarAccesosDirectos();
    }

    private void cargarAccesosDirectos() {
        if (quickAccessBar == null) return;
        quickAccessBar.getChildren().clear();
        quickAccessBar.getStyleClass().remove("drop-hint");
        int uid = usuarioActualId();
        if (uid < 0) return;
        List<AccesoDirecto> lista;
        try {
            lista = accesoDirectoDAO.listarPorUsuario(uid);
        } catch (Exception ex) {
            logDAO.guardar("MainController", "cargarAccesosDirectos", ex.getMessage(), ex);
            return;
        }
        int agregados = 0;
        for (AccesoDirecto a : lista) {
            if (!tienePermisoParaRuta(a.getVistaRuta())) continue;
            Button b = new Button(a.getTitulo());
            b.getStyleClass().add("quick-access-btn");
            b.setGraphic(new FontIcon(a.getIconoLiteral()));
            b.setContentDisplay(ContentDisplay.TOP);
            b.setTooltip(new Tooltip("Arrastra fuera de la barra para quitar"));
            b.getProperties().put("vistaRuta", a.getVistaRuta());
            b.getProperties().put("accesoId", a.getId());
            b.setOnAction(e -> {
                if (tienePermisoParaRuta(a.getVistaRuta())) cargarVista(a.getVistaRuta());
            });
            String payload = a.getVistaRuta() + "|" + a.getTitulo() + "|" + a.getIconoLiteral();
            b.setOnDragDetected(e -> {
                Dragboard db = b.startDragAndDrop(TransferMode.MOVE);
                ClipboardContent cc = new ClipboardContent();
                cc.put(FORMATO_ACCESO_MOVER, payload);
                db.setContent(cc);
                e.consume();
            });
            b.setOnDragDone(e -> {
                if (!e.isDropCompleted()) quitarAcceso(a.getVistaRuta());
                e.consume();
            });
            MenuItem miQuitar = new MenuItem("Quitar de accesos directos");
            miQuitar.setOnAction(e -> quitarAcceso(a.getVistaRuta()));
            ContextMenu menuQuitar = new ContextMenu(miQuitar);
            b.setOnContextMenuRequested(e -> {
                menuQuitar.show(b, e.getScreenX(), e.getScreenY());
                e.consume();
            });
            quickAccessBar.getChildren().add(b);
            agregados++;
        }
        if (agregados == 0) {
            Label hint = new Label("＋ Arrastra accesos aquí");
            hint.getStyleClass().add("drop-placeholder");
            hint.setMouseTransparent(true);
            quickAccessBar.getChildren().add(hint);
        }
    }


    private ContextMenu crearFlyoutGrupo(String... items) {
        ContextMenu menu = new ContextMenu();
        menu.setStyle("-fx-background-color: -fx-bg-card; -fx-border-color: -fx-border; -fx-border-width: 1; -fx-background-radius: 6; -fx-border-radius: 6;");
        for (String item : items) {
            MenuItem mi = new MenuItem(item);
            mi.setStyle("-fx-text-fill: -fx-text-primary; -fx-padding: 6 12 6 12; -fx-font-size: 12px;");
            menu.getItems().add(mi);
        }
        return menu;
    }

    private void verificarCertificadoAsync() {
        Task<com.vendex.service.CertificadoAlertaService.ResultadoAlerta> task = new Task<>() {
            @Override protected com.vendex.service.CertificadoAlertaService.ResultadoAlerta call() {
                try { return new com.vendex.service.CertificadoAlertaService().verificarEstadoCertificado(); } catch (Exception e) { return null; }
            }
        };
        task.setOnSucceeded(e -> {
            var res = task.getValue();
            if (res == null) return;
            if (res.debeMostrarBanner) mostrarBannerCertificado(res);
            if (res.debeMostrarModal) mostrarModalCertificado(res);
        });
        new Thread(task, "Hilo-Verifica-Certificado").start();
    }

    private void mostrarBannerCertificado(com.vendex.service.CertificadoAlertaService.ResultadoAlerta res) {
        if (bannerCertificado == null || lblBannerCertificado == null) return;
        String nivel = res.info.getNivel().name();
        String colorFondo = switch (nivel) {
            case "AVISO" -> "#fff3cd";
            case "ADVERTENCIA" -> "#ffe0b2";
            case "CRITICO" -> "#f8d7da";
            case "EXPIRADO" -> "#f5c6cb";
            default -> "#fff3cd";
        };
        String colorTexto = switch (nivel) {
            case "AVISO" -> "#856404";
            case "ADVERTENCIA" -> "#7a3e00";
            case "CRITICO", "EXPIRADO" -> "#721c24";
            default -> "#856404";
        };
        bannerCertificado.setStyle("-fx-background-color: " + colorFondo + "; -fx-border-color: #ffc107; -fx-border-width: 0 0 1 0; -fx-padding: 8 12;");
        lblBannerCertificado.setStyle("-fx-text-fill: " + colorTexto + "; -fx-font-weight: bold;");
        lblBannerCertificado.setText(res.mensajeBanner + "  (Titular: " + res.info.getTitular().split(",")[0] + " | Expira: " + res.info.getFechaExpiracion() + " | " + res.info.getDiasRestantes() + " días)");
        bannerCertificado.setVisible(true);
        bannerCertificado.setManaged(true);
    }

    @FXML
    private void cerrarBannerCertificado() {
        if (bannerCertificado != null) { bannerCertificado.setVisible(false); bannerCertificado.setManaged(false); }
    }

    @FXML
    private void cerrarBannerSri() {
        if (bannerSri != null) { bannerSri.setVisible(false); bannerSri.setManaged(false); }
    }

    private void actualizarBannerOffline() {
        if (bannerOffline == null || lblBannerOffline == null) return;
        if (ApiConfig.isModoRemoto() && OfflineHelper.debeUsarModoOffline()) {
            lblBannerOffline.setText("Modo OFFLINE — algunas operaciones se guardan en cola local.");
            bannerOffline.setVisible(true);
            bannerOffline.setManaged(true);
        } else {
            bannerOffline.setVisible(false);
            bannerOffline.setManaged(false);
        }
    }

    @FXML
    private void cerrarBannerOffline() {
        if (bannerOffline != null) { bannerOffline.setVisible(false); bannerOffline.setManaged(false); }
    }

    @FXML
    private void sincronizarOffline() {
        cerrarBannerOffline();
        Task<Void> task = new Task<>() {
            @Override protected Void call() {
                SyncService.INSTANCE.intentarSincronizacion();
                return null;
            }
        };
        task.setOnSucceeded(e -> actualizarBannerOffline());
        task.setOnFailed(e -> actualizarBannerOffline());
        new Thread(task, "SyncManual").start();
    }

    private void iniciarBannerOffline() {
        javafx.animation.Timeline tl = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.seconds(15), e -> actualizarBannerOffline())
        );
        tl.setCycleCount(javafx.animation.Animation.INDEFINITE);
        tl.play();
    }

    private void iniciarBannerSriPendientes() {
        javafx.animation.Timeline tl = new javafx.animation.Timeline(
            new javafx.animation.KeyFrame(javafx.util.Duration.seconds(5), e -> actualizarBannerSriPendientes()),
            new javafx.animation.KeyFrame(javafx.util.Duration.seconds(120), e -> actualizarBannerSriPendientes())
        );
        tl.setCycleCount(javafx.animation.Animation.INDEFINITE);
        tl.play();
        // también actualizar al inicio en hilo fondo
        actualizarBannerSriPendientes();
    }

    private void actualizarBannerSriPendientes() {
        Task<Integer> task = new Task<>() {
            @Override protected Integer call() {
                try { return AppContext.getInstance().comprobantePendienteSriDAO.contarPendientes(); } catch (Exception e) { return 0; }
            }
        };
        task.setOnSucceeded(e -> {
            int c = task.getValue() != null ? task.getValue() : 0;
            if (bannerSri == null || lblBannerSri == null) return;
            if (c > 0) {
                lblBannerSri.setText(c + " comprobante(s) esperando autorización del SRI — servicio con demoras, se reintenta cada 2min automáticamente");
                bannerSri.setVisible(true);
                bannerSri.setManaged(true);
            } else {
                bannerSri.setVisible(false);
                bannerSri.setManaged(false);
            }
        });
        new Thread(task, "Hilo-Banner-SRI").start();
    }

    @FXML
    private void irConfigurarContingenciaSRI() {
        String actual = com.vendex.util.SRIContingenciaConfig.getEmailDestino();
        javafx.scene.control.TextInputDialog dlg = new javafx.scene.control.TextInputDialog(actual != null ? actual : "");
        dlg.setTitle("SRI Contingencia — Email notificaciones");
        dlg.setHeaderText("Email parametrizado por cliente (RECHAZADA / AGOTADA 24h)");
        dlg.setContentText("Email destino:");
        var res = dlg.showAndWait();
        if (res.isPresent()) {
            String email = res.get().trim();
            if (!email.isEmpty() && !email.contains("@")) {
                new Alert(Alert.AlertType.WARNING, "Email inválido").showAndWait();
                return;
            }
            com.vendex.util.SRIContingenciaConfig.setEmailDestino(email);
            new Alert(Alert.AlertType.INFORMATION, email.isEmpty() ? "Email de contingencia eliminado." : "Email guardado: " + email + "\n~/.vendex/contingencia.properties").showAndWait();
        }
    }

    @FXML
    private void irConfigurarPostgres() {
        String actual = "";
        // no mostrar password actual por seguridad, solo indicar si existe
        boolean tiene = com.vendex.config.PostgresConfig.tienePassword();
        javafx.scene.control.TextInputDialog dlg = new javafx.scene.control.TextInputDialog("");
        dlg.setTitle("Flyway — Postgres migrador");
        dlg.setHeaderText(tiene ? "Postgres password ya configurado (cifrado)" : "Configurar postgres superuser para Flyway");
        dlg.setContentText("Password postgres (se guardará cifrado en ~/.vendex/postgres.properties solo en host):");
        var res = dlg.showAndWait();
        if (res.isPresent()) {
            String pwd = res.get().trim();
            if (pwd.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Password vacío, no se guardó.").showAndWait();
                return;
            }
            try {
                com.vendex.config.PostgresConfig.guardarPassword(pwd);
                new Alert(Alert.AlertType.INFORMATION, "Password postgres guardado cifrado.\nArchivo: " + com.vendex.config.PostgresConfig.getArchivo().getAbsolutePath() + "\nReinicie para migrar.").showAndWait();
            } catch (Exception e) {
                new Alert(Alert.AlertType.ERROR, "Error guardando: " + e.getMessage()).showAndWait();
            }
        }
    }

    private void mostrarModalCertificado(com.vendex.service.CertificadoAlertaService.ResultadoAlerta res) {
        javafx.application.Platform.runLater(() -> {
            Alert alert = new Alert(res.info.getNivel() == com.vendex.util.CertificadoDigitalInfo.Nivel.EXPIRADO ? Alert.AlertType.ERROR : Alert.AlertType.WARNING);
            alert.setTitle("Certificado de Firma - " + res.info.getNivel().name());
            alert.setHeaderText(res.mensajeModal != null ? res.mensajeModal.split("\n")[0] : "Certificado por expirar");
            TextArea ta = new TextArea(res.mensajeModal != null ? res.mensajeModal : res.mensajeBanner);
            ta.setWrapText(true); ta.setEditable(false); ta.setPrefHeight(220); ta.setPrefWidth(520);
            VBox box = new VBox(ta); VBox.setVgrow(ta, Priority.ALWAYS);
            alert.getDialogPane().setContent(box);
            alert.getDialogPane().setPrefSize(580, 340);
            alert.setResizable(true);
            alert.showAndWait();
        });
    }

    private boolean tienePermisoParaRuta(String ruta) {
        // El Centro de reportes se abre con cualquier permiso de Reportería.
        if ("/view/ReportesHomeView.fxml".equals(ruta)) return tieneAlgunPermisoReporte();
        // Utilidad y margen: solo dueño/administrador con REPORTE_FINANCIERO.
        if ("/view/UtilidadMargenView.fxml".equals(ruta)) {
            return com.vendex.util.PermisosReporte.puedeVerUtilidadYMargen();
        }
        // Auditoría de acciones: solo dueño/administrador con REPORTE_AUDITORIA.
        if ("/view/AuditoriaView.fxml".equals(ruta)) {
            return com.vendex.util.PermisosReporte.puedeVerAuditoria();
        }
        // mapeo ruta → permiso (si no está mapeado, permitir por compat)
        String perm = switch (ruta) {
            case "/view/FacturaView.fxml" -> "FACTURA_EMITIR";
            case "/view/NotaCreditoView.fxml" -> "NOTA_CREDITO_EMITIR";
            case "/view/NotaDebitoView.fxml" -> "NOTA_DEBITO_EMITIR";
            case "/view/GuiaRemisionView.fxml" -> "GUIA_REMISION_EMITIR";
            case "/view/RetencionView.fxml" -> "RETENCION_EMITIR";
            case "/view/CajaView.fxml" -> "CAJA_ABRIR";
            case "/view/InventarioView.fxml", "/view/GestionStockView.fxml", "/view/UbicacionPercheroView.fxml" -> "INVENTARIO_AJUSTAR";
            case "/view/UsuariosView.fxml", "/view/GestionRolesView.fxml", "/view/MarcaAguaView.fxml" -> "USUARIO_GESTIONAR";
            case "/view/ConfiguracionEmailView.fxml", "/view/FirmaView.fxml", "/view/NumeracionView.fxml", "/view/BackupView.fxml" -> "CONFIGURACION_EMAIL_EDITAR";
            case "/view/ConsumoIaView.fxml" -> "USUARIO_GESTIONAR";
            case "/view/AnalisisIaView.fxml" -> "REPORTE_VER";
            case "/view/DashboardView.fxml", "/view/Dashboard2View.fxml" -> "REPORTE_VER";
            case "/view/ComprobanteVentaReporteView.fxml",
                 "/view/HistorialVentaView.fxml",
                 "/view/HistorialProformaView.fxml",
                 "/view/VentasProductoView.fxml",
                 "/view/VentasClienteView.fxml",
                 "/view/VentasVendedorView.fxml" -> "REPORTE_VENTAS";
            case "/view/HistorialCompraView.fxml",
                 "/view/ComprasProveedorView.fxml",
                 "/view/EvolucionCostosView.fxml" -> "REPORTE_COMPRAS";
            case "/view/HistorialProductoView.fxml",
                 "/view/StockValorizadoView.fxml",
                 "/view/KardexView.fxml",
                 "/view/ReposicionSugeridaView.fxml",
                 "/view/ProductosSinRotacionView.fxml",
                 "/view/ClasificacionAbcView.fxml" -> "REPORTE_INVENTARIO";
            case "/view/CierreCajaView.fxml" -> "REPORTE_FINANCIERO";
            case "/view/AntiguedadSaldoView.fxml" -> "REPORTE_FINANCIERO";
            case "/view/EstadoCuentaView.fxml" -> "REPORTE_FINANCIERO";
            case "/view/PrestamosCuotasView.fxml" -> "REPORTE_FINANCIERO";
            case "/view/FlujoCajaView.fxml" -> "REPORTE_FINANCIERO";
            case "/view/ComprobanteEstadoView.fxml" -> "REPORTE_TRIBUTARIO";
            case "/view/ResumenIvaView.fxml" -> "REPORTE_TRIBUTARIO";
            case "/view/RetencionReporteView.fxml" -> "REPORTE_TRIBUTARIO";
            case "/view/AnexoContadorView.fxml" -> "REPORTE_TRIBUTARIO";
            default -> null;
        };
        if (perm == null) return true;
        return com.vendex.util.SesionActual.tienePermiso(perm);
    }

    @FXML private void irGestionRoles() { cargarVista("/view/GestionRolesView.fxml"); }

    private void cargarVista(String ruta) {
        if (!tienePermisoParaRuta(ruta)) {
            new Alert(Alert.AlertType.ERROR, "No tienes permiso para esta acción: " + ruta + "\nSolicita a un ADMINISTRADOR que te asigne el permiso.").showAndWait();
            return;
        }
        List<Stage> abiertas = ventanasPorVista.computeIfAbsent(ruta, ignorada -> new ArrayList<>());
        abiertas.removeIf(ventana -> !ventana.isShowing() && !ventanasMinimizadas.contains(ventana));
        if (abiertas.size() >= MAX_VENTANAS_POR_VISTA) {
            Stage existente = abiertas.get(abiertas.size() - 1);
            Alert aviso = new Alert(Alert.AlertType.INFORMATION,
                    "Ya hay " + MAX_VENTANAS_POR_VISTA + " ventanas abiertas de esta pantalla. "
                            + "Se activó una de las existentes.", ButtonType.OK);
            aviso.initOwner(ventanaPrincipal());
            aviso.setHeaderText("Límite de ventanas alcanzado");
            aviso.showAndWait();
            enfocarVentana(existente, controladoresVentana.get(existente));
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(ruta));
            VendexControllerFactory.aplicar(loader);
            Parent vista = loader.load();
            Object controller = loader.getController();
            conectarControladorVista(controller);
            aplicarMayusculas(vista);
            Stage ventana = new Stage();
            ventana.initStyle(StageStyle.UNDECORATED);
            Stage principal = ventanaPrincipal();
            if (principal != null) ventana.initOwner(principal);
            ventana.setResizable(true);
            ventana.setMinWidth(650);
            ventana.setMinHeight(450);
            int numero = siguienteNumeroVentana(abiertas);
            ventana.setTitle("Vendex - " + tituloVentana(ruta) + " (" + numero + ")");
            ventana.getIcons().add(new Image(getClass().getResourceAsStream("/img/inventario.png")));
            BorderPane raizVentana = new BorderPane(vista);
            raizVentana.setTop(crearBarraSuperiorVentana(ventana, ruta));
            Scene scene = new Scene(raizVentana, anchoInicial(vista), altoInicial(vista) + 36);
            ThemeManager.aplicarTemaGuardado(scene);
            ventana.setScene(scene);
            configurarRedimensionVentana(scene, ventana);

            controladoresVentana.put(ventana, controller);
            numeroVentana.put(ventana, numero);
            rutasVentana.put(ventana, ruta);
            abiertas.add(ventana);
            ventana.iconifiedProperty().addListener((obs, antes, minimizada) -> {
                if (minimizada) minimizarVentanaDentroDeVendex(ventana);
            });
            ventana.focusedProperty().addListener((obs, antes, enfocada) -> {
                if (enfocada) enfocarVentana(ventana, controller);
            });
            ventana.setOnCloseRequest(event -> {
                if (!cerrarVentanasPorSesion && !confirmarDescartar(controller, ventana)) event.consume();
            });
            ventana.setOnHidden(event -> {
                if (!ventanasMinimizadas.contains(ventana)) quitarVentana(ruta, ventana);
            });
            ventana.show();
            actualizarBarraVentanasMinimizadas();
            enfocarVentana(ventana, controller);
        } catch (Exception e) {
            abiertas.removeIf(ventana -> !ventana.isShowing() && !ventanasMinimizadas.contains(ventana));
            mostrarErrorCargaVista(ruta, e);
        }
    }

    /** La ventana principal conserva el dashboard y la navegación; los módulos se abren aparte. */
    private void cargarVistaPrincipal(String ruta) {
        if (!tienePermisoParaRuta(ruta)) {
            new Alert(Alert.AlertType.ERROR, "No tienes permiso para esta acción: " + ruta
                    + "\nSolicita a un ADMINISTRADOR que te asigne el permiso.").showAndWait();
            return;
        }
        try {
            if (controladorVistaActual instanceof AparienciaController apariencia)
                apariencia.descartarVistaPrevia();
            FXMLLoader loader = new FXMLLoader(getClass().getResource(ruta));
            VendexControllerFactory.aplicar(loader);
            Parent vista = loader.load();
            Object controller = loader.getController();
            conectarControladorVista(controller);
            aplicarMayusculas(vista);
            contenedor.getChildren().setAll(vista);
            controladorVistaActual = controller;
            if (asistenteController != null) {
                asistenteController.setDocumentoActivo(controller instanceof DocumentoVendexi documento ? documento : null);
            }
        } catch (Exception e) {
            mostrarErrorCargaVista(ruta, e);
        }
    }

    private void conectarControladorVista(Object controller) {
        if (controller instanceof DashboardController dashboard) dashboard.setMainController(this);
        else if (controller instanceof Dashboard2Controller dashboard2) dashboard2.setMainController(this);
        else if (controller instanceof ReportesHomeController reporteria) reporteria.setMainController(this);
    }

    private Stage ventanaPrincipal() {
        return contenedor != null && contenedor.getScene() != null
                && contenedor.getScene().getWindow() instanceof Stage stage ? stage : null;
    }

    private void instalarCierreVentanaPrincipal() {
        javafx.application.Platform.runLater(() -> {
            Stage principal = ventanaPrincipal();
            if (principal == null) return;
            principal.setOnCloseRequest(event -> {
                if (!confirmarDescartarDocumentosAbiertos()) event.consume();
            });
            principal.focusedProperty().addListener((obs, antes, enfocada) -> {
                if (enfocada && asistenteController != null) {
                    asistenteController.setDocumentoActivo(controladorVistaActual instanceof DocumentoVendexi documento
                            ? documento : null);
                }
            });
        });
    }

    private int siguienteNumeroVentana(List<Stage> abiertas) {
        for (int candidato = 1; candidato <= MAX_VENTANAS_POR_VISTA; candidato++) {
            final int numero = candidato;
            if (abiertas.stream().noneMatch(ventana -> numeroVentana.getOrDefault(ventana, 0) == numero)) return candidato;
        }
        return abiertas.size() + 1;
    }

    private void enfocarVentana(Stage ventana, Object controller) {
        if (ventana == null) return;
        if (ventanasMinimizadas.contains(ventana)) {
            restaurarVentana(ventana, false);
            return;
        }
        List<Stage> abiertas = ventanasPorVista.values().stream().filter(lista -> lista.contains(ventana))
                .findFirst().orElse(null);
        if (abiertas != null) {
            abiertas.remove(ventana);
            abiertas.add(ventana);
        }
        ventanaMasReciente = ventana;
        ventana.toFront();
        ventana.requestFocus();
        if (asistenteController != null) {
            asistenteController.setDocumentoActivo(controller instanceof DocumentoVendexi documento ? documento : null);
        }
    }

    private void quitarVentana(String ruta, Stage ventana) {
        ventanasMinimizadas.remove(ventana);
        List<Stage> abiertas = ventanasPorVista.get(ruta);
        if (abiertas != null) {
            abiertas.remove(ventana);
            if (abiertas.isEmpty()) ventanasPorVista.remove(ruta);
        }
        // Cerrar Apariencia sin pulsar Aplicar descarta la vista previa en todo el
        // sistema. Si ya se aplicó es un restablecimiento sin efecto (mismo tema).
        if (controladoresVentana.get(ventana) instanceof AparienciaController apariencia)
            apariencia.descartarVistaPrevia();
        controladoresVentana.remove(ventana);
        numeroVentana.remove(ventana);
        rutasVentana.remove(ventana);
        if (ventanaMasReciente == ventana) {
            ventanaMasReciente = null;
            if (asistenteController != null) asistenteController.setDocumentoActivo(null);
        }
        actualizarBarraVentanasMinimizadas();
    }

    /** Oculta el Stage minimizado y lo conserva accesible en la barra inferior de Vendex. */
    private void minimizarVentanaDentroDeVendex(Stage ventana) {
        if (ventana == null || ventanasMinimizadas.contains(ventana)) return;
        ventanasMinimizadas.add(ventana);
        javafx.application.Platform.runLater(() -> {
            if (!ventanasMinimizadas.contains(ventana)) return;
            ventana.setIconified(false);
            ventana.hide();
            if (ventanaMasReciente == ventana) {
                ventanaMasReciente = null;
                if (asistenteController != null) asistenteController.setDocumentoActivo(null);
            }
            actualizarBarraVentanasMinimizadas();
        });
    }

    private void restaurarVentana(Stage ventana, boolean maximizar) {
        if (ventana == null || !controladoresVentana.containsKey(ventana)) return;
        ventanasMinimizadas.remove(ventana);
        ventana.setIconified(false);
        if (!ventana.isShowing()) ventana.show();
        if (maximizar) ventana.setMaximized(true);
        actualizarBarraVentanasMinimizadas();
        enfocarVentana(ventana, controladoresVentana.get(ventana));
    }

    private HBox crearBarraSuperiorVentana(Stage ventana, String ruta) {
        Label titulo = new Label(tituloVentana(ruta) + " · Ventana " + numeroVentana.getOrDefault(ventana, 1));
        titulo.setStyle("-fx-font-weight: bold; -fx-padding: 0 8 0 6;");
        HBox espacio = new HBox();
        HBox.setHgrow(espacio, Priority.ALWAYS);

        Button minimizar = new Button("—");
        minimizar.setId("minimizar-ventana");
        minimizar.getStyleClass().add("window-control");
        minimizar.setTooltip(new Tooltip("Minimizar a la barra de ventanas de Vendex"));
        minimizar.setOnAction(event -> minimizarVentanaDentroDeVendex(ventana));

        Button maximizar = new Button();
        maximizar.setId("maximizar-ventana");
        maximizar.getStyleClass().add("window-control");
        maximizar.setTooltip(new Tooltip("Maximizar o restaurar esta pantalla"));
        Runnable actualizarIconoMaximizar = () -> maximizar.setText(ventana.isMaximized() ? "❐" : "□");
        actualizarIconoMaximizar.run();
        ventana.maximizedProperty().addListener((obs, anterior, actual) -> actualizarIconoMaximizar.run());
        maximizar.setOnAction(event -> ventana.setMaximized(!ventana.isMaximized()));

        Button cerrar = new Button("×");
        cerrar.setId("cerrar-ventana");
        cerrar.getStyleClass().addAll("window-control", "window-control-close");
        cerrar.setTooltip(new Tooltip("Cerrar esta pantalla"));
        cerrar.setOnAction(event -> ventana.close());

        HBox barra = new HBox(6, titulo, espacio, minimizar, maximizar, cerrar);
        barra.setId("barra-superior-ventana");
        barra.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        barra.setStyle("-fx-padding: 4 8 4 8; -fx-background-color: -fx-bg-card-alt; "
                + "-fx-border-color: -fx-border; -fx-border-width: 0 0 1 0;");

        final double[] arrastre = new double[4];
        barra.setOnMousePressed(event -> {
            if (event.getTarget() instanceof Button || ventana.isMaximized()) return;
            arrastre[0] = event.getScreenX(); arrastre[1] = event.getScreenY();
            arrastre[2] = ventana.getX(); arrastre[3] = ventana.getY();
        });
        barra.setOnMouseDragged(event -> {
            if (event.getTarget() instanceof Button || ventana.isMaximized()) return;
            ventana.setX(arrastre[2] + event.getScreenX() - arrastre[0]);
            ventana.setY(arrastre[3] + event.getScreenY() - arrastre[1]);
        });
        barra.setOnMouseClicked(event -> {
            if (!(event.getTarget() instanceof Button) && event.getClickCount() == 2)
                ventana.setMaximized(!ventana.isMaximized());
        });
        return barra;
    }

    /** Redimensionamiento por los bordes de la ventana sin decoración nativa. */
    private void configurarRedimensionVentana(Scene scene, Stage ventana) {
        final double borde = 7;
        final Cursor[] cursorActivo = {Cursor.DEFAULT};
        final double[] inicio = new double[6]; // x, y, ancho, alto, puntero x, puntero y
        final boolean[] redimensionando = {false};

        scene.addEventFilter(MouseEvent.MOUSE_MOVED, event -> {
            if (!redimensionando[0] && !ventana.isMaximized()) {
                cursorActivo[0] = cursorBorde(event.getSceneX(), event.getSceneY(), scene.getWidth(), scene.getHeight(), borde);
                scene.setCursor(cursorActivo[0]);
            }
        });
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (ventana.isMaximized() || cursorActivo[0] == Cursor.DEFAULT) return;
            redimensionando[0] = true;
            inicio[0] = ventana.getX(); inicio[1] = ventana.getY();
            inicio[2] = ventana.getWidth(); inicio[3] = ventana.getHeight();
            inicio[4] = event.getScreenX(); inicio[5] = event.getScreenY();
            event.consume();
        });
        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {
            if (!redimensionando[0]) return;
            double dx = event.getScreenX() - inicio[4], dy = event.getScreenY() - inicio[5];
            Cursor cursor = cursorActivo[0];
            boolean oeste = cursor == Cursor.W_RESIZE || cursor == Cursor.NW_RESIZE || cursor == Cursor.SW_RESIZE;
            boolean este = cursor == Cursor.E_RESIZE || cursor == Cursor.NE_RESIZE || cursor == Cursor.SE_RESIZE;
            boolean norte = cursor == Cursor.N_RESIZE || cursor == Cursor.NW_RESIZE || cursor == Cursor.NE_RESIZE;
            boolean sur = cursor == Cursor.S_RESIZE || cursor == Cursor.SW_RESIZE || cursor == Cursor.SE_RESIZE;
            double ancho = este ? inicio[2] + dx : oeste ? inicio[2] - dx : inicio[2];
            double alto = sur ? inicio[3] + dy : norte ? inicio[3] - dy : inicio[3];
            ancho = Math.max(ventana.getMinWidth(), ancho);
            alto = Math.max(ventana.getMinHeight(), alto);
            ventana.setWidth(ancho); ventana.setHeight(alto);
            if (oeste) ventana.setX(inicio[0] + inicio[2] - ancho);
            if (norte) ventana.setY(inicio[1] + inicio[3] - alto);
            event.consume();
        });
        scene.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            if (!redimensionando[0]) return;
            redimensionando[0] = false;
            event.consume();
        });
    }

    private static Cursor cursorBorde(double x, double y, double ancho, double alto, double borde) {
        boolean oeste = x <= borde, este = x >= ancho - borde;
        boolean norte = y <= borde, sur = y >= alto - borde;
        if (norte && oeste) return Cursor.NW_RESIZE;
        if (norte && este) return Cursor.NE_RESIZE;
        if (sur && oeste) return Cursor.SW_RESIZE;
        if (sur && este) return Cursor.SE_RESIZE;
        if (norte) return Cursor.N_RESIZE;
        if (sur) return Cursor.S_RESIZE;
        if (oeste) return Cursor.W_RESIZE;
        if (este) return Cursor.E_RESIZE;
        return Cursor.DEFAULT;
    }

    /** Un botón por tipo de pantalla; instancias repetidas se despliegan en su menú. */
    private void actualizarBarraVentanasMinimizadas() {
        if (barraVentanasMinimizadas == null) return;
        barraVentanasMinimizadas.getChildren().clear();
        Map<String, List<Stage>> agrupadas = new java.util.TreeMap<>((a, b) -> {
            int comparacion = tituloVentana(a).compareToIgnoreCase(tituloVentana(b));
            return comparacion != 0 ? comparacion : a.compareToIgnoreCase(b);
        });
        for (Stage ventana : ventanasMinimizadas) {
            String ruta = rutasVentana.get(ventana);
            if (ruta != null && controladoresVentana.containsKey(ventana))
                agrupadas.computeIfAbsent(ruta, ignorada -> new ArrayList<>()).add(ventana);
        }
        for (var entrada : agrupadas.entrySet()) {
            List<Stage> instancias = entrada.getValue();
            instancias.sort(java.util.Comparator.comparingInt(v -> numeroVentana.getOrDefault(v, 0)));
            MenuButton grupo = new MenuButton(tituloVentana(entrada.getKey())
                    + (instancias.size() > 1 ? " (" + instancias.size() + ")" : ""));
            grupo.setId("ventanas-minimizadas-" + entrada.getKey().replaceAll("[^A-Za-z0-9]+", "-"));
            grupo.setTooltip(new Tooltip(instancias.size() > 1
                    ? "Ventanas minimizadas de " + tituloVentana(entrada.getKey())
                    : "Restaurar o maximizar " + tituloVentana(entrada.getKey())));
            for (Stage ventana : instancias) {
                MenuItem restaurar = new MenuItem("Restaurar: " + ventana.getTitle());
                restaurar.setOnAction(event -> restaurarVentana(ventana, false));
                MenuItem maximizar = new MenuItem("Maximizar: " + ventana.getTitle());
                maximizar.setOnAction(event -> restaurarVentana(ventana, true));
                grupo.getItems().addAll(restaurar, maximizar);
                if (instancias.size() > 1 && ventana != instancias.get(instancias.size() - 1))
                    grupo.getItems().add(new javafx.scene.control.SeparatorMenuItem());
            }
            barraVentanasMinimizadas.getChildren().add(grupo);
        }
        boolean hayMinimizadas = !agrupadas.isEmpty();
        barraVentanasMinimizadas.setVisible(hayMinimizadas);
        barraVentanasMinimizadas.setManaged(hayMinimizadas);
    }

    private boolean tieneCambiosPendientes(Object controller) {
        if (controller instanceof FacturaController factura) return factura.tieneCambiosPendientes();
        if (controller instanceof NotaVentaController proforma) return proforma.tieneCambiosPendientes();
        return false;
    }

    private boolean confirmarDescartar(Object controller, Stage owner) {
        if (!tieneCambiosPendientes(controller)) return true;
        ButtonType descartar = new ButtonType("Cerrar y descartar", javafx.scene.control.ButtonBar.ButtonData.YES);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Este documento tiene cambios sin registrar. Si lo cierras, se perderán.", descartar, ButtonType.CANCEL);
        confirm.setTitle("Cambios pendientes");
        confirm.setHeaderText("¿Cerrar este documento?");
        if (owner != null) confirm.initOwner(owner);
        return confirm.showAndWait().orElse(ButtonType.CANCEL) == descartar;
    }

    private boolean confirmarDescartarDocumentosAbiertos() {
        long pendientes = controladoresVentana.values().stream().filter(this::tieneCambiosPendientes).count();
        if (controladorVistaActual != null && tieneCambiosPendientes(controladorVistaActual)) pendientes++;
        if (pendientes == 0) return true;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Hay " + pendientes + " factura(s) o proforma(s) con cambios sin registrar. "
                        + "Al cerrar sesión se perderán.",
                new ButtonType("Cerrar y descartar", javafx.scene.control.ButtonBar.ButtonData.YES), ButtonType.CANCEL);
        confirm.setTitle("Documentos pendientes");
        confirm.setHeaderText("¿Cerrar sesión y descartar cambios?");
        return confirm.showAndWait().orElse(ButtonType.CANCEL).getButtonData()
                == javafx.scene.control.ButtonBar.ButtonData.YES;
    }

    private void cerrarVentanasAbiertas() {
        cerrarVentanasPorSesion = true;
        try {
            for (List<Stage> abiertas : new ArrayList<>(ventanasPorVista.values())) {
                for (Stage ventana : new ArrayList<>(abiertas)) ventana.close();
            }
            ventanasPorVista.clear();
            controladoresVentana.clear();
            numeroVentana.clear();
            rutasVentana.clear();
            ventanasMinimizadas.clear();
            ventanaMasReciente = null;
            actualizarBarraVentanasMinimizadas();
            if (asistenteController != null) asistenteController.setDocumentoActivo(null);
        } finally {
            cerrarVentanasPorSesion = false;
        }
    }

    private static double anchoInicial(Parent vista) {
        double ancho = vista.prefWidth(-1);
        return Double.isFinite(ancho) && ancho >= 650 && ancho <= 1800 ? ancho : 1100;
    }

    private static double altoInicial(Parent vista) {
        double alto = vista.prefHeight(-1);
        return Double.isFinite(alto) && alto >= 450 && alto <= 1200 ? alto : 760;
    }

    private static String tituloVentana(String ruta) {
        String archivo = ruta.substring(ruta.lastIndexOf('/') + 1).replace("View.fxml", "");
        return switch (archivo) {
            case "Factura" -> "Factura de venta";
            case "NotaVenta" -> "Proforma";
            case "IngresoMercaderia" -> "Ingreso de factura";
            case "NotaCredito" -> "Nota de crédito";
            case "NotaDebito" -> "Nota de débito";
            case "GuiaRemision" -> "Guía de remisión";
            case "Retencion" -> "Retención";
            case "Cliente" -> "Clientes";
            case "Proveedor" -> "Proveedores";
            case "Dashboard2" -> "Dashboard 2";
            case "ReportesHome" -> "Centro de reportes";
            default -> archivo.replaceAll("([a-z])([A-Z])", "$1 $2");
        };
    }

    private void mostrarErrorCargaVista(String ruta, Exception e) {
        java.io.StringWriter sw = new java.io.StringWriter();
        e.printStackTrace(new java.io.PrintWriter(sw));
        String detalle = sw.toString();
        logDAO.guardar("MainController", "cargarVista", detalle, e);
        String rutaArchivo;
        try {
            java.nio.file.Path dir = obtenerDirectorioBase().resolve("vendex-errors");
            java.nio.file.Files.createDirectories(dir);
            String timestamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            rutaArchivo = dir.resolve("error-" + timestamp + ".txt").toString();
            java.nio.file.Files.writeString(java.nio.file.Paths.get(rutaArchivo), detalle);
        } catch (Exception ex) {
            rutaArchivo = null;
        }
        String finalRutaArchivo = rutaArchivo;
        javafx.application.Platform.runLater(() -> {
            String mensaje = "No se pudo abrir: " + ruta;
            if (finalRutaArchivo != null) mensaje += "\n\nDetalle guardado en:\n" + finalRutaArchivo;
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error al cargar vista");
            alert.setHeaderText(mensaje);
            alert.setContentText("Revisa el archivo de detalle para copiar el error completo.");
            alert.showAndWait();
        });
    }

     private java.nio.file.Path obtenerDirectorioBase() {
         try {
             java.security.CodeSource cs = MainController.class.getProtectionDomain().getCodeSource();
             if (cs != null && cs.getLocation() != null) {
                 java.nio.file.Path loc = java.nio.file.Paths.get(cs.getLocation().toURI());
                 if (java.nio.file.Files.isRegularFile(loc)) {
                     java.nio.file.Path padre = loc.getParent();
                     if (padre != null && "app".equals(padre.getFileName().toString())) {
                         return padre.getParent();
                     }
                     return padre;
                 }
             }
         } catch (Exception ignored) {
         }
         String base = System.getProperty("user.dir");
         if (base == null || base.isBlank()) {
             base = System.getProperty("user.home");
         }
         return java.nio.file.Paths.get(base);
     }

        private void aplicarMayusculas(Node nodo) {
           if (nodo instanceof Parent parent) {
               for (Node n : parent.lookupAll(".text-field")) {
                  if (n instanceof TextField tf) {
                      if (tf.getStyleClass().contains("no-uppercase")) continue;
                      UpperCaseTextFormatter.apply(tf);
                   }
               }
               com.vendex.util.DatabaseInputLimits.apply(parent);
           }
      }
}
