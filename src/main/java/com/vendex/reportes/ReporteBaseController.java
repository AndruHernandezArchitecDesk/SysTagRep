package com.vendex.reportes;

import com.vendex.config.AppContext;
import com.vendex.model.Empresa;
import com.vendex.model.Sucursal;
import com.vendex.model.Usuario;
import com.vendex.util.SesionActual;
import com.vendex.util.SortTable;
import javafx.animation.PauseTransition;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.concurrent.Task;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

/**
 * Base de todos los reportes de Reportería.
 *
 * <p>Construye la interfaz común: título, presets de fecha, rango libre,
 * sucursal, búsqueda, tabla con columnas, fila de totales, paginación y
 * carga en segundo plano. Un reporte nuevo solo extiende esta clase y
 * define:</p>
 *
 * <ul>
 *   <li>{@link #titulo()}, {@link #icono()} y {@link #placeholderBusqueda()}</li>
 *   <li>{@link #columnas()}: qué columnas mostrar y cómo extraer cada valor</li>
 *   <li>{@link #consultar(ReporteFiltro)}: la consulta paginada</li>
 * </ul>
 *
 * <p>El FXML del reporte solo necesita dos contenedores:
 * {@code zonaCabecera} y {@code zonaCuerpo}.</p>
 */
public abstract class ReporteBaseController<T> implements Initializable {

    protected final AppContext ctx;

    @FXML protected VBox zonaCabecera;
    @FXML protected VBox zonaCuerpo;

    protected TableView<T> tblReporte;
    protected TextField txtBuscar;
    protected DatePicker dpDesde;
    protected DatePicker dpHasta;
    protected ComboBox<PresetFecha> cmbPreset;
    protected ComboBox<Sucursal> cmbSucursal;
    protected ComboBox<Integer> cmbPageSize;
    protected Button btnAnterior;
    protected Button btnSiguiente;
    protected Button btnActualizar;
    protected Button btnExportarExcel;
    protected Button btnExportarPdf;
    protected Label lblPaginaInfo;
    protected Label lblTotales;
    protected ProgressIndicator progreso;

    protected final ObservableList<T> datos = FXCollections.observableArrayList();

    protected int paginaActual = 1;
    protected int tamanoPagina = 25;
    protected int totalPaginas = 1;
    protected int totalRegistros = 0;

    private Task<PaginaReporte<T>> tareaActual;
    private final PauseTransition esperaBusqueda = new PauseTransition(Duration.millis(350));
    private boolean ajustandoFechas;
    private boolean ajustandoSucursal;
    private boolean exportando;

    protected ReporteBaseController(AppContext ctx) {
        this.ctx = ctx;
    }

    // ------------------------------------------------------------------
    // Contrato del reporte concreto
    // ------------------------------------------------------------------

    protected abstract String titulo();

    protected abstract String icono();

    protected abstract List<ColumnaReporte<T>> columnas();

    protected abstract PaginaReporte<T> consultar(ReporteFiltro filtro);

    protected String placeholderBusqueda() {
        return "Buscar...";
    }

    /** Texto de la fila de totales. Si devuelve vacío, la fila se oculta. */
    protected String resumenTotales(List<T> items) {
        return "";
    }

    /**
     * Texto de totales para la exportación. Por defecto reutiliza el de pantalla,
     * pero un reporte puede ajustarlo cuando el texto dice "página".
     */
    protected String resumenTotalesExportacion(List<T> items) {
        return resumenTotales(items);
    }

    /**
     * Indica si la consulta del reporte filtra por sucursal. Mientras sea false,
     * el selector muestra la sucursal de la sesión pero queda deshabilitado para
     * no dar una falsa sensación de filtrado.
     */
    protected boolean soportaFiltroSucursal() {
        return false;
    }

    /**
     * Indica si el reporte usa el rango de fechas común (desde/hasta). Los
     * reportes de corte, como la antigüedad de saldos, devuelven false y
     * agregan su propio selector de fecha de corte en {@link #configurarFiltros}.
     * En ese caso las fechas internas siguen sincronizadas con el corte para
     * que la exportación conserve el contexto.
     */
    protected boolean usaRangoFechas() {
        return true;
    }

