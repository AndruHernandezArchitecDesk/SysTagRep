package com.vendex.controller;

import com.vendex.util.PermisosReporte;
import com.vendex.util.SesionActual;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.javafx.FontIcon;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

/**
 * Centro de reportes: puerta de entrada de Reportería.
 * Agrupa por categoría solo las pantallas ya implementadas y visibles para el
 * rol del usuario. Los reportes pendientes se agregan aquí cuando estén listos
 * (no se muestran vacíos). Solo navega; la funcionalidad vive en cada pantalla.
 */
public class ReportesHomeController implements Initializable {

    private MainController mainController;

    @FXML private VBox contenedorSecciones;

    public void setMainController(MainController mainController) {
        this.mainController = mainController;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        construirSecciones();
    }

    private void construirSecciones() {
        if (contenedorSecciones == null) return;

        List<VBox> secciones = new ArrayList<>();
        agregar(secciones, seccion("Dashboards", "fas-chart-line",
                tarjeta("REPORTE_VER", "Panel principal", "Resumen del negocio y accesos rápidos",
                        "fas-home", () -> abrirPrincipal("/view/DashboardView.fxml")),
                tarjeta("REPORTE_VER", "Dashboard de gráficos", "Ventas, compras e inventario en gráficos",
                        "fas-chart-bar", () -> abrirPrincipal("/view/Dashboard2View.fxml")),
                tarjeta("REPORTE_VER", "Análisis con IA", "Rotación, márgenes y tendencias del período",
                        "fas-robot", () -> abrirVista("/view/AnalisisIaView.fxml"))
        ));
        agregar(secciones, seccion("Ventas", "fas-file-invoice-dollar",
                tarjeta("REPORTE_VENTAS", "Reporte de ventas", "Comprobantes emitidos y detalle por período",
                        "fas-clipboard-list", () -> abrirVista("/view/ComprobanteVentaReporteView.fxml")),
                tarjeta("REPORTE_VENTAS", "Historial de ventas", "Facturas y comprobantes históricos",
                        "fas-shopping-cart", () -> abrirVista("/view/HistorialVentaView.fxml")),
                tarjeta("REPORTE_VENTAS", "Historial de proformas", "Proformas emitidas con reimpresión de PDF",
                        "fas-file-alt", () -> abrirVista("/view/HistorialProformaView.fxml")),
                tarjeta("REPORTE_VENTAS", "Ventas por producto, marca y grupo",
                        "Cantidad y monto vendidos por producto, marca o grupo con ranking",
                        "fas-sort-amount-down", () -> abrirVista("/view/VentasProductoView.fxml")),
                tarjeta("REPORTE_VENTAS", "Ventas por cliente",
                        "Monto neto, facturas, ticket promedio y clientes inactivos",
                        "fas-user-tag", () -> abrirVista("/view/VentasClienteView.fxml")),
                tarjeta("REPORTE_VENTAS", "Ventas por vendedor y metas",
                        "Ranking de vendedores y cumplimiento de metas diarias o semanales",
                        "fas-user-tie", () -> abrirVista("/view/VentasVendedorView.fxml")),
                tarjetaDueno("REPORTE_FINANCIERO", "Utilidad y margen",
                        "Venta neta, costo, utilidad y margen por producto o por factura",
                        "fas-percentage", () -> abrirVista("/view/UtilidadMargenView.fxml"))
        ));
        agregar(secciones, seccion("Compras", "fas-truck-loading",
                tarjeta("REPORTE_COMPRAS", "Historial de compras", "Facturas de compra y proveedores",
                        "fas-truck", () -> abrirVista("/view/HistorialCompraView.fxml")),
                tarjeta("REPORTE_COMPRAS", "Compras por proveedor",
                        "Monto comprado, facturas, crédito pendiente y última compra",
                        "fas-truck-loading", () -> abrirVista("/view/ComprasProveedorView.fxml")),
                tarjeta("REPORTE_COMPRAS", "Evolución de costos",
                        "Costo actual de cada producto frente a compras anteriores e historial",
                        "fas-chart-line", () -> abrirVista("/view/EvolucionCostosView.fxml"))
        ));
        agregar(secciones, seccion("Inventario", "fas-boxes",
                tarjeta("REPORTE_INVENTARIO", "Historial de productos", "Movimientos, precios y modificaciones",
                        "fas-box-open", () -> abrirVista("/view/HistorialProductoView.fxml")),
                tarjeta("REPORTE_INVENTARIO", "Stock valorizado",
                        "Dinero en inventario por producto, marca, grupo o sucursal",
                        "fas-warehouse", () -> abrirVista("/view/StockValorizadoView.fxml")),
                tarjeta("REPORTE_INVENTARIO", "Kardex",
                        "Entradas, salidas y saldo por producto en una sucursal",
                        "fas-boxes", () -> abrirVista("/view/KardexView.fxml")),
                tarjeta("REPORTE_INVENTARIO", "Reposición sugerida",
                        "Lista de compras por proveedor según stock mínimo y ventas",
                        "fas-clipboard-list", () -> abrirVista("/view/ReposicionSugeridaView.fxml")),
                tarjeta("REPORTE_INVENTARIO", "Productos sin rotación",
                        "Existencias sin ventas recientes y su costo inmovilizado",
                        "fas-history", () -> abrirVista("/view/ProductosSinRotacionView.fxml")),
                tarjeta("REPORTE_INVENTARIO", "Clasificación ABC",
                        "Productos que generan la mayor parte de la venta del período",
                        "fas-chart-pie", () -> abrirVista("/view/ClasificacionAbcView.fxml"))
        ));
        agregar(secciones, seccion("Financiero", "fas-coins",
                tarjeta("REPORTE_FINANCIERO", "Cierres de caja", "Apertura, ingresos, egresos, arqueo y diferencia",
                        "fas-cash-register", () -> abrirVista("/view/CierreCajaView.fxml")),
                tarjeta("REPORTE_FINANCIERO", "Flujo de caja",
                        "Ingresos, egresos y saldo acumulado por sesión, cuadrado con cierres",
                        "fas-exchange-alt", () -> abrirVista("/view/FlujoCajaView.fxml")),
                tarjeta("REPORTE_FINANCIERO", "Antigüedad de saldos",
                        "Por cobrar y por pagar agrupado por días vencidos",
                        "fas-clock", () -> abrirVista("/view/AntiguedadSaldoView.fxml")),
                tarjeta("REPORTE_FINANCIERO", "Estado de cuenta",
                        "Movimientos y saldo acumulado por cliente o proveedor",
                        "fas-file-invoice", () -> abrirVista("/view/EstadoCuentaView.fxml")),
                tarjeta("REPORTE_FINANCIERO", "Préstamos y cuotas",
                        "Cuotas pagadas y pendientes, saldo y próximos vencimientos",
                        "fas-coins", () -> abrirVista("/view/PrestamosCuotasView.fxml"))
        ));
        agregar(secciones, seccion("Tributario (SRI)", "fas-stamp",
                tarjeta("REPORTE_TRIBUTARIO", "Comprobantes por estado",
                        "Facturas, notas, guías y retenciones autorizadas o pendientes",
                        "fas-clipboard-check", () -> abrirVista("/view/ComprobanteEstadoView.fxml")),
                tarjeta("REPORTE_TRIBUTARIO", "Resumen de IVA",
                        "IVA de ventas, notas de crédito y compras por mes",
                        "fas-percent", () -> abrirVista("/view/ResumenIvaView.fxml")),
                tarjeta("REPORTE_TRIBUTARIO", "Retenciones emitidas",
                        "Retenciones por proveedor, sustento, porcentaje y valor",
                        "fas-file-contract", () -> abrirVista("/view/RetencionReporteView.fxml")),
                tarjeta("REPORTE_TRIBUTARIO", "Exportación para contador (ATS)",
                        "Excel con hojas Ventas, Compras, Retenciones y Anulados",
                        "fas-file-excel", () -> abrirVista("/view/AnexoContadorView.fxml"))
        ));
        // Alertas es operativa (también vive en la campana del encabezado):
        // se muestra sin permiso específico de reportes.
        agregar(secciones, seccion("Auditoría", "fas-user-shield",
                tarjetaDueno("REPORTE_AUDITORIA", "Auditoría de acciones",
                        "Quién hizo qué y cuándo: usuarios, acciones, módulos y denegaciones",
                        "fas-user-shield", () -> abrirVista("/view/AuditoriaView.fxml"))
        ));
        agregar(secciones, seccion("Alertas", "fas-bell",
                tarjeta(null, "Alertas", "Stock bajo, cartera vencida, cuotas y metas",
                        "fas-exclamation-triangle", () -> abrirVista("/view/AlertaView.fxml"))
        ));

        contenedorSecciones.getChildren().setAll(secciones);
    }

