package com.vendex.controller;

import com.vendex.config.AppContext;
import com.vendex.dao.AuditoriaReporteDAO;
import com.vendex.model.AuditoriaAccionItem;
import com.vendex.model.AuditoriaReporte;
import com.vendex.model.AuditoriaUsuarioOpcion;
import com.vendex.reportes.ColumnaReporte;
import com.vendex.reportes.PaginaReporte;
import com.vendex.reportes.PresetFecha;
import com.vendex.reportes.ReporteBaseController;
import com.vendex.reportes.ReporteFiltro;
import com.vendex.util.PermisosReporte;
import javafx.application.Platform;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.util.ArrayList;
import java.util.List;

/**
 * Reporte de auditoría de acciones: consulta {@code auditoria_accion} por
 * rango de fechas, usuario, acción y módulo, con opción de incluir o excluir
 * las denegaciones de permiso. Responde "quién hizo qué y cuándo" y es de solo
 * lectura, restringido al dueño/administrador con {@code REPORTE_AUDITORIA}.
 */
public class AuditoriaController extends ReporteBaseController<AuditoriaAccionItem> {

    private final AuditoriaReporteDAO dao;

    private ComboBox<Opcion> cmbUsuario;
    private ComboBox<Opcion> cmbAccion;
    private ComboBox<Opcion> cmbModulo;
    private CheckBox chkDenegados;

    private volatile Integer usuarioFiltro;
    private volatile String accionFiltro = "";
    private volatile String moduloFiltro = "";
    private volatile boolean incluirDenegados = true;
    private volatile AuditoriaReporte ultimoReporte;
    private volatile boolean accesoDenegado;
    private boolean ajustandoOpciones;

    private record Opcion(String valor, String etiqueta) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public AuditoriaController() {
        this(AppContext.getInstance());
    }

    public AuditoriaController(AppContext ctx) {
        super(ctx);
        this.dao = ctx.auditoriaReporteDAO;
    }

    @Override
    protected String titulo() {
        return "Auditoría de acciones";
    }

    @Override
    protected String icono() {
        return "fas-user-shield";
    }

    @Override
    protected String placeholderBusqueda() {
        return "Buscar por usuario, acción, módulo, detalle o resultado";
    }

    @Override
    protected boolean soportaFiltroSucursal() {
        return false;
    }

    @Override
    protected PresetFecha presetPorDefecto() {
        return PresetFecha.ESTE_ANO;
    }

    @Override
    protected List<ColumnaReporte<AuditoriaAccionItem>> columnas() {
        return List.of(
                ColumnaReporte.fechaHora("Fecha y hora", 140, AuditoriaAccionItem::getFecha),
                ColumnaReporte.texto("Usuario", 160, AuditoriaAccionItem::getUsuario),
                ColumnaReporte.texto("Acción", 170, AuditoriaAccionItem::getAccion),
                ColumnaReporte.texto("Módulo", 110, AuditoriaAccionItem::getModulo),
                ColumnaReporte.texto("Resultado", 90, AuditoriaAccionItem::getResultado),
                ColumnaReporte.texto("Detalle", 320, AuditoriaAccionItem::getDetalle),
                ColumnaReporte.texto("Sucursal", 140, AuditoriaAccionItem::getSucursal)
        );
    }

    @Override
    protected void configurarFiltros(FlowPane filtros) {
        cmbUsuario = new ComboBox<>();
        cmbUsuario.setPrefWidth(170);
        cmbUsuario.getItems().setAll(new Opcion("", "Todos los usuarios"));
        cmbUsuario.setValue(cmbUsuario.getItems().get(0));
        cmbUsuario.setOnAction(e -> {
            if (ajustandoOpciones) return;
            usuarioFiltro = parseUsuario(cmbUsuario.getValue());
            recargar();
        });

        cmbModulo = new ComboBox<>();
        cmbModulo.setPrefWidth(130);
        cmbModulo.getItems().setAll(new Opcion("", "Todos"));
        cmbModulo.setValue(cmbModulo.getItems().get(0));
        cmbModulo.setOnAction(e -> {
            if (ajustandoOpciones) return;
            moduloFiltro = valorOpcion(cmbModulo.getValue());
            recargar();
        });

        cmbAccion = new ComboBox<>();
        cmbAccion.setPrefWidth(180);
        cmbAccion.getItems().setAll(new Opcion("", "Todas"));
        cmbAccion.setValue(cmbAccion.getItems().get(0));
        cmbAccion.setOnAction(e -> {
            if (ajustandoOpciones) return;
            accionFiltro = valorOpcion(cmbAccion.getValue());
            recargar();
        });

        chkDenegados = new CheckBox("Incluir denegaciones");
        chkDenegados.setSelected(true);
        chkDenegados.setOnAction(e -> {
            incluirDenegados = chkDenegados.isSelected();
            recargar();
        });

        filtros.getChildren().addAll(0, List.of(
                new Label("Usuario:"), cmbUsuario,
                new Label("Módulo:"), cmbModulo,
                new Label("Acción:"), cmbAccion,
                chkDenegados));
    }