    /**
     * Texto propio del reporte (por ejemplo el tipo y el tercero elegidos) que
     * se añade a la línea de filtros de la exportación. Debe devolver una
     * descripción corta y se invoca en el hilo de interfaz antes de exportar.
     */
    protected String descripcionFiltroExportacion() {
        return "";
    }

    /** Preset de fecha con el que abre el reporte. */
    protected PresetFecha presetPorDefecto() {
        return PresetFecha.ESTE_MES;
    }

    protected void alSeleccionar(T item) {
    }

    protected void alDobleClic(T item) {
    }

    /** Permite añadir botones propios a la cabecera (reimprimir, anular, etc.). */
    protected void configurarAcciones(HBox acciones) {
    }

    /** Permite añadir filtros propios a la barra común (por ejemplo, usuario). */
    protected void configurarFiltros(FlowPane filtros) {
    }

    /** Permite añadir nodos extra al cuerpo (por ejemplo, una tabla de detalle). */
    protected void configurarCuerpo(VBox cuerpo) {
    }

    // ------------------------------------------------------------------
    // Inicialización
    // ------------------------------------------------------------------

    @Override
    public final void initialize(URL url, ResourceBundle rb) {
        if (zonaCabecera == null || zonaCuerpo == null) {
            throw new IllegalStateException(
                    "El FXML del reporte debe declarar fx:id=\"zonaCabecera\" y fx:id=\"zonaCuerpo\"");
        }
        construirInterfaz();
        configurarColumnas();
        configurarEventos();
        cargarSucursales();
        cargarDatos();
    }

    private void construirInterfaz() {
        tblReporte = new TableView<>(datos);
        tblReporte.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tblReporte.setPlaceholder(new Label("No hay datos para los filtros seleccionados."));

        Label etiquetaTitulo = new Label(titulo(), new FontIcon(icono()));
        etiquetaTitulo.getStyleClass().add("titulo");
        if (etiquetaTitulo.getGraphic() instanceof FontIcon icono) {
            icono.getStyleClass().add("titulo-icono");
        }

        FlowPane filtros = construirFiltros();

        HBox acciones = new HBox(10);
        acciones.setAlignment(Pos.CENTER_RIGHT);
        configurarAcciones(acciones);

        btnExportarExcel = new Button("Excel", new FontIcon("fas-file-excel"));
        btnExportarExcel.setOnAction(e -> exportar(false));
        btnExportarPdf = new Button("PDF", new FontIcon("fas-file-pdf"));
        btnExportarPdf.setOnAction(e -> exportar(true));
        acciones.getChildren().addAll(btnExportarExcel, btnExportarPdf);

        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        HBox cabecera = new HBox(10, etiquetaTitulo, espacio, acciones);
        cabecera.setAlignment(Pos.CENTER_LEFT);

        zonaCabecera.getChildren().setAll(cabecera, filtros);

        progreso = new ProgressIndicator();
        progreso.setMaxSize(64, 64);
        progreso.setVisible(false);
        progreso.setManaged(false);

        StackPane contenedorTabla = new StackPane(tblReporte, progreso);
        VBox.setVgrow(contenedorTabla, Priority.ALWAYS);

        lblTotales = new Label();
        lblTotales.setStyle("-fx-font-weight: bold; -fx-padding: 4 2 4 2;");
        lblTotales.setVisible(false);
        lblTotales.setManaged(false);

        HBox paginacion = construirPaginacion();
        zonaCuerpo.getChildren().setAll(contenedorTabla, lblTotales, paginacion);
        configurarCuerpo(zonaCuerpo);
    }

