package com.vendex.config;

import com.vendex.controller.api.BackupApiController;
import com.vendex.controller.api.CajaApiController;
import com.vendex.controller.api.ClienteApiController;
import com.vendex.controller.api.ComprobanteApiController;
import com.vendex.controller.api.CuentaPorCobrarApiController;
import com.vendex.controller.api.DashboardApiController;
import com.vendex.controller.api.EmpresaApiController;
import com.vendex.controller.api.FacturaApiController;
import com.vendex.controller.api.FacturaDetalleApiController;
import com.vendex.controller.api.GuiaRemisionApiController;
import com.vendex.controller.api.HistorialProductoApiController;
import com.vendex.controller.api.InventarioApiController;
import com.vendex.controller.api.LicenciaCentralApiController;
import com.vendex.controller.api.LogApiController;
import com.vendex.controller.api.LoginApiController;
import com.vendex.controller.api.NotaCreditoApiController;
import com.vendex.controller.api.NotaVentaApiController;
import com.vendex.controller.api.ProformaApiController;
import com.vendex.controller.api.RetencionApiController;
import com.vendex.controller.api.ReporteAnexoContadorApiController;
import com.vendex.controller.api.ReporteRetencionesApiController;
import com.vendex.controller.api.SecuenciaDocumentoApiController;
import com.vendex.controller.api.SucursalApiController;
import com.vendex.controller.api.TransferenciaApiController;
import com.vendex.controller.api.VehiculoApiController;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.util.logging.Level;
import java.util.logging.Logger;

public class ApiServer {

    private static final Logger LOG = Logger.getLogger(ApiServer.class.getName());
    private static Javalin app;
    private static final int DEFAULT_PORT = 7070;

    public static synchronized void startIfEnabled() {
        String portProp = System.getProperty("api.port", System.getenv("API_PORT") != null ? System.getenv("API_PORT") : "");
        boolean enabled = "true".equalsIgnoreCase(System.getProperty("api.enabled", System.getenv("API_ENABLED") != null ? System.getenv("API_ENABLED") : "false"));
        if (!portProp.isBlank()) enabled = true;
        if (!enabled) {
            LOG.info("API REST deshabilitada (usar -Dapi.enabled=true -Dapi.port=7070 para habilitar)");
            return;
        }
        int port = DEFAULT_PORT;
        try { if (!portProp.isBlank()) port = Integer.parseInt(portProp); } catch (NumberFormatException ignore) {}
        start(port);
    }

