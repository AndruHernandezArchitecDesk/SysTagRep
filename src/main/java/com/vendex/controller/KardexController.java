package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.KardexReporteDAO;
import com.vendex.model.Kardex;
import com.vendex.model.KardexMovimiento;
import com.vendex.model.KardexProducto;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import javafx.concurrent.Task;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Kardex de un producto en una sucursal: compras, ventas, notas de crédito con
 * reingreso, transferencias y el ajuste que absorbe las existencias iniciales
 * o los movimientos sin bitácora, con el saldo acumulado después de cada uno.
 *
 * <p>Cuando el rango consultado llega hasta hoy, el saldo final debe coincidir
 * con el stock actual del producto en la sucursal.</p>
 */
public class KardexController extends ReporteBaseController<KardexMovimiento> {

    private final KardexReporteDAO dao;

    private ComboBox<KardexProducto> cmbProducto;

    /** null hasta que se carguen los productos; el código vacío es válido (sin código). */
    private volatile String codigoFiltro;
    private volatile Kardex ultimoKardex;

    private int versionProductos;
    private boolean ajustandoProductos;

    public KardexController() {
        this(AppContext.getInstance());
    }

    public KardexController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.kardexReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Kardex";
    }

    @Override
    protected String icono() {
        return "fas-boxes";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por tipo, documento o descripción";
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
    protected List<ColumnaReporte<KardexMovimiento>> columnas() {
        return List.of(
                ColumnaReporte.fechaHora("Fecha", 135, KardexMovimiento::getFecha),
                ColumnaReporte.texto("Tipo", 130, KardexMovimiento::getTipo),
                ColumnaReporte.texto("Documento", 150, KardexMovimiento::getDocumento),
                ColumnaReporte.texto("Descripción", 280, KardexMovimiento::getDescripcion),
                ColumnaReporte.entero("Entrada", 80, KardexMovimiento::getEntrada),
                ColumnaReporte.entero("Salida", 80, KardexMovimiento::getSalida),
                ColumnaReporte.entero("Saldo", 85, KardexMovimiento::getSaldo)
        );
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbProducto = new ComboBox<>();
        cmbProducto.setPrefWidth(400);
        cmbProducto.setPromptText("Seleccione un producto");
        cmbProducto.setOnAction(e -> {
            if (ajustandoProductos) return;
            KardexProducto seleccionado = cmbProducto.getValue();
            String nuevoCodigo = seleccionado != null ? seleccionado.getCodigo() : null;
            if (Objects.equals(nuevoCodigo, codigoFiltro) && ultimoKardex != null) return;
            codigoFiltro = nuevoCodigo;
            ultimoKardex = null;
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Producto:"), cmbProducto));

        cargarProductos();
    }

    private void cargarProductos() {
        final int version = ++versionProductos;
        Task<List<KardexProducto>> tarea = new Task<>() {
            @Override
            protected List<KardexProducto> call() {
                return dao.productos();
            }
        };
        tarea.setOnSucceeded(e -> {
            if (version != versionProductos) return;
            List<KardexProducto> lista = tarea.getValue() != null
                    ? tarea.getValue() : List.of();
            ajustandoProductos = true;
            try {
                cmbProducto.getItems().setAll(lista);
                if (lista.isEmpty()) {
                    cmbProducto.setValue(null);
                    codigoFiltro = null;
                    ultimoKardex = null;
                } else {
                    KardexProducto primero = lista.get(0);
                    cmbProducto.setValue(primero);
                    codigoFiltro = primero.getCodigo();
                    ultimoKardex = null;
                }
            } finally {
                ajustandoProductos = false;
            }
            recargar();
        });
        tarea.setOnFailed(e -> {
            if (version != versionProductos) return;
            ajustandoProductos = true;
            try {
                cmbProducto.getItems().clear();
                cmbProducto.setValue(null);
                codigoFiltro = null;
                ultimoKardex = null;
            } finally {
                ajustandoProductos = false;
            }
            recargar();
        });
        Thread hilo = new Thread(tarea, "reporte-kardex-productos");
        hilo.setDaemon(true);
        hilo.start();
    }

    @Override
    protected PaginaReporte<KardexMovimiento> consultar(ReporteFiltro filtro) {
        String codigo = codigoFiltro;
        if (codigo == null) {
            ultimoKardex = null;
            return PaginaReporte.vacia(Math.max(1, filtro.pagina()),
                    Math.max(1, filtro.tamano()));
        }

        Kardex kardex = dao.cargar(codigo, filtro.sucursalId(), filtro.desde(), filtro.hasta());
        ultimoKardex = kardex;

        List<KardexMovimiento> todos = kardex.getMovimientos() != null
                ? kardex.getMovimientos() : List.of();
        String texto = filtro.texto() != null
                ? filtro.texto().trim().toLowerCase(Locale.ROOT) : "";
        List<KardexMovimiento> filtrados = new ArrayList<>();
        for (KardexMovimiento mov : todos) {
            if (texto.isEmpty() || coincide(mov, texto)) filtrados.add(mov);
        }

        int total = filtrados.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<KardexMovimiento> paginaItems = desde < hasta
                ? new ArrayList<>(filtrados.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    private static boolean coincide(KardexMovimiento mov, String texto) {
        return contiene(mov.getTipo(), texto)
                || contiene(mov.getDocumento(), texto)
                || contiene(mov.getDescripcion(), texto);
    }

    private static boolean contiene(String valor, String texto) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(texto);
    }

    @Override
    protected String resumenTotales(List<KardexMovimiento> items) {
        return resumen(ultimoKardex);
    }

    @Override
    protected String resumenTotalesExportacion(List<KardexMovimiento> items) {
        return resumen(ultimoKardex);
    }

    private static String resumen(Kardex kardex) {
        if (kardex == null) {
            return "Seleccione un producto para consultar el Kardex.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Saldo inicial: ").append(kardex.getSaldoInicial())
                .append("  ·  Entradas: ").append(kardex.getTotalEntradas())
                .append("  ·  Salidas: ").append(kardex.getTotalSalidas())
                .append("  ·  Saldo final: ").append(kardex.getSaldoFinal())
                .append("  ·  Stock actual: ").append(kardex.getStockActual());
        int diferencia = kardex.getDiferenciaStock();
        if (diferencia == 0) {
            sb.append("  ·  Cuadra con el stock actual");
        } else {
            sb.append("  ·  Diferencia con stock actual: ").append(diferencia);
        }
        return sb.toString();
    }

    @Override
    protected String descripcionFiltroExportacion() {
        KardexProducto producto = cmbProducto != null ? cmbProducto.getValue() : null;
        return "Producto: " + (producto != null ? producto.toString() : "Sin seleccionar");
    }
}
