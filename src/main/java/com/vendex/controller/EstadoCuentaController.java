package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.EstadoCuentaReporteDAO;
import com.vendex.model.EstadoCuenta;
import com.vendex.model.EstadoCuentaMovimiento;
import com.vendex.model.TerceroEstadoCuenta;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import javafx.concurrent.Task;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Estado de cuenta de un cliente (por cobrar) o proveedor (por pagar):
 * facturas/compras a crédito como cargos, abonos/adelantos y notas de crédito
 * como créditos, con el saldo acumulado después de cada movimiento. El saldo
 * final coincide con la cartera pendiente cuando el período llega hasta hoy.
 */
public class EstadoCuentaController extends ReporteBaseController<EstadoCuentaMovimiento> {

    private final EstadoCuentaReporteDAO dao;

    private ComboBox<OpcionTipo> cmbTipo;
    private ComboBox<TerceroEstadoCuenta> cmbTercero;

    private volatile String tipoFiltro = "COBRAR";
    private volatile int terceroId = 0;
    private volatile EstadoCuenta ultimoEstado;

    private int versionTerceros;
    private boolean ajustandoTerceros;

    private record OpcionTipo(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public EstadoCuentaController() {
        this(AppContext.getInstance());
    }

    public EstadoCuentaController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.estadoCuentaReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Estado de cuenta";
    }