    @Override
    protected PaginaReporte<AuditoriaAccionItem> consultar(ReporteFiltro filtro) {
        if (!PermisosReporte.puedeVerAuditoria()) {
            accesoDenegado = true;
            ultimoReporte = new AuditoriaReporte();
            return PaginaReporte.vacia(Math.max(1, filtro.pagina()),
                    Math.max(1, filtro.tamano()));
        }
        accesoDenegado = false;
        AuditoriaReporte reporte = dao.cargar(filtro.desde(), filtro.hasta(),
                usuarioFiltro, accionFiltro, moduloFiltro, incluirDenegados,
                filtro.texto(), filtro.pagina(), filtro.tamano());
        ultimoReporte = reporte;
        try {
            Platform.runLater(() -> aplicarOpciones(reporte));
        } catch (IllegalStateException ignored) {
            // sin toolkit JavaFX (pruebas sin UI): no hay selectores que actualizar
        }
        return new PaginaReporte<>(reporte.getItems(), reporte.getTotal(),
                Math.max(1, filtro.pagina()), Math.max(1, filtro.tamano()));
    }

    private void aplicarOpciones(AuditoriaReporte reporte) {
        if (reporte == null || cmbUsuario == null || cmbModulo == null || cmbAccion == null) {
            return;
        }
        ajustandoOpciones = true;
        try {
            List<Opcion> usuarios = new ArrayList<>();
            usuarios.add(new Opcion("", "Todos los usuarios"));
            for (AuditoriaUsuarioOpcion u : reporte.getUsuarios()) {
                usuarios.add(new Opcion(String.valueOf(u.getId()), u.getNombre()));
            }
            seleccionar(cmbUsuario, usuarios, usuarioFiltro != null
                    ? String.valueOf(usuarioFiltro) : "");

            List<Opcion> modulos = new ArrayList<>();
            modulos.add(new Opcion("", "Todos"));
            for (String modulo : reporte.getModulos()) {
                modulos.add(new Opcion(modulo, modulo));
            }
            seleccionar(cmbModulo, modulos, moduloFiltro != null ? moduloFiltro : "");

            List<Opcion> acciones = new ArrayList<>();
            acciones.add(new Opcion("", "Todas"));
            for (String accion : reporte.getAcciones()) {
                acciones.add(new Opcion(accion, accion));
            }
            seleccionar(cmbAccion, acciones, accionFiltro != null ? accionFiltro : "");
        } finally {
            ajustandoOpciones = false;
        }
    }

    private static void seleccionar(ComboBox<Opcion> combo, List<Opcion> opciones,
                                    String valorBuscado) {
        combo.getItems().setAll(opciones);
        Opcion elegida = opciones.get(0);
        for (Opcion opcion : opciones) {
            if (opcion.valor().equals(valorBuscado)) {
                elegida = opcion;
                break;
            }
        }
        combo.setValue(elegida);
    }

    private static Integer parseUsuario(Opcion opcion) {
        if (opcion == null || opcion.valor() == null || opcion.valor().isBlank()) return null;
        try {
            return Integer.valueOf(opcion.valor());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String valorOpcion(Opcion opcion) {
        return opcion != null && opcion.valor() != null ? opcion.valor() : "";
    }

    @Override
    protected String resumenTotales(List<AuditoriaAccionItem> items) {
        if (accesoDenegado) {
            return "La auditoría está restringida al dueño/administrador con el permiso REPORTE_AUDITORIA.";
        }
        return resumen(ultimoReporte);
    }

    @Override
    protected String resumenTotalesExportacion(List<AuditoriaAccionItem> items) {
        if (accesoDenegado) {
            return "La auditoría está restringida al dueño/administrador con el permiso REPORTE_AUDITORIA.";
        }
        return resumen(ultimoReporte);
    }

    private String resumen(AuditoriaReporte reporte) {
        if (reporte == null) return "";
        if (reporte.getTotal() == 0) {
            return "Sin registros de auditoría para los filtros seleccionados.";
        }
        StringBuilder texto = new StringBuilder();
        texto.append("Acciones: ").append(reporte.getTotal())
                .append("  ·  Permitidas: ").append(reporte.getPermitidas())
                .append("  ·  Denegaciones ");
        if (incluirDenegados) {
            texto.append("incluidas: ").append(reporte.getDenegadas());
        } else {
            texto.append("excluidas (habilitar \"Incluir denegaciones\" para ver ")
                    .append("los intentos rechazados)");
        }
        texto.append("  ·  Usuarios: ").append(reporte.getUsuariosDistintos())
                .append("  ·  Acciones distintas: ").append(reporte.getAccionesDistintas());
        return texto.toString();
    }

    @Override
    protected String descripcionFiltroExportacion() {
        String usuario = "Todos";
        if (usuarioFiltro != null) {
            usuario = "Usuario #" + usuarioFiltro;
            if (cmbUsuario != null && cmbUsuario.getValue() != null) {
                usuario = cmbUsuario.getValue().etiqueta();
            }
        }
        String modulo = moduloFiltro != null && !moduloFiltro.isBlank() ? moduloFiltro : "Todos";
        String accion = accionFiltro != null && !accionFiltro.isBlank() ? accionFiltro : "Todas";
        return "Auditoría de acciones · Usuario: " + usuario
                + " · Módulo: " + modulo
                + " · Acción: " + accion
                + " · Incluye denegaciones: " + (incluirDenegados ? "Sí" : "No");
    }
}
