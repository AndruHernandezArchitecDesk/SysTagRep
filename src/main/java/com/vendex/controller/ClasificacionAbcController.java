package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.ClasificacionAbcReporteDAO;
import com.vendex.model.ClasificacionAbc;
import com.vendex.model.ClasificacionAbcItem;
import com.vendex.model.Usuario;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.util.SesionActual;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.layout.FlowPane;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Clasificación ABC: ordena los productos por venta (o utilidad del período,
 * esta última visible solo para el dueño/administrador) y los clasifica de
 * forma acumulada en A, B y C según umbrales configurables.
 */
public class ClasificacionAbcController extends ReporteBaseController<ClasificacionAbcItem> {

    private final ClasificacionAbcReporteDAO dao;

    private ComboBox<OpcionMetrica> cmbMetrica;
    private Spinner<Integer> spnUmbralA;
    private Spinner<Integer> spnUmbralB;

    private volatile String metricaFiltro = "VENTA";
    private volatile int umbralAFiltro = 80;
    private volatile int umbralBFiltro = 15;
    private volatile ClasificacionAbc ultimoReporte;
    private boolean ajustandoUmbrales;

    private record OpcionMetrica(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public ClasificacionAbcController() {
        this(AppContext.getInstance());
    }

    public ClasificacionAbcController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.clasificacionAbcReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Clasificación ABC";
    }

    @Override
    protected String icono() {
        return "fas-chart-pie";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por código, descripción o clase";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
    }

    @Override
    protected PresetFecha presetPorDefecto() {
        return PresetFecha.ESTE_ANO;
    }

