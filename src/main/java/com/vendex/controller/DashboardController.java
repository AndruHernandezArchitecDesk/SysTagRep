package com.vendex.controller;

import com.vendex.dao.DashboardDAO;
import com.vendex.dao.InventarioDAO;
import com.vendex.dao.LogDAO;
import com.vendex.model.Inventario;
import com.vendex.util.LogoManager;
import com.vendex.util.ScrambleText;
import com.vendex.util.ThemeManager;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.net.URL;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import com.vendex.dao.InventarioDAOPostgres;
import com.vendex.dao.LogDAOPostgres;
import com.vendex.dao.DashboardDAOPostgres;
import com.vendex.dao.EmpresaDAOPostgres;
import com.vendex.model.Empresa;

public class DashboardController implements Initializable {

    public DashboardController() {
        this(com.vendex.config.AppContext.getInstance());
    }

    public DashboardController(com.vendex.config.AppContext ctx) {
        this.dashboardDAO = ctx.dashboardDAO;
        this.inventarioDAO = ctx.inventarioDAO;
        this.logDAO = ctx.logDAO;
    }

    private static final int UMBRAL_STOCK_BAJO = 5;

    @FXML
    private Label lblVentasHoy;

    @FXML
    private Label lblTitulo;

    @FXML
    private ImageView imgLogo;

    @FXML
    private Label lblFacturasEmitidas;

    @FXML
    private Label lblProductosVendidos;

    @FXML
    private Label lblClientesAtendidos;

    @FXML
    private BarChart<String, Number> chartVentas;

    @FXML
    private AreaChart<String, Number> chartVentasArea;

    @FXML
    private CategoryAxis xAxisArea;

    @FXML
    private NumberAxis yAxisArea;

    @FXML
    private LineChart<String, Number> chartClientes;

    @FXML
    private CategoryAxis xAxisClientes;

    @FXML
    private NumberAxis yAxisClientes;

    @FXML
    private PieChart donutFormaPago;

    @FXML
    private StackPane donutPane;

    @FXML
    private Label lblStatTotal;

    @FXML
    private Label lblStatPromedio;

    @FXML
    private Label lblStatMaximo;

    @FXML
    private Label lblStatCrecimiento;

    @FXML
    private VBox listaStockBajo;

    private MainController mainController;

    private final DashboardDAO dashboardDAO;
    private final InventarioDAO inventarioDAO;
    private final LogDAO logDAO;

    public void setMainController(MainController mainController) {
        this.mainController = mainController;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        if (imgLogo != null) {
            imgLogo.imageProperty().bind(LogoManager.logoProperty());
        }
        new ScrambleText(lblTitulo, nombreEmpresa()).repeat(true).play();
        cargarKpis();
        cargarGraficoVentas();
        cargarEstadisticasVentas();
        cargarClientesAcumulados();
        cargarDonut();
        cargarStockBajo();
        if (lblTitulo.getScene() != null) {
            ThemeManager.aplicarTemaGuardado(lblTitulo.getScene());
        }
    }

    private String nombreEmpresa() {
        try {
            List<Empresa> empresas = new EmpresaDAOPostgres().listar();
            if (!empresas.isEmpty()) {
                String razon = empresas.get(0).getRazonSocial();
                if (razon != null && !razon.isBlank()) return razon;
            }
        } catch (Exception ignored) {}
        return "VENDEX Repuestos Automotrices";
    }

    private void cargarKpis() {
        try {
            LocalDate hoy = LocalDate.now();
            double ventas = dashboardDAO.ventasDelDia(hoy);
            int facturas = dashboardDAO.facturasEmitidasDelDia(hoy);
            int productos = dashboardDAO.productosVendidosDelDia(hoy);
            int clientes = dashboardDAO.clientesAtendidosDelDia(hoy);

            lblVentasHoy.setText(String.format(java.util.Locale.US, "$%,.2f", ventas));
            lblFacturasEmitidas.setText(String.valueOf(facturas));
            lblProductosVendidos.setText(String.valueOf(productos));
            lblClientesAtendidos.setText(String.valueOf(clientes));
        } catch (Exception e) {
            logDAO.guardar("DashboardController", "cargarKpis", e.getMessage(), e);
        }
    }

