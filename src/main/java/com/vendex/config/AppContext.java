package com.vendex.config;

import com.vendex.dao.*;
import com.vendex.service.*;
import com.vendex.remote.*;

/**
 * Composition root — cableado manual de DAOs y servicios.
 * Centraliza la creación de implementaciones Postgres y su inyección en servicios.
 * Transición dual: código legacy que hace `new FacturaRegistroDAO()` debe migrar a `new FacturaRegistroDAOPostgres()`
 * o mejor a `AppContext.getInstance().facturaRegistroDAO`.
 */
public class AppContext {

    private static volatile AppContext instancia;
    private final boolean modoRemoto = esRemoto();
    private final RestClient restClient = new RestClient(com.vendex.remote.ApiConfig.host());

    private static boolean esRemoto() { return com.vendex.remote.ApiConfig.isModoRemoto(); }

    private <T> T dao(java.util.function.Supplier<T> local, java.util.function.Supplier<T> remote) {
        return modoRemoto ? remote.get() : local.get();
    }

    /** Fase 6: en modo remoto, auto-login contra la API central (credenciales por env/props). */
    private static void autenticarSiRemoto() {
        String u = System.getProperty("api.user", System.getenv().getOrDefault("VENDEX_API_USER", ""));
        String p = System.getProperty("api.pass", System.getenv().getOrDefault("VENDEX_API_PASS", ""));
        if (u.isBlank()) {
            System.err.println("Vendex: modo remoto sin api.user/VENDEX_API_USER — las llamadas API devolverán 401");
            return;
        }
        if (!com.vendex.remote.RestClient.login(com.vendex.remote.ApiConfig.host(), u, p)) {
            System.err.println("Vendex: auto-login API fallido para '" + u + "'");
        }
    }

