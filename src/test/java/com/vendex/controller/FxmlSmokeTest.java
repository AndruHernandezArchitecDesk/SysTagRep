package com.vendex.controller;

import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Smoke test: carga los FXML modificados con su controller real para detectar
 * fx:id/onAction inexistentes o errores de contexto JavaFX en tiempo de ejecución.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FxmlSmokeTest {

    @BeforeAll
    static void initToolkit() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // toolkit ya inicializado
        }
        Platform.setImplicitExit(false);
    }

    private Object cargar(String ruta) throws Exception {
        AtomicReference<Object> ctrl = new AtomicReference<>();
        AtomicReference<Throwable> err = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(getClass().getResource(ruta));
                loader.load();
                ctrl.set(loader.getController());
            } catch (Throwable t) {
                err.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(120, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout cargando " + ruta);
        if (err.get() != null) {
            if (err.get() instanceof Exception e) throw e;
            throw new RuntimeException(err.get());
        }
        return ctrl.get();
    }

    @Test
    @Order(2)
    void cargaInventarioViewConFiltrosVehiculo() throws Exception {
        Object controller = cargar("/view/InventarioView.fxml");
        assertNotNull(controller, "controller InventarioController");
        assertNotNull(controller.getClass().getDeclaredField("cmbVehMarca"), "campo cmbVehMarca");
        assertNotNull(controller.getClass().getDeclaredField("cmbVehModelo"), "campo cmbVehModelo");
        assertNotNull(controller.getClass().getDeclaredField("cmbVehAnio"), "campo cmbVehAnio");
    }

    @Test
    @Order(3)
    void cargaChatWidgetConFiltrosVehiculo() throws Exception {
        Object controller = cargar("/view/ChatWidget.fxml");
        assertNotNull(controller, "controller ChatWidgetController");
        assertNotNull(controller.getClass().getDeclaredField("cmbMarca"), "campo cmbMarca");
        assertNotNull(controller.getClass().getDeclaredField("cmbModelo"), "campo cmbModelo");
        assertNotNull(controller.getClass().getDeclaredField("cmbAnio"), "campo cmbAnio");
    }

    @Test
    @Order(4)
    void cargaNotaVentaViewConFiltrosVehiculo() throws Exception {
        Object controller = cargar("/view/NotaVentaView.fxml");
        assertNotNull(controller, "controller NotaVentaController");
        assertNotNull(controller.getClass().getDeclaredField("cmbProdVehMarca"), "campo cmbProdVehMarca");
        assertNotNull(controller.getClass().getDeclaredField("cmbProdVehModelo"), "campo cmbProdVehModelo");
        assertNotNull(controller.getClass().getDeclaredField("cmbProdVehAnio"), "campo cmbProdVehAnio");
    }

    @Test
    @Order(7)
    void cargaSeguimientoSriViewConColumnaAcciones() throws Exception {
        Object controller = cargar("/view/SeguimientoSriView.fxml");
        assertNotNull(controller, "controller SeguimientoSriController");
        assertNotNull(controller.getClass().getDeclaredField("colAcciones"), "campo colAcciones");
        java.lang.reflect.Field f = controller.getClass().getDeclaredField("colAcciones");
        f.setAccessible(true);
        assertNotNull(f.get(controller), "colAcciones cableada desde FXML");
    }

    @Test
    @Order(1)
    void cargaMainViewConQuickAccessBar() throws Exception {
        // MainView exige sesion con permiso (igual que en produccion tras login);
        // sin esto el gate muestra un modal y la carga se cuelga. Se cierra al final
        // para no fugar sesion a otros tests del mismo JVM.
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of("REPORTE_VER"));
        try {
            Object controller = cargar("/view/MainView.fxml");
            assertNotNull(controller, "controller MainController");
            assertNotNull(controller.getClass().getDeclaredField("quickAccessBar"), "campo quickAccessBar");
            java.lang.reflect.Field dock = controller.getClass().getDeclaredField("barraVentanasMinimizadas");
            dock.setAccessible(true);
            assertNotNull(dock.get(controller), "barra inferior para ventanas minimizadas cableada desde FXML");
            java.lang.reflect.Field asistente = controller.getClass().getDeclaredField("asistenteController");
            asistente.setAccessible(true);
            assertNotNull(asistente.get(controller), "asistente único inyectado desde fx:include");

            java.lang.reflect.Field navItems = controller.getClass().getDeclaredField("navItemsBox");
            navItems.setAccessible(true);
            javafx.scene.layout.VBox cajaItems = (javafx.scene.layout.VBox) navItems.get(controller);
            assertNotNull(cajaItems, "campo navItemsBox cableado desde FXML");
            long grupos = cajaItems.getChildren().stream()
                    .filter(n -> n instanceof javafx.scene.layout.VBox v && v.getStyleClass().contains("nav-group-vbox"))
                    .count();
            org.junit.jupiter.api.Assertions.assertEquals(6, grupos, "grupos colapsables del sidebar");
            long items = cajaItems.getChildren().stream()
                    .filter(n -> n instanceof javafx.scene.layout.VBox v && v.getStyleClass().contains("nav-group-vbox"))
                    .flatMap(n -> ((javafx.scene.layout.VBox) n).getChildren().stream())
                    .filter(n -> n instanceof javafx.scene.layout.VBox v && v.getStyleClass().contains("nav-group-items"))
                    .count();
            org.junit.jupiter.api.Assertions.assertEquals(6, items, "contenedor de ítems por grupo");
            long chevrons = cajaItems.getChildren().stream()
                    .filter(n -> n instanceof javafx.scene.layout.VBox v && v.getStyleClass().contains("nav-group-vbox"))
                    .flatMap(n -> ((javafx.scene.layout.VBox) n).getChildren().stream())
                    .filter(n -> n instanceof javafx.scene.layout.HBox)
                    .flatMap(n -> ((javafx.scene.layout.HBox) n).getChildren().stream())
                    .filter(n -> n instanceof javafx.scene.control.Button b && b.getStyleClass().contains("nav-collapse-btn"))
                    .count();
            org.junit.jupiter.api.Assertions.assertEquals(6, chevrons, "chevron por grupo");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(6)
    void recolectaBotonesSidebarSinLookup() throws Exception {
        // Sintético y rápido: no carga FXML ni toca BD.
        javafx.scene.layout.VBox raiz = new javafx.scene.layout.VBox();
        javafx.scene.control.Button arrastrable = new javafx.scene.control.Button("Facturas de Venta");
        arrastrable.getStyleClass().add("nav-item");
        javafx.scene.control.Button grupo = new javafx.scene.control.Button("Crédito");
        grupo.getStyleClass().add("nav-group");
        javafx.scene.control.Button noArrastrable = new javafx.scene.control.Button("Cerrar Sesión");
        noArrastrable.getStyleClass().add("nav-item");
        javafx.scene.control.Button sinEstilo = new javafx.scene.control.Button("Facturas de Venta");
        javafx.scene.control.Button chevron = new javafx.scene.control.Button();
        chevron.getStyleClass().add("nav-collapse-btn");
        javafx.scene.layout.VBox anidado = new javafx.scene.layout.VBox(grupo, noArrastrable);
        raiz.getChildren().addAll(arrastrable, sinEstilo, chevron, anidado);
        java.util.List<javafx.scene.control.Button> botones =
                MainController.recolectarBotonesSidebar(raiz);
        org.junit.jupiter.api.Assertions.assertEquals(2, botones.size(), "solo arrastrables con estilo");
        org.junit.jupiter.api.Assertions.assertTrue(botones.contains(arrastrable));
        org.junit.jupiter.api.Assertions.assertTrue(botones.contains(grupo));
    }

    @Test
    @Order(9)
    void aplicaEstadoDeGrupoColapsadoSobreNodosSinteticos() {
        javafx.scene.layout.VBox items = new javafx.scene.layout.VBox();
        items.setId("grupoDemo");
        javafx.scene.control.Button chevron = new javafx.scene.control.Button();
        chevron.setGraphic(new org.kordamp.ikonli.javafx.FontIcon("fas-chevron-up"));

        MainController.aplicarGrupoColapsado(items, chevron, true);
        org.junit.jupiter.api.Assertions.assertFalse(items.isVisible(), "ítems ocultos al colapsar");
        org.junit.jupiter.api.Assertions.assertFalse(items.isManaged(), "ítems no reservan espacio al colapsar");
        org.junit.jupiter.api.Assertions.assertEquals("fas-chevron-down",
                ((org.kordamp.ikonli.javafx.FontIcon) chevron.getGraphic()).getIconLiteral());

        MainController.aplicarGrupoColapsado(items, chevron, false);
        org.junit.jupiter.api.Assertions.assertTrue(items.isVisible(), "ítems visibles al expandir");
        org.junit.jupiter.api.Assertions.assertTrue(items.isManaged(), "ítems reservan espacio al expandir");
        org.junit.jupiter.api.Assertions.assertEquals("fas-chevron-up",
                ((org.kordamp.ikonli.javafx.FontIcon) chevron.getGraphic()).getIconLiteral());
    }

    @Test
    @Order(5)
    void catalogoVistasResuelveRutasArrastrables() {
        org.junit.jupiter.api.Assertions.assertEquals("/view/FacturaView.fxml",
                com.vendex.util.CatalogoVistas.rutaDe("Facturas de Venta"));
        org.junit.jupiter.api.Assertions.assertEquals("/view/NotaVentaView.fxml",
                com.vendex.util.CatalogoVistas.rutaDe("Proformas"));
        org.junit.jupiter.api.Assertions.assertEquals("/view/EmpresaView.fxml",
                com.vendex.util.CatalogoVistas.rutaDe("Mi Empresa"));
        org.junit.jupiter.api.Assertions.assertNull(com.vendex.util.CatalogoVistas.rutaDe("Cerrar Sesión"));
        org.junit.jupiter.api.Assertions.assertNull(com.vendex.util.CatalogoVistas.rutaDe("Cola Offline"));
    }

        @Test
    @Order(8)
    void cargaMiEmpresaViewConCamposSriYLogo() throws Exception {

        Object controller = cargar("/view/EmpresaView.fxml");
        assertNotNull(controller, "controller EmpresaController");
        for (String campo : new String[]{"txtRuc", "txtRazonSocial", "txtTelefono", "cmbObligado",
                "txtAgenteRetencion", "imgLogo", "btnGuardar", "btnCancelar"}) {
            java.lang.reflect.Field f = controller.getClass().getDeclaredField(campo);
            f.setAccessible(true);
            assertNotNull(f.get(controller), campo + " cableado desde FXML");
        }
    }

    @Test
    @Order(20)
    void temasNoTienenErroresCssNiLookupsDeColorSinTipo() throws Exception {
        java.util.List<Logger> loggers = java.util.List.of(
                Logger.getLogger("javafx.css.CssParser"),
                Logger.getLogger("javafx.scene.CssStyleHelper"));
        java.util.List<String> erroresCss = new java.util.concurrent.CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override public void publish(LogRecord record) {
                if (record.getLevel().intValue() >= Level.WARNING.intValue()
                        && record.getMessage() != null
                        && (record.getMessage().contains("CSS Error parsing")
                        || record.getMessage().contains("Could not resolve '-fx-")
                        || record.getMessage().contains("Caught 'java.lang.ClassCastException"))) {
                    erroresCss.add(record.getMessage());
                }
            }
            @Override public void flush() { }
            @Override public void close() { }
        };
        loggers.forEach(logger -> logger.addHandler(handler));
        try {
            AtomicReference<Throwable> err = new AtomicReference<>();
            CountDownLatch latch = new CountDownLatch(1);
            Platform.runLater(() -> {
                try {
                    for (String theme : new String[]{"theme-organic.css", "theme-cyberpunk.css",
                            "theme-pink-blossom.css", "theme-nature-breeze.css"}) {
                        javafx.scene.control.ComboBox<String> combo = new javafx.scene.control.ComboBox<>();
                        combo.getItems().add("tema");
                        javafx.scene.control.TableView<String> table = new javafx.scene.control.TableView<>();
                        javafx.scene.control.TitledPane section = new javafx.scene.control.TitledPane("Sección", table);
                        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(section);
                        javafx.scene.layout.HBox header = new javafx.scene.layout.HBox(new javafx.scene.control.Label("Header"));
                        header.getStyleClass().add("header");
                        javafx.scene.layout.VBox root = new javafx.scene.layout.VBox(header,
                                new javafx.scene.control.TextField(), combo, scroll,
                                new javafx.scene.control.Button("Acción"));
                        if ("theme-cyberpunk.css".equals(theme)) root.getStyleClass().add("dark-mode");
                        javafx.scene.Scene scene = new javafx.scene.Scene(root);
                        scene.getStylesheets().add(getClass().getResource("/css/base.css").toExternalForm());
                        if ("theme-pink-blossom.css".equals(theme) || "theme-nature-breeze.css".equals(theme))
                            scene.getStylesheets().add(getClass().getResource("/css/theme-organic.css").toExternalForm());
                        scene.getStylesheets().add(getClass().getResource("/css/" + theme).toExternalForm());
                        root.applyCss();
                        root.layout();
                    }
                } catch (Throwable t) {
                    err.set(t);
                } finally {
                    latch.countDown();
                }
            });
            if (!latch.await(30, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout parseando el tema oscuro");
            if (err.get() != null) throw new AssertionError("No se pudo aplicar el CSS oscuro", err.get());
            org.junit.jupiter.api.Assertions.assertTrue(erroresCss.isEmpty(), String.join("\n", erroresCss));
        } finally {
            loggers.forEach(logger -> logger.removeHandler(handler));
        }
    }

    @Test
    @Order(21)
    void cargaAparienciaView() throws Exception {
        assertNotNull(cargar("/view/AparienciaView.fxml"), "controller AparienciaController");
    }

    @Test
    @Order(25)
    void cargaConfiguracionMarcaAguaCompartida() throws Exception {
        Object controller = cargar("/view/MarcaAguaView.fxml");
        assertNotNull(controller, "controller MarcaAguaController");
        for (String field : new String[]{"chkFactura", "chkProforma", "cmbDistribucion", "sldOpacidad",
                "imgLogo", "btnActualizarLogo", "btnVistaPrevia", "btnGuardar"}) {
            java.lang.reflect.Field f = controller.getClass().getDeclaredField(field);
            f.setAccessible(true);
            assertNotNull(f.get(controller), field + " cableado desde FXML");
        }
    }

    @Test
    @Order(24)
    void cargaMarcaAguaViewConOpcionesCompartidas() throws Exception {
        Object controller = cargar("/view/MarcaAguaView.fxml");
        assertNotNull(controller, "controller MarcaAguaController");
        for (String campo : new String[]{"chkFactura", "chkProforma", "cmbDistribucion",
                "sldOpacidad", "imgLogo", "btnActualizarLogo", "btnVistaPrevia", "btnGuardar"}) {
            java.lang.reflect.Field f = controller.getClass().getDeclaredField(campo);
            f.setAccessible(true);
            assertNotNull(f.get(controller), campo + " cableado desde FXML");
        }
    }

    @Test
    @Order(22)
    void vistaPreviaAmbientalReutilizaYEliminaUnaSolaCapa() throws Exception {
        AtomicReference<Throwable> err = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                javafx.scene.layout.StackPane root = new javafx.scene.layout.StackPane(new javafx.scene.control.Label("Contenido"));
                javafx.scene.Scene scene = new javafx.scene.Scene(root);
                com.vendex.util.ThemeManager.Theme previous = com.vendex.util.ThemeManager.getCurrentTheme();
                com.vendex.util.ThemeManager.preview(scene, com.vendex.util.ThemeManager.Theme.PINK_BLOSSOM);
                com.vendex.util.AmbientEffectManager.preview(scene,
                        com.vendex.util.ThemeManager.Theme.PINK_BLOSSOM, true,
                        com.vendex.util.ThemeManager.AmbientIntensity.LOW,
                        com.vendex.util.ThemeManager.AmbientSpeed.SLOW);
                com.vendex.util.AmbientEffectManager.attach(scene);
                org.junit.jupiter.api.Assertions.assertEquals(2, root.getChildren().size(),
                        "una única capa ambiental además del contenido");
                com.vendex.util.AmbientEffectManager.detach(scene);
                org.junit.jupiter.api.Assertions.assertEquals(1, root.getChildren().size(),
                        "la capa ambiental se elimina al liberar la escena");
                org.junit.jupiter.api.Assertions.assertEquals(previous, com.vendex.util.ThemeManager.getCurrentTheme(),
                        "la vista previa no persiste el tema");
            } catch (Throwable t) {
                err.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(30, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout comprobando capa ambiental");
        if (err.get() != null) throw new AssertionError("Falló la vista previa ambiental", err.get());
    }

    @Test
    @Order(23)
    void ingresoFacturaEncuentraSuBorderPaneDentroDeLaVentanaPrincipal() throws Exception {
        javafx.scene.layout.BorderPane rootFormulario = new javafx.scene.layout.BorderPane();
        javafx.scene.control.Button guardar = new javafx.scene.control.Button("Guardar");
        rootFormulario.setCenter(guardar);
        javafx.scene.layout.StackPane contenido = new javafx.scene.layout.StackPane(rootFormulario);
        javafx.scene.layout.BorderPane shell = new javafx.scene.layout.BorderPane();
        shell.setCenter(contenido);
        org.junit.jupiter.api.Assertions.assertSame(rootFormulario,
                IngresoMercaderiaController.encontrarRaizIngreso(guardar));
    }

    @Test
    @Order(9)
    void cargaFacturaViewSinErroresExpresion() throws Exception {
        // Regresion: promptText="$ ..." rompia el FXMLLoader (Invalid path en KeyPath).
        Object controller = cargar("/view/FacturaView.fxml");
        assertNotNull(controller, "controller FacturaController");
        java.lang.reflect.Field f = controller.getClass().getDeclaredField("txtDescuento");
        f.setAccessible(true);
        assertNotNull(f.get(controller), "txtDescuento cableado desde FXML");
    }

    @Test
    @Order(10)
    void cargaNotaVentaViewSinErroresExpresion() throws Exception {
        Object controller = cargar("/view/NotaVentaView.fxml");
        assertNotNull(controller, "controller NotaVentaController");
        java.lang.reflect.Field f = controller.getClass().getDeclaredField("txtDescuento");
        f.setAccessible(true);
        assertNotNull(f.get(controller), "txtDescuento cableado desde FXML");
    }

    @Test
    @Order(11)
    void cargaCajaViewConColumnaAccionesHistorial() throws Exception {
        Object controller = cargar("/view/CajaView.fxml");
        assertNotNull(controller, "controller CajaController");
        java.lang.reflect.Field f = controller.getClass().getDeclaredField("colHistAcciones");
        f.setAccessible(true);
        assertNotNull(f.get(controller), "colHistAcciones cableada desde FXML");
    }

    @Test
    @Order(12)
    void cargaPrestamoViewConTooltipsYEstilo() throws Exception {
        Object controller = cargar("/view/PrestamoView.fxml");
        assertNotNull(controller, "controller PrestamoController");
        java.lang.reflect.Field f = controller.getClass().getDeclaredField("tblPrestamos");
        f.setAccessible(true);
        assertNotNull(f.get(controller), "tblPrestamos cableada desde FXML");
        java.lang.reflect.Field acciones = controller.getClass().getDeclaredField("colAcciones");
        acciones.setAccessible(true);
        assertNotNull(acciones.get(controller), "colAcciones de eliminar cableada desde FXML");
        java.lang.reflect.Field f2 = controller.getClass().getDeclaredField("lblResumen");
        f2.setAccessible(true);
        assertNotNull(f2.get(controller), "lblResumen cableada desde FXML");
        java.lang.reflect.Field f3 = controller.getClass().getDeclaredField("tblIngresos");
        f3.setAccessible(true);
        assertNotNull(f3.get(controller), "tblIngresos cableada desde FXML");
        java.lang.reflect.Field f4 = controller.getClass().getDeclaredField("colIngMonto");
        f4.setAccessible(true);
        assertNotNull(f4.get(controller), "colIngMonto cableada desde FXML");
        java.lang.reflect.Field f5 = controller.getClass().getDeclaredField("paneIngresos");
        f5.setAccessible(true);
        assertNotNull(f5.get(controller), "paneIngresos cableada desde FXML");
        java.lang.reflect.Field f6 = controller.getClass().getDeclaredField("btnToggleIngresos");
        f6.setAccessible(true);
        assertNotNull(f6.get(controller), "btnToggleIngresos cableada desde FXML");
        AtomicReference<Throwable> err = new AtomicReference<>();
        CountDownLatch fin = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                var btn = (javafx.scene.control.Button) f6.get(controller);
                var pane = (javafx.scene.control.TitledPane) f5.get(controller);
                org.junit.jupiter.api.Assertions.assertEquals("Ingresos recientes", btn.getText(),
                        "rótulo del botón de ingresos recientes");
                org.junit.jupiter.api.Assertions.assertNotNull(btn.getTooltip(),
                        "tooltip instalado desde FXML (patrón <tooltip>)");
                org.junit.jupiter.api.Assertions.assertFalse(btn.getText().contains("javafx.scene"),
                        "el botón no debe mostrar la clase del tooltip");
                btn.fire();
                org.junit.jupiter.api.Assertions.assertFalse(pane.isVisible(), "panel oculto tras toggle");
                org.junit.jupiter.api.Assertions.assertFalse(pane.isManaged(), "panel no ocupa espacio tras toggle");
                btn.fire();
                org.junit.jupiter.api.Assertions.assertTrue(pane.isVisible(), "panel visible tras segundo toggle");
                org.junit.jupiter.api.Assertions.assertTrue(pane.isManaged(), "panel ocupa espacio tras segundo toggle");
            } catch (Throwable t) { err.set(t); } finally { fin.countDown(); }
        });
        org.junit.jupiter.api.Assertions.assertTrue(fin.await(60, TimeUnit.SECONDS));
        if (err.get() != null) throw new AssertionError("Toggle de ingresos recientes inválido", err.get());
    }

    @Test
    @Order(16)
    void factura_productoTemporalSeAgregaAlBorradorCalculandoIvaEncima() throws Exception {
        var controller = (FacturaController) cargar("/view/FacturaView.fxml");
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch fin = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                var boton = FacturaController.class.getDeclaredField("btnProductoTemporal"); boton.setAccessible(true);
                var accion = (javafx.scene.control.Button) boton.get(controller);
                assertNotNull(accion.getParent(), "Botón montado junto al buscador");
                String codigo = "TMP-" + java.util.UUID.randomUUID().toString();
                var d = controller.agregarTemporalFactura(codigo, "REPUESTO DE PRUEBA", 3, new java.math.BigDecimal("11.50"));
                org.junit.jupiter.api.Assertions.assertEquals(0, d.getInventarioId());
                var contexto = controller.contextoVendexi();
                org.junit.jupiter.api.Assertions.assertEquals(1, contexto.lineas.size());
                org.junit.jupiter.api.Assertions.assertEquals(3, contexto.lineas.get(0).cantidad);
                org.junit.jupiter.api.Assertions.assertFalse(contexto.lineas.get(0).codigo.contains("TEMPORAL"));
                // Precio ya sin IVA: sub = 3 x 11.50 = 34.50; iva = 15%; total = sub + iva
                var sub = FacturaController.class.getDeclaredField("lblSubtotal"); sub.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("34.50",
                        ((javafx.scene.control.Label) sub.get(controller)).getText());
                var iva = FacturaController.class.getDeclaredField("lblIva"); iva.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("5.18",
                        ((javafx.scene.control.Label) iva.get(controller)).getText());
                var total = FacturaController.class.getDeclaredField("lblTotal"); total.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("39.68", ((javafx.scene.control.Label) total.get(controller)).getText());
                org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                        () -> controller.agregarTemporalFactura(codigo.toLowerCase(), "OTRO", 1, java.math.BigDecimal.TEN));
            } catch (Throwable t) { error.set(t); } finally { fin.countDown(); }
        });
        org.junit.jupiter.api.Assertions.assertTrue(fin.await(60, TimeUnit.SECONDS));
        if (error.get() != null) throw new AssertionError("Producto temporal de factura inválido", error.get());
    }

    /** Simula el commit del doble clic en la celda de precio unitario (TableCell.commitEdit). */
    private static <S> void dispararPrecioCommit(javafx.scene.control.TableColumn<S, java.math.BigDecimal> col,
            javafx.scene.control.TableView<S> tabla, java.math.BigDecimal nuevo) {
        var posicion = new javafx.scene.control.TablePosition<S, java.math.BigDecimal>(tabla, 0, col);
        var evento = new javafx.scene.control.TableColumn.CellEditEvent<S, java.math.BigDecimal>(tabla, posicion,
                javafx.scene.control.TableColumn.<S, java.math.BigDecimal>editCommitEvent(), nuevo);
        col.getOnEditCommit().handle(evento);
    }

    @Test
    @Order(16)
    void factura_precioUnitarioEditableConDobleClicRecalculaTotales() throws Exception {
        var controller = (FacturaController) cargar("/view/FacturaView.fxml");
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch fin = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                var converter = new com.vendex.util.PrecioCeldaConverter();
                org.junit.jupiter.api.Assertions.assertNull(converter.fromString("abc"),
                        "texto no numérico no lanza excepción: devuelve null");
                org.junit.jupiter.api.Assertions.assertEquals(0, new java.math.BigDecimal("11.50")
                        .compareTo(converter.fromString("11,50")), "acepta coma decimal");
                org.junit.jupiter.api.Assertions.assertEquals("12.00", converter.toString(new java.math.BigDecimal("12")),
                        "la celda muestra 2 decimales");
                org.junit.jupiter.api.Assertions.assertTrue(
                        com.vendex.service.ProductoTemporalFactura.precioValido(new java.math.BigDecimal("10.500")));
                org.junit.jupiter.api.Assertions.assertFalse(
                        com.vendex.service.ProductoTemporalFactura.precioValido(new java.math.BigDecimal("10.555")));
                org.junit.jupiter.api.Assertions.assertFalse(
                        com.vendex.service.ProductoTemporalFactura.precioValido(java.math.BigDecimal.ZERO));

                String codigo = "TMP-" + java.util.UUID.randomUUID().toString();
                var d = controller.agregarTemporalFactura(codigo, "REPUESTO DE PRUEBA", 3, new java.math.BigDecimal("11.50"));

                var fTabla = FacturaController.class.getDeclaredField("tblDetalle"); fTabla.setAccessible(true);
                var tabla = (javafx.scene.control.TableView<com.vendex.model.FacturaDetalle>) fTabla.get(controller);
                var fCol = FacturaController.class.getDeclaredField("colPrecioUnitario"); fCol.setAccessible(true);
                var col = (javafx.scene.control.TableColumn<com.vendex.model.FacturaDetalle, java.math.BigDecimal>) fCol.get(controller);
                var fCant = FacturaController.class.getDeclaredField("colCantidad"); fCant.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertTrue(tabla.isEditable(), "tabla habilitada para edición");
                org.junit.jupiter.api.Assertions.assertNotNull(col.getOnEditCommit(), "editor de precio unitario cableado");
                org.junit.jupiter.api.Assertions.assertFalse(((javafx.scene.control.TableColumn<?, ?>) fCant.get(controller)).isEditable(),
                        "la columna cantidad no entra en modo edición");

                // 11.50 → 12.00 (precio sin IVA): subtotal 36.00, IVA 5.40, total 41.40
                dispararPrecioCommit(col, tabla, new java.math.BigDecimal("12.00"));
                org.junit.jupiter.api.Assertions.assertEquals(0, new java.math.BigDecimal("12.00").compareTo(d.getPrecioUnitario()),
                        "precio unitario actualizado");
                org.junit.jupiter.api.Assertions.assertEquals(0, new java.math.BigDecimal("36.00").compareTo(d.getPrecioTotal()),
                        "precio total = 3 × 12.00");
                var fSub = FacturaController.class.getDeclaredField("lblSubtotal"); fSub.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("36.00",
                        ((javafx.scene.control.Label) fSub.get(controller)).getText(), "subtotal recalculado");
                var fTotal = FacturaController.class.getDeclaredField("lblTotal"); fTotal.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("41.40",
                        ((javafx.scene.control.Label) fTotal.get(controller)).getText(), "total = sub + IVA, igual que el XML");
                var fIva = FacturaController.class.getDeclaredField("lblIva"); fIva.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("5.40",
                        ((javafx.scene.control.Label) fIva.get(controller)).getText(), "IVA 15% sobre el nuevo subtotal");

                // Precios inválidos: revertir silencioso (el modelo no cambia)
                dispararPrecioCommit(col, tabla, java.math.BigDecimal.ZERO);
                dispararPrecioCommit(col, tabla, null);
                org.junit.jupiter.api.Assertions.assertEquals(0, new java.math.BigDecimal("12.00").compareTo(d.getPrecioUnitario()),
                        "precio inválido no modifica el modelo");
            } catch (Throwable t) { error.set(t); } finally { fin.countDown(); }
        });
        org.junit.jupiter.api.Assertions.assertTrue(fin.await(60, TimeUnit.SECONDS));
        if (error.get() != null) throw new AssertionError("Edición de precio unitario en factura inválida", error.get());
    }

    @Test
    @Order(16)
    void proforma_precioUnitarioEditableConDobleClicRecalculaTotales() throws Exception {
        var controller = (NotaVentaController) cargar("/view/NotaVentaView.fxml");
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch fin = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                var fItems = NotaVentaController.class.getDeclaredField("itemsDetalle"); fItems.setAccessible(true);
                @SuppressWarnings("unchecked")
                var items = (javafx.collections.ObservableList<com.vendex.model.DetalleVenta>) fItems.get(controller);
                var d = new com.vendex.model.DetalleVenta(1, "P-1", "PIEZA DE PRUEBA", 2, new java.math.BigDecimal("10.00"));
                items.add(d);

                var fTabla = NotaVentaController.class.getDeclaredField("tblDetalle"); fTabla.setAccessible(true);
                var tabla = (javafx.scene.control.TableView<com.vendex.model.DetalleVenta>) fTabla.get(controller);
                var fCol = NotaVentaController.class.getDeclaredField("colPrecioUnitario"); fCol.setAccessible(true);
                var col = (javafx.scene.control.TableColumn<com.vendex.model.DetalleVenta, java.math.BigDecimal>) fCol.get(controller);
                var fCant = NotaVentaController.class.getDeclaredField("colCantidad"); fCant.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertTrue(tabla.isEditable(), "tabla habilitada para edición");
                org.junit.jupiter.api.Assertions.assertNotNull(col.getOnEditCommit(), "editor de precio unitario cableado");
                org.junit.jupiter.api.Assertions.assertFalse(((javafx.scene.control.TableColumn<?, ?>) fCant.get(controller)).isEditable(),
                        "la columna cantidad no entra en modo edición");

                // 10.00 → 12.50 sin IVA: subtotal y total = 25.00
                dispararPrecioCommit(col, tabla, new java.math.BigDecimal("12.50"));
                org.junit.jupiter.api.Assertions.assertEquals(0, new java.math.BigDecimal("12.50").compareTo(d.getPrecioUnitario()),
                        "precio unitario actualizado");
                org.junit.jupiter.api.Assertions.assertEquals(0, new java.math.BigDecimal("25.00").compareTo(d.getPrecioTotal()),
                        "precio total = 2 × 12.50");
                var fSub = NotaVentaController.class.getDeclaredField("lblSubtotal"); fSub.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("25.00",
                        ((javafx.scene.control.Label) fSub.get(controller)).getText(), "subtotal recalculado");
                var fTotal = NotaVentaController.class.getDeclaredField("lblTotal"); fTotal.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("25.00",
                        ((javafx.scene.control.Label) fTotal.get(controller)).getText(), "total sin IVA");

                // Con IVA 15%: iva 3.75, total 28.75
                var fChk = NotaVentaController.class.getDeclaredField("chkIva"); fChk.setAccessible(true);
                var chk = (javafx.scene.control.CheckBox) fChk.get(controller);
                chk.setSelected(true);
                chk.getOnAction().handle(new javafx.event.ActionEvent());
                var fIva = NotaVentaController.class.getDeclaredField("lblIva"); fIva.setAccessible(true);
                org.junit.jupiter.api.Assertions.assertEquals("3.75",
                        ((javafx.scene.control.Label) fIva.get(controller)).getText(), "IVA 15% recalculado");
                org.junit.jupiter.api.Assertions.assertEquals("28.75",
                        ((javafx.scene.control.Label) fTotal.get(controller)).getText(), "total con IVA");

                // Precio inválido: revertir silencioso
                dispararPrecioCommit(col, tabla, java.math.BigDecimal.ZERO);
                dispararPrecioCommit(col, tabla, null);
                org.junit.jupiter.api.Assertions.assertEquals(0, new java.math.BigDecimal("12.50").compareTo(d.getPrecioUnitario()),
                        "precio inválido no modifica el modelo");
            } catch (Throwable t) { error.set(t); } finally { fin.countDown(); }
        });
        org.junit.jupiter.api.Assertions.assertTrue(fin.await(60, TimeUnit.SECONDS));
        if (error.get() != null) throw new AssertionError("Edición de precio unitario en proforma inválida", error.get());
    }

    @Test
    @Order(16)
    void ingresoMercaderia_montaPanelStockNegativoEnLateralDerecho() throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch fin = new CountDownLatch(1);
        AtomicReference<javafx.stage.Stage> stageRef = new AtomicReference<>();
        AtomicReference<Object> controllerRef = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                var loader = new javafx.fxml.FXMLLoader(getClass().getResource("/view/IngresoMercaderiaView.fxml"));
                javafx.scene.Parent root = loader.load();
                controllerRef.set(loader.getController());
                var stage = new javafx.stage.Stage(); stage.setScene(new javafx.scene.Scene(root, 1100, 720));
                stageRef.set(stage); stage.show();
            } catch (Throwable t) { error.set(t); fin.countDown(); return; }
            Platform.runLater(() -> Platform.runLater(() -> {
                try {
                    Object controller = controllerRef.get();
                    stageRef.get().getScene().getRoot().applyCss();
                    stageRef.get().getScene().getRoot().layout();
                    java.lang.reflect.Field f = controller.getClass().getDeclaredField("stockNegativo");
                    f.setAccessible(true);
                    StockNegativoPane panel = (StockNegativoPane) f.get(controller);
                    assertNotNull(panel, "panel instanciado");
                    java.lang.reflect.Field div = controller.getClass().getDeclaredField("divisorioStock"); div.setAccessible(true);
                    var divisor = (javafx.scene.control.SplitPane) div.get(controller);
                    org.junit.jupiter.api.Assertions.assertSame(panel, divisor.getItems().get(1), "panel a la derecha del formulario");
                    org.junit.jupiter.api.Assertions.assertTrue(divisor.getDividerPositions()[0] > 0.5);
                    controller.getClass().getMethod("setCerrarAlGuardar", boolean.class).invoke(controller, true);
                    org.junit.jupiter.api.Assertions.assertEquals(1, divisor.getItems().size(), "Edición modal no muestra el panel global");
                    controller.getClass().getMethod("setCerrarAlGuardar", boolean.class).invoke(controller, false);
                    org.junit.jupiter.api.Assertions.assertEquals(2, divisor.getItems().size(), "Formulario principal recupera el panel");
                    java.lang.reflect.Field btnF = controller.getClass().getDeclaredField("btnTogglePanelStock");
                    btnF.setAccessible(true);
                    var btnToggle = (javafx.scene.control.Button) btnF.get(controller);
                    assertNotNull(btnToggle.getParent(), "botón de ocultar panel montado en el encabezado");
                    org.junit.jupiter.api.Assertions.assertEquals("Stock negativo", btnToggle.getText(),
                            "rótulo del botón de stock negativo");
                    org.junit.jupiter.api.Assertions.assertNotNull(btnToggle.getTooltip(),
                            "tooltip instalado desde FXML (patrón <tooltip>)");
                    org.junit.jupiter.api.Assertions.assertFalse(btnToggle.getText().contains("javafx.scene"),
                            "el botón no debe mostrar la clase del tooltip");
                    btnToggle.fire();
                    org.junit.jupiter.api.Assertions.assertEquals(1, divisor.getItems().size(), "toggle oculta el panel de stock negativo");
                    btnToggle.fire();
                    org.junit.jupiter.api.Assertions.assertEquals(2, divisor.getItems().size(), "segundo toggle vuelve a mostrar el panel");
                    org.junit.jupiter.api.Assertions.assertTrue(divisor.getDividerPositions()[0] > 0.5, "divider restablecido al mostrar");
                } catch (Throwable t) { error.set(t); }
                finally { stageRef.get().close(); fin.countDown(); }
            }));
        });
        org.junit.jupiter.api.Assertions.assertTrue(fin.await(60, TimeUnit.SECONDS));
        if (error.get() != null) throw new AssertionError("Panel lateral de stock negativo inválido", error.get());
    }

    @Test
    @Order(15)
    void chatWidget_muestraRolYBloqueoPorRespuesta() throws Exception {
        ChatWidgetController controller = (ChatWidgetController) cargar("/view/ChatWidget.fxml");
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                var estado = com.vendex.chatbot.GeminiChatbotService.EstadoIA.IA_ACTIVA;
                controller.agregarRespuesta(new com.vendex.chatbot.GeminiChatbotService.RespuestaChat(
                        "Stock real", estado, false, "VENTAS", java.util.List.of()));
                controller.agregarRespuesta(new com.vendex.chatbot.GeminiChatbotService.RespuestaChat(
                        "Licencia sin acceso", estado, false, null, java.util.List.of("FINANCIERO")));
                controller.agregarRespuesta(new com.vendex.chatbot.GeminiChatbotService.RespuestaChat(
                        "Hola", estado, false));
                controller.agregarRespuesta(new com.vendex.chatbot.GeminiChatbotService.RespuestaChat(
                        "Búsqueda local", com.vendex.chatbot.GeminiChatbotService.EstadoIA.SIN_API_KEY, true));
                java.lang.reflect.Field campo = ChatWidgetController.class.getDeclaredField("mensajesBox");
                campo.setAccessible(true);
                var mensajes = ((javafx.scene.layout.VBox) campo.get(controller)).getChildren();
                org.junit.jupiter.api.Assertions.assertEquals(4, mensajes.size());
                var venta = (javafx.scene.layout.VBox) ((javafx.scene.layout.HBox) mensajes.get(0)).getChildren().get(0);
                var bloqueo = (javafx.scene.layout.VBox) ((javafx.scene.layout.HBox) mensajes.get(1)).getChildren().get(0);
                org.junit.jupiter.api.Assertions.assertEquals("Rol IA: VENTAS",
                        ((javafx.scene.control.Label) venta.getChildren().get(0)).getText());
                org.junit.jupiter.api.Assertions.assertTrue(bloqueo.getChildren().get(0).getStyleClass().contains("mensaje-rol-bloqueado"));
                org.junit.jupiter.api.Assertions.assertTrue(((javafx.scene.control.Label) bloqueo.getChildren().get(0)).getText().contains("FINANCIERO"));
                for (int i = 2; i < 4; i++) {
                    var cuerpo = (javafx.scene.layout.VBox) ((javafx.scene.layout.HBox) mensajes.get(i)).getChildren().get(0);
                    org.junit.jupiter.api.Assertions.assertEquals(1, cuerpo.getChildren().size(), "Sin etiqueta de rol heredada");
                }
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        org.junit.jupiter.api.Assertions.assertTrue(latch.await(60, TimeUnit.SECONDS));
        if (error.get() != null) throw new AssertionError("Indicador de rol inválido", error.get());
    }

    @Test
    @Order(14)
    void cargaNotaCreditoSinPanelYConContextoParaMascota() throws Exception {
        Object controller = cargar("/view/NotaCreditoView.fxml");
        java.lang.reflect.Field f = controller.getClass().getDeclaredField("vendexi");
        f.setAccessible(true);
        org.junit.jupiter.api.Assertions.assertNull(f.get(controller), "Sin panel ni asistente propio en el formulario");
        DocumentoVendexi documento = (DocumentoVendexi) controller;
        org.junit.jupiter.api.Assertions.assertNull(documento.accionAgregarVendexi(), "NC no agrega referencias ajenas");
        AtomicReference<com.vendex.service.VendexiSugerenciaService.Contexto> ctx = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                ctx.set(documento.contextoVendexi());
                org.junit.jupiter.api.Assertions.assertFalse(ctx.get().clienteSeleccionado);
                java.lang.reflect.Field detalles = controller.getClass().getDeclaredField("detallesNc");
                detalles.setAccessible(true);
                @SuppressWarnings("unchecked")
                var lineas = (java.util.List<com.vendex.service.NotaCreditoService.DetalleNCInput>) detalles.get(controller);
                lineas.add(new com.vendex.service.NotaCreditoService.DetalleNCInput(7, 9, "NC-7", "FILTRO",
                        new java.math.BigDecimal("2"), new java.math.BigDecimal("12.50")));
                ctx.set(documento.contextoVendexi());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        org.junit.jupiter.api.Assertions.assertTrue(latch.await(60, TimeUnit.SECONDS));
        if (error.get() != null) throw new AssertionError("Contexto NC inválido", error.get());
        org.junit.jupiter.api.Assertions.assertEquals("nota_credito", ctx.get().modulo);
        org.junit.jupiter.api.Assertions.assertEquals(1, ctx.get().lineas.size());
        org.junit.jupiter.api.Assertions.assertEquals(7, ctx.get().lineas.get(0).inventarioId);
        org.junit.jupiter.api.Assertions.assertEquals(2, ctx.get().lineas.get(0).cantidad);
        org.junit.jupiter.api.Assertions.assertEquals(new java.math.BigDecimal("12.50"), ctx.get().lineas.get(0).precio);
    }

    @Test
    @Order(13)
    void formulariosSinPanelesVendexiIncrustados() throws Exception {
        AtomicReference<Throwable> err = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                for (String ruta : new String[]{"/view/FacturaView.fxml", "/view/NotaVentaView.fxml", "/view/NotaCreditoView.fxml"}) {
                    var loader = new javafx.fxml.FXMLLoader(getClass().getResource(ruta));
                    javafx.scene.Parent raiz = loader.load();
                    org.junit.jupiter.api.Assertions.assertTrue(loader.getController() instanceof DocumentoVendexi);
                    org.junit.jupiter.api.Assertions.assertFalse(contienePanelVendexi(raiz), ruta);
                }
            } catch (Throwable t) {
                err.set(t);
            } finally {
                latch.countDown();
            }
        });
        org.junit.jupiter.api.Assertions.assertTrue(latch.await(60, TimeUnit.SECONDS), "timeout cargando formularios");
        if (err.get() != null) {
            throw new AssertionError("Formulario sin panel inválido", err.get());
        }
    }

    @Test
    @Order(14)
    void cargaUbicacionPercheroViewConBotonesReubicados() throws Exception {
        Object controller = cargar("/view/UbicacionPercheroView.fxml");
        assertNotNull(controller, "controller UbicacionPercheroController");
        for (String campo : new String[]{"cmbPerchero", "btnNuevoPerchero", "btnEliminarPerchero", "btnNuevaSeccion"}) {
            java.lang.reflect.Field f = controller.getClass().getDeclaredField(campo);
            f.setAccessible(true);
            assertNotNull(f.get(controller), campo + " cableado desde FXML");
        }
    }

    private static java.lang.reflect.Field campo(Object controller, String nombre) throws NoSuchFieldException {
        Class<?> tipo = controller.getClass();
        while (tipo != null) {
            try {
                return tipo.getDeclaredField(nombre);
            } catch (NoSuchFieldException e) {
                tipo = tipo.getSuperclass();
            }
        }
        throw new NoSuchFieldException(nombre);
    }

    @Test
    @Order(24)
    void cargaHistorialProformaViewConPaginacionYTabla() throws Exception {
        Object controller = cargar("/view/HistorialProformaView.fxml");
        assertNotNull(controller, "controller HistorialProformaController");
        for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                "lblPaginaInfo", "lblTotales", "btnReimprimir",
                "btnExportarExcel", "btnExportarPdf"}) {
            java.lang.reflect.Field f = campo(controller, campo);
            f.setAccessible(true);
            assertNotNull(f.get(controller), campo + " cableado desde el reporte base");
        }
        java.lang.reflect.Field f = campo(controller, "tblReporte");
        f.setAccessible(true);
        javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
        org.junit.jupiter.api.Assertions.assertEquals(9, tabla.getColumns().size(),
                "columnas definidas por HistorialProformaController");
    }

    @Test
    @Order(25)
    void cargaReportesHomeViewConSecciones() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS", "REPORTE_COMPRAS", "REPORTE_INVENTARIO",
                "REPORTE_FINANCIERO", "REPORTE_TRIBUTARIO", "REPORTE_AUDITORIA"));
        try {
            Object controller = cargar("/view/ReportesHomeView.fxml");
            assertNotNull(controller, "controller ReportesHomeController");
            java.lang.reflect.Field f = controller.getClass().getDeclaredField("contenedorSecciones");
            f.setAccessible(true);
            Object contenedor = f.get(controller);
            assertNotNull(contenedor, "contenedorSecciones cableado desde FXML");
            javafx.scene.layout.VBox secciones = (javafx.scene.layout.VBox) contenedor;
            org.junit.jupiter.api.Assertions.assertEquals(8, secciones.getChildren().size(),
                    "secciones visibles: Dashboards, Ventas, Compras, Inventario, Financiero, Tributario, Auditoría y Alertas");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(26)
    void centroReportesOcultaSeccionesSinPermiso() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("BODEGUERO");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_INVENTARIO", "REPORTE_COMPRAS"));
        try {
            Object controller = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field f = controller.getClass().getDeclaredField("contenedorSecciones");
            f.setAccessible(true);
            javafx.scene.layout.VBox secciones = (javafx.scene.layout.VBox) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(3, secciones.getChildren().size(),
                    "BODEGUERO ve Compras, Inventario y Alertas");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(27)
    void cargaCierreCajaViewConFiltrosYExportacion() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_FINANCIERO"));
        try {
            Object controller = cargar("/view/CierreCajaView.fxml");
            assertNotNull(controller, "controller CierreCajaController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte base");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(11, tabla.getColumns().size(),
                    "columnas definidas por CierreCajaController");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(28)
    void cargaComprobanteEstadoViewConFiltrosTributarios() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_TRIBUTARIO"));
        try {
            Object controller = cargar("/view/ComprobanteEstadoView.fxml");
            assertNotNull(controller, "controller ComprobanteEstadoController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbTipo", "cmbEstado"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(7, tabla.getColumns().size(),
                    "columnas definidas por ComprobanteEstadoController");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(29)
    void cargaResumenIvaViewConColumnasMensuales() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_TRIBUTARIO"));
        try {
            Object controller = cargar("/view/ResumenIvaView.fxml");
            assertNotNull(controller, "controller ResumenIvaController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte base");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(9, tabla.getColumns().size(),
                    "columnas definidas por ResumenIvaController");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_ANO, preset,
                    "el reporte abre con el año en curso");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(30)
    void cargaRetencionReporteViewConColumnasEmitidas() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_TRIBUTARIO"));
        try {
            Object controller = cargar("/view/RetencionReporteView.fxml");
            assertNotNull(controller, "controller RetencionReporteController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbTipo"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(9, tabla.getColumns().size(),
                    "columnas definidas por RetencionReporteController");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(31)
    void cargaAnexoContadorViewConAccionDeCuatroHojas() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_TRIBUTARIO"));
        try {
            Object controller = cargar("/view/AnexoContadorView.fxml");
            assertNotNull(controller, "controller AnexoContadorController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "btnExportarContador"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(4, tabla.getColumns().size(),
                    "columnas de vista previa del anexo del contador");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(32)
    void cargaAntiguedadSaldoViewConCorteYRangos() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_FINANCIERO"));
        try {
            Object controller = cargar("/view/AntiguedadSaldoView.fxml");
            assertNotNull(controller, "controller AntiguedadSaldoController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbTipo", "dpCorte"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(8, tabla.getColumns().size(),
                    "columnas: identificación, tercero y cinco rangos con total");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.HOY, preset,
                    "la antigüedad abre con corte de hoy");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(33)
    void cargaEstadoCuentaViewConTerceroYMovimientos() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_FINANCIERO"));
        try {
            Object controller = cargar("/view/EstadoCuentaView.fxml");
            assertNotNull(controller, "controller EstadoCuentaController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbTipo", "cmbTercero"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(7, tabla.getColumns().size(),
                    "columnas: fecha, tipo, documento, descripción, cargo, abono y saldo");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_ANO,
                    preset, "el estado de cuenta abre con el año en curso");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(34)
    void cargaStockValorizadoViewConAgrupacionYColumnas() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_INVENTARIO"));
        try {
            Object controller = cargar("/view/StockValorizadoView.fxml");
            assertNotNull(controller, "controller StockValorizadoController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbAgrupacion"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field fc = campo(controller, "cmbAgrupacion");
            fc.setAccessible(true);
            javafx.scene.control.ComboBox<?> agrupacion =
                    (javafx.scene.control.ComboBox<?>) fc.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(4, agrupacion.getItems().size(),
                    "agrupaciones: producto, marca, grupo y sucursal");
            org.junit.jupiter.api.Assertions.assertEquals("Producto",
                    String.valueOf(agrupacion.getValue()), "abre agrupado por producto");

            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(9, tabla.getColumns().size(),
                    "columnas: código, descripción, marca, grupo, sucursal, lotes, stock, costo y valor");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.HOY, preset,
                    "el stock valorizado es una foto de hoy");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(35)
    void cargaKardexViewConProductoYColumnas() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_INVENTARIO"));
        try {
            Object controller = cargar("/view/KardexView.fxml");
            assertNotNull(controller, "controller KardexController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbProducto"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(7, tabla.getColumns().size(),
                    "columnas: fecha, tipo, documento, descripción, entrada, salida y saldo");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_ANO,
                    preset, "el Kardex abre con el año en curso");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(36)
    void cargaReposicionSugeridaViewConFiltrosYColumnas() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_INVENTARIO"));
        try {
            Object controller = cargar("/view/ReposicionSugeridaView.fxml");
            assertNotNull(controller, "controller ReposicionSugeridaController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "spnMinimo", "cmbDias", "cmbAgrupacion"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(11, tabla.getColumns().size(),
                    "columnas de reposición sugerida");

            java.lang.reflect.Field fs = campo(controller, "spnMinimo");
            fs.setAccessible(true);
            javafx.scene.control.Spinner<?> minimo =
                    (javafx.scene.control.Spinner<?>) fs.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(5, minimo.getValue(),
                    "mínimo por defecto: 5 unidades");

            java.lang.reflect.Field fd = campo(controller, "cmbDias");
            fd.setAccessible(true);
            javafx.scene.control.ComboBox<?> dias =
                    (javafx.scene.control.ComboBox<?>) fd.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(30, dias.getValue(),
                    "ventana de ventas por defecto: 30 días");

            java.lang.reflect.Field fa = campo(controller, "cmbAgrupacion");
            fa.setAccessible(true);
            javafx.scene.control.ComboBox<?> agrupacion =
                    (javafx.scene.control.ComboBox<?>) fa.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals("Proveedor",
                    String.valueOf(agrupacion.getValue()),
                    "abre agrupado por proveedor habitual");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(37)
    void cargaProductosSinRotacionViewConSelectorYColumnas() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_INVENTARIO"));
        try {
            Object controller = cargar("/view/ProductosSinRotacionView.fxml");
            assertNotNull(controller, "controller ProductosSinRotacionController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbDias"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(8, tabla.getColumns().size(),
                    "columnas: código, descripción, proveedor, sucursal, lotes, stock, costo unit. y costo inmovilizado");

            java.lang.reflect.Field fd = campo(controller, "cmbDias");
            fd.setAccessible(true);
            javafx.scene.control.ComboBox<?> dias =
                    (javafx.scene.control.ComboBox<?>) fd.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(
                    java.util.List.of(60, 90, 180), dias.getItems(),
                    "selector de días sin ventas: 60, 90 y 180");
            org.junit.jupiter.api.Assertions.assertEquals(90, dias.getValue(),
                    "ventana por defecto: 90 días");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.HOY, preset,
                    "productos sin rotación es una foto de hoy");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(38)
    void cargaClasificacionAbcViewConMetricasYUmbrales() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_INVENTARIO"));
        try {
            Object controller = cargar("/view/ClasificacionAbcView.fxml");
            assertNotNull(controller, "controller ClasificacionAbcController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbMetrica", "spnUmbralA", "spnUmbralB"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(8, tabla.getColumns().size(),
                    "columnas: clase, código, descripción, unidades, venta, participación, acumulado y utilidad");

            java.lang.reflect.Field fm = campo(controller, "cmbMetrica");
            fm.setAccessible(true);
            javafx.scene.control.ComboBox<?> metrica =
                    (javafx.scene.control.ComboBox<?>) fm.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(2, metrica.getItems().size(),
                    "dueño puede ordenar por venta o utilidad");
            org.junit.jupiter.api.Assertions.assertEquals("Venta",
                    String.valueOf(metrica.getValue()), "abre ordenado por venta");

            java.lang.reflect.Field fa = campo(controller, "spnUmbralA");
            fa.setAccessible(true);
            javafx.scene.control.Spinner<?> umbralA =
                    (javafx.scene.control.Spinner<?>) fa.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(80, umbralA.getValue(),
                    "umbral A por defecto: 80 %");

            java.lang.reflect.Field fb = campo(controller, "spnUmbralB");
            fb.setAccessible(true);
            javafx.scene.control.Spinner<?> umbralB =
                    (javafx.scene.control.Spinner<?>) fb.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(15, umbralB.getValue(),
                    "umbral B por defecto: siguiente 15 %");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_ANO,
                    preset, "la clasificación ABC abre con el año en curso");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(39)
    void clasificacionAbcOcultaUtilidadSinRolDueno() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(2);
        u.setRol("VENDEDOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_INVENTARIO"));
        try {
            Object controller = cargar("/view/ClasificacionAbcView.fxml");
            assertNotNull(controller, "controller ClasificacionAbcController");

            java.lang.reflect.Field fm = campo(controller, "cmbMetrica");
            fm.setAccessible(true);
            javafx.scene.control.ComboBox<?> metrica =
                    (javafx.scene.control.ComboBox<?>) fm.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(1, metrica.getItems().size(),
                    "sin rol dueño solo se ordena por venta");
            org.junit.jupiter.api.Assertions.assertEquals("Venta",
                    String.valueOf(metrica.getValue()), "métrica forzada a venta");

            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(7, tabla.getColumns().size(),
                    "sin rol dueño no se muestra la columna de utilidad");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(40)
    void cargaVentasProductoViewConAgrupacionYRanking() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS"));
        try {
            Object controller = cargar("/view/VentasProductoView.fxml");
            assertNotNull(controller, "controller VentasProductoController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbAgrupacion", "cmbOrden"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(5, tabla.getColumns().size(),
                    "columnas: #, código, descripción, unidades y venta");

            java.lang.reflect.Field fa = campo(controller, "cmbAgrupacion");
            fa.setAccessible(true);
            javafx.scene.control.ComboBox<?> agrupacion =
                    (javafx.scene.control.ComboBox<?>) fa.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(3, agrupacion.getItems().size(),
                    "agrupaciones: producto, marca y grupo");
            org.junit.jupiter.api.Assertions.assertEquals("Producto",
                    String.valueOf(agrupacion.getValue()), "abre agrupado por producto");

            java.lang.reflect.Field fo = campo(controller, "cmbOrden");
            fo.setAccessible(true);
            javafx.scene.control.ComboBox<?> orden =
                    (javafx.scene.control.ComboBox<?>) fo.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(2, orden.getItems().size(),
                    "ranking: más vendidos y menos vendidos");
            org.junit.jupiter.api.Assertions.assertEquals("Más vendidos",
                    String.valueOf(orden.getValue()), "abre con los más vendidos");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_MES,
                    preset, "ventas por producto abre con el mes en curso");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(41)
    void cargaVentasClienteViewConRankingYUltimaCompra() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS"));
        try {
            Object controller = cargar("/view/VentasClienteView.fxml");
            assertNotNull(controller, "controller VentasClienteController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbOrden"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(8, tabla.getColumns().size(),
                    "columnas: #, cliente, identificación, facturas, venta, ticket, última compra y días");

            java.lang.reflect.Field fo = campo(controller, "cmbOrden");
            fo.setAccessible(true);
            javafx.scene.control.ComboBox<?> orden =
                    (javafx.scene.control.ComboBox<?>) fo.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(2, orden.getItems().size(),
                    "órdenes: mejores clientes y más tiempo sin comprar");
            org.junit.jupiter.api.Assertions.assertEquals("Mejores clientes",
                    String.valueOf(orden.getValue()), "abre con el ranking de mejores clientes");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_MES,
                    preset, "ventas por cliente abre con el mes en curso");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(42)
    void cargaVentasVendedorViewConRankingYMetas() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS"));
        try {
            Object controller = cargar("/view/VentasVendedorView.fxml");
            assertNotNull(controller, "controller VentasVendedorController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "tblMetas", "lblResumenMetas"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(5, tabla.getColumns().size(),
                    "columnas: #, vendedor, facturas, venta neta y ticket");

            java.lang.reflect.Field fm = campo(controller, "tblMetas");
            fm.setAccessible(true);
            javafx.scene.control.TableView<?> metas = (javafx.scene.control.TableView<?>) fm.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(8, metas.getColumns().size(),
                    "metas: entidad, tipo, período, ventas, objetivo, faltante, avance y estado");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_MES,
                    preset, "ventas por vendedor abre con el mes en curso");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(43)
    void cargaUtilidadMargenViewConModosYExportacion() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS", "REPORTE_FINANCIERO"));
        try {
            Object controller = cargar("/view/UtilidadMargenView.fxml");
            assertNotNull(controller, "controller UtilidadMargenController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbModo"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(8, tabla.getColumns().size(),
                    "por producto: #, código, descripción, unidades, venta, costo, utilidad y margen %");

            java.lang.reflect.Field fm = campo(controller, "cmbModo");
            fm.setAccessible(true);
            javafx.scene.control.ComboBox<?> modo =
                    (javafx.scene.control.ComboBox<?>) fm.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(2, modo.getItems().size(),
                    "modos: por producto y por factura");
            org.junit.jupiter.api.Assertions.assertEquals("Producto", String.valueOf(modo.getValue()),
                    "abre por producto");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_MES,
                    preset, "utilidad y margen abre con el mes en curso");

            // Cambiar a modo por factura: se reconstruyen las columnas (9 columnas).
            java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicReference<Throwable> error =
                    new java.util.concurrent.atomic.AtomicReference<>();
            Platform.runLater(() -> {
                try {
                    @SuppressWarnings("unchecked")
                    javafx.scene.control.ComboBox<Object> combo =
                            (javafx.scene.control.ComboBox<Object>) fm.get(controller);
                    combo.setValue(combo.getItems().get(1));
                    if (combo.getOnAction() != null) {
                        combo.getOnAction().handle(new javafx.event.ActionEvent());
                    }
                } catch (Throwable t) {
                    error.set(t);
                } finally {
                    latch.countDown();
                }
            });
            org.junit.jupiter.api.Assertions.assertTrue(latch.await(5, TimeUnit.SECONDS),
                    "cambio de modo en el hilo FX");
            if (error.get() != null) throw new AssertionError("cambio de modo falló", error.get());
            org.junit.jupiter.api.Assertions.assertEquals(9, tabla.getColumns().size(),
                    "por factura: #, comprobante, fecha, cliente, unidades, venta, costo, utilidad y margen %");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(44)
    void utilidadMargenSoloVisibleYAccesibleParaDueno() throws Exception {
        // Un rol operativo con REPORTE_FINANCIERO (como CAJERO por defecto) no ve ni accede.
        com.vendex.model.Usuario cajero = new com.vendex.model.Usuario();
        cajero.setId(2);
        cajero.setRol("CAJERO");
        com.vendex.util.SesionActual.setUsuarioForTest(cajero);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS", "REPORTE_FINANCIERO"));
        try {
            org.junit.jupiter.api.Assertions.assertFalse(
                    com.vendex.util.PermisosReporte.puedeVerUtilidadYMargen(),
                    "CAJERO no es dueño/administrador");
            Object controller = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field f = controller.getClass().getDeclaredField("contenedorSecciones");
            f.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) f.get(controller);
            org.junit.jupiter.api.Assertions.assertFalse(contieneTexto(secciones, "Utilidad y margen"),
                    "tarjeta oculta para roles que no son dueño/administrador");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }

        // Dueño/administrador sin REPORTE_FINANCIERO tampoco accede.
        com.vendex.model.Usuario admin = new com.vendex.model.Usuario();
        admin.setId(1);
        admin.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(admin);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS"));
        try {
            org.junit.jupiter.api.Assertions.assertFalse(
                    com.vendex.util.PermisosReporte.puedeVerUtilidadYMargen(),
                    "requiere el permiso REPORTE_FINANCIERO del paso 2");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }

        // Dueño/administrador con REPORTE_FINANCIERO sí ve la tarjeta.
        com.vendex.util.SesionActual.setUsuarioForTest(admin);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS", "REPORTE_FINANCIERO"));
        try {
            org.junit.jupiter.api.Assertions.assertTrue(
                    com.vendex.util.PermisosReporte.puedeVerUtilidadYMargen(),
                    "dueño/administrador con REPORTE_FINANCIERO");
            Object controller = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field f = controller.getClass().getDeclaredField("contenedorSecciones");
            f.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) f.get(controller);
            org.junit.jupiter.api.Assertions.assertTrue(contieneTexto(secciones, "Utilidad y margen"),
                    "tarjeta visible para dueño/administrador");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(45)
    void cargaComprasProveedorViewConFiltrosYExportacion() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_COMPRAS"));
        try {
            Object controller = cargar("/view/ComprasProveedorView.fxml");
            assertNotNull(controller, "controller ComprasProveedorController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(7, tabla.getColumns().size(),
                    "compras por proveedor: #, proveedor, identificación, facturas, monto, crédito y última compra");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_MES,
                    preset, "compras por proveedor abre con el mes en curso");

            Object home = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field fh = home.getClass().getDeclaredField("contenedorSecciones");
            fh.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) fh.get(home);
            org.junit.jupiter.api.Assertions.assertTrue(contieneTexto(secciones, "Compras por proveedor"),
                    "tarjeta visible en la sección Compras");
            org.junit.jupiter.api.Assertions.assertTrue(contieneTexto(secciones, "Evolución de costos"),
                    "tarjeta de evolución de costos visible en Compras");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(46)
    void cargaEvolucionCostosViewConModosYResumen() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_COMPRAS"));
        try {
            Object controller = cargar("/view/EvolucionCostosView.fxml");
            assertNotNull(controller, "controller EvolucionCostosController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbModo"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(10, tabla.getColumns().size(),
                    "resumen: #, código, descripción, costo actual, anterior, variación $, %, última compra, último costo y compras");

            java.lang.reflect.Field fm = campo(controller, "cmbModo");
            fm.setAccessible(true);
            javafx.scene.control.ComboBox<?> modo =
                    (javafx.scene.control.ComboBox<?>) fm.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(2, modo.getItems().size(),
                    "modos: resumen por producto e historial de compras");
            org.junit.jupiter.api.Assertions.assertEquals("Resumen por producto", String.valueOf(modo.getValue()),
                    "abre con el resumen por producto");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_MES,
                    preset, "evolución de costos abre con el mes en curso");

            // Cambiar a historial de compras: se reconstruyen las columnas (11 columnas).
            java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicReference<Throwable> error =
                    new java.util.concurrent.atomic.AtomicReference<>();
            Platform.runLater(() -> {
                try {
                    @SuppressWarnings("unchecked")
                    javafx.scene.control.ComboBox<Object> combo =
                            (javafx.scene.control.ComboBox<Object>) fm.get(controller);
                    combo.setValue(combo.getItems().get(1));
                    if (combo.getOnAction() != null) {
                        combo.getOnAction().handle(new javafx.event.ActionEvent());
                    }
                } catch (Throwable t) {
                    error.set(t);
                } finally {
                    latch.countDown();
                }
            });
            org.junit.jupiter.api.Assertions.assertTrue(latch.await(5, TimeUnit.SECONDS),
                    "cambio de modo en el hilo FX");
            if (error.get() != null) throw new AssertionError("cambio de modo falló", error.get());
            org.junit.jupiter.api.Assertions.assertEquals(11, tabla.getColumns().size(),
                    "historial: #, fecha, código, descripción, proveedor, factura, cantidad, costo unitario, anterior, variación $ y %");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }

        // Sin REPORTE_COMPRAS no se ve ni se puede abrir (permiso de categoría Compras).
        com.vendex.model.Usuario vendedor = new com.vendex.model.Usuario();
        vendedor.setId(2);
        vendedor.setRol("VENDEDOR");
        com.vendex.util.SesionActual.setUsuarioForTest(vendedor);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS"));
        try {
            org.junit.jupiter.api.Assertions.assertFalse(
                    com.vendex.util.PermisosReporte.puedeVerCompras(),
                    "sin REPORTE_COMPRAS no puede ver reportes de compras");
            Object home = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field fh = home.getClass().getDeclaredField("contenedorSecciones");
            fh.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) fh.get(home);
            org.junit.jupiter.api.Assertions.assertFalse(contieneTexto(secciones, "Compras por proveedor"),
                    "tarjeta oculta sin REPORTE_COMPRAS");
            org.junit.jupiter.api.Assertions.assertFalse(contieneTexto(secciones, "Evolución de costos"),
                    "tarjeta de evolución oculta sin REPORTE_COMPRAS");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(47)
    void cargaPrestamosCuotasViewConModosYCorte() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("CONTADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_FINANCIERO"));
        try {
            Object controller = cargar("/view/PrestamosCuotasView.fxml");
            assertNotNull(controller, "controller PrestamosCuotasController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbModo", "dpCorte"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(14, tabla.getColumns().size(),
                    "préstamos: entidad, estado, principal, tasa, periodicidad, cuota, pagadas, pendientes, saldo, próx. cuota, próx. vencimiento, falta próx., vencidas y por vencer");

            java.lang.reflect.Field fm = campo(controller, "cmbModo");
            fm.setAccessible(true);
            javafx.scene.control.ComboBox<?> modo =
                    (javafx.scene.control.ComboBox<?>) fm.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(2, modo.getItems().size(),
                    "modos: préstamos y cuotas pendientes");
            org.junit.jupiter.api.Assertions.assertEquals("Préstamos", String.valueOf(modo.getValue()),
                    "abre con el listado de préstamos");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.HOY,
                    preset, "préstamos y cuotas abre con el corte de hoy");

            java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicReference<Throwable> error =
                    new java.util.concurrent.atomic.AtomicReference<>();
            Platform.runLater(() -> {
                try {
                    @SuppressWarnings("unchecked")
                    javafx.scene.control.ComboBox<Object> combo =
                            (javafx.scene.control.ComboBox<Object>) fm.get(controller);
                    combo.setValue(combo.getItems().get(1));
                    if (combo.getOnAction() != null) {
                        combo.getOnAction().handle(new javafx.event.ActionEvent());
                    }
                } catch (Throwable t) {
                    error.set(t);
                } finally {
                    latch.countDown();
                }
            });
            org.junit.jupiter.api.Assertions.assertTrue(latch.await(5, TimeUnit.SECONDS),
                    "cambio de modo en el hilo FX");
            if (error.get() != null) throw new AssertionError("cambio de modo falló", error.get());
            org.junit.jupiter.api.Assertions.assertEquals(9, tabla.getColumns().size(),
                    "cuotas: entidad, préstamo, cuota, vencimiento, monto, pagado, falta, estado y situación");

            Object home = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field fh = home.getClass().getDeclaredField("contenedorSecciones");
            fh.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) fh.get(home);
            org.junit.jupiter.api.Assertions.assertTrue(contieneTexto(secciones, "Préstamos y cuotas"),
                    "tarjeta visible en la sección Financiero");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }

        com.vendex.model.Usuario vendedor = new com.vendex.model.Usuario();
        vendedor.setId(2);
        vendedor.setRol("VENDEDOR");
        com.vendex.util.SesionActual.setUsuarioForTest(vendedor);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS"));
        try {
            org.junit.jupiter.api.Assertions.assertFalse(
                    com.vendex.util.PermisosReporte.puedeVerFinanciero(),
                    "sin REPORTE_FINANCIERO no puede ver préstamos y cuotas");
            Object home = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field fh = home.getClass().getDeclaredField("contenedorSecciones");
            fh.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) fh.get(home);
            org.junit.jupiter.api.Assertions.assertFalse(contieneTexto(secciones, "Préstamos y cuotas"),
                    "tarjeta oculta sin REPORTE_FINANCIERO");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    @Test
    @Order(48)
    void cargaFlujoCajaViewConFiltrosYExportacion() throws Exception {
        com.vendex.model.Usuario u = new com.vendex.model.Usuario();
        u.setId(1);
        u.setRol("CONTADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(u);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_FINANCIERO"));
        try {
            Object controller = cargar("/view/FlujoCajaView.fxml");
            assertNotNull(controller, "controller FlujoCajaController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte base");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(10, tabla.getColumns().size(),
                    "fecha, sesión, tipo, rubro, descripción, referencia, ingreso, egreso, saldo y usuario");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_MES,
                    preset, "flujo de caja abre en el mes en curso");

            org.junit.jupiter.api.Assertions.assertEquals("/view/FlujoCajaView.fxml",
                    com.vendex.util.CatalogoVistas.rutaDe("Flujo de caja"));

            Object home = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field fh = home.getClass().getDeclaredField("contenedorSecciones");
            fh.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) fh.get(home);
            org.junit.jupiter.api.Assertions.assertTrue(contieneTexto(secciones, "Flujo de caja"),
                    "tarjeta visible en la sección Financiero");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }

        com.vendex.model.Usuario vendedor = new com.vendex.model.Usuario();
        vendedor.setId(2);
        vendedor.setRol("VENDEDOR");
        com.vendex.util.SesionActual.setUsuarioForTest(vendedor);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_VENTAS"));
        try {
            org.junit.jupiter.api.Assertions.assertFalse(
                    com.vendex.util.PermisosReporte.puedeVerFinanciero(),
                    "sin REPORTE_FINANCIERO no puede ver el flujo de caja");
            Object home = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field fh = home.getClass().getDeclaredField("contenedorSecciones");
            fh.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) fh.get(home);
            org.junit.jupiter.api.Assertions.assertFalse(contieneTexto(secciones, "Flujo de caja"),
                    "tarjeta oculta sin REPORTE_FINANCIERO");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }


    @Test
    @Order(49)
    void cargaAuditoriaViewConFiltrosYExportacion() throws Exception {
        com.vendex.model.Usuario admin = new com.vendex.model.Usuario();
        admin.setId(1);
        admin.setRol("ADMINISTRADOR");
        com.vendex.util.SesionActual.setUsuarioForTest(admin);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_AUDITORIA"));
        try {
            Object controller = cargar("/view/AuditoriaView.fxml");
            assertNotNull(controller, "controller AuditoriaController");
            for (String campo : new String[]{"tblReporte", "txtBuscar", "dpDesde", "dpHasta",
                    "cmbPreset", "cmbSucursal", "cmbPageSize", "btnAnterior", "btnSiguiente",
                    "lblPaginaInfo", "lblTotales", "btnExportarExcel", "btnExportarPdf",
                    "cmbUsuario", "cmbAccion", "cmbModulo", "chkDenegados"}) {
                java.lang.reflect.Field f = campo(controller, campo);
                f.setAccessible(true);
                assertNotNull(f.get(controller), campo + " cableado desde el reporte");
            }
            java.lang.reflect.Field f = campo(controller, "tblReporte");
            f.setAccessible(true);
            javafx.scene.control.TableView<?> tabla = (javafx.scene.control.TableView<?>) f.get(controller);
            org.junit.jupiter.api.Assertions.assertEquals(7, tabla.getColumns().size(),
                    "fecha y hora, usuario, acción, módulo, resultado, detalle y sucursal");

            java.lang.reflect.Field fp = campo(controller, "cmbPreset");
            fp.setAccessible(true);
            Object preset = ((javafx.scene.control.ComboBox<?>) fp.get(controller)).getValue();
            org.junit.jupiter.api.Assertions.assertEquals(com.vendex.reportes.PresetFecha.ESTE_ANO,
                    preset, "auditoría abre en el año en curso");

            org.junit.jupiter.api.Assertions.assertEquals("/view/AuditoriaView.fxml",
                    com.vendex.util.CatalogoVistas.rutaDe("Auditoría"));
            org.junit.jupiter.api.Assertions.assertTrue(
                    com.vendex.util.PermisosReporte.puedeVerAuditoria(),
                    "dueño/administrador con REPORTE_AUDITORIA");

            Object home = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field fh = home.getClass().getDeclaredField("contenedorSecciones");
            fh.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) fh.get(home);
            org.junit.jupiter.api.Assertions.assertTrue(contieneTexto(secciones, "Auditoría de acciones"),
                    "tarjeta visible en la sección Auditoría");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }

        com.vendex.model.Usuario vendedor = new com.vendex.model.Usuario();
        vendedor.setId(2);
        vendedor.setRol("VENDEDOR");
        com.vendex.util.SesionActual.setUsuarioForTest(vendedor);
        com.vendex.util.SesionActual.setPermisosForTest(java.util.Set.of(
                "REPORTE_VER", "REPORTE_AUDITORIA"));
        try {
            org.junit.jupiter.api.Assertions.assertFalse(
                    com.vendex.util.PermisosReporte.puedeVerAuditoria(),
                    "un vendedor con el permiso no puede ver la auditoría");
            Object home = cargar("/view/ReportesHomeView.fxml");
            java.lang.reflect.Field fh = home.getClass().getDeclaredField("contenedorSecciones");
            fh.setAccessible(true);
            javafx.scene.Node secciones = (javafx.scene.Node) fh.get(home);
            org.junit.jupiter.api.Assertions.assertFalse(contieneTexto(secciones, "Auditoría de acciones"),
                    "tarjeta oculta para no dueño/administrador");
        } finally {
            com.vendex.util.SesionActual.cerrar();
        }
    }

    private boolean contieneTexto(javafx.scene.Node nodo, String texto) {
        if (nodo instanceof javafx.scene.control.Label label && texto.equals(label.getText())) return true;
        if (nodo instanceof javafx.scene.control.Button boton) {
            if (texto.equals(boton.getText())) return true;
            if (boton.getGraphic() != null && contieneTexto(boton.getGraphic(), texto)) return true;
        }
        if (nodo instanceof javafx.scene.Parent padre) {
            for (var hijo : padre.getChildrenUnmodifiable()) {
                if (contieneTexto(hijo, texto)) return true;
            }
        }
        return false;
    }

    private boolean contienePanelVendexi(javafx.scene.Node nodo) {
        if (nodo.getStyleClass().contains("vendexi-panel")) return true;
        if (nodo instanceof javafx.scene.control.ScrollPane scroll && scroll.getContent() != null
                && contienePanelVendexi(scroll.getContent())) return true;
        if (nodo instanceof javafx.scene.control.TitledPane titulo && titulo.getContent() != null
                && contienePanelVendexi(titulo.getContent())) return true;
        if (nodo instanceof javafx.scene.Parent padre) {
            for (var hijo : padre.getChildrenUnmodifiable()) if (contienePanelVendexi(hijo)) return true;
        }
        return false;
    }
}