    private void cargarGraficoVentas() {
        try {
            Map<String, Double> ventasNV = dashboardDAO.ventasPorDia(30);
            Map<String, Double> ventasFact = dashboardDAO.facturasPorDia(30);

            java.util.TreeSet<String> todosDias = new java.util.TreeSet<>();
            todosDias.addAll(ventasNV.keySet());
            todosDias.addAll(ventasFact.keySet());

            XYChart.Series<String, Number> serieNV = new XYChart.Series<>();
            serieNV.setName("Proforma");
            XYChart.Series<String, Number> serieFact = new XYChart.Series<>();
            serieFact.setName("Factura Electrónica");

            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM");
            LinkedHashMap<String, String> labelPorDia = new LinkedHashMap<>();

            for (String dia : todosDias) {
                String label = LocalDate.parse(dia).format(fmt);
                labelPorDia.put(dia, label);
                serieNV.getData().add(new XYChart.Data<>(label, ventasNV.getOrDefault(dia, 0.0)));
                serieFact.getData().add(new XYChart.Data<>(label, ventasFact.getOrDefault(dia, 0.0)));
            }

            chartVentas.getData().clear();
            chartVentas.getData().addAll(serieNV, serieFact);

            Platform.runLater(() -> {
                if (serieNV.getNode() != null) {
                    serieNV.getNode().setStyle("-fx-bar-fill: #22c55e;");
                }
                if (serieFact.getNode() != null) {
                    serieFact.getNode().setStyle("-fx-bar-fill: #16a34a;");
                }
            });
        } catch (Exception e) {
            logDAO.guardar("DashboardController", "cargarGraficoVentas", e.getMessage(), e);
        }
    }