    public static synchronized void start(int port) {
        if (app != null) {
            LOG.warning("API ya iniciada en puerto " + port);
            return;
        }
        AppContext ctx = AppContext.getInstance();
        SucursalApiController sucursalCtrl = new SucursalApiController(ctx.sucursalDAO);
        InventarioApiController inventarioCtrl = new InventarioApiController(ctx.inventarioDAO, ctx.vehiculoDAO, ctx.inventarioVehiculoDAO);
        TransferenciaApiController transfCtrl = new TransferenciaApiController(ctx.transferenciaInventarioService, ctx.transferenciaInventarioDAO);
        VehiculoApiController vehiculoCtrl = new VehiculoApiController(ctx.vehiculoDAO, ctx.inventarioVehiculoDAO);
        FacturaApiController facturaCtrl = new FacturaApiController(ctx);
        FacturaDetalleApiController facturaDetalleCtrl = new FacturaDetalleApiController(ctx);
        CajaApiController cajaCtrl = new CajaApiController(ctx);
        LoginApiController loginCtrl = new LoginApiController(ctx);
        ClienteApiController clienteCtrl = new ClienteApiController(ctx);
        ComprobanteApiController comprobanteCtrl = new ComprobanteApiController(ctx);
        CuentaPorCobrarApiController cuentaCtrl = new CuentaPorCobrarApiController(ctx);
        NotaVentaApiController notaVentaCtrl = new NotaVentaApiController(ctx);
        ProformaApiController proformaCtrl = new ProformaApiController(ctx);
        com.vendex.controller.api.ReporteCajaApiController reporteCajaCtrl =
                new com.vendex.controller.api.ReporteCajaApiController(ctx);
        com.vendex.controller.api.ReporteComprobantesApiController reporteComprobantesCtrl =
                new com.vendex.controller.api.ReporteComprobantesApiController(ctx);
        com.vendex.controller.api.ReporteIvaApiController reporteIvaCtrl =
                new com.vendex.controller.api.ReporteIvaApiController(ctx);
        ReporteRetencionesApiController reporteRetencionesCtrl =
                new ReporteRetencionesApiController(ctx);
        ReporteAnexoContadorApiController reporteAnexoCtrl =
                new ReporteAnexoContadorApiController(ctx);
        com.vendex.controller.api.ReporteAntiguedadApiController reporteAntiguedadCtrl =
                new com.vendex.controller.api.ReporteAntiguedadApiController(ctx);
        com.vendex.controller.api.ReporteEstadoCuentaApiController reporteEstadoCuentaCtrl =
                new com.vendex.controller.api.ReporteEstadoCuentaApiController(ctx);
        com.vendex.controller.api.ReporteStockValorizadoApiController reporteStockCtrl =
                new com.vendex.controller.api.ReporteStockValorizadoApiController(ctx);
        com.vendex.controller.api.ReporteKardexApiController reporteKardexCtrl =
                new com.vendex.controller.api.ReporteKardexApiController(ctx);
        com.vendex.controller.api.ReporteReposicionSugeridaApiController reporteReposicionCtrl =
                new com.vendex.controller.api.ReporteReposicionSugeridaApiController(ctx);
        com.vendex.controller.api.ReporteProductosSinRotacionApiController reporteSinRotacionCtrl =
                new com.vendex.controller.api.ReporteProductosSinRotacionApiController(ctx);
        com.vendex.controller.api.ReporteClasificacionAbcApiController reporteAbcCtrl =
                new com.vendex.controller.api.ReporteClasificacionAbcApiController(ctx);
        com.vendex.controller.api.ReporteVentasProductoApiController reporteVentasProductoCtrl =
                new com.vendex.controller.api.ReporteVentasProductoApiController(ctx);
        com.vendex.controller.api.ReporteVentasClienteApiController reporteVentasClienteCtrl =
                new com.vendex.controller.api.ReporteVentasClienteApiController(ctx);
        com.vendex.controller.api.ReporteVentasVendedorApiController reporteVentasVendedorCtrl =
                new com.vendex.controller.api.ReporteVentasVendedorApiController(ctx);
        com.vendex.controller.api.ReporteUtilidadMargenApiController reporteUtilidadMargenCtrl =
                new com.vendex.controller.api.ReporteUtilidadMargenApiController(ctx);
        com.vendex.controller.api.ReporteComprasProveedorApiController reporteComprasProveedorCtrl =
                new com.vendex.controller.api.ReporteComprasProveedorApiController(ctx);
        com.vendex.controller.api.ReporteEvolucionCostosApiController reporteEvolucionCostosCtrl =
                new com.vendex.controller.api.ReporteEvolucionCostosApiController(ctx);
        com.vendex.controller.api.ReportePrestamosCuotasApiController reportePrestamosCuotasCtrl =
                new com.vendex.controller.api.ReportePrestamosCuotasApiController(ctx);
        com.vendex.controller.api.ReporteFlujoCajaApiController reporteFlujoCajaCtrl =
                new com.vendex.controller.api.ReporteFlujoCajaApiController(ctx);
        com.vendex.controller.api.ReporteAuditoriaApiController reporteAuditoriaCtrl =
                new com.vendex.controller.api.ReporteAuditoriaApiController(ctx);
        NotaCreditoApiController notaCreditoCtrl = new NotaCreditoApiController(ctx);
        GuiaRemisionApiController guiaCtrl = new GuiaRemisionApiController(ctx);
        HistorialProductoApiController historialCtrl = new HistorialProductoApiController(ctx);
        RetencionApiController retencionCtrl = new RetencionApiController(ctx);
        DashboardApiController dashboardCtrl = new DashboardApiController(ctx);
        SecuenciaDocumentoApiController secuenciaCtrl = new SecuenciaDocumentoApiController(ctx);
        EmpresaApiController empresaCtrl = new EmpresaApiController(ctx);
        LogApiController logCtrl = new LogApiController(ctx);
        LicenciaCentralApiController licenciasCtrl = new LicenciaCentralApiController(
                new com.vendex.service.LicenciaCentralService(ctx.licenciaCentralDAO));
        BackupApiController backupCtrl = new BackupApiController();
        var vetxiHistorialCtrl = new com.vendex.controller.api.VetxiHistorialApiController(ctx.vetxiHistorialService);
        var vetxiHerramientasCtrl = new com.vendex.controller.api.HerramientasAgenteApiController();
        com.vendex.controller.api.UsuarioAdminApiController usuarioAdminCtrl = new com.vendex.controller.api.UsuarioAdminApiController();
        com.vendex.controller.api.OfflineSyncApiController offlineSyncCtrl = new com.vendex.controller.api.OfflineSyncApiController(ctx);

        app = Javalin.create(cfg -> {
            cfg.http.defaultContentType = "application/json";
            // Aislamiento: por defecto solo escucha en localhost (spec §13.2);
            // -Dapi.bind=0.0.0.0 para exponer (solo tras endurecer red/TLS).
            cfg.jetty.defaultHost = System.getProperty("api.bind", "localhost");
            // CORS se habilita explícitamente: -Dapi.cors=true (nativos no lo necesitan)
            if ("true".equalsIgnoreCase(System.getProperty("api.cors",
                    System.getenv().getOrDefault("API_CORS", "false")))) {
                cfg.bundledPlugins.enableCors(cors -> cors.addRule(it -> it.anyHost()));
            }
        });

        // ===== Fase 6: autenticación + autorización + aislamiento por hilo =====
        app.before("/*", c -> {
            // Limpieza defensiva: nunca heredar sesión de una petición anterior del mismo hilo
            com.vendex.util.SesionActual.cerrarApi();
            String metodo = c.method().name();
            String path = c.path();
            if (com.vendex.api.ApiAuthService.esPublico(metodo, path)) return;
            String token = com.vendex.api.ApiAuthService.extraerBearer(c.header("Authorization"));
            com.vendex.api.ApiAuthService.Claims claims = com.vendex.api.ApiAuthService.verificar(token);
            if (claims == null) {
                throw new com.vendex.api.ApiAuthException(401, "No autenticado o token inválido");
            }
            com.vendex.model.Usuario u = AppContext.getInstance().usuarioDAO.obtenerPorId(claims.userId());
            if (u == null || !u.isEstado()) {
                throw new com.vendex.api.ApiAuthException(401, "Usuario inexistente o desactivado");
            }
            // Sesión por-hilo: aislamiento entre peticiones concurrentes (UI no se toca)
            com.vendex.util.SesionActual.iniciarApi(u, claims.sucursalId(), claims.puntoEmisionId());
            String permiso = com.vendex.api.ApiAuthService.permisoRequerido(metodo, path);
            if (permiso != null && !com.vendex.util.SesionActual.tienePermiso(permiso)) {
                try {
                    new com.vendex.dao.AuditoriaAccionDAOPostgres().registrar(u.getId(), permiso, "DENEGADO",
                            "API " + metodo + " " + path);
                } catch (Exception ignored) {}
                throw new com.vendex.api.ApiAuthException(403,
                        "Permiso requerido para esta operación: " + permiso);
            }
            // Fase 7: idempotencia — si esta escritura ya se procesó, devolver la respuesta cacheada
            if ("POST".equalsIgnoreCase(metodo)) {
                String idem = c.header("Idempotency-Key");
                if (idem != null && !idem.isBlank()) {
                    com.vendex.api.IdempotencyStore.Entrada previa = com.vendex.api.IdempotencyStore.get(idem);
                    if (previa != null) {
                        throw new com.vendex.api.RespuestaIdempotente(previa.status(), previa.body());
                    }
                }
            }
        });
        app.after("/*", c -> {
            // Fase 7: cachear respuesta exitosa de escrituras con Idempotency-Key
            if ("POST".equalsIgnoreCase(c.method().name())) {
                String idem = c.header("Idempotency-Key");
                if (idem != null && !idem.isBlank()) {
                    String resultado = c.result();
                    if (resultado != null && !resultado.isBlank()) {
                        com.vendex.api.IdempotencyStore.put(idem, c.status().getCode(), resultado);
                    }
                }
            }
            com.vendex.util.SesionActual.cerrarApi();
        });

        app.get("/api/health", ctx2 -> ctx2.json(java.util.Map.of("status", "UP", "sucursales", ctx.sucursalDAO.listar().size())));

        app.post("/api/auth/login", loginCtrl::login);
        app.post("/api/auth/logout", loginCtrl::logout);
        app.get("/api/auth/me", loginCtrl::me);

        var cuotasIa = new com.vendex.dao.CuotaIADAOPostgres();
        var consumoIa = new com.vendex.controller.api.ConsumoIaApiController(ctx.vendexiConsumoDAO);
        app.post("/api/ia/consumo/{accion}", consumoIa::ejecutar);
        app.post("/api/ia/cuotas/reservar", c -> c.json(cuotasIa.reservar(c.bodyAsClass(com.vendex.model.CuotaIA.Reserva.class))));
        app.post("/api/ia/cuotas/finalizar", c -> {
            cuotasIa.finalizar(c.bodyAsClass(com.vendex.model.CuotaIA.Fin.class));
            c.json(java.util.Map.of("ok", true));
        });
        app.get("/api/ia/cuotas/panel", c -> c.json(cuotasIa.panel()));
        app.post("/api/ia/cuotas/config", c -> {
            cuotasIa.guardar(c.bodyAsClass(com.vendex.model.CuotaIA.Config.class));
            c.json(java.util.Map.of("ok", true));
        });

        app.get("/api/vetxi/conversaciones", vetxiHistorialCtrl::conversaciones);
        app.get("/api/vetxi/conversaciones/{id}/mensajes", vetxiHistorialCtrl::mensajes);
        app.post("/api/vetxi/mensajes", vetxiHistorialCtrl::guardar);
        app.get("/api/vetxi/herramientas/productos", vetxiHerramientasCtrl::productos);
        app.get("/api/vetxi/herramientas/complementarios", vetxiHerramientasCtrl::complementarios);
        app.get("/api/vetxi/herramientas/compatibles", vetxiHerramientasCtrl::compatibles);
        app.get("/api/vetxi/herramientas/clientes", vetxiHerramientasCtrl::clientes);
        app.get("/api/vetxi/herramientas/ventas/{clienteId}", vetxiHerramientasCtrl::ventas);
        app.get("/api/vetxi/herramientas/saldo/{clienteId}", vetxiHerramientasCtrl::saldo);
        app.get("/api/vetxi/herramientas/mas-vendidos", vetxiHerramientasCtrl::masVendidos);
        app.get("/api/vetxi/herramientas/mejor-margen", vetxiHerramientasCtrl::mejorMargen);

        // Fase 6b: administración central de licencias + respaldos
        app.post("/api/licencias/emitir", licenciasCtrl::emitir);
        app.post("/api/licencias/revocar", licenciasCtrl::revocar);
        app.get("/api/licencias/validar", licenciasCtrl::validar);
        app.post("/api/licencias/validar", licenciasCtrl::validar);
        app.get("/api/licencias/emitidas", licenciasCtrl::listarEmitidas);
        app.get("/api/licencias/revocadas", licenciasCtrl::listarRevocadas);
        app.post("/api/respaldos", backupCtrl::ejecutar);
        app.get("/api/respaldos", backupCtrl::listar);

        // Fase 7: administración de permisos y sucursales por usuario
        app.get("/api/usuarios/{id}/permisos", usuarioAdminCtrl::obtenerPermisos);
        app.put("/api/usuarios/{id}/permisos", usuarioAdminCtrl::guardarPermisos);
        app.get("/api/usuarios/{id}/sucursales", usuarioAdminCtrl::obtenerSucursales);
        app.put("/api/usuarios/{id}/sucursales", usuarioAdminCtrl::guardarSucursales);

        // Fase 7: endpoints que cierran los huecos del SyncService offline
        app.post("/api/nota-debito", offlineSyncCtrl::emitirNotaDebito);
        app.post("/api/inventario/eliminar", offlineSyncCtrl::eliminarInventario);
        app.post("/api/ingreso-mercaderia", offlineSyncCtrl::ingresoMercaderia);
        app.post("/api/cuentas-por-cobrar/adelanto", offlineSyncCtrl::adelantoCobrar);
        app.post("/api/cuentas-por-pagar/adelanto", offlineSyncCtrl::adelantoPagar);

        app.get("/api/sucursales", sucursalCtrl::listar);
        app.get("/api/sucursales/{id}", sucursalCtrl::obtenerPorId);
        app.post("/api/sucursales", sucursalCtrl::crear);

        app.get("/api/empresa", empresaCtrl::listar);
        app.get("/api/empresa/{id}", empresaCtrl::obtenerPorId);
        app.post("/api/empresa", empresaCtrl::crear);
        app.put("/api/empresa/{id}", empresaCtrl::actualizar);

        app.get("/api/inventario", inventarioCtrl::listar);
        app.get("/api/inventario/stock-negativo", inventarioCtrl::stockNegativo);
        app.get("/api/inventario/{id}", inventarioCtrl::obtenerPorId);
        app.post("/api/inventario", inventarioCtrl::guardar);
        app.put("/api/inventario/{id}", inventarioCtrl::actualizar);
        app.delete("/api/inventario/{id}", inventarioCtrl::eliminar);
        app.post("/api/inventario/{id}/stock/descontar", inventarioCtrl::descontarStock);
        app.post("/api/inventario/{id}/stock/devolver", inventarioCtrl::devolverStock);
        app.get("/api/inventario/sucursal/{sucursalId}", inventarioCtrl::listarPorSucursal);
        app.get("/api/inventario/codigo/{codigo}/sucursal/{sucursalId}", inventarioCtrl::obtenerPorCodigo);
        app.get("/api/facturas", facturaCtrl::listar);
        app.get("/api/facturas/{id}", facturaCtrl::obtenerPorId);
        app.get("/api/facturas/clave", facturaCtrl::obtenerPorClave);
        app.post("/api/facturas", facturaCtrl::emitir);
        app.post("/api/facturas/registro", facturaCtrl::insertarRegistro);
        app.put("/api/facturas/estado", facturaCtrl::actualizarEstado);
        app.get("/api/facturas/pendientes-sri", facturaCtrl::listarPendientesSri);
        app.get("/api/facturas/contar", facturaCtrl::contar);
        app.post("/api/facturas/{id}/detalles", facturaDetalleCtrl::insertar);
        app.get("/api/facturas/{id}/detalles", facturaDetalleCtrl::listarPorFactura);
        app.post("/api/comprobantes", comprobanteCtrl::insertar);
        app.put("/api/comprobantes/estado", comprobanteCtrl::actualizarEstado);
        app.post("/api/comprobantes/envio", comprobanteCtrl::guardarEnvio);
        app.get("/api/comprobantes/secuencial/{tipo}", comprobanteCtrl::obtenerSecuencial);
        app.post("/api/cuenta-por-cobrar", cuentaCtrl::insertar);
        app.post("/api/cuenta-por-cobrar/{id}/pagar", cuentaCtrl::marcarPagado);
        app.get("/api/cuenta-por-cobrar/creditos-activos", cuentaCtrl::creditosActivos);
        app.get("/api/cuenta-por-cobrar/cliente/{clienteId}", cuentaCtrl::porCliente);
        app.get("/api/cuenta-por-cobrar/detalles-venta/{notaVentaId}", cuentaCtrl::detallesVenta);
        app.post("/api/historial-producto", historialCtrl::insertar);
        app.get("/api/historial-producto", historialCtrl::listarPorFecha);

        app.get("/api/caja/abierta", cajaCtrl::abierta);
        app.post("/api/caja/abrir", cajaCtrl::abrir);
        app.post("/api/caja/cerrar", cajaCtrl::cerrar);
        app.get("/api/caja/sesiones/{id}", cajaCtrl::obtenerPorId);
        app.get("/api/caja/movimientos/{sesionId}", cajaCtrl::movimientos);
        app.get("/api/caja/movimientos/{sesionId}/total", cajaCtrl::totalMovimientos);
        app.get("/api/caja/resumen/{sesionId}", cajaCtrl::resumen);
        app.get("/api/caja/sesiones", cajaCtrl::listarPorFecha);

        app.post("/api/transferencias", transfCtrl::transferir);
        app.get("/api/transferencias", transfCtrl::listar);

        app.get("/api/vehiculos", vehiculoCtrl::listar);
        app.get("/api/vehiculos/{id}", vehiculoCtrl::obtenerPorId);
        app.post("/api/vehiculos", vehiculoCtrl::crear);
        app.get("/api/vehiculos/vin/{vin}", vehiculoCtrl::buscarPorVin);
        app.post("/api/vehiculos/import", vehiculoCtrl::importar);
        app.get("/api/inventario/{id}/compatibilidades", vehiculoCtrl::listarCompatibilidades);
        app.post("/api/inventario/{id}/compatibilidades", vehiculoCtrl::asociarCompatibilidades);

        app.get("/api/clientes", clienteCtrl::listar);
        app.get("/api/clientes/{id}", clienteCtrl::obtenerPorId);
        app.post("/api/clientes", clienteCtrl::crear);
        app.put("/api/clientes/{id}", clienteCtrl::actualizar);
        app.delete("/api/clientes/{id}", clienteCtrl::eliminar);

        app.get("/api/nota-venta", notaVentaCtrl::listar);
        app.get("/api/nota-venta/{id}", notaVentaCtrl::obtenerPorId);
        app.post("/api/nota-venta", notaVentaCtrl::emitir);

        app.get("/api/proformas", proformaCtrl::listar);
        app.get("/api/proformas/{id}", proformaCtrl::obtener);

        app.get("/api/reportes/cierres-caja", reporteCajaCtrl::listar);
        app.get("/api/reportes/cierres-caja/usuarios", reporteCajaCtrl::usuarios);
        app.get("/api/reportes/comprobantes-estado", reporteComprobantesCtrl::listar);
        app.get("/api/reportes/resumen-iva", reporteIvaCtrl::listar);
        app.get("/api/reportes/retenciones", reporteRetencionesCtrl::listar);
        app.get("/api/reportes/anexo-contador", reporteAnexoCtrl::listar);
        app.get("/api/reportes/antiguedad-saldos", reporteAntiguedadCtrl::listar);
        app.get("/api/reportes/antiguedad-saldos/detalle", reporteAntiguedadCtrl::detalle);
        app.get("/api/reportes/estado-cuenta/terceros", reporteEstadoCuentaCtrl::terceros);
        app.get("/api/reportes/estado-cuenta", reporteEstadoCuentaCtrl::cargar);
        app.get("/api/reportes/stock-valorizado", reporteStockCtrl::listar);
        app.get("/api/reportes/kardex/productos", reporteKardexCtrl::productos);
        app.get("/api/reportes/kardex", reporteKardexCtrl::cargar);
        app.get("/api/reportes/reposicion-sugerida", reporteReposicionCtrl::listar);
        app.get("/api/reportes/productos-sin-rotacion", reporteSinRotacionCtrl::listar);
        app.get("/api/reportes/clasificacion-abc", reporteAbcCtrl::listar);
        app.get("/api/reportes/ventas-producto", reporteVentasProductoCtrl::listar);
        app.get("/api/reportes/ventas-cliente", reporteVentasClienteCtrl::listar);
        app.get("/api/reportes/ventas-vendedor", reporteVentasVendedorCtrl::listar);
        app.get("/api/reportes/utilidad-margen", reporteUtilidadMargenCtrl::listar);
        app.get("/api/reportes/compras-proveedor", reporteComprasProveedorCtrl::listar);
        app.get("/api/reportes/evolucion-costos", reporteEvolucionCostosCtrl::listar);
        app.get("/api/reportes/prestamos-cuotas", reportePrestamosCuotasCtrl::listar);
        app.get("/api/reportes/flujo-caja", reporteFlujoCajaCtrl::listar);
        app.get("/api/reportes/auditoria", reporteAuditoriaCtrl::listar);

        app.get("/api/nota-credito", notaCreditoCtrl::listar);
        app.get("/api/nota-credito/{id}", notaCreditoCtrl::obtenerPorId);
        app.get("/api/nota-credito/clave", notaCreditoCtrl::obtenerPorClave);
        app.post("/api/nota-credito", notaCreditoCtrl::insertar);
        app.put("/api/nota-credito/estado", notaCreditoCtrl::actualizarEstado);
        app.put("/api/nota-credito/xml", notaCreditoCtrl::actualizarXmlFirmado);
        app.get("/api/nota-credito/por-factura/{facturaRegistroId}", notaCreditoCtrl::listarPorFactura);
        app.get("/api/nota-credito/pendientes-sri", notaCreditoCtrl::listarPendientesSri);
        app.get("/api/nota-credito/contar", notaCreditoCtrl::contar);
        app.post("/api/nota-credito/emitir", notaCreditoCtrl::emitir);

        app.get("/api/guia-remision", guiaCtrl::listar);
        app.get("/api/guia-remision/{id}", guiaCtrl::obtenerPorId);
        app.get("/api/guia-remision/clave", guiaCtrl::obtenerPorClave);
        app.post("/api/guia-remision", guiaCtrl::insertar);
        app.put("/api/guia-remision/estado", guiaCtrl::actualizarEstado);
        app.get("/api/guia-remision/pendientes-sri", guiaCtrl::listarPendientesSri);

        app.get("/api/retencion", retencionCtrl::listar);
        app.get("/api/retencion/{id}", retencionCtrl::obtenerPorId);
        app.get("/api/retencion/clave", retencionCtrl::obtenerPorClave);
        app.post("/api/retencion", retencionCtrl::insertar);
        app.put("/api/retencion/estado", retencionCtrl::actualizarEstado);
        app.get("/api/retencion/pendientes-sri", retencionCtrl::listarPendientesSri);

        app.get("/api/dashboard/metricas", dashboardCtrl::metricas);

        app.post("/api/logs", logCtrl::guardar);

        app.get("/api/secuencia-documento/{puntoEmisionId}/{tipo}", secuenciaCtrl::obtener);
        app.post("/api/secuencia-documento/{puntoEmisionId}/{tipo}/marcar-usado", secuenciaCtrl::marcarUsado);
        app.post("/api/secuencia-documento/bloque", secuenciaCtrl::reservarBloque);
        app.put("/api/secuencia-documento/bloque/{bloqueId}/usado", secuenciaCtrl::marcarBloqueUsado);
        app.get("/api/secuencia-documento/bloque-disponible", secuenciaCtrl::obtenerBloqueDisponible);
        app.get("/api/secuencia-documento/bloques", secuenciaCtrl::listarBloques);
        app.post("/api/secuencia-documento/bloques/liberar-expirados", secuenciaCtrl::liberarExpirados);

        app.exception(com.vendex.api.ApiAuthException.class, (e, ctx2) ->
                ctx2.status(e.status).json(java.util.Map.of("error", e.getMessage())));

        // Fase 7: replay de Idempotency-Key — devolver la respuesta original sin re-ejecutar
        app.exception(com.vendex.api.RespuestaIdempotente.class, (e, ctx2) -> {
            ctx2.status(e.getStatus()).contentType("application/json").result(e.getBody());
        });

        app.exception(Exception.class, (e, ctx2) -> {
            LOG.log(Level.WARNING, "API error", e);
            ctx2.status(500).json(java.util.Map.of("error", e.getMessage() != null ? e.getMessage() : "Error interno"));
        });

        app.start(port);
        LOG.info("API REST Vendex iniciada en http://localhost:" + port + "/api/health");
    }

    public static synchronized void stop() {
        if (app != null) {
            app.stop();
            app = null;
            LOG.info("API REST detenida");
        }
    }

    public static boolean isRunning() {
        return app != null;
    }

    public static Javalin getApp() { return app; }
}