    // DAOs
    public final FacturaRegistroDAO facturaRegistroDAO;
    public final FacturaDetalleDAO facturaDetalleDAO;
    public final SecuenciaDocumentoDAO secuenciaDAO;
    public final ComprobanteDAO comprobanteDAO;
    public final NotaCreditoRegistroDAO notaCreditoRegistroDAO;
    public final NotaCreditoDetalleDAO notaCreditoDetalleDAO;
    public final NotaDebitoRegistroDAO notaDebitoRegistroDAO;
    public final NotaDebitoMotivoDAO notaDebitoMotivoDAO;
    public final GuiaRemisionRegistroDAO guiaRemisionRegistroDAO;
    public final GuiaRemisionDestinatarioDAO guiaRemisionDestinatarioDAO;
    public final GuiaRemisionDetalleDAO guiaRemisionDetalleDAO;
    public final RetencionRegistroDAO retencionRegistroDAO;
    public final RetencionDocumentoSustentoDAO retencionDocumentoSustentoDAO;
    public final RetencionDetalleDAO retencionDetalleDAO;
    public final InventarioDAO inventarioDAO;
    public final HistorialProductoDAO historialProductoDAO;
    public final CuentaPorCobrarDAO cuentaPorCobrarDAO;
    public final ClienteDAO clienteDAO;
    public final EmpresaDAO empresaDAO;
    public final CajaSesionDAO cajaSesionDAO;
    public final CajaMovimientoDAO cajaMovimientoDAO;
    public final CierreCajaReporteDAO cierreCajaReporteDAO;
    public final FlujoCajaReporteDAO flujoCajaReporteDAO;
    public final AuditoriaReporteDAO auditoriaReporteDAO;
    public final ComprobanteEstadoReporteDAO comprobanteEstadoReporteDAO;
    public final ResumenIvaReporteDAO resumenIvaReporteDAO;
    public final RetencionReporteDAO retencionReporteDAO;
    public final AnexoContadorReporteDAO anexoContadorReporteDAO;
    public final AntiguedadSaldoReporteDAO antiguedadSaldoReporteDAO;
    public final EstadoCuentaReporteDAO estadoCuentaReporteDAO;
    public final StockValorizadoReporteDAO stockValorizadoReporteDAO;
    public final KardexReporteDAO kardexReporteDAO;
    public final ReposicionSugeridaReporteDAO reposicionSugeridaReporteDAO;
    public final ProductosSinRotacionReporteDAO productosSinRotacionReporteDAO;
    public final ClasificacionAbcReporteDAO clasificacionAbcReporteDAO;
    public final VentasProductoReporteDAO ventasProductoReporteDAO;
    public final VentasClienteReporteDAO ventasClienteReporteDAO;
    public final VentasVendedorReporteDAO ventasVendedorReporteDAO;
    public final UtilidadMargenReporteDAO utilidadMargenReporteDAO;
    public final ComprasProveedorReporteDAO comprasProveedorReporteDAO;
    public final EvolucionCostoReporteDAO evolucionCostoReporteDAO;
    public final PrestamosCuotasReporteDAO prestamosCuotasReporteDAO;
    public final ProveedorDAO proveedorDAO;
    public final CuentaPorPagarDAO cuentaPorPagarDAO;
    public final EntidadFinancieraDAO entidadFinancieraDAO;
    public final PrestamoDAO prestamoDAO;
    public final FacturaProveedorDAO facturaProveedorDAO;
    public final VendedorDAO vendedorDAO;
    public final UsuarioDAO usuarioDAO;
    public final RolDAO rolDAO;
    public final PermisoDAO permisoDAO;
    public final AuditoriaAccionDAO auditoriaAccionDAO;
    public final VentaResumenDAO ventaResumenDAO;
    public final ProformaHistorialDAO proformaHistorialDAO;
    public final CertificadoEstadoDAO certificadoEstadoDAO;
    public final ComprobantePendienteSriDAO comprobantePendienteSriDAO;
    public final ComprobanteTempDAO comprobanteTempDAO;
    public final MarcaDAO marcaDAO;
    public final NotaVentaRegistroDAO notaVentaRegistroDAO;
    public final UbicacionDetalleDAO ubicacionDetalleDAO;
    public final LogDAO logDAO;
    public final GrupoDAO grupoDAO;
    public final TablaRetencionDAO tablaRetencionDAO;
    public final ConfiguracionEmailDAO configuracionEmailDAO;
    public final PercheroDAO percheroDAO;
    public final NotaVentaDetalleDAO notaVentaDetalleDAO;
    public final UbicacionPerchaDAO ubicacionPerchaDAO;
    public final CodigoDAO codigoDAO;
    public final RepuestoChatbotDAO repuestoChatbotDAO;
    /** Agente IA: herramientas de lectura del ERP para el chatbot (null en modo remoto). */
    public final com.vendex.chatbot.HerramientasAgente herramientasAgente;
    public final AlertaDAO alertaDAO;
    public final LoginIntentoLogDAO loginIntentoLogDAO;
    public final DashboardDAO dashboardDAO;
    public final SucursalDAO sucursalDAO;
    public final PuntoEmisionDAO puntoEmisionDAO;
    public final TransferenciaInventarioDAO transferenciaInventarioDAO;
    public final VehiculoDAO vehiculoDAO;
    public final InventarioVehiculoDAO inventarioVehiculoDAO;
    public final SecuenciaBloqueDAO secuenciaBloqueDAO;
    public final VendexiConsumoDAO vendexiConsumoDAO;
    public final VetxiHistorialDAO vetxiHistorialDAO;
    public final LicenciaCentralDAO licenciaCentralDAO;
    public final UsuarioPermisoDAO usuarioPermisoDAO;
    public final UsuarioSucursalDAO usuarioSucursalDAO;

    // Servicios
    public final FacturaService facturaService;
    public final NotaCreditoService notaCreditoService;
    public final NotaDebitoService notaDebitoService;
    public final GuiaRemisionService guiaRemisionService;
    public final RetencionService retencionService;
    public final TransferenciaInventarioService transferenciaInventarioService;
    public final AlertaService alertaService;
    public final CajaService cajaService;
    public final PrestamoService prestamoService;
    public final CertificadoAlertaService certificadoAlertaService;
    public final ServicioReintentoSri servicioReintentoSri;
    public final VendexiConsumoService vendexiConsumoService;
    public final VetxiHistorialService vetxiHistorialService;
    public final AnalisisEmpresarialService analisisEmpresarialService;