    /**
     * Carga las estadísticas de ventas mensuales y el gráfico de área verde.
     */
    private void cargarEstadisticasVentas() {
        try {
            // Obtener estadísticas (últimos 12 meses)
            Map<String, Double> stats = dashboardDAO.estadisticasVentasMensuales(12);
            
            double total = stats.getOrDefault("total", 0.0);
            double promedio = stats.getOrDefault("promedio", 0.0);
            double maximo = stats.getOrDefault("maximo", 0.0);
            double crecimiento = stats.getOrDefault("crecimientoPorcentaje", 0.0);

            // Actualizar etiquetas de estadísticas
            lblStatTotal.setText(String.format(java.util.Locale.US, "$%,.2f", total));
            lblStatPromedio.setText(String.format(java.util.Locale.US, "$%,.2f", promedio));
            lblStatMaximo.setText(String.format(java.util.Locale.US, "$%,.2f", maximo));
            
            // Color del crecimiento: verde si positivo, rojo si negativo
            String colorCrecimiento = crecimiento >= 0 ? "#4ade80" : "#f87171";
            String signo = crecimiento >= 0 ? "+" : "";
            lblStatCrecimiento.setText(String.format(java.util.Locale.US, "%s%.1f%%", signo, crecimiento));
            lblStatCrecimiento.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + colorCrecimiento + ";");

            // Cargar datos para el gráfico de área
            Map<String, Double> ventasPorMes = dashboardDAO.ventasPorMes(12);
            
            XYChart.Series<String, Number> serieArea = new XYChart.Series<>();
            serieArea.setName("Ventas Mensuales");

            DateTimeFormatter fmtMes = DateTimeFormatter.ofPattern("MMM yyyy");
            
            // Ordenar los meses cronológicamente
            java.util.TreeSet<String> mesesOrdenados = new java.util.TreeSet<>(ventasPorMes.keySet());
            
            for (String mesKey : mesesOrdenados) {
                double valor = ventasPorMes.getOrDefault(mesKey, 0.0);
                // Convertir "YYYY-MM" a "MMM YYYY" para mostrar
                String label = YearMonth.parse(mesKey).format(fmtMes);
                serieArea.getData().add(new XYChart.Data<>(label, valor));
            }

            chartVentasArea.getData().clear();
            chartVentasArea.getData().add(serieArea);

            // Estilizar el gráfico de área con color verde y curva suavizada
            Platform.runLater(() -> {
                // Desactivar símbolos en los puntos
                chartVentasArea.setCreateSymbols(false);
                
                // Estilo para la línea de la serie
                if (serieArea.getNode() != null) {
                    serieArea.getNode().setStyle("-fx-stroke: #22c55e; -fx-stroke-width: 2.5px;");
                }
                
                // Aplicar estilo CSS al área (fill) y línea usando lookup
                Node areaFill = chartVentasArea.lookup(".chart-series-area-fill");
                if (areaFill != null) {
                    areaFill.setStyle("-fx-fill: linear-gradient(to bottom, rgba(34,197,94,0.4), rgba(34,197,94,0.05));");
                }
                
                Node areaLine = chartVentasArea.lookup(".chart-series-area-line");
                if (areaLine != null) {
                    areaLine.setStyle("-fx-stroke: #22c55e; -fx-stroke-width: 2.5px;");
                }
            });

        } catch (Exception e) {
            logDAO.guardar("DashboardController", "cargarEstadisticasVentas", e.getMessage(), e);
        }
    }

    private String[] coloresNV() {
        return switch (ThemeManager.getCurrentTheme()) {
            case CYBERPUNK -> new String[]{"#8be9fd", "#74d4f7", "#5cbde0", "#42a5c9", "#298fb2"};
            case PINK_BLOSSOM -> new String[]{"#EC4899", "#DB2777", "#BE185D", "#9D174D", "#831843"};
            case NATURE_BREEZE -> new String[]{"#43A047", "#388E3C", "#2E7D32", "#1B5E20", "#33691E"};
            default -> new String[]{"#3498db", "#2980b9", "#1f6dad", "#174f83", "#0f3859"};
        };
    }

    private String[] coloresFact() {
        return switch (ThemeManager.getCurrentTheme()) {
            case CYBERPUNK -> new String[]{"#ffb86c", "#f0a050", "#e08840", "#d07030", "#b85820"};
            case PINK_BLOSSOM -> new String[]{"#F472B6", "#EC4899", "#DB2777", "#BE185D", "#9D174D"};
            case NATURE_BREEZE -> new String[]{"#81C784", "#66BB6A", "#4CAF50", "#43A047", "#2E7D32"};
            default -> new String[]{"#e67e22", "#d35400", "#ba4a00", "#a04000", "#873600"};
        };
    }

    private void cargarStockBajo() {
        try {
            List<Inventario> bajos = inventarioDAO.listarStockBajo(UMBRAL_STOCK_BAJO);
            listaStockBajo.getChildren().clear();
            if (bajos.isEmpty()) {
                Label vacio = new Label("No hay productos con stock bajo.");
                vacio.setStyle("-fx-font-size: 13px");
                listaStockBajo.getChildren().add(vacio);
                return;
            }
            int maxMostrar = 15;
            int mostrar = Math.min(bajos.size(), maxMostrar);
            for (int i = 0; i < mostrar; i++) {
                Inventario inv = bajos.get(i);
                HBox row = new HBox();
                row.setAlignment(Pos.CENTER_LEFT);
                row.setSpacing(8);
                Label punto = new Label("•");
                punto.setStyle("-fx-font-size: 14px; -fx-font-weight: bold");
                Label nombre = new Label(inv.getDescripcion());
                nombre.setStyle("-fx-font-size: 14px");
                Region region = new Region();
                HBox.setHgrow(region, Priority.ALWAYS);
                Label cantidad = new Label(String.valueOf(inv.getCantidad()));
                cantidad.setStyle("-fx-font-size: 14px; -fx-font-weight: bold");
                row.getChildren().addAll(punto, nombre, region, cantidad);
                listaStockBajo.getChildren().add(row);
            }
            if (bajos.size() > maxMostrar) {
                Label mas = new Label("... y " + (bajos.size() - maxMostrar) + " más");
                mas.setStyle("-fx-font-size: 13px");
                listaStockBajo.getChildren().add(mas);
            }
        } catch (Exception e) {
            logDAO.guardar("DashboardController", "cargarStockBajo", e.getMessage(), e);
        }
    }

    @FXML
    private void irDashboard2() {
        if (mainController != null) {
            mainController.abrirDashboard2();
        }
    }

    /**
     * Carga el gráfico de analítica de clientes acumulados (línea discontinua azul).
     */
    private void cargarClientesAcumulados() {
        try {
            Map<String, Double> acumulado = dashboardDAO.clientesAcumuladosPorMes();

            XYChart.Series<String, Number> serie = new XYChart.Series<>();
            serie.setName("Clientes acumulados");

            DateTimeFormatter fmtMes = DateTimeFormatter.ofPattern("MMM yyyy");
            java.util.TreeSet<String> mesesOrdenados = new java.util.TreeSet<>(acumulado.keySet());
            int limite = Math.min(mesesOrdenados.size(), 12);
            int contado = 0;

            for (String mesKey : mesesOrdenados) {
                if (contado >= limite) break;
                String label = YearMonth.parse(mesKey).format(fmtMes);
                serie.getData().add(new XYChart.Data<>(label, acumulado.get(mesKey)));
                contado++;
            }

            chartClientes.getData().clear();
            chartClientes.getData().add(serie);

            Platform.runLater(() -> {
                chartClientes.setCreateSymbols(true);
                chartClientes.setLegendVisible(false);

                if (serie.getNode() != null) {
                    serie.getNode().setStyle(
                        "-fx-stroke: #3984F5; -fx-stroke-width: 2px; -fx-stroke-dash-array: 6 4;"
                    );
                }
                for (XYChart.Data<String, Number> data : serie.getData()) {
                    if (data.getNode() != null) {
                        data.getNode().setStyle("-fx-background-color: #3984F5; -fx-background-radius: 50%; -fx-pref-width: 10px; -fx-pref-height: 10px;");
                        Tooltip tt = new Tooltip();
                        tt.setText(data.getXValue() + " — " + data.getYValue().intValue() + " clientes acumulados");
                        Tooltip.install(data.getNode(), tt);
                    }
                }
            });
        } catch (Exception e) {
            logDAO.guardar("DashboardController", "cargarClientesAcumulados", e.getMessage(), e);
        }
    }

    /**
     * Carga el gráfico de dona: distribución de ventas por forma de pago.
     * Forma: Circular, Agujero central 55-60%, 3 Segmentos, Separación Pequeña,
     * Sin bordes gruesos, Animación Aparición progresiva, Tooltip con Estado, Cantidad y Porcentaje.
     */
    private void cargarDonut() {
        try {
            ObservableList<PieChart.Data> data = getDonutDataVentasFormaPago();
            donutFormaPago.setData(data);
            donutFormaPago.setClockwise(true);
            donutFormaPago.setLegendVisible(false);
            donutFormaPago.setLabelsVisible(false);

            double total = data.stream().mapToDouble(PieChart.Data::getPieValue).sum();

            Platform.runLater(() -> {
                for (PieChart.Data slice : data) {
                    if (slice.getNode() != null) {
                        double value = slice.getPieValue();
                        double pct = total > 0 ? (value / total) * 100 : 0;
                        Tooltip tooltip = new Tooltip(
                            slice.getName() + " — $" + String.format(java.util.Locale.US, "%,.2f", value) +
                            " (" + String.format("%.1f", pct) + "%)"
                        );
                        Tooltip.install(slice.getNode(), tooltip);
                    }
                }

                // Agujero central 55-60%: círculo del mismo color de fondo sobre el centro del pastel.
                if (!donutPane.getChildren().stream().anyMatch(c -> c instanceof Circle)) {
                    Circle hole = new Circle();
                    hole.setFill(Color.web("#1a1a2e"));
                    hole.radiusProperty().bind(
                        Bindings.min(donutPane.widthProperty(), donutPane.heightProperty()).multiply(0.23)
                    );
                    hole.setMouseTransparent(true);
                    donutPane.getChildren().add(hole);

                    // Etiqueta central con el total de ventas
                    Label totalLabel = new Label("$" + String.format(java.util.Locale.US, "%,.2f", total));
                    totalLabel.getStyleClass().add("donut-total-label");
                    totalLabel.setStyle("-fx-text-fill: #ffffff; -fx-font-weight: bold; -fx-font-size: 14px;");
                    totalLabel.setAlignment(Pos.CENTER);
                    totalLabel.setMouseTransparent(true);
                    StackPane.setAlignment(totalLabel, Pos.CENTER);
                    donutPane.getChildren().add(totalLabel);
                }
            });
        } catch (Exception e) {
            logDAO.guardar("DashboardController", "cargarDonut", e.getMessage(), e);
        }
    }

    /**
     * Datos para la dona de ventas por forma de pago (máx 3 segmentos).
     * Si hay menos de 3 en BD, completa con valores por defecto.
     */
    private ObservableList<PieChart.Data> getDonutDataVentasFormaPago() {
        ObservableList<PieChart.Data> data = FXCollections.observableArrayList();
        try {
            Map<String, Double> ventasForma = dashboardDAO.ventasPorFormaPago();
            int i = 0;
            for (Map.Entry<String, Double> entry : ventasForma.entrySet()) {
                if (i >= 3) break;
                String label = entry.getKey();
                if (label.length() > 15) label = label.substring(0, 12) + "...";
                data.add(new PieChart.Data(label, entry.getValue()));
                i++;
            }
            // Completar a 3 si faltan
            while (data.size() < 3) {
                data.add(new PieChart.Data("Sin datos", 0.0));
            }
        } catch (Exception e) {
            // Fallback: datos de ejemplo
            data.addAll(
                new PieChart.Data("Efectivo", 371.20),
                new PieChart.Data("Tarjeta", 591.60),
                new PieChart.Data("Transferencia", 835.20)
            );
        }
        return data;
    }
}