    @Override
    protected List<ColumnaReporte<ClasificacionAbcItem>> columnas() {
        List<ColumnaReporte<ClasificacionAbcItem>> cols = new ArrayList<>();
        cols.add(ColumnaReporte.texto("Clase", 65, ClasificacionAbcItem::getClase));
        cols.add(ColumnaReporte.texto("Código", 90, ClasificacionAbcItem::getCodigo));
        cols.add(ColumnaReporte.texto("Descripción", 270, ClasificacionAbcItem::getDescripcion));
        cols.add(ColumnaReporte.entero("Unidades", 80, ClasificacionAbcItem::getUnidades));
        cols.add(ColumnaReporte.moneda("Venta", 105, ClasificacionAbcItem::getVenta));
        cols.add(ColumnaReporte.texto("Participación %", 105,
                i -> porcentaje(i.getParticipacion())));
        cols.add(ColumnaReporte.texto("% Acumulado", 100,
                i -> porcentaje(i.getAcumulado())));
        if (puedeVerUtilidad()) {
            cols.add(ColumnaReporte.moneda("Utilidad", 105, ClasificacionAbcItem::getUtilidad));
        }
        return cols;
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbMetrica = new ComboBox<>();
        cmbMetrica.setPrefWidth(120);
        cmbMetrica.getItems().add(new OpcionMetrica("VENTA", "Venta"));
        if (puedeVerUtilidad()) {
            cmbMetrica.getItems().add(new OpcionMetrica("UTILIDAD", "Utilidad"));
        }
        cmbMetrica.setValue(cmbMetrica.getItems().get(0));
        cmbMetrica.setOnAction(e -> {
            OpcionMetrica opcion = cmbMetrica.getValue();
            String nueva = opcion != null ? opcion.valor() : "VENTA";
            if (nueva.equals(metricaFiltro) && ultimoReporte != null) return;
            metricaFiltro = nueva;
            ultimoReporte = null;
            recargar();
        });

        spnUmbralA = new Spinner<>();
        spnUmbralA.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 98, umbralAFiltro));
        spnUmbralA.setPrefWidth(80);
        spnUmbralA.setEditable(true);
        spnUmbralA.valueProperty().addListener((obs, antes, ahora) -> {
            if (ajustandoUmbrales || ahora == null || ahora <= 0) return;
            if (ahora == umbralAFiltro && ultimoReporte != null) return;
            umbralAFiltro = Math.min(98, ahora);
            int maxB = Math.max(1, 99 - umbralAFiltro);
            if (umbralBFiltro > maxB) {
                umbralBFiltro = maxB;
                ajustarSpinner(spnUmbralB, umbralBFiltro);
            }
            ultimoReporte = null;
            recargar();
        });
        spnUmbralA.getEditor().setOnAction(e ->
                confirmarSpinner(spnUmbralA, umbralAFiltro, 1, 98));
        spnUmbralA.getEditor().focusedProperty().addListener((obs, antes, ahora) -> {
            if (!ahora) confirmarSpinner(spnUmbralA, umbralAFiltro, 1, 98);
        });

        spnUmbralB = new Spinner<>();
        spnUmbralB.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 99, umbralBFiltro));
        spnUmbralB.setPrefWidth(80);
        spnUmbralB.setEditable(true);
        spnUmbralB.valueProperty().addListener((obs, antes, ahora) -> {
            if (ajustandoUmbrales || ahora == null || ahora <= 0) return;
            int maxB = Math.max(1, 99 - umbralAFiltro);
            int valor = Math.min(ahora, maxB);
            if (valor != ahora) {
                ajustarSpinner(spnUmbralB, valor);
            }
            if (valor == umbralBFiltro && ultimoReporte != null) return;
            umbralBFiltro = valor;
            ultimoReporte = null;
            recargar();
        });
        spnUmbralB.getEditor().setOnAction(e ->
                confirmarSpinner(spnUmbralB, umbralBFiltro, 1, Math.max(1, 99 - umbralAFiltro)));
        spnUmbralB.getEditor().focusedProperty().addListener((obs, antes, ahora) -> {
            if (!ahora) confirmarSpinner(spnUmbralB, umbralBFiltro, 1,
                    Math.max(1, 99 - umbralAFiltro));
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Ordenar por:"), cmbMetrica,
                new Label("Clase A hasta (%):"), spnUmbralA,
                new Label("Clase B siguiente (%):"), spnUmbralB));
    }

    private void ajustarSpinner(Spinner<Integer> spinner, int valor) {
        boolean anterior = ajustandoUmbrales;
        ajustandoUmbrales = true;
        try {
            spinner.getValueFactory().setValue(valor);
            if (spinner.getEditor() != null) spinner.getEditor().setText(String.valueOf(valor));
        } finally {
            ajustandoUmbrales = anterior;
        }
    }

    private void confirmarSpinner(Spinner<Integer> spinner, int actual, int min, int max) {
        try {
            int valor = Integer.parseInt(spinner.getEditor().getText().trim());
            valor = Math.max(min, Math.min(Math.max(min, max), valor));
            if (Objects.equals(valor, spinner.getValue())) {
                spinner.getEditor().setText(String.valueOf(valor));
            } else {
                spinner.getValueFactory().setValue(valor);
            }
        } catch (Exception e) {
            spinner.getEditor().setText(String.valueOf(actual));
        }
    }

    @Override
    protected PaginaReporte<ClasificacionAbcItem> consultar(ReporteFiltro filtro) {
        ClasificacionAbc reporte = dao.cargar(filtro.sucursalId(), filtro.desde(), filtro.hasta(),
                metricaFiltro, umbralAFiltro, umbralBFiltro);
        ultimoReporte = reporte;

        List<ClasificacionAbcItem> todos = reporte.getItems() != null
                ? reporte.getItems() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<ClasificacionAbcItem> filtrados = new ArrayList<>();
        for (ClasificacionAbcItem item : todos) {
            if (texto.isEmpty() || coincide(item, texto)) filtrados.add(item);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<ClasificacionAbcItem> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(ClasificacionAbcItem item, String texto) {
        return contiene(item.getClase(), texto)
                || contiene(item.getCodigo(), texto)
                || contiene(item.getDescripcion(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<ClasificacionAbcItem> items) {
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<ClasificacionAbcItem> items) {
        return resumen(ultimoReporte);
    }

    private String resumen(ClasificacionAbc reporte) {
        if (reporte == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("Productos: ").append(reporte.getProductos())
                .append("  ·  Clase A: ").append(reporte.getClaseA())
                .append("  ·  Clase B: ").append(reporte.getClaseB())
                .append("  ·  Clase C: ").append(reporte.getClaseC())
                .append("  ·  Venta total: ").append(money(reporte.getTotalVenta()));
        if (puedeVerUtilidad()) {
            sb.append("  ·  Utilidad total: ").append(money(reporte.getTotalUtilidad()));
        }
        sb.append("  ·  Orden: ").append("UTILIDAD".equals(reporte.getMetrica())
                        ? "Utilidad" : "Venta")
                .append("  ·  Umbrales: A hasta ").append(reporte.getUmbralA())
                .append(" %, B siguiente ").append(reporte.getUmbralB()).append(" %");
        return sb.toString();
    }

    private static String porcentaje(BigDecimal valor) {
        BigDecimal numero = (valor != null ? valor : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        return numero.toPlainString() + " %";
    }

    private static String money(BigDecimal valor) {
        BigDecimal numero = (valor != null ? valor : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        return numero.signum() < 0
                ? "-$" + numero.abs().toPlainString()
                : "$" + numero.toPlainString();
    }

    private static boolean puedeVerUtilidad() {
        Usuario u = SesionActual.getUsuario();
        if (u == null || u.getRol() == null) return false;
        String rol = u.getRol().trim().toUpperCase(Locale.ROOT);
        return "ADMINISTRADOR".equals(rol) || "DUENO".equals(rol) || "DUEÑO".equals(rol);
    }

    @Override
    protected String descripcionFiltroExportacion() {
        String orden = "UTILIDAD".equals(metricaFiltro) ? "Utilidad" : "Venta";
        return "Ordenado por " + orden
                + " · Clase A hasta " + umbralAFiltro + " %"
                + " · Clase B siguiente " + umbralBFiltro + " %";
    }
}