    private FlowPane construirFiltros() {
        PresetFecha presetInicial = presetPorDefecto();
        cmbPreset = new ComboBox<>(FXCollections.observableArrayList(PresetFecha.values()));
        cmbPreset.setValue(presetInicial);
        cmbPreset.setPrefWidth(150);

        dpDesde = new DatePicker();
        dpHasta = new DatePicker();
        dpDesde.setPrefWidth(140);
        dpHasta.setPrefWidth(140);
        aplicarPreset(presetInicial);

        cmbSucursal = new ComboBox<>();
        cmbSucursal.setPrefWidth(180);
        cmbSucursal.setDisable(true);

        txtBuscar = new TextField();
        txtBuscar.setPromptText(placeholderBusqueda());
        txtBuscar.setPrefWidth(260);
        HBox.setHgrow(txtBuscar, Priority.ALWAYS);

        btnActualizar = new Button("Actualizar", new FontIcon("fas-sync-alt"));

        FlowPane barra = new FlowPane(10, 8);
        if (usaRangoFechas()) {
            barra.getChildren().addAll(
                    new Label("Período:"), cmbPreset,
                    new Label("Desde:"), dpDesde,
                    new Label("Hasta:"), dpHasta);
        }
        barra.getChildren().addAll(
                new Label("Sucursal:"), cmbSucursal,
                new FontIcon("fas-search"), txtBuscar,
                btnActualizar);
        barra.setAlignment(Pos.CENTER_LEFT);
        configurarFiltros(barra);
        return barra;
    }

    private HBox construirPaginacion() {
        cmbPageSize = new ComboBox<>(FXCollections.observableArrayList(25, 50, 100));
        cmbPageSize.setValue(tamanoPagina);
        cmbPageSize.setPrefWidth(80);

        btnAnterior = new Button("◀ Anterior");
        btnSiguiente = new Button("Siguiente ▶");

        lblPaginaInfo = new Label();
        lblPaginaInfo.setStyle("-fx-font-weight: bold;");

        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);