    private void agregar(List<VBox> secciones, VBox seccion) {
        if (seccion != null) secciones.add(seccion);
    }

    private VBox seccion(String titulo, String icono, Button... tarjetas) {
        List<Button> visibles = new ArrayList<>();
        for (Button tarjeta : tarjetas) {
            if (tarjeta != null) visibles.add(tarjeta);
        }
        if (visibles.isEmpty()) return null;

        FontIcon iconoSeccion = new FontIcon(icono);
        iconoSeccion.setIconSize(16);
        Label etiqueta = new Label(titulo, iconoSeccion);
        etiqueta.getStyleClass().add("reporte-seccion-titulo");
        FlowPane fila = new FlowPane(12, 12);
        fila.getChildren().addAll(visibles);
        return new VBox(10, etiqueta, fila);
    }

    /** Tarjeta visible solo para el dueño/administrador (utilidad y margen). */
    private Button tarjetaDueno(String permiso, String titulo, String descripcion, String icono, Runnable accion) {
        if (!PermisosReporte.esDuenoOAdministrador()) return null;
        return tarjeta(permiso, titulo, descripcion, icono, accion);
    }

    private Button tarjeta(String permiso, String titulo, String descripcion, String icono, Runnable accion) {
        if (permiso != null && !SesionActual.tienePermiso(permiso)) return null;

        FontIcon iconoCard = new FontIcon(icono);
        iconoCard.setIconSize(22);

        Label etiquetaTitulo = new Label(titulo);
        etiquetaTitulo.getStyleClass().add("reporte-titulo");

        Label etiquetaDescripcion = new Label(descripcion);
        etiquetaDescripcion.getStyleClass().add("reporte-descripcion");
        etiquetaDescripcion.setWrapText(true);

        VBox contenido = new VBox(6, iconoCard, etiquetaTitulo, etiquetaDescripcion);
        contenido.setAlignment(Pos.TOP_LEFT);
        contenido.setPrefWidth(232);

        Button card = new Button();
        card.setGraphic(contenido);
        card.setContentDisplay(ContentDisplay.TOP);
        card.setAlignment(Pos.TOP_LEFT);
        card.getStyleClass().add("reporte-card");
        card.setPrefWidth(268);
        card.setPrefHeight(124);
        card.setOnAction(evento -> accion.run());
        return card;
    }

    private void abrirVista(String ruta) {
        if (mainController != null) mainController.abrirVista(ruta);
    }

    private void abrirPrincipal(String ruta) {
        if (mainController != null) mainController.abrirVistaPrincipal(ruta);
    }
}