    @Override
    protected String icono() {
        return "fas-file-invoice";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por documento, tipo o descripción";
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
    protected List<ColumnaReporte<EstadoCuentaMovimiento>> columnas() {
        return List.of(
                ColumnaReporte.fecha("Fecha", 95, EstadoCuentaMovimiento::getFecha),
                ColumnaReporte.texto("Tipo", 135, EstadoCuentaMovimiento::getTipo),
                ColumnaReporte.texto("Documento", 150, EstadoCuentaMovimiento::getDocumento),
                ColumnaReporte.texto("Descripción", 280, EstadoCuentaMovimiento::getDescripcion),
                ColumnaReporte.moneda("Cargo", 105, EstadoCuentaMovimiento::getCargo),
                ColumnaReporte.moneda("Abono", 105, EstadoCuentaMovimiento::getAbono),
                ColumnaReporte.moneda("Saldo", 115, EstadoCuentaMovimiento::getSaldo)
        );
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbTipo = new ComboBox<>();
        cmbTipo.setPrefWidth(140);
        cmbTipo.getItems().setAll(
                new OpcionTipo("COBRAR", "Por cobrar"),
                new OpcionTipo("PAGAR", "Por pagar"));
        cmbTipo.setValue(cmbTipo.getItems().get(0));
        cmbTipo.setOnAction(e -> {
            OpcionTipo opcion = cmbTipo.getValue();
            String nuevoTipo = opcion != null ? opcion.valor() : "COBRAR";
            if (nuevoTipo.equals(tipoFiltro) && !cmbTercero.getItems().isEmpty()) return;
            tipoFiltro = nuevoTipo;
            terceroId = 0;
            ultimoEstado = null;
            ajustandoTerceros = true;
            try {
                cmbTercero.getItems().clear();
                cmbTercero.setValue(null);
            } finally {
                ajustandoTerceros = false;
            }
            actualizarPromptTercero();
            recargar();
            cargarTerceros();
        });

        cmbTercero = new ComboBox<>();
        cmbTercero.setPrefWidth(320);
        cmbTercero.setPromptText("Seleccione un cliente");
        cmbTercero.setOnAction(e -> {
            if (ajustandoTerceros) return;
            TerceroEstadoCuenta seleccionado = cmbTercero.getValue();
            int nuevoId = seleccionado != null ? seleccionado.getId() : 0;
            if (nuevoId == terceroId && ultimoEstado != null) return;
            terceroId = nuevoId;
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Tipo:"), cmbTipo,
                new Label("Cliente / Proveedor:"), cmbTercero));

        cargarTerceros();
    }

    private void actualizarPromptTercero() {
        cmbTercero.setPromptText("PAGAR".equals(tipoFiltro)
                ? "Seleccione un proveedor"
                : "Seleccione un cliente");
    }

    private void cargarTerceros() {
        final int version = ++versionTerceros;
        final String tipo = tipoFiltro;
        Task<List<TerceroEstadoCuenta>> tarea = new Task<>() {
            @Override
            protected List<TerceroEstadoCuenta> call() {
                return dao.terceros(tipo);
            }
        };
        tarea.setOnSucceeded(e -> {
            if (version != versionTerceros || !tipo.equals(tipoFiltro)) return;
            List<TerceroEstadoCuenta> lista = tarea.getValue() != null
                    ? tarea.getValue() : List.of();
            ajustandoTerceros = true;
            try {
                cmbTercero.getItems().setAll(lista);
                if (lista.isEmpty()) {
                    cmbTercero.setValue(null);
                    terceroId = 0;
                    ultimoEstado = null;
                } else {
                    TerceroEstadoCuenta primero = lista.get(0);
                    cmbTercero.setValue(primero);
                    terceroId = primero.getId();
                    ultimoEstado = null;
                }
            } finally {
                ajustandoTerceros = false;
            }
            recargar();
        });
        tarea.setOnFailed(e -> {
            if (version != versionTerceros) return;
            ajustandoTerceros = true;
            try {
                cmbTercero.getItems().clear();
                cmbTercero.setValue(null);
                terceroId = 0;
                ultimoEstado = null;
            } finally {
                ajustandoTerceros = false;
            }
            recargar();
        });
        Thread hilo = new Thread(tarea, "reporte-estado-cuenta-terceros");
        hilo.setDaemon(true);
        hilo.start();
    }

    @Override
    protected PaginaReporte<EstadoCuentaMovimiento> consultar(ReporteFiltro filtro) {
        int id = terceroId;
        if (id <= 0) {
            EstadoCuenta vacio = new EstadoCuenta();
            vacio.setTipo(tipoFiltro);
            vacio.setTerceroId(0);
            ultimoEstado = vacio;
            return PaginaReporte.vacia(Math.max(1, filtro.pagina()),
                    Math.max(1, filtro.tamano()));
        }

        EstadoCuenta estado = dao.cargar(tipoFiltro, id, filtro.desde(), filtro.hasta(),
                filtro.sucursalId(), filtro.texto());
        ultimoEstado = estado;

        List<EstadoCuentaMovimiento> todos = estado.getMovimientos() != null
                ? estado.getMovimientos() : List.of();
        int total = todos.size();
        int pagina = Math.max(1, filtro.pagina());
        int tamano = Math.max(1, filtro.tamano());
        int desde = Math.min(total, (pagina - 1) * tamano);
        int hasta = Math.min(total, desde + tamano);
        List<EstadoCuentaMovimiento> paginaItems = desde < hasta
                ? new ArrayList<>(todos.subList(desde, hasta))
                : new ArrayList<>();
        return new PaginaReporte<>(paginaItems, total, pagina, tamano);
    }

    @Override
    protected String resumenTotales(List<EstadoCuentaMovimiento> items) {
        return resumen(ultimoEstado);
    }

    @Override
    protected String resumenTotalesExportacion(List<EstadoCuentaMovimiento> items) {
        return resumen(ultimoEstado);
    }

    private static String resumen(EstadoCuenta estado) {
        if (estado == null) return "";
        if (estado.getTerceroId() <= 0) {
            return "Seleccione un cliente o proveedor para consultar su estado de cuenta.";
        }
        boolean pagar = "PAGAR".equalsIgnoreCase(estado.getTipo());
        int movimientos = estado.getMovimientos() != null ? estado.getMovimientos().size() : 0;
        return "Saldo inicial: " + money(estado.getSaldoInicial())
                + "  ·  Cargos: " + money(estado.getTotalCargos())
                + "  ·  Abonos / NC: " + money(estado.getTotalAbonos())
                + "  ·  " + (pagar ? "Saldo final por pagar: " : "Saldo final por cobrar: ")
                + money(estado.getSaldoFinal())
                + "  ·  " + movimientos + (movimientos == 1 ? " movimiento" : " movimientos");
    }

    private static String money(BigDecimal valor) {
        BigDecimal numero = (valor != null ? valor : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        return numero.signum() < 0
                ? "-$" + numero.abs().toPlainString()
                : "$" + numero.toPlainString();
    }

    @Override
    protected String descripcionFiltroExportacion() {
        String tipo = "PAGAR".equals(tipoFiltro)
                ? "Por pagar (proveedor)" : "Por cobrar (cliente)";
        TerceroEstadoCuenta tercero = cmbTercero != null ? cmbTercero.getValue() : null;
        return tipo + " · " + (tercero != null ? tercero.toString() : "Sin seleccionar");
    }
}