    private AppContext() {
        if (modoRemoto) autenticarSiRemoto();
        // DAOs (Postgres locales o Rest segun modoRemoto)
        this.facturaRegistroDAO = dao(() -> new FacturaRegistroDAOPostgres(), () -> new FacturaRegistroDAORest(restClient));
        this.facturaDetalleDAO = dao(() -> new FacturaDetalleDAOPostgres(), () -> new FacturaDetalleDAORest(restClient));
        this.secuenciaDAO = dao(() -> new SecuenciaDocumentoDAOPostgres(), () -> new SecuenciaDocumentoDAORest(restClient));
        this.comprobanteDAO = dao(() -> new ComprobanteDAOPostgres(), () -> new ComprobanteDAORest(restClient));
        this.notaCreditoRegistroDAO = dao(() -> new NotaCreditoRegistroDAOPostgres(), () -> new NotaCreditoRegistroDAORest(restClient));
        this.notaCreditoDetalleDAO = dao(() -> new NotaCreditoDetalleDAOPostgres(), () -> new NotaCreditoDetalleDAORest(restClient));
        this.notaDebitoRegistroDAO = dao(() -> new NotaDebitoRegistroDAOPostgres(), () -> new NotaDebitoRegistroDAORest(restClient));
        this.notaDebitoMotivoDAO = dao(() -> new NotaDebitoMotivoDAOPostgres(), () -> new NotaDebitoMotivoDAORest(restClient));
        this.guiaRemisionRegistroDAO = dao(() -> new GuiaRemisionRegistroDAOPostgres(), () -> new GuiaRemisionRegistroDAORest(restClient));
        this.guiaRemisionDestinatarioDAO = dao(() -> new GuiaRemisionDestinatarioDAOPostgres(), () -> new GuiaRemisionDestinatarioDAORest(restClient));
        this.guiaRemisionDetalleDAO = dao(() -> new GuiaRemisionDetalleDAOPostgres(), () -> new GuiaRemisionDetalleDAORest(restClient));
        this.retencionRegistroDAO = dao(() -> new RetencionRegistroDAOPostgres(), () -> new RetencionRegistroDAORest(restClient));
        this.retencionDocumentoSustentoDAO = dao(() -> new RetencionDocumentoSustentoDAOPostgres(), () -> new RetencionDocumentoSustentoDAORest(restClient));
        this.retencionDetalleDAO = dao(() -> new RetencionDetalleDAOPostgres(), () -> new RetencionDetalleDAORest(restClient));
        this.inventarioDAO = dao(() -> new InventarioDAOPostgres(), () -> new InventarioDAORest(restClient));
        this.historialProductoDAO = dao(() -> new HistorialProductoDAOPostgres(), () -> new HistorialProductoDAORest(restClient));
        this.cuentaPorCobrarDAO = dao(() -> new CuentaPorCobrarDAOPostgres(), () -> new CuentaPorCobrarDAORest(restClient));
        this.clienteDAO = dao(() -> new ClienteDAOPostgres(), () -> new ClienteDAORest(restClient));
        this.empresaDAO = dao(() -> new EmpresaDAOPostgres(), () -> new EmpresaDAORest(restClient));
        this.cajaSesionDAO = dao(() -> new CajaSesionDAOPostgres(), () -> new CajaSesionDAORest(restClient));
        this.cajaMovimientoDAO = dao(() -> new CajaMovimientoDAOPostgres(), () -> new CajaMovimientoDAORest(restClient));
        this.cierreCajaReporteDAO = dao(() -> new CierreCajaReporteDAOPostgres(),
                () -> new CierreCajaReporteDAORest(restClient));
        this.flujoCajaReporteDAO = dao(() -> new FlujoCajaReporteDAOPostgres(),
                () -> new FlujoCajaReporteDAORest(restClient));
        this.auditoriaReporteDAO = dao(() -> new AuditoriaReporteDAOPostgres(),
                () -> new AuditoriaReporteDAORest(restClient));
        this.comprobanteEstadoReporteDAO = dao(() -> new ComprobanteEstadoReporteDAOPostgres(),
                () -> new ComprobanteEstadoReporteDAORest(restClient));
        this.resumenIvaReporteDAO = dao(() -> new ResumenIvaReporteDAOPostgres(),
                () -> new ResumenIvaReporteDAORest(restClient));
        this.retencionReporteDAO = dao(() -> new RetencionReporteDAOPostgres(),
                () -> new RetencionReporteDAORest(restClient));
        this.anexoContadorReporteDAO = dao(() -> new AnexoContadorReporteDAOPostgres(),
                () -> new AnexoContadorReporteDAORest(restClient));
        this.antiguedadSaldoReporteDAO = dao(() -> new AntiguedadSaldoReporteDAOPostgres(),
                () -> new AntiguedadSaldoReporteDAORest(restClient));
        this.estadoCuentaReporteDAO = dao(() -> new EstadoCuentaReporteDAOPostgres(),
                () -> new EstadoCuentaReporteDAORest(restClient));
        this.stockValorizadoReporteDAO = dao(() -> new StockValorizadoReporteDAOPostgres(),
                () -> new StockValorizadoReporteDAORest(restClient));
        this.kardexReporteDAO = dao(() -> new KardexReporteDAOPostgres(),
                () -> new KardexReporteDAORest(restClient));
        this.reposicionSugeridaReporteDAO = dao(() -> new ReposicionSugeridaReporteDAOPostgres(),
                () -> new ReposicionSugeridaReporteDAORest(restClient));
        this.productosSinRotacionReporteDAO = dao(() -> new ProductosSinRotacionReporteDAOPostgres(),
                () -> new ProductosSinRotacionReporteDAORest(restClient));
        this.clasificacionAbcReporteDAO = dao(() -> new ClasificacionAbcReporteDAOPostgres(),
                () -> new ClasificacionAbcReporteDAORest(restClient));
        this.ventasProductoReporteDAO = dao(() -> new VentasProductoReporteDAOPostgres(),
                () -> new VentasProductoReporteDAORest(restClient));
        this.ventasClienteReporteDAO = dao(() -> new VentasClienteReporteDAOPostgres(),
                () -> new VentasClienteReporteDAORest(restClient));
        this.proveedorDAO = dao(() -> new ProveedorDAOPostgres(), () -> new ProveedorDAORest(restClient));
        this.cuentaPorPagarDAO = dao(() -> new CuentaPorPagarDAOPostgres(), () -> new CuentaPorPagarDAORest(restClient));
        // Préstamos: entidad siempre local (gestión central); préstamos con Rest en modo remoto
        this.entidadFinancieraDAO = new EntidadFinancieraDAOPostgres();
        this.prestamoDAO = dao(() -> new PrestamoDAOPostgres(), () -> new PrestamoDAORest(restClient));
        this.facturaProveedorDAO = dao(() -> new FacturaProveedorDAOPostgres(), () -> new FacturaProveedorDAORest(restClient));
        this.vendedorDAO = dao(() -> new VendedorDAOPostgres(), () -> new VendedorDAORest(restClient));
        this.usuarioDAO = dao(() -> new UsuarioDAOPostgres(), () -> new UsuarioDAORest(restClient));
        this.rolDAO = dao(() -> new RolDAOPostgres(), () -> new RolDAORest(restClient));
        this.permisoDAO = dao(() -> new PermisoDAOPostgres(), () -> new PermisoDAORest(restClient));
        this.auditoriaAccionDAO = dao(() -> new AuditoriaAccionDAOPostgres(), () -> new AuditoriaAccionDAORest(restClient));
        this.ventaResumenDAO = dao(() -> new VentaResumenDAOPostgres(), () -> new VentaResumenDAORest(restClient));
        this.proformaHistorialDAO = dao(() -> new ProformaHistorialDAOPostgres(), () -> new ProformaHistorialDAORest(restClient));
        this.certificadoEstadoDAO = dao(() -> new CertificadoEstadoDAOPostgres(), () -> new CertificadoEstadoDAORest(restClient));
        this.comprobantePendienteSriDAO = dao(() -> new ComprobantePendienteSriDAOPostgres(), () -> new ComprobantePendienteSriDAORest(restClient));
        this.comprobanteTempDAO = dao(() -> new ComprobanteTempDAOPostgres(), () -> new ComprobanteTempDAORest(restClient));
        this.marcaDAO = dao(() -> new MarcaDAOPostgres(), () -> new MarcaDAORest(restClient));
        this.notaVentaRegistroDAO = dao(() -> new NotaVentaRegistroDAOPostgres(), () -> new NotaVentaRegistroDAORest(restClient));
        this.ubicacionDetalleDAO = dao(() -> new UbicacionDetalleDAOPostgres(), () -> new UbicacionDetalleDAORest(restClient));
        this.logDAO = dao(() -> new LogDAOPostgres(), () -> new LogDAORest(restClient));
        this.grupoDAO = dao(() -> new GrupoDAOPostgres(), () -> new GrupoDAORest(restClient));
        this.tablaRetencionDAO = dao(() -> new TablaRetencionDAOPostgres(), () -> new TablaRetencionDAORest(restClient));
        this.configuracionEmailDAO = dao(() -> new ConfiguracionEmailDAOPostgres(), () -> new ConfiguracionEmailDAORest(restClient));
        this.percheroDAO = dao(() -> new PercheroDAOPostgres(), () -> new PercheroDAORest(restClient));
        this.notaVentaDetalleDAO = dao(() -> new NotaVentaDetalleDAOPostgres(), () -> new NotaVentaDetalleDAORest(restClient));
        this.ubicacionPerchaDAO = dao(() -> new UbicacionPerchaDAOPostgres(), () -> new UbicacionPerchaDAORest(restClient));
        this.codigoDAO = dao(() -> new CodigoDAOPostgres(), () -> new CodigoDAORest(restClient));
        this.repuestoChatbotDAO = dao(() -> new RepuestoChatbotDAOPostgres(), () -> new RepuestoChatbotDAORest(restClient));
        this.herramientasAgente = dao(() -> new com.vendex.dao.HerramientasAgenteDAOPostgres(),
                () -> new com.vendex.remote.HerramientasAgenteDAORest(restClient));
        this.alertaDAO = dao(() -> new AlertaDAOPostgres(), () -> new AlertaDAORest(restClient));
        this.secuenciaBloqueDAO = dao(() -> new SecuenciaBloqueDAOPostgres(), () -> new SecuenciaBloqueDAORest(restClient));
        this.loginIntentoLogDAO = dao(() -> new LoginIntentoLogDAOPostgres(), () -> new LoginIntentoLogDAORest(restClient));
        this.dashboardDAO = dao(() -> new DashboardDAOPostgres(), () -> new DashboardDAORest(restClient));
        this.sucursalDAO = dao(() -> new SucursalDAOPostgres(), () -> new SucursalDAORest(restClient));
        this.puntoEmisionDAO = dao(() -> new PuntoEmisionDAOPostgres(), () -> new PuntoEmisionDAORest(restClient));
        this.transferenciaInventarioDAO = dao(() -> new TransferenciaInventarioDAOPostgres(), () -> new TransferenciaInventarioDAORest(restClient));
        this.vehiculoDAO = dao(() -> new VehiculoDAOPostgres(), () -> new VehiculoDAORest(restClient));
        this.inventarioVehiculoDAO = dao(() -> new InventarioVehiculoDAOPostgres(), () -> new InventarioVehiculoDAORest(restClient));
        // Medición Vendexi (solo local por ahora; modalidad central llega con Fase 6)
        this.vendexiConsumoDAO = dao(() -> new VendexiConsumoDAOPostgres(), () -> new VendexiConsumoDAORest(restClient));
        this.vetxiHistorialDAO = dao(() -> new VetxiHistorialDAOPostgres(), () -> new VetxiHistorialDAORest(restClient));
        // Fase 6b: administración central de licencias (siempre local en la instancia central)
        this.licenciaCentralDAO = new LicenciaCentralDAOPostgres();
        // Fase 7: permisos y sucursales por usuario (siempre local; modo remoto los resuelve el server)
        this.usuarioPermisoDAO = new UsuarioPermisoDAOPostgres();
        this.usuarioSucursalDAO = new UsuarioSucursalDAOPostgres();

        // Servicios con inyección por constructor
        this.facturaService = new FacturaService(
                empresaDAO, clienteDAO, inventarioDAO, facturaRegistroDAO, facturaDetalleDAO,
                secuenciaDAO, comprobanteDAO, cuentaPorCobrarDAO, historialProductoDAO, logDAO
        );
        this.facturaService.setAlertaDAO(alertaDAO);
        this.notaCreditoService = new NotaCreditoService(
                empresaDAO, clienteDAO, inventarioDAO, facturaRegistroDAO, facturaDetalleDAO,
                secuenciaDAO, comprobanteDAO, notaCreditoRegistroDAO, notaCreditoDetalleDAO,
                historialProductoDAO, cajaSesionDAO, cajaMovimientoDAO, logDAO
        );
        this.notaDebitoService = new NotaDebitoService(
                empresaDAO, clienteDAO, facturaRegistroDAO, secuenciaDAO, comprobanteDAO,
                notaDebitoRegistroDAO, notaDebitoMotivoDAO, cajaSesionDAO, cajaMovimientoDAO, logDAO
        );
        this.guiaRemisionService = new GuiaRemisionService(
                empresaDAO, clienteDAO, facturaRegistroDAO, secuenciaDAO, comprobanteDAO,
                guiaRemisionRegistroDAO, guiaRemisionDestinatarioDAO, guiaRemisionDetalleDAO, logDAO
        );
        this.retencionService = new RetencionService(
                empresaDAO, proveedorDAO, secuenciaDAO, comprobanteDAO,
                retencionRegistroDAO, retencionDocumentoSustentoDAO, retencionDetalleDAO, logDAO
        );
        this.transferenciaInventarioService = new TransferenciaInventarioService(
                inventarioDAO, sucursalDAO, transferenciaInventarioDAO, logDAO
        );
        this.prestamoService = new PrestamoService(prestamoDAO, entidadFinancieraDAO, ventaResumenDAO);
        this.alertaService = new AlertaService(alertaDAO, inventarioDAO, cuentaPorCobrarDAO, prestamoDAO, prestamoService);
        // Metas con la misma instancia de préstamos y servicio que usan las alertas.
        this.ventasVendedorReporteDAO = dao(
                () -> new VentasVendedorReporteDAOPostgres(prestamoDAO, prestamoService),
                () -> new VentasVendedorReporteDAORest(restClient));
        this.utilidadMargenReporteDAO = dao(
                UtilidadMargenReporteDAOPostgres::new,
                () -> new UtilidadMargenReporteDAORest(restClient));
        this.comprasProveedorReporteDAO = dao(
                ComprasProveedorReporteDAOPostgres::new,
                () -> new ComprasProveedorReporteDAORest(restClient));
        this.evolucionCostoReporteDAO = dao(
                EvolucionCostoReporteDAOPostgres::new,
                () -> new EvolucionCostoReporteDAORest(restClient));
        this.prestamosCuotasReporteDAO = dao(
                PrestamosCuotasReporteDAOPostgres::new,
                () -> new PrestamosCuotasReporteDAORest(restClient));
        this.cajaService = new CajaService(cajaSesionDAO, cajaMovimientoDAO);
        this.certificadoAlertaService = new CertificadoAlertaService(certificadoEstadoDAO, empresaDAO);
        this.servicioReintentoSri = new ServicioReintentoSri(
                comprobantePendienteSriDAO, comprobanteDAO, facturaRegistroDAO,
                notaCreditoRegistroDAO, notaDebitoRegistroDAO, guiaRemisionRegistroDAO, retencionRegistroDAO
        );
        this.vendexiConsumoService = new VendexiConsumoService(vendexiConsumoDAO);
        this.vetxiHistorialService = new VetxiHistorialService(vetxiHistorialDAO);
        this.analisisEmpresarialService = new AnalisisEmpresarialService(
                inventarioDAO, dashboardDAO, historialProductoDAO, vendexiConsumoService);
    }

    public static AppContext getInstance() {
        if (instancia == null) {
            synchronized (AppContext.class) {
                if (instancia == null) instancia = new AppContext();
            }
        }
        return instancia;
    }

    /** Para tests: permite reemplazar la instancia singleton con mocks */
    public static void setInstance(AppContext ctx) {
        instancia = ctx;
    }

    public static void reset() {
        instancia = null;
    }
}
