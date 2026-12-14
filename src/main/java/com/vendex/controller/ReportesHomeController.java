package com.vendex.controller;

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
import java.util.List;
import java.util.ResourceBundle;

/**
 * Centro de reportes: puerta de entrada de Reportería.
 * Agrupa por categoría solo las pantallas ya implementadas. Los reportes
 * pendientes se agregan aquí cuando estén listos (no se muestran vacíos).
 * Solo navega; toda la funcionalidad vive en las pantallas de destino.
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

        contenedorSecciones.getChildren().setAll(
                seccion("Dashboards", "fas-chart-line", List.of(
                        tarjeta("Panel principal", "Resumen del negocio y accesos rápidos",
                                "fas-home", () -> abrirPrincipal("/view/DashboardView.fxml")),
                        tarjeta("Dashboard de gráficos", "Ventas, compras e inventario en gráficos",
                                "fas-chart-bar", () -> abrirPrincipal("/view/Dashboard2View.fxml")),
                        tarjeta("Análisis con IA", "Rotación, márgenes y tendencias del período",
                                "fas-robot", () -> abrirVista("/view/AnalisisIaView.fxml"))
                )),
                seccion("Ventas", "fas-file-invoice-dollar", List.of(
                        tarjeta("Reporte de ventas", "Comprobantes emitidos y detalle por período",
                                "fas-clipboard-list", () -> abrirVista("/view/ComprobanteVentaReporteView.fxml")),
                        tarjeta("Historial de ventas", "Facturas y comprobantes históricos",
                                "fas-shopping-cart", () -> abrirVista("/view/HistorialVentaView.fxml")),
                        tarjeta("Historial de proformas", "Proformas emitidas con reimpresión de PDF",
                                "fas-file-alt", () -> abrirVista("/view/HistorialProformaView.fxml"))
                )),
                seccion("Compras", "fas-truck-loading", List.of(
                        tarjeta("Historial de compras", "Facturas de compra y proveedores",
                                "fas-truck", () -> abrirVista("/view/HistorialCompraView.fxml"))
                )),
                seccion("Inventario", "fas-boxes", List.of(
                        tarjeta("Historial de productos", "Movimientos, precios y modificaciones",
                                "fas-box-open", () -> abrirVista("/view/HistorialProductoView.fxml"))
                )),
                seccion("Alertas", "fas-bell", List.of(
                        tarjeta("Alertas", "Stock bajo, cartera vencida, cuotas y metas",
                                "fas-exclamation-triangle", () -> abrirVista("/view/AlertaView.fxml"))
                ))
        );
    }

    private VBox seccion(String titulo, String icono, List<Button> tarjetas) {
        FontIcon iconoSeccion = new FontIcon(icono);
        iconoSeccion.setIconSize(16);
        Label etiqueta = new Label(titulo, iconoSeccion);
        etiqueta.getStyleClass().add("reporte-seccion-titulo");
        FlowPane fila = new FlowPane(12, 12);
        fila.getChildren().addAll(tarjetas);
        return new VBox(10, etiqueta, fila);
    }

    private Button tarjeta(String titulo, String descripcion, String icono, Runnable accion) {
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
