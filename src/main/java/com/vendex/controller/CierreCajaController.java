package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.CierreCajaReporteDAO;
import com.vendex.model.CierreCajaResumen;
import com.vendex.model.PaginaCierres;
import com.vendex.model.Usuario;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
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
 * Reporte de cierres de caja: consulta histórica de aperturas, movimientos,
 * arqueo y diferencia. Caja conserva la operación; aquí solo se consulta y
 * exporta.
 */
public class CierreCajaController extends ReporteBaseController<CierreCajaResumen> {

    private final CierreCajaReporteDAO dao;
    private ComboBox<OpcionUsuario> cmbUsuario;
    private volatile Integer usuarioFiltro;
    private boolean ajustandoUsuario;

    private record OpcionUsuario(Integer id, String nombre) {
        @Override
        public String toString() {
            return nombre;
        }
    }

    public CierreCajaController() {
        this(AppContext.getInstance());
    }

    public CierreCajaController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.cierreCajaReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Cierres de Caja";
    }

    @Override
    protected String icono() {
        return "fas-cash-register";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Usuario, estado u observación";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return true;
    }

    @Override
    protected List<ColumnaReporte<CierreCajaResumen>> columnas() {
        return List.of(
                ColumnaReporte.fechaHora("Apertura", 130, CierreCajaResumen::getFechaApertura),
                ColumnaReporte.fechaHora("Cierre", 130, CierreCajaResumen::getFechaCierre),
                ColumnaReporte.texto("Usuario", 150, CierreCajaResumen::getUsuario),
                ColumnaReporte.texto("Sucursal", 110, CierreCajaResumen::getSucursal),
                ColumnaReporte.moneda("Inicial", 90, CierreCajaResumen::getMontoInicial),
                ColumnaReporte.moneda("Ingresos", 90, CierreCajaResumen::getIngresos),
                ColumnaReporte.moneda("Egresos", 90, CierreCajaResumen::getEgresos),
                ColumnaReporte.moneda("Esperado", 90, CierreCajaResumen::getEsperado),
                ColumnaReporte.moneda("Arqueo", 90, CierreCajaResumen::getMontoFisico),
                ColumnaReporte.moneda("Diferencia", 95, CierreCajaResumen::getDiferencia),
                ColumnaReporte.texto("Estado", 80, CierreCajaResumen::getEstado)
        );
    }

    @Override
    protected PaginaReporte<CierreCajaResumen> consultar(ReporteFiltro filtro) {
        PaginaCierres pagina = dao.listar(filtro.desde(), filtro.hasta(), usuarioFiltro,
                filtro.sucursalId(), filtro.texto(), filtro.pagina(), filtro.tamano());
        return new PaginaReporte<>(pagina.getItems(), pagina.getTotal(),
                pagina.getPage(), pagina.getSize());
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbUsuario = new ComboBox<>();
        cmbUsuario.setPrefWidth(170);
        filtros.getChildren().addAll(new Label("Usuario:"), cmbUsuario);
        cmbUsuario.setOnAction(e -> {
            if (ajustandoUsuario) return;
            OpcionUsuario opcion = cmbUsuario.getValue();
            usuarioFiltro = opcion != null && opcion.id() != null && opcion.id() > 0
                    ? opcion.id() : null;
            recargar();
        });
        cargarUsuarios();
    }

    private void cargarUsuarios() {
        Task<List<Usuario>> tarea = new Task<>() {
            @Override
            protected List<Usuario> call() {
                return dao.listarUsuarios();
            }
        };

        tarea.setOnSucceeded(e -> aplicarUsuarios(tarea.getValue()));
        tarea.setOnFailed(e -> aplicarUsuarios(List.of()));

        Thread hilo = new Thread(tarea, "reporte-cierres-usuarios");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void aplicarUsuarios(List<Usuario> usuarios) {
        List<OpcionUsuario> opciones = new ArrayList<>();
        opciones.add(new OpcionUsuario(0, "Todos"));
        if (usuarios != null) {
            for (Usuario u : usuarios) {
                opciones.add(new OpcionUsuario(u.getId(), nombre(u)));
            }
        }
        ajustandoUsuario = true;
        try {
            cmbUsuario.getItems().setAll(opciones);
            cmbUsuario.setValue(opciones.get(0));
        } finally {
            ajustandoUsuario = false;
        }
    }

    private static String nombre(Usuario u) {
        String nombre = ((u.getNombre() != null ? u.getNombre() : "") + " "
                + (u.getApellido() != null ? u.getApellido() : "")).trim();
        if (!nombre.isBlank()) return nombre;
        return u.getUsername() != null ? u.getUsername() : "Usuario #" + u.getId();
    }

    @Override
    protected String resumenTotales(List<CierreCajaResumen> items) {
        return resumen(items, "Totales de la página");
    }

    @Override
    protected String resumenTotalesExportacion(List<CierreCajaResumen> items) {
        return resumen(items, "Totales del período");
    }

    private static String resumen(List<CierreCajaResumen> items, String prefijo) {
        if (items == null || items.isEmpty()) return "Sin cierres en el período.";
        BigDecimal inicial = BigDecimal.ZERO;
        BigDecimal ingresos = BigDecimal.ZERO;
        BigDecimal egresos = BigDecimal.ZERO;
        BigDecimal diferencia = BigDecimal.ZERO;
        for (CierreCajaResumen c : items) {
            inicial = inicial.add(cero(c.getMontoInicial()));
            ingresos = ingresos.add(cero(c.getIngresos()));
            egresos = egresos.add(cero(c.getEgresos()));
            diferencia = diferencia.add(cero(c.getDiferencia()));
        }
        return prefijo + ": inicial $" + money(inicial)
                + "  ·  ingresos $" + money(ingresos)
                + "  ·  egresos $" + money(egresos)
                + "  ·  diferencia $" + money(diferencia)
                + "  ·  " + items.size() + " cierres";
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static String money(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