        HBox barra = new HBox(10,
                new Label("Registros por pág.:"), cmbPageSize,
                espacio, btnAnterior, lblPaginaInfo, btnSiguiente);
        barra.setAlignment(Pos.CENTER_LEFT);
        actualizarPaginaInfo();
        return barra;
    }

    private void configurarColumnas() {
        agregarColumnas();

        tblReporte.getSelectionModel().selectedItemProperty()
                .addListener((obs, antes, ahora) -> alSeleccionar(ahora));
        tblReporte.setRowFactory(tv -> {
            TableRow<T> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !fila.isEmpty()) alDobleClic(fila.getItem());
            });
            return fila;
        });
    }

    private void agregarColumnas() {
        for (ColumnaReporte<T> spec : columnas()) {
            if (spec == null) continue;
            TableColumn<T, Object> columna = new TableColumn<>(spec.titulo());
            columna.setPrefWidth(spec.ancho());
            columna.setCellValueFactory(cd -> new SimpleObjectProperty<>(spec.valor().apply(cd.getValue())));
            columna.setCellFactory(c -> new TableCell<>() {
                @Override
                protected void updateItem(Object valor, boolean vacio) {
                    super.updateItem(valor, vacio);
                    if (vacio || valor == null) {
                        setText(null);
                        setStyle("");
                        return;
                    }
                    setText(ColumnaReporte.formatear(valor, spec.tipo()));
                    setStyle(ColumnaReporte.alineacion(spec.tipo()));
                }
            });
            tblReporte.getColumns().add(columna);
        }
        SortTable.agregarBotones(tblReporte);
    }

    /** Rehace las columnas cuando el reporte cambia de modo de visualización. */
    protected final void reconstruirColumnas() {
        if (tblReporte == null) return;
        tblReporte.getSortOrder().clear();
        tblReporte.getColumns().clear();
        agregarColumnas();
    }

    private void configurarEventos() {
        cmbPreset.setOnAction(e -> {
            if (ajustandoFechas) return;
            aplicarPreset(cmbPreset.getValue());
            paginaActual = 1;
            cargarDatos();
        });

        dpDesde.setOnAction(e -> {
            if (ajustandoFechas) return;
            marcarPersonalizado();
            paginaActual = 1;
            cargarDatos();
        });
        dpHasta.setOnAction(e -> {
            if (ajustandoFechas) return;
            marcarPersonalizado();
            paginaActual = 1;
            cargarDatos();
        });

        esperaBusqueda.setOnFinished(e -> {
            paginaActual = 1;
            cargarDatos();
        });
        txtBuscar.textProperty().addListener((obs, antes, ahora) -> {
            esperaBusqueda.stop();
            esperaBusqueda.playFromStart();
        });

        cmbPageSize.setOnAction(e -> {
            Integer valor = cmbPageSize.getValue();
            if (valor == null || valor <= 0) return;
            tamanoPagina = valor;
            paginaActual = 1;
            cargarDatos();
        });

        btnAnterior.setOnAction(e -> {
            if (paginaActual > 1) {
                paginaActual--;
                cargarDatos();
            }
        });
        btnSiguiente.setOnAction(e -> {
            if (paginaActual < totalPaginas) {
                paginaActual++;
                cargarDatos();
            }
        });
        btnActualizar.setOnAction(e -> {
            paginaActual = 1;
            cargarDatos();
        });

        cmbSucursal.setOnAction(e -> {
            if (ajustandoSucursal) return;
            paginaActual = 1;
            cargarDatos();
        });
    }

    // ------------------------------------------------------------------
    // Datos
    // ------------------------------------------------------------------

    /** Vuelve a la primera página y recarga. Útil para acciones externas al reporte. */
    protected final void recargar() {
        paginaActual = 1;
        cargarDatos();
    }

    private void cargarDatos() {
        if (tareaActual != null) tareaActual.cancel();

        final int paginaSolicitada = paginaActual;
        final ReporteFiltro filtro = new ReporteFiltro(
                dpDesde.getValue(), dpHasta.getValue(), txtBuscar.getText(),
                sucursalId(), paginaSolicitada, tamanoPagina);

        Task<PaginaReporte<T>> tarea = new Task<>() {
            @Override
            protected PaginaReporte<T> call() {
                return consultar(filtro);
            }
        };
        tareaActual = tarea;
        mostrarCargando(true);

        tarea.setOnSucceeded(e -> {
            if (tarea != tareaActual) return;
            PaginaReporte<T> pagina = tarea.getValue();
            if (pagina == null) pagina = PaginaReporte.vacia(paginaSolicitada, tamanoPagina);

            totalRegistros = pagina.total();
            totalPaginas = Math.max(1,
                    (int) Math.ceil((double) totalRegistros / Math.max(1, tamanoPagina)));

            if (paginaActual > totalPaginas) {
                paginaActual = totalPaginas;
                cargarDatos();
                return;
            }

            datos.setAll(pagina.items());
            actualizarPaginaInfo();
            mostrarCargando(false);
            actualizarTotales();
        });

        tarea.setOnFailed(e -> {
            if (tarea != tareaActual) return;
            datos.clear();
            totalRegistros = 0;
            totalPaginas = 1;
            actualizarPaginaInfo();
            mostrarCargando(false);
            Throwable error = tarea.getException();
            mostrarMensaje("No se pudo cargar el reporte: "
                    + (error != null && error.getMessage() != null ? error.getMessage() : "error desconocido"));
        });

        Thread hilo = new Thread(tarea, "reporte-" + titulo().replace(' ', '-').toLowerCase());
        hilo.setDaemon(true);
        hilo.start();
    }

    // ------------------------------------------------------------------
    // Exportación
    // ------------------------------------------------------------------

    private void exportar(boolean pdf) {
        if (exportando) return;
        File destino = elegirDestino(pdf);
        if (destino == null) return;

        final LocalDate desde = dpDesde.getValue();
        final LocalDate hasta = dpHasta.getValue();
        final String texto = txtBuscar.getText();
        final String descripcionFiltro = descripcionFiltroExportacion();
        final Integer sucursal = sucursalId();
        final String sucursalNombre = cmbSucursal.getValue() != null
                ? cmbSucursal.getValue().toString() : "";
        final String usuario = usuarioActual();
        final String titulo = titulo();
        final List<ColumnaReporte<T>> columnas = columnas();
        final File archivo = destino;
        final boolean esPdf = pdf;

        exportando = true;
        mostrarCargando(true);
        btnExportarExcel.setDisable(true);
        btnExportarPdf.setDisable(true);

        Task<Void> tarea = new Task<>() {
            @Override
            protected Void call() throws Exception {
                List<T> todos = cargarTodos(desde, hasta, texto, sucursal);
                String filtroImpreso = unirFiltros(descripcionFiltro, texto);
                ContextoExportacion contexto = new ContextoExportacion(
                        titulo, desde, hasta, sucursalNombre, filtroImpreso, usuario,
                        LocalDateTime.now(), empresa());
                String resumen = resumenTotalesExportacion(todos);
                if (esPdf) {
                    ExportadorPdf.exportar(archivo, contexto, columnas, todos, resumen);
                } else {
                    ExportadorExcel.exportar(archivo, contexto, columnas, todos, resumen);
                }
                return null;
            }
        };

        tarea.setOnSucceeded(e -> {
            terminarExportacion();
            Alert alerta = new Alert(Alert.AlertType.INFORMATION);
            alerta.setTitle("Exportación completada");
            alerta.setHeaderText("Reporte exportado");
            alerta.setContentText("Archivo generado:\n" + archivo.getAbsolutePath());
            alerta.showAndWait();
        });

        tarea.setOnFailed(e -> {
            terminarExportacion();
            Throwable error = tarea.getException();
            Alert alerta = new Alert(Alert.AlertType.ERROR);
            alerta.setTitle("Error al exportar");
            alerta.setHeaderText("No se pudo generar el archivo");
            alerta.setContentText(error != null && error.getMessage() != null
                    ? error.getMessage() : "Error desconocido");
            alerta.showAndWait();
        });

        Thread hilo = new Thread(tarea, "reporte-exportacion");
        hilo.setDaemon(true);
        hilo.start();
    }

    private static String unirFiltros(String descripcion, String texto) {
        String a = descripcion != null ? descripcion.trim() : "";
        String b = texto != null ? texto.trim() : "";
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return a + " · " + b;
    }

    private void terminarExportacion() {
        exportando = false;
        mostrarCargando(false);
        actualizarTotales();
        if (btnExportarExcel != null) btnExportarExcel.setDisable(false);
        if (btnExportarPdf != null) btnExportarPdf.setDisable(false);
    }

    /** Recorre todas las páginas del filtro actual para exportar el resultado completo. */
    private List<T> cargarTodos(LocalDate desde, LocalDate hasta, String texto, Integer sucursalId) {
        final int lote = 500;
        List<T> todos = new ArrayList<>();
        int total = Integer.MAX_VALUE;
        for (int pagina = 1; pagina <= 2000 && todos.size() < total; pagina++) {
            PaginaReporte<T> p = consultar(new ReporteFiltro(desde, hasta, texto, sucursalId, pagina, lote));
            if (p == null || p.items().isEmpty()) break;
            todos.addAll(p.items());
            total = p.total();
        }
        return todos;
    }

    protected Empresa empresa() {
        try {
            List<Empresa> empresas = ctx.empresaDAO.listar();
            return empresas != null && !empresas.isEmpty() ? empresas.get(0) : null;
        } catch (Exception e) {
            return null;
        }
    }

    protected static String usuarioActual() {
        Usuario u = SesionActual.getUsuario();
        if (u == null) return "";
        String nombre = ((u.getNombre() != null ? u.getNombre() : "") + " "
                + (u.getApellido() != null ? u.getApellido() : "")).trim();
        if (!nombre.isEmpty()) return nombre;
        return u.getUsername() != null ? u.getUsername() : "";
    }

    protected File elegirDestino(boolean pdf) {
        FileChooser fc = new FileChooser();
        fc.setTitle(pdf ? "Exportar reporte a PDF" : "Exportar reporte a Excel");
        fc.setInitialFileName(nombreArchivo(pdf));
        if (pdf) {
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf"));
        } else {
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"));
        }
        File archivo = fc.showSaveDialog(tblReporte.getScene() != null
                ? tblReporte.getScene().getWindow() : null);
        if (archivo == null) return null;
        String extension = pdf ? ".pdf" : ".xlsx";
        if (!archivo.getName().toLowerCase().endsWith(extension)) {
            File padre = archivo.getParentFile();
            archivo = padre != null
                    ? new File(padre, archivo.getName() + extension)
                    : new File(archivo.getAbsolutePath() + extension);
        }
        return archivo;
    }

    private String nombreArchivo(boolean pdf) {
        String base = titulo().replaceAll("[^A-Za-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (base.isBlank()) base = "Reporte";
        LocalDate desde = dpDesde.getValue();
        LocalDate hasta = dpHasta.getValue();
        if (desde != null) base += "_" + desde;
        if (hasta != null && !hasta.equals(desde)) base += "_" + hasta;
        return base + (pdf ? ".pdf" : ".xlsx");
    }

    private void cargarSucursales() {
        Task<List<Sucursal>> tarea = new Task<>() {
            @Override
            protected List<Sucursal> call() {
                return ctx.sucursalDAO.listarActivas();
            }
        };

        tarea.setOnSucceeded(e -> aplicarSucursales(tarea.getValue()));
        tarea.setOnFailed(e -> aplicarSucursales(null));

        Thread hilo = new Thread(tarea, "reporte-sucursales");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void aplicarSucursales(List<Sucursal> sucursales) {
        if (!soportaFiltroSucursal()) {
            // El reporte aún no filtra por sucursal: se muestra solo la de la
            // sesión como contexto, sin ofrecer opciones que no aplican.
            sucursales = List.of(sucursalSesion());
        } else if (sucursales == null || sucursales.isEmpty()) {
            sucursales = List.of(sucursalSesion());
        }
        ajustandoSucursal = true;
        try {
            cmbSucursal.getItems().setAll(sucursales);
            int id = SesionActual.getSucursalId();
            Sucursal seleccionada = sucursales.stream()
                    .filter(s -> s.getId() == id)
                    .findFirst()
                    .orElse(sucursales.get(0));
            cmbSucursal.setValue(seleccionada);
            cmbSucursal.setDisable(!soportaFiltroSucursal() || sucursales.size() <= 1);
        } finally {
            ajustandoSucursal = false;
        }
    }

    private Sucursal sucursalSesion() {
        Sucursal sucursal = new Sucursal();
        int id = SesionActual.getSucursalId();
        sucursal.setId(id);
        sucursal.setCodigo(String.valueOf(id));
        sucursal.setNombre("Sucursal " + id);
        sucursal.setActivo(true);
        return sucursal;
    }

    protected Integer sucursalId() {
        Sucursal seleccionada = cmbSucursal != null ? cmbSucursal.getValue() : null;
        return seleccionada != null ? seleccionada.getId() : SesionActual.getSucursalId();
    }

    private void actualizarPaginaInfo() {
        lblPaginaInfo.setText("Página " + paginaActual + " de " + totalPaginas
                + " (" + totalRegistros + " registros)");
        btnAnterior.setDisable(paginaActual <= 1);
        btnSiguiente.setDisable(paginaActual >= totalPaginas);
    }

    private void actualizarTotales() {
        String resumen = resumenTotales(datos);
        boolean visible = resumen != null && !resumen.isBlank();
        lblTotales.setText(visible ? resumen : "");
        lblTotales.setVisible(visible);
        lblTotales.setManaged(visible);
    }

    protected void mostrarCargando(boolean cargando) {
        progreso.setVisible(cargando);
        progreso.setManaged(cargando);
        if (cargando) mostrarMensaje("Cargando…");
    }

    private void mostrarMensaje(String mensaje) {
        lblTotales.setText(mensaje);
        lblTotales.setVisible(true);
        lblTotales.setManaged(true);
    }

    // ------------------------------------------------------------------
    // Formato
    // ------------------------------------------------------------------

    private void aplicarPreset(PresetFecha preset) {
        if (preset == null || preset == PresetFecha.PERSONALIZADO) return;
        LocalDate[] rango = preset.rango(LocalDate.now());
        ajustandoFechas = true;
        try {
            dpDesde.setValue(rango[0]);
            dpHasta.setValue(rango[1]);
        } finally {
            ajustandoFechas = false;
        }
    }

    private void marcarPersonalizado() {
        if (cmbPreset.getValue() == PresetFecha.PERSONALIZADO) return;
        ajustandoFechas = true;
        try {
            cmbPreset.setValue(PresetFecha.PERSONALIZADO);
        } finally {
            ajustandoFechas = false;
        }
    }

    /** Nodo de utilidad para que los reportes armen acciones con el mismo estilo. */
    protected static Node icono(String literal, int tamano) {
        FontIcon icono = new FontIcon(literal);
        icono.setIconSize(tamano);
        return icono;
    }
}
