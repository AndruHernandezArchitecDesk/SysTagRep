package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.AnexoContador;
import com.vendex.model.AnexoResumenFila;
import com.vendex.model.AntiguedadDocumento;
import com.vendex.model.AntiguedadSaldoFila;
import com.vendex.model.ClasificacionAbc;
import com.vendex.model.EstadoCuenta;
import com.vendex.model.Kardex;
import com.vendex.model.KardexMovimiento;
import com.vendex.model.KardexProducto;
import com.vendex.model.PaginaAntiguedadSaldo;
import com.vendex.model.PaginaResumenIva;
import com.vendex.model.ResumenIvaMes;
import com.vendex.model.UtilidadMargenReporte;
import com.vendex.model.VentasClienteItem;
import com.vendex.model.VentasClienteReporte;
import com.vendex.model.VentasProductoItem;
import com.vendex.model.VentasProductoReporte;
import com.vendex.model.VentasVendedorItem;
import com.vendex.model.VentasVendedorReporte;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Paso 30 — pruebas de cuadre contra PostgreSQL real.
 *
 * <p>Se crea una base temporal única con Flyway hasta V49 (V50 depende de
 * columnas que aún no crean las migraciones: ver docs/reporteria_cuadre.md) y
 * se completa con el DDL suplementario que en producción aplican los
 * {@code ensure*}. El fixture es controlado e incluye servicios, anulados,
 * notas de crédito con/sin reingreso, dos sucursales, stock negativo y
 * transferencias.</p>
 *
 * <p>Cada cruce se valida contra SQL directo sobre las tablas de origen, no
 * solo entre DAOs, para que un error silencioso (los DAOs devuelven listas
 * vacías al capturar SQLException) haga fallar la prueba.</p>
 */
class CuadreReportesPostgresTest {

    private static final String PG_HOST = System.getProperty("vendex.test.pg.host", "localhost");
    private static final String PG_PORT = System.getProperty("vendex.test.pg.port", "5432");
    private static final String PG_USER = System.getProperty("vendex.test.pg.user", "postgres");
    private static final String PG_PASS = System.getProperty("vendex.test.pg.password", "admin");
    private static final String ADMIN_URL = "jdbc:postgresql://" + PG_HOST + ":" + PG_PORT + "/postgres";

    private static Connection admin;
    private static String dbName;
    private static String tempUrl;

    private static final LocalDate MARZO_INICIO = LocalDate.of(2025, 3, 1);
    private static final LocalDate MARZO_FIN = LocalDate.of(2025, 3, 31);
    private static final LocalDate CORTE_MARZO = LocalDate.of(2025, 3, 31);
    private static final LocalDate CORTE_ABRIL = LocalDate.of(2025, 4, 30);

    @BeforeAll
    static void crearBaseYFixture() throws Exception {
        try {
            admin = DriverManager.getConnection(ADMIN_URL, PG_USER, PG_PASS);
        } catch (SQLException e) {
            admin = null;
        }
        assumeTrue(admin != null, "PostgreSQL local no disponible en " + ADMIN_URL
                + " (configurar con -Dvendex.test.pg.* para ejecutar el cuadre)");

        dbName = "testdb_cuadre_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        tempUrl = "jdbc:postgresql://" + PG_HOST + ":" + PG_PORT + "/" + dbName;
        ejecutarAdmin("CREATE DATABASE \"" + dbName + "\"");

        boolean ok = false;
        try {
            Flyway flyway = Flyway.configure()
                    .dataSource(tempUrl, PG_USER, PG_PASS)
                    .locations("classpath:db/migration")
                    .target(MigrationVersion.fromVersion("49"))
                    .baselineOnMigrate(false)
                    .validateOnMigrate(true)
                    .load();
            flyway.migrate();

            try (Connection con = DriverManager.getConnection(tempUrl, PG_USER, PG_PASS)) {
                aplicarDdlSuplementario(con);
                sembrarFixture(con);
            }

            DatabaseConnection.setConnectionParams(tempUrl, PG_USER, PG_PASS);
            ok = true;
        } finally {
            if (!ok) {
                DatabaseConnection.resetToDefault();
                eliminarBaseTemporal();
            }
        }
    }

    @AfterAll
    static void limpiar() throws Exception {
        DatabaseConnection.resetToDefault();
        try {
            eliminarBaseTemporal();
        } finally {
            if (admin != null) admin.close();
        }
    }

    // ------------------------------------------------------------------
    // 1) Reporte de ventas = suma de facturas - notas de crédito
    // ------------------------------------------------------------------

    @Test
    void ventasDeMarzo_cuadranEntreReportesYContraDetalle() throws Exception {
        BigDecimal detalleFacturas = escalar(
                "SELECT COALESCE(SUM(COALESCE(fd.subtotal, fd.precio_total, fd.cantidad * fd.precio_unitario, 0)), 0)"
                        + " FROM factura_detalle fd JOIN factura_registro fr ON fr.id = fd.factura_registro_id"
                        + " LEFT JOIN inventario i ON i.id = fd.inventario_id"
                        + " WHERE COALESCE(fr.fecha, fr.fecha_registro)::date BETWEEN ? AND ?"
                        + "   AND COALESCE(fr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
                        + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
                        + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'",
                MARZO_INICIO, MARZO_FIN);
        BigDecimal detalleNc = escalar(
                "SELECT COALESCE(SUM(-COALESCE(ncd.precio_total_sin_impuesto,"
                        + " ncd.cantidad * COALESCE(ncd.precio_unitario, 0) - COALESCE(ncd.descuento, 0), 0)), 0)"
                        + " FROM nota_credito_detalle ncd"
                        + " JOIN nota_credito_registro ncr ON ncr.id = ncd.nota_credito_id"
                        + " LEFT JOIN factura_detalle fd ON fd.id = ncd.factura_detalle_id"
                        + " LEFT JOIN inventario i ON i.id = COALESCE(ncd.inventario_id, fd.inventario_id)"
                        + " WHERE COALESCE(ncr.fecha_emision, ncr.creado_en)::date BETWEEN ? AND ?"
                        + "   AND COALESCE(ncr.estado_sri, '') NOT IN ('ANULADO', 'ANULADA')"
                        + "   AND UPPER(TRIM(COALESCE(i.codigo, fd.codigo, ''))) <> '000'"
                        + "   AND UPPER(TRIM(COALESCE(i.descripcion, fd.descripcion, ''))) <> 'SERVICIO LOGISTICO'",
                MARZO_INICIO, MARZO_FIN);
        assertMoney("80.00", detalleFacturas, "detalle de facturas sin servicio ni anuladas");
        assertMoney("-24.00", detalleNc, "notas de crédito netas sin anuladas");
        assertMoney("56.00", detalleFacturas.add(detalleNc), "facturas netas - NC = venta neta");

        VentasProductoReporteDAO productoDAO = new VentasProductoReporteDAOPostgres();
        VentasProductoReporte productoGlobal = productoDAO.cargar(
                null, MARZO_INICIO, MARZO_FIN, "PRODUCTO", "DESC");
        assertEquals(3, productoGlobal.getRegistros());
        assertEquals(6, productoGlobal.getTotalUnidades());
        assertMoney("56.00", productoGlobal.getTotalVenta());
        assertProducto(productoGlobal, "P001", "Pastillas de freno", 3, "36.00");
        assertProducto(productoGlobal, "P002", "Filtro de aceite", 2, "16.00");
        assertProducto(productoGlobal, "P003", "Bujía de encendido", 1, "4.00");

        VentasProductoReporte productoB1 = productoDAO.cargar(
                1, MARZO_INICIO, MARZO_FIN, "PRODUCTO", "DESC");
        assertEquals(3, productoB1.getRegistros());
        assertEquals(4, productoB1.getTotalUnidades());
        assertMoney("32.00", productoB1.getTotalVenta());

        VentasProductoReporte productoB2 = productoDAO.cargar(
                2, MARZO_INICIO, MARZO_FIN, "PRODUCTO", "DESC");
        assertEquals(1, productoB2.getRegistros());
        assertMoney("24.00", productoB2.getTotalVenta());
        assertProducto(productoB2, "P001", "Pastillas de freno", 2, "24.00");

        VentasProductoReporte porMarca = productoDAO.cargar(
                null, MARZO_INICIO, MARZO_FIN, "MARCA", "DESC");
        assertMoney("56.00", porMarca.getTotalVenta());
        assertEquals(2, porMarca.getRegistros());
        assertProducto(porMarca, "", "Genérica", 4, "40.00");
        assertProducto(porMarca, "", "Premium", 2, "16.00");

        VentasProductoReporte porGrupo = productoDAO.cargar(
                null, MARZO_INICIO, MARZO_FIN, "GRUPO", "DESC");
        assertMoney("56.00", porGrupo.getTotalVenta());
        assertEquals(2, porGrupo.getRegistros());
        assertProducto(porGrupo, "", "Frenos", 4, "40.00");
        assertProducto(porGrupo, "", "Filtros", 2, "16.00");

        VentasClienteReporteDAO clienteDAO = new VentasClienteReporteDAOPostgres();
        VentasClienteReporte clienteGlobal = clienteDAO.cargar(
                null, MARZO_INICIO, MARZO_FIN, "MEJORES");
        assertEquals(3, clienteGlobal.getClientes());
        assertEquals(2, clienteGlobal.getClientesConCompras());
        assertEquals(1, clienteGlobal.getClientesSinCompras());
        assertEquals(4, clienteGlobal.getTotalFacturas(),
                "cuenta cabeceras no anuladas, incluida la factura de servicio");
        assertMoney("56.00", clienteGlobal.getTotalVenta());
        assertMoney("14.00", clienteGlobal.getTicketPromedio());
        assertCliente(clienteGlobal, "Juan Pérez", 2, "12.00");
        assertCliente(clienteGlobal, "María López", 2, "44.00");
        assertCliente(clienteGlobal, "Carlos Ruiz", 0, "0.00");

        VentasClienteReporte clienteB1 = clienteDAO.cargar(
                1, MARZO_INICIO, MARZO_FIN, "MEJORES");
        assertMoney("32.00", clienteB1.getTotalVenta());
        assertEquals(3, clienteB1.getTotalFacturas());
        assertCliente(clienteB1, "Juan Pérez", 2, "12.00");
        assertCliente(clienteB1, "María López", 1, "20.00");
        assertCliente(clienteB1, "Carlos Ruiz", 0, "0.00");

        VentasClienteReporte clienteB2 = clienteDAO.cargar(
                2, MARZO_INICIO, MARZO_FIN, "MEJORES");
        assertMoney("24.00", clienteB2.getTotalVenta());
        assertEquals(1, clienteB2.getTotalFacturas());
        assertCliente(clienteB2, "María López", 1, "24.00");

        VentasVendedorReporte vendedorGlobal = new VentasVendedorReporteDAOPostgres().cargar(
                null, MARZO_INICIO, MARZO_FIN);
        assertEquals(2, vendedorGlobal.getVendedores());
        assertEquals(4, vendedorGlobal.getTotalFacturas());
        assertMoney("56.00", vendedorGlobal.getTotalVenta());
        assertVendedor(vendedorGlobal, "Ana Pérez", 3, "32.00");
        assertVendedor(vendedorGlobal, "Luis Gómez", 1, "24.00");

        VentasVendedorReporte vendedorB1 = new VentasVendedorReporteDAOPostgres().cargar(
                1, MARZO_INICIO, MARZO_FIN);
        assertEquals(1, vendedorB1.getVendedores());
        assertEquals(3, vendedorB1.getTotalFacturas());
        assertMoney("32.00", vendedorB1.getTotalVenta());

        ClasificacionAbcReporteDAO abcDAO = new ClasificacionAbcReporteDAOPostgres();
        ClasificacionAbc abcGlobal = abcDAO.cargar(
                null, MARZO_INICIO, MARZO_FIN, "VENTA", 80, 15);
        assertEquals(3, abcGlobal.getProductos());
        assertMoney("56.00", abcGlobal.getTotalVenta());
        assertMoney("16.00", abcGlobal.getTotalUtilidad());
        ClasificacionAbc abcUtilidad = abcDAO.cargar(
                null, MARZO_INICIO, MARZO_FIN, "UTILIDAD", 80, 15);
        assertMoney("56.00", abcUtilidad.getTotalVenta());
        assertMoney("16.00", abcUtilidad.getTotalUtilidad());
        ClasificacionAbc abcB1 = abcDAO.cargar(
                1, MARZO_INICIO, MARZO_FIN, "VENTA", 80, 15);
        assertMoney("32.00", abcB1.getTotalVenta());
        assertMoney("12.00", abcB1.getTotalUtilidad());
        ClasificacionAbc abcB2 = abcDAO.cargar(
                2, MARZO_INICIO, MARZO_FIN, "VENTA", 80, 15);
        assertMoney("24.00", abcB2.getTotalVenta());
        assertMoney("4.00", abcB2.getTotalUtilidad());

        UtilidadMargenReporteDAO margenDAO = new UtilidadMargenReporteDAOPostgres();
        UtilidadMargenReporte margenProducto = margenDAO.cargar(
                null, MARZO_INICIO, MARZO_FIN, "PRODUCTO");
        assertEquals(3, margenProducto.getProductos());
        assertEquals(6, margenProducto.getTotalUnidades());
        assertMoney("56.00", margenProducto.getTotalVenta());
        assertMoney("40.00", margenProducto.getTotalCosto());
        assertMoney("16.00", margenProducto.getTotalUtilidad());
        assertMoney("28.6", margenProducto.getMargenPct().setScale(1));

        UtilidadMargenReporte margenFactura = margenDAO.cargar(
                null, MARZO_INICIO, MARZO_FIN, "FACTURA");
        assertEquals(3, margenFactura.getFacturas());
        assertMoney("56.00", margenFactura.getTotalVenta());
        assertMoney("40.00", margenFactura.getTotalCosto());
        assertMoney("16.00", margenFactura.getTotalUtilidad());

        UtilidadMargenReporte margenB1 = margenDAO.cargar(
                1, MARZO_INICIO, MARZO_FIN, "PRODUCTO");
        assertMoney("32.00", margenB1.getTotalVenta());
        assertMoney("20.00", margenB1.getTotalCosto());
        assertMoney("12.00", margenB1.getTotalUtilidad());

        AnexoContadorReporteDAO anexoDAO = new AnexoContadorReporteDAOPostgres();
        AnexoContador anexo = anexoDAO.cargar(MARZO_INICIO, MARZO_FIN, null, null);
        assertEquals(4, anexo.getVentas().size(), "facturas no anuladas incluye servicio");
        BigDecimal anexoBase = sumar(anexo.getVentas().stream().map(v -> v.getBaseImponible()).toList());
        BigDecimal anexoIva = sumar(anexo.getVentas().stream().map(v -> v.getIva()).toList());
        BigDecimal anexoTotal = sumar(anexo.getVentas().stream().map(v -> v.getTotal()).toList());
        assertMoney("95.00", anexoBase);
        assertMoney("12.00", anexoIva);
        assertMoney("107.00", anexoTotal);
        assertEquals(2, anexo.getCompras().size());
        assertMoney("70.00", sumar(anexo.getCompras().stream().map(c -> c.getBaseImponible()).toList()));
        assertMoney("10.50", sumar(anexo.getCompras().stream().map(c -> c.getIva()).toList()));
        assertMoney("80.50", sumar(anexo.getCompras().stream().map(c -> c.getTotal()).toList()));
        assertTrue(anexo.getRetenciones().isEmpty());
        assertEquals(2, anexo.getAnulados().size(),
                "factura anulada + nota de crédito anulada");
        assertMoney("82.80", sumar(anexo.getAnulados().stream().map(a -> a.getTotal()).toList()));

        List<AnexoResumenFila> resumen = anexo.resumenFilas();
        assertEquals(4, resumen.size());
        assertEquals("Ventas", resumen.get(0).getHoja());
        assertEquals(4, resumen.get(0).getRegistros());
        assertMoney("107.00", resumen.get(0).getTotal());
        assertEquals("Compras", resumen.get(1).getHoja());
        assertEquals(2, resumen.get(1).getRegistros());
        assertMoney("80.50", resumen.get(1).getTotal());
        assertEquals("Anulados", resumen.get(3).getHoja());
        assertEquals(2, resumen.get(3).getRegistros());
        assertMoney("82.80", resumen.get(3).getTotal());

        // Cuadre entre hojas: base de facturas - NC = venta neta; la factura de
        // servicio (15.00, 0% IVA) es la unica diferencia frente al reporte de ventas.
        assertMoney("56.00", anexoBase.subtract(detalleNc.abs()).subtract(new BigDecimal("15.00")));
        assertEquals(0, productoGlobal.getTotalVenta().compareTo(anexoBase.subtract(detalleNc.abs()).subtract(new BigDecimal("15.00"))));

        AnexoContador anexoB1 = anexoDAO.cargar(MARZO_INICIO, MARZO_FIN, 1, null);
        assertEquals(3, anexoB1.getVentas().size());
        assertMoney("79.40", sumar(anexoB1.getVentas().stream().map(v -> v.getTotal()).toList()));
        assertEquals(2, anexoB1.getCompras().size());

        AnexoContador anexoB2 = anexoDAO.cargar(MARZO_INICIO, MARZO_FIN, 2, null);
        assertEquals(1, anexoB2.getVentas().size());
        assertMoney("27.60", sumar(anexoB2.getVentas().stream().map(v -> v.getTotal()).toList()));
        assertTrue(anexoB2.getCompras().isEmpty());
    }

    @Test
    void ventasDeFebrero_cuadranConNotaDeCreditoDeFacturaAnterior() {
        LocalDate febInicio = LocalDate.of(2025, 2, 1);
        LocalDate febFin = LocalDate.of(2025, 2, 28);

        VentasProductoReporte producto = new VentasProductoReporteDAOPostgres().cargar(
                null, febInicio, febFin, "PRODUCTO", "DESC");
        assertMoney("-8.00", producto.getTotalVenta());
        assertEquals(1, producto.getRegistros());
        assertProducto(producto, "P002", "Filtro de aceite", -1, "-8.00");

        VentasClienteReporte cliente = new VentasClienteReporteDAOPostgres().cargar(
                null, febInicio, febFin, "MEJORES");
        assertMoney("-8.00", cliente.getTotalVenta());
        assertEquals(0, cliente.getTotalFacturas());
        assertCliente(cliente, "María López", 0, "-8.00");

        VentasVendedorReporte vendedor = new VentasVendedorReporteDAOPostgres().cargar(
                null, febInicio, febFin);
        assertMoney("-8.00", vendedor.getTotalVenta());
        assertEquals(0, vendedor.getTotalFacturas());
        assertVendedor(vendedor, "Ana Pérez", 0, "-8.00");

        UtilidadMargenReporte margenProducto = new UtilidadMargenReporteDAOPostgres().cargar(
                null, febInicio, febFin, "PRODUCTO");
        assertMoney("-8.00", margenProducto.getTotalVenta());
        assertMoney("-4.00", margenProducto.getTotalCosto());
        assertMoney("-4.00", margenProducto.getTotalUtilidad());
        assertEquals(1, margenProducto.getProductos());

        UtilidadMargenReporte margenFactura = new UtilidadMargenReporteDAOPostgres().cargar(
                null, febInicio, febFin, "FACTURA");
        assertMoney("-8.00", margenFactura.getTotalVenta());
        assertMoney("-4.00", margenFactura.getTotalCosto());
        assertEquals(1, margenFactura.getFacturas());
        assertEquals(7, margenFactura.getItems().get(0).getFacturaId(),
                "la NC se imputa a la factura de enero que la originó");

        ClasificacionAbc abc = new ClasificacionAbcReporteDAOPostgres().cargar(
                null, febInicio, febFin, "VENTA", 80, 15);
        assertEquals(0, abc.getProductos(), "ABC solo considera productos con venta neta positiva");
        assertMoney("0.00", abc.getTotalVenta());
    }

    // ------------------------------------------------------------------
    // 2) Antigüedad de saldos = cuentas por cobrar / pagar
    // ------------------------------------------------------------------

    @Test
    void carteraDeMarzo_cuadraConAntiguedadYEstadoDeCuenta() throws Exception {
        BigDecimal sqlCobrarMarzo = escalar(
                "SELECT COALESCE(SUM(COALESCE(total, 0) - COALESCE(adelanto, 0)), 0)"
                        + " FROM cuentas_por_cobrar"
                        + " WHERE estado = 'Pendiente' AND fecha_registro <= ?::date",
                CORTE_MARZO);
        BigDecimal sqlPagarMarzo = escalar(
                "SELECT COALESCE(SUM(COALESCE(total, 0) - COALESCE(adelanto, 0)), 0)"
                        + " FROM cuentas_por_pagar"
                        + " WHERE estado = 'Pendiente' AND fecha_registro <= ?::date",
                CORTE_MARZO);
        assertMoney("134.00", sqlCobrarMarzo);
        assertMoney("85.00", sqlPagarMarzo);

        AntiguedadSaldoReporteDAOPostgres antiguedad = new AntiguedadSaldoReporteDAOPostgres();
        PaginaAntiguedadSaldo cobrar = antiguedad.listar(
                "COBRAR", CORTE_MARZO, null, "", 1, 50);
        assertEquals(2, cobrar.getTotal());
        assertEquals(2, cobrar.getItems().size());
        assertMoney("134.00", sumarCobrar(cobrar));
        AntiguedadSaldoFila juan = buscarAntiguedad(cobrar, "Juan Pérez");
        assertMoney("0.00", juan.getCorriente());
        assertMoney("36.40", juan.getD1a30());
        assertMoney("70.00", juan.getMas90());
        assertMoney("106.40", juan.getTotal());
        AntiguedadSaldoFila maria = buscarAntiguedad(cobrar, "María López");
        assertMoney("0.00", maria.getCorriente());
        assertMoney("27.60", maria.getD1a30());
        assertMoney("27.60", maria.getTotal());

        PaginaAntiguedadSaldo cobrarB1 = antiguedad.listar(
                "COBRAR", CORTE_MARZO, 1, "", 1, 50);
        assertEquals(1, cobrarB1.getTotal());
        assertMoney("106.40", sumarCobrar(cobrarB1));
        PaginaAntiguedadSaldo cobrarB2 = antiguedad.listar(
                "COBRAR", CORTE_MARZO, 2, "", 1, 50);
        assertEquals(1, cobrarB2.getTotal());
        assertMoney("27.60", sumarCobrar(cobrarB2));

        PaginaAntiguedadSaldo cobrarAbril = antiguedad.listar(
                "COBRAR", CORTE_ABRIL, null, "", 1, 50);
        assertEquals(2, cobrarAbril.getTotal());
        assertMoney("144.00", sumarCobrar(cobrarAbril));
        PaginaAntiguedadSaldo cobrarAbrilB2 = antiguedad.listar(
                "COBRAR", CORTE_ABRIL, 2, "", 1, 50);
        assertMoney("37.60", sumarCobrar(cobrarAbrilB2));

        List<AntiguedadDocumento> docsJuan = antiguedad.detalle(
                "COBRAR", 1, CORTE_MARZO, null);
        assertEquals(2, docsJuan.size());
        assertMoney("106.40", sumar(sumarDocs(docsJuan), BigDecimal.ZERO));
        AntiguedadDocumento proformaJuan = docsJuan.stream()
                .filter(d -> "PROF-001".equals(d.getCodigo())).findFirst().orElseThrow();
        assertMoney("100.00", proformaJuan.getTotal());
        assertMoney("30.00", proformaJuan.getAdelanto());
        assertMoney("70.00", proformaJuan.getSaldo());

        PaginaAntiguedadSaldo pagar = antiguedad.listar(
                "PAGAR", CORTE_MARZO, null, "", 1, 50);
        assertEquals(2, pagar.getTotal());
        assertMoney("85.00", sumarPagar(pagar));
        AntiguedadSaldoFila andina = buscarAntiguedad(pagar, "Distribuidora Andina");
        assertMoney("40.00", andina.getCorriente());
        assertMoney("15.00", andina.getMas90());
        assertMoney("55.00", andina.getTotal());
        AntiguedadSaldoFila norte = buscarAntiguedad(pagar, "Repuestos Norte");
        assertMoney("30.00", norte.getCorriente());
        assertMoney("30.00", norte.getTotal());

        PaginaAntiguedadSaldo pagarB1 = antiguedad.listar(
                "PAGAR", CORTE_MARZO, 1, "", 1, 50);
        assertMoney("55.00", sumarPagar(pagarB1));
        PaginaAntiguedadSaldo pagarB2 = antiguedad.listar(
                "PAGAR", CORTE_MARZO, 2, "", 1, 50);
        assertMoney("30.00", sumarPagar(pagarB2));
        PaginaAntiguedadSaldo pagarAbril = antiguedad.listar(
                "PAGAR", CORTE_ABRIL, null, "", 1, 50);
        assertMoney("115.00", sumarPagar(pagarAbril));
        PaginaAntiguedadSaldo pagarAbrilB2 = antiguedad.listar(
                "PAGAR", CORTE_ABRIL, 2, "", 1, 50);
        assertMoney("60.00", sumarPagar(pagarAbrilB2));

        List<AntiguedadDocumento> docsAndina = antiguedad.detalle(
                "PAGAR", 1, CORTE_MARZO, null);
        assertEquals(2, docsAndina.size());
        assertMoney("55.00", sumarDocs(docsAndina));

        List<Object[]> cxcActivas = new CuentaPorCobrarDAOPostgres().listarCreditosActivos();
        assertEquals(4, cxcActivas.size(),
                "Pendientes: 1, 2, 3 y 5; excluye la cuenta Pagada #4");
        List<Object[]> cxpActivas = new CuentaPorPagarDAOPostgres().listarCreditosActivos();
        assertEquals(4, cxpActivas.size(),
                "Pendientes: 1, 3, 4 y 5; excluye la cuenta Pagada #2");

        EstadoCuentaReporteDAOPostgres estadoDAO = new EstadoCuentaReporteDAOPostgres();
        EstadoCuenta estadoJuan = estadoDAO.cargar(
                "COBRAR", 1, MARZO_INICIO, MARZO_FIN, null, null);
        assertMoney("70.00", estadoJuan.getSaldoInicial());
        assertMoney("41.40", estadoJuan.getTotalCargos());
        assertMoney("32.60", estadoJuan.getTotalAbonos());
        assertMoney("78.80", estadoJuan.getSaldoFinal(),
                "saldo pendiente de cartera 106.40 - NC autorizadas 27.60");
        assertEquals(4, estadoJuan.getMovimientos().size());

        EstadoCuenta estadoMaria = estadoDAO.cargar(
                "COBRAR", 2, MARZO_INICIO, MARZO_FIN, 2, null);
        assertMoney("0.00", estadoMaria.getSaldoInicial());
        assertMoney("67.60", estadoMaria.getTotalCargos());
        assertMoney("40.00", estadoMaria.getTotalAbonos());
        assertMoney("27.60", estadoMaria.getSaldoFinal());
        assertEquals(0, estadoMaria.getSaldoFinal().compareTo(maria.getTotal()),
                "estado de cuenta de Maria = saldo por cobrar de la antiguedad");

        EstadoCuenta estadoMariaAbril = estadoDAO.cargar(
                "COBRAR", 2, LocalDate.of(2025, 4, 1), CORTE_ABRIL, 2, null);
        assertMoney("27.60", estadoMariaAbril.getSaldoInicial());
        assertMoney("10.00", estadoMariaAbril.getTotalCargos());
        assertMoney("37.60", estadoMariaAbril.getSaldoFinal());
        assertMoney("37.60", sumarCobrar(cobrarAbrilB2));

        EstadoCuenta estadoAndina = estadoDAO.cargar(
                "PAGAR", 1, MARZO_INICIO, MARZO_FIN, null, null);
        assertMoney("15.00", estadoAndina.getSaldoInicial());
        assertMoney("57.50", estadoAndina.getTotalCargos());
        assertMoney("17.50", estadoAndina.getTotalAbonos());
        assertMoney("55.00", estadoAndina.getSaldoFinal());
        assertEquals(0, estadoAndina.getSaldoFinal().compareTo(andina.getTotal()),
                "estado de cuenta por pagar = antiguedad del proveedor");

        EstadoCuenta estadoNorte = estadoDAO.cargar(
                "PAGAR", 2, MARZO_INICIO, MARZO_FIN, null, null);
        assertMoney("0.00", estadoNorte.getSaldoInicial());
        assertMoney("53.00", estadoNorte.getTotalCargos(),
                "23.00 de cuenta Pagada + 30.00 pendiente; la de abril queda fuera");
        assertMoney("23.00", estadoNorte.getTotalAbonos());
        assertMoney("30.00", estadoNorte.getSaldoFinal());
        assertEquals(0, estadoNorte.getSaldoFinal().compareTo(norte.getTotal()));
    }

    // ------------------------------------------------------------------
    // 3) Kardex = stock actual
    // ------------------------------------------------------------------

    @Test
    void kardex_cuadraConStockActualEnAmbasSucursales() {
        KardexReporteDAOPostgres kardexDAO = new KardexReporteDAOPostgres();
        List<KardexProducto> productos = kardexDAO.productos();
        assertEquals(3, productos.size(),
                "excluye servicios 000 y lotes inactivos");
        assertTrue(productos.stream().anyMatch(p -> "P001".equals(p.getCodigo())));
        assertTrue(productos.stream().anyMatch(p -> "P002".equals(p.getCodigo())));
        assertTrue(productos.stream().anyMatch(p -> "P003".equals(p.getCodigo())));
        assertFalse(productos.stream().anyMatch(p -> "000".equals(p.getCodigo())));
        assertFalse(productos.stream().anyMatch(p -> "INACTIVO".equals(p.getCodigo())));

        Kardex p001B1 = kardexDAO.cargar("P001", 1, MARZO_INICIO, MARZO_FIN);
        assertEquals("Pastillas de freno", p001B1.getDescripcion());
        assertEquals("Matriz", p001B1.getSucursal());
        assertEquals(8, p001B1.getStockActual(), "suma de lotes activos, ignora lote inactivo");
        assertEquals(7, p001B1.getSaldoInicial(), "ajuste residual antes del rango");
        assertEquals(6, p001B1.getTotalEntradas());
        assertEquals(5, p001B1.getTotalSalidas());
        assertEquals(8, p001B1.getSaldoFinal());
        assertEquals(0, p001B1.getDiferenciaStock());
        assertEquals(4, p001B1.getMovimientos().size(),
                "no incluye la factura ANULADA ni la NC sin reingreso");
        assertMovimiento(p001B1.getMovimientos().get(0), "Compra", 5, 0, 12);
        assertMovimiento(p001B1.getMovimientos().get(1), "Venta", 0, 3, 9);
        assertMovimiento(p001B1.getMovimientos().get(2), "Nota de crédito", 1, 0, 10);
        assertMovimiento(p001B1.getMovimientos().get(3), "Transferencia", 0, 2, 8);

        Kardex p001B2 = kardexDAO.cargar("P001", 2, MARZO_INICIO, MARZO_FIN);
        assertEquals("Norte", p001B2.getSucursal());
        assertEquals(2, p001B2.getStockActual(), "lote recibido por transferencia");
        assertEquals(2, p001B2.getSaldoInicial(), "stock inicial del lote");
        assertEquals(2, p001B2.getTotalEntradas());
        assertEquals(2, p001B2.getTotalSalidas());
        assertEquals(2, p001B2.getSaldoFinal());
        assertEquals(0, p001B2.getDiferenciaStock());
        assertEquals(2, p001B2.getMovimientos().size());
        assertMovimiento(p001B2.getMovimientos().get(0), "Venta", 0, 2, 0);
        assertMovimiento(p001B2.getMovimientos().get(1), "Transferencia", 2, 0, 2);

        Kardex p001Global = kardexDAO.cargar("P001", null, MARZO_INICIO, MARZO_FIN);
        assertEquals(10, p001Global.getStockActual());
        assertEquals(9, p001Global.getSaldoInicial());
        assertEquals(8, p001Global.getTotalEntradas());
        assertEquals(7, p001Global.getTotalSalidas());
        assertEquals(10, p001Global.getSaldoFinal());
        assertEquals(0, p001Global.getDiferenciaStock());
        assertEquals(6, p001Global.getMovimientos().size());

        Kardex p001Historico = kardexDAO.cargar(
                "P001", 1, LocalDate.of(1900, 1, 1), LocalDate.now());
        assertEquals(8, p001Historico.getStockActual());
        assertEquals(8, p001Historico.getSaldoFinal());
        assertEquals(0, p001Historico.getDiferenciaStock());
        assertEquals(5, p001Historico.getMovimientos().size());
        assertEquals("Ajuste", p001Historico.getMovimientos().get(0).getTipo());

        Kardex p002 = kardexDAO.cargar("P002", 1, MARZO_INICIO, MARZO_FIN);
        assertEquals(3, p002.getStockActual());
        assertEquals(0, p002.getSaldoInicial(),
                "ajuste +1 y venta de enero -1 quedan antes del rango");
        assertEquals(5, p002.getTotalEntradas());
        assertEquals(2, p002.getTotalSalidas());
        assertEquals(3, p002.getSaldoFinal());
        assertEquals(0, p002.getDiferenciaStock());
        assertEquals(2, p002.getMovimientos().size());

        Kardex p003 = kardexDAO.cargar("P003", 1, MARZO_INICIO, MARZO_FIN);
        assertEquals(-1, p003.getStockActual(), "stock negativo");
        assertEquals(0, p003.getSaldoInicial());
        assertEquals(0, p003.getTotalEntradas());
        assertEquals(1, p003.getTotalSalidas());
        assertEquals(-1, p003.getSaldoFinal());
        assertEquals(0, p003.getDiferenciaStock());
        assertEquals(1, p003.getMovimientos().size());
        assertMovimiento(p003.getMovimientos().get(0), "Venta", 0, 1, -1);
    }

    // ------------------------------------------------------------------
    // 4) Resumen de IVA = ventas y compras del período
    // ------------------------------------------------------------------

    @Test
    void resumenIva_cuadraConVentasYComprasPorMesYSucursal() {
        ResumenIvaReporteDAOPostgres ivaDAO = new ResumenIvaReporteDAOPostgres();

        PaginaResumenIva marzoGlobal = ivaDAO.listar(
                MARZO_INICIO, MARZO_FIN, null, null, 1, 50);
        assertEquals(1, marzoGlobal.getTotal());
        ResumenIvaMes marzo = marzoGlobal.getItems().get(0);
        assertEquals("2025-03", marzo.getMes());
        assertMoney("80.00", marzo.getVentasBaseGravada());
        assertMoney("15.00", marzo.getVentasBaseCero(), "factura de servicio 0% IVA");
        assertMoney("12.00", marzo.getVentasIva());
        assertMoney("24.00", marzo.getNcBaseGravada());
        assertMoney("0.00", marzo.getNcBaseCero());
        assertMoney("3.60", marzo.getNcIva());
        assertMoney("70.00", marzo.getComprasBase());
        assertMoney("10.50", marzo.getComprasIva());
        assertMoney("56.00", marzo.getBaseNetaGravada());
        assertMoney("-2.10", marzo.getIvaAPagar());

        VentasProductoReporte ventasMarzo = new VentasProductoReporteDAOPostgres().cargar(
                null, MARZO_INICIO, MARZO_FIN, "PRODUCTO", "DESC");
        assertEquals(0, marzo.getBaseNetaGravada().compareTo(ventasMarzo.getTotalVenta()),
                "base neta gravada del IVA = venta neta de reportes de ventas");

        AnexoContador anexoMarzo = new AnexoContadorReporteDAOPostgres().cargar(
                MARZO_INICIO, MARZO_FIN, null, null);
        assertMoney("70.00", sumar(anexoMarzo.getCompras().stream()
                .map(c -> c.getBaseImponible()).toList()));
        assertEquals(0, marzo.getComprasBase().compareTo(sumar(anexoMarzo.getCompras().stream()
                .map(c -> c.getBaseImponible()).toList())),
                "compras del IVA = base de compras del anexo");

        PaginaResumenIva marzoB1 = ivaDAO.listar(
                MARZO_INICIO, MARZO_FIN, 1, null, 1, 50);
        ResumenIvaMes marzo1 = marzoB1.getItems().get(0);
        assertMoney("56.00", marzo1.getVentasBaseGravada());
        assertMoney("15.00", marzo1.getVentasBaseCero());
        assertMoney("8.40", marzo1.getVentasIva());
        assertMoney("24.00", marzo1.getNcBaseGravada());
        assertMoney("3.60", marzo1.getNcIva());
        assertMoney("70.00", marzo1.getComprasBase());
        assertMoney("10.50", marzo1.getComprasIva());
        assertMoney("32.00", marzo1.getBaseNetaGravada());
        assertMoney("-5.70", marzo1.getIvaAPagar());

        PaginaResumenIva marzoB2 = ivaDAO.listar(
                MARZO_INICIO, MARZO_FIN, 2, null, 1, 50);
        ResumenIvaMes marzo2 = marzoB2.getItems().get(0);
        assertMoney("24.00", marzo2.getVentasBaseGravada());
        assertMoney("0.00", marzo2.getVentasBaseCero());
        assertMoney("3.60", marzo2.getVentasIva());
        assertMoney("0.00", marzo2.getNcBaseGravada());
        assertMoney("0.00", marzo2.getComprasBase());
        assertMoney("24.00", marzo2.getBaseNetaGravada());
        assertMoney("3.60", marzo2.getIvaAPagar());

        VentasProductoReporte ventasB1 = new VentasProductoReporteDAOPostgres().cargar(
                1, MARZO_INICIO, MARZO_FIN, "PRODUCTO", "DESC");
        VentasProductoReporte ventasB2 = new VentasProductoReporteDAOPostgres().cargar(
                2, MARZO_INICIO, MARZO_FIN, "PRODUCTO", "DESC");
        assertEquals(0, marzo1.getBaseNetaGravada().compareTo(ventasB1.getTotalVenta()));
        assertEquals(0, marzo2.getBaseNetaGravada().compareTo(ventasB2.getTotalVenta()));

        PaginaResumenIva eneroMarzo = ivaDAO.listar(
                LocalDate.of(2025, 1, 1), MARZO_FIN, null, null, 1, 50);
        assertEquals(3, eneroMarzo.getTotal());
        assertEquals("2025-03", eneroMarzo.getItems().get(0).getMes());
        assertEquals("2025-02", eneroMarzo.getItems().get(1).getMes());
        assertEquals("2025-01", eneroMarzo.getItems().get(2).getMes());

        ResumenIvaMes febrero = eneroMarzo.getItems().get(1);
        assertMoney("0.00", febrero.getVentasBaseGravada());
        assertMoney("8.00", febrero.getNcBaseGravada());
        assertMoney("1.20", febrero.getNcIva());
        assertMoney("0.00", febrero.getComprasBase());
        assertMoney("-8.00", febrero.getBaseNetaGravada());
        assertMoney("-1.20", febrero.getIvaAPagar());

        LocalDate febInicio = LocalDate.of(2025, 2, 1);
        LocalDate febFin = LocalDate.of(2025, 2, 28);
        VentasProductoReporte ventasFebrero = new VentasProductoReporteDAOPostgres().cargar(
                null, febInicio, febFin, "PRODUCTO", "DESC");
        assertEquals(0, febrero.getBaseNetaGravada().compareTo(ventasFebrero.getTotalVenta()),
                "IVA de febrero cruza con la NC de febrero aunque la factura sea de enero");

        ResumenIvaMes enero = eneroMarzo.getItems().get(2);
        assertMoney("8.00", enero.getVentasBaseGravada());
        assertMoney("1.20", enero.getVentasIva());
        assertMoney("0.00", enero.getNcBaseGravada());
        assertMoney("0.00", enero.getComprasBase());
        assertMoney("8.00", enero.getBaseNetaGravada());
        assertMoney("1.20", enero.getIvaAPagar());

        PaginaResumenIva filtroMes = ivaDAO.listar(
                LocalDate.of(2025, 1, 1), MARZO_FIN, null, "2025-02", 1, 50);
        assertEquals(1, filtroMes.getTotal());
        assertEquals("2025-02", filtroMes.getItems().get(0).getMes());
    }

    // ------------------------------------------------------------------
    // DDL suplementario (equivalente a los ensure* de produccion)
    // ------------------------------------------------------------------

    private static void aplicarDdlSuplementario(Connection con) throws SQLException {
        ejecutar(con,
                "CREATE TABLE IF NOT EXISTS cuentas_por_cobrar ("
                        + " id SERIAL PRIMARY KEY,"
                        + " nota_venta_id INTEGER,"
                        + " cliente_id INTEGER,"
                        + " total NUMERIC(12,2),"
                        + " meses_plazo INTEGER,"
                        + " interes NUMERIC(12,2),"
                        + " cuota_mensual NUMERIC(12,2),"
                        + " estado VARCHAR(20) DEFAULT 'Pendiente',"
                        + " fecha_registro TIMESTAMP DEFAULT now(),"
                        + " adelanto NUMERIC(12,2) DEFAULT 0,"
                        + " factura_registro_id INTEGER)",
                "CREATE TABLE IF NOT EXISTS cuentas_por_pagar ("
                        + " id SERIAL PRIMARY KEY,"
                        + " inventario_id INTEGER,"
                        + " proveedor_id INTEGER,"
                        + " total NUMERIC(12,2),"
                        + " meses_plazo INTEGER,"
                        + " interes NUMERIC(12,2),"
                        + " cuota_mensual NUMERIC(12,2),"
                        + " adelanto NUMERIC(12,2) DEFAULT 0,"
                        + " estado VARCHAR(20) DEFAULT 'Pendiente',"
                        + " fecha_registro TIMESTAMP DEFAULT now())",
                "ALTER TABLE factura_detalle ADD COLUMN IF NOT EXISTS subtotal NUMERIC(12,2)",
                "ALTER TABLE factura_detalle ADD COLUMN IF NOT EXISTS iva NUMERIC(12,2)",
                "ALTER TABLE factura_detalle ADD COLUMN IF NOT EXISTS descuento NUMERIC(12,2) DEFAULT 0",
                "ALTER TABLE factura_detalle ADD COLUMN IF NOT EXISTS total NUMERIC(12,2)",
                "ALTER TABLE factura_detalle ADD COLUMN IF NOT EXISTS fecha_registro TIMESTAMP DEFAULT now()",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS costo_sin_iva NUMERIC(12,2)",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS fecha_ingreso TIMESTAMP",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS proveedor_id INTEGER",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS grupo_id INTEGER",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS marca_id INTEGER",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS ubicacion_percha_id INTEGER",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS forma_pago VARCHAR(50) DEFAULT 'Efectivo'",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS meses_plazo INTEGER",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS interes NUMERIC(12,2)",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS numero_factura VARCHAR(100)",
                "ALTER TABLE inventario ADD COLUMN IF NOT EXISTS tag_codigo VARCHAR(100)",
                "ALTER TABLE comprobantes_electronicos ADD COLUMN IF NOT EXISTS fecha_emision TIMESTAMP DEFAULT now()"
        );
    }

    // ------------------------------------------------------------------
    // Fixture controlado
    // ------------------------------------------------------------------

    private static void sembrarFixture(Connection con) throws SQLException {
        ejecutar(con,
                "INSERT INTO sucursal(id, codigo, nombre, es_central, activo) VALUES"
                        + " (1, '001', 'Matriz', true, true),"
                        + " (2, '002', 'Norte', false, true)"
                        + " ON CONFLICT (id) DO UPDATE SET codigo = EXCLUDED.codigo,"
                        + " nombre = EXCLUDED.nombre, es_central = EXCLUDED.es_central, activo = EXCLUDED.activo",
                "INSERT INTO usuarios(id, username, password, nombre, apellido, rol, estado, activo) VALUES"
                        + " (1, 'ana', 'x', 'Ana', 'Pérez', 'usuario', true, true),"
                        + " (2, 'luis', 'x', 'Luis', 'Gómez', 'usuario', true, true)",

                "INSERT INTO cliente(id, nombre, identificacion, estado) VALUES"
                        + " (1, 'Juan Pérez', '0102030405', true),"
                        + " (2, 'María López', '0203040506', true),"
                        + " (3, 'Carlos Ruiz', '0304050607', true)",
                "INSERT INTO proveedor(id, nombre, identificacion, estado) VALUES"
                        + " (1, 'Distribuidora Andina', '1790012345001', true),"
                        + " (2, 'Repuestos Norte', '1790098765001', true)",
                "INSERT INTO marca(id, nombre, estado) VALUES"
                        + " (1, 'Genérica', true), (2, 'Premium', true)",
                "INSERT INTO grupo(id, nombre, estado) VALUES"
                        + " (1, 'Frenos', true), (2, 'Filtros', true)",

                // Lotes: la cantidad es el stock final; el Kardex reconcilia con el ajuste.
                "INSERT INTO inventario(id, codigo, descripcion, costo_sin_iva, cantidad, precio_venta,"
                        + " fecha_ingreso, estado, proveedor_id, grupo_id, marca_id, numero_factura, sucursal_id) VALUES"
                        + " (1, 'P001', 'Pastillas de freno', 10.00, 8, 12.00, '2025-02-01 09:00:00', true, 1, 1, 1, 'F001-001', 1),"
                        + " (2, 'P001', 'Pastillas de freno', 10.00, 2, 12.00, '2025-02-01 09:00:00', true, 1, 1, 1, NULL, 2),"
                        + " (3, 'P002', 'Filtro de aceite', 4.00, 3, 8.00, '2025-02-10 09:00:00', true, 2, 2, 2, 'F002-001', 1),"
                        + " (4, 'P003', 'Bujía de encendido', 2.00, -1, 4.00, '2025-02-15 09:00:00', true, 1, 1, 1, 'F003-001', 1),"
                        + " (5, '000', 'SERVICIO LOGISTICO', 0.00, 1, 15.00, '2025-02-01 09:00:00', true, NULL, NULL, NULL, NULL, 1),"
                        + " (6, 'P001', 'Pastillas de freno', 10.00, 50, 12.00, '2025-02-01 09:00:00', false, 1, 1, 1, 'INACTIVA', 1),"
                        + " (7, 'INACTIVO', 'Producto descontinuado', 1.00, 10, 2.00, '2025-02-01 09:00:00', false, NULL, NULL, NULL, NULL, 1)",

                // Facturas de venta: cabeceras consistentes con el detalle.
                "INSERT INTO factura_registro(id, cliente_id, fecha, codigo, forma_pago, subtotal, iva,"
                        + " descuento, total, clave_acceso, num_comprobante, ambiente_sri, estado_sri,"
                        + " fecha_registro, sucursal_id, usuario_id) VALUES"
                        + " (1, 1, '2025-03-05 10:00:00', '001-001-000000001', 'CREDITO', 36.00, 5.40, 0.00, 41.40,"
                        + "  'CLAVE-F001', '001-001-000000001', 'PRODUCCION', 'AUTORIZADO', '2025-03-05 10:00:00', 1, 1),"
                        + " (2, 2, '2025-03-08 12:00:00', '002-001-000000002', 'EFECTIVO', 24.00, 3.60, 0.00, 27.60,"
                        + "  'CLAVE-F002', '002-001-000000002', 'PRODUCCION', 'AUTORIZADO', '2025-03-08 12:00:00', 2, 2),"
                        + " (3, 2, '2025-03-12 09:30:00', '001-001-000000003', 'EFECTIVO', 20.00, 3.00, 0.00, 23.00,"
                        + "  'CLAVE-F003', '001-001-000000003', 'PRODUCCION', 'AUTORIZADO', '2025-03-12 09:30:00', 1, 1),"
                        + " (4, 3, '2025-03-14 15:00:00', '001-001-000000004', 'EFECTIVO', 60.00, 9.00, 0.00, 69.00,"
                        + "  'CLAVE-F004', '001-001-000000004', 'PRODUCCION', 'ANULADA', '2025-03-14 15:00:00', 1, 2),"
                        + " (5, 1, '2025-03-20 11:00:00', '001-001-000000005', 'EFECTIVO', 15.00, 0.00, 0.00, 15.00,"
                        + "  'CLAVE-F005', '001-001-000000005', 'PRODUCCION', 'AUTORIZADO', '2025-03-20 11:00:00', 1, 1),"
                        + " (7, 2, '2025-01-15 09:00:00', '001-001-000000007', 'EFECTIVO', 8.00, 1.20, 0.00, 9.20,"
                        + "  'CLAVE-F007', '001-001-000000007', 'PRODUCCION', 'AUTORIZADO', '2025-01-15 09:00:00', 1, 1)",

                "INSERT INTO factura_detalle(id, factura_registro_id, inventario_id, codigo, descripcion,"
                        + " cantidad, precio_unitario, precio_total, subtotal, iva, descuento, total) VALUES"
                        + " (1, 1, 1, 'P001', 'Pastillas de freno', 3, 12.00, 36.00, 36.00, 5.40, 0.00, 41.40),"
                        + " (2, 2, 2, 'P001', 'Pastillas de freno', 2, 12.00, 24.00, 24.00, 3.60, 0.00, 27.60),"
                        + " (3, 3, 3, 'P002', 'Filtro de aceite', 2, 8.00, 16.00, 16.00, 2.40, 0.00, 18.40),"
                        + " (4, 3, 4, 'P003', 'Bujía de encendido', 1, 4.00, 4.00, 4.00, 0.60, 0.00, 4.60),"
                        + " (5, 4, 1, 'P001', 'Pastillas de freno', 5, 12.00, 60.00, 60.00, 9.00, 0.00, 69.00),"
                        + " (6, 5, 5, '000', 'SERVICIO LOGISTICO', 1, 15.00, 15.00, 15.00, 0.00, 0.00, 15.00),"
                        + " (7, 7, 3, 'P002', 'Filtro de aceite', 1, 8.00, 8.00, 8.00, 1.20, 0.00, 9.20)",

                // Notas de crédito: una reingresa stock, otra no, una anulada y una de factura anterior.
                "INSERT INTO nota_credito_registro(id, clave_acceso, factura_registro_id, establecimiento,"
                        + " punto_emision, secuencial, fecha_emision, cliente_id, motivo, tipo_motivo,"
                        + " total_sin_impuestos, valor_iva, valor_modificacion, reingresa_stock, estado_sri,"
                        + " usuario_id, creado_en, sucursal_id) VALUES"
                        + " (1, 'CLAVE-NC001', 1, '001', '001', '000000101', '2025-03-10 10:00:00', 1,"
                        + "  'Devolución parcial', 'DEVOLUCION', 12.00, 1.80, 13.80, true, 'AUTORIZADO', 1,"
                        + "  '2025-03-10 10:00:00', 1),"
                        + " (2, 'CLAVE-NC002', 1, '001', '001', '000000102', '2025-03-15 10:00:00', 1,"
                        + "  'Descuento posterior', 'DESCUENTO', 12.00, 1.80, 13.80, false, 'AUTORIZADO', 1,"
                        + "  '2025-03-15 10:00:00', 1),"
                        + " (3, 'CLAVE-NC003', 1, '001', '001', '000000103', '2025-03-16 10:00:00', 1,"
                        + "  'Nota anulada', 'DEVOLUCION', 12.00, 1.80, 13.80, false, 'ANULADO', 1,"
                        + "  '2025-03-16 10:00:00', 1),"
                        + " (4, 'CLAVE-NC004', 7, '001', '001', '000000104', '2025-02-10 10:00:00', 2,"
                        + "  'Devolución factura enero', 'DEVOLUCION', 8.00, 1.20, 9.20, false, 'AUTORIZADO', 1,"
                        + "  '2025-02-10 10:00:00', 1)",
                "INSERT INTO nota_credito_detalle(id, nota_credito_id, factura_detalle_id, inventario_id,"
                        + " descripcion, cantidad, precio_unitario, descuento, codigo_porcentaje_iva,"
                        + " precio_total_sin_impuesto) VALUES"
                        + " (1, 1, 1, 1, 'Pastillas de freno', 1, 12.00, 0.00, '4', 12.00),"
                        + " (2, 2, 1, 1, 'Pastillas de freno', 1, 12.00, 0.00, '4', 12.00),"
                        + " (3, 3, 1, 1, 'Pastillas de freno', 1, 12.00, 0.00, '4', 12.00),"
                        + " (4, 4, 7, 3, 'Filtro de aceite', 1, 8.00, 0.00, '4', 8.00)",

                // Compras del período (base + IVA = total).
                "INSERT INTO factura_proveedor(id, numero_factura, proveedor_id, codigo, descripcion,"
                        + " grupo_id, marca_id, costo_sin_iva, iva, cantidad, total_linea, fecha,"
                        + " inventario_id, sucursal_id, cuenta_por_pagar_id, forma_pago, meses_plazo, interes) VALUES"
                        + " (1, 'F001-001', 1, 'P001', 'Pastillas de freno', 1, 1, 10.00, 1.50, 5, 57.50,"
                        + "  '2025-03-02 08:00:00', 1, 1, 1, 'CREDITO', 1, 0.00),"
                        + " (2, 'F002-001', 2, 'P002', 'Filtro de aceite', 2, 2, 4.00, 0.60, 5, 23.00,"
                        + "  '2025-03-04 08:00:00', 3, 1, 2, 'CREDITO', 1, 0.00)",

                // Cartera: pendientes, pagadas, adelantos, corte de marzo y cuenta de abril.
                "INSERT INTO nota_venta_registro(id, cliente_id, fecha, codigo, forma_pago, estado_sri,"
                        + " sucursal_id, usuario_id, fecha_registro) VALUES"
                        + " (1, 1, '2024-12-15 09:00:00', 'PROF-001', 'CREDITO', 'AUTORIZADO', 1, 1,"
                        + "  '2024-12-15 09:00:00'),"
                        + " (2, 2, '2025-03-09 11:00:00', 'PROF-002', 'CREDITO', 'AUTORIZADO', 2, 2,"
                        + "  '2025-03-09 11:00:00'),"
                        + " (3, 2, '2025-04-10 09:00:00', 'PROF-003', 'CREDITO', 'AUTORIZADO', 2, 2,"
                        + "  '2025-04-10 09:00:00')",
                "INSERT INTO cuentas_por_cobrar(id, nota_venta_id, factura_registro_id, cliente_id, total,"
                        + " meses_plazo, interes, cuota_mensual, adelanto, estado, fecha_registro) VALUES"
                        + " (1, NULL, 1, 1, 41.40, 1, 0.00, 0.00, 5.00, 'Pendiente', '2025-03-05 10:00:00'),"
                        + " (2, NULL, 2, 2, 27.60, 0, 0.00, 0.00, 0.00, 'Pendiente', '2025-03-08 12:00:00'),"
                        + " (3, 1, NULL, 1, 100.00, 2, 0.00, 0.00, 30.00, 'Pendiente', '2024-12-15 09:00:00'),"
                        + " (4, 2, NULL, 2, 40.00, 0, 0.00, 0.00, 40.00, 'Pagado', '2025-03-09 11:00:00'),"
                        + " (5, 3, NULL, 2, 10.00, 0, 0.00, 0.00, 0.00, 'Pendiente', '2025-04-10 09:00:00')",
                "INSERT INTO cuentas_por_pagar(id, inventario_id, proveedor_id, total, meses_plazo,"
                        + " interes, cuota_mensual, adelanto, estado, fecha_registro) VALUES"
                        + " (1, 1, 1, 57.50, 1, 0.00, 0.00, 17.50, 'Pendiente', '2025-03-02 08:00:00'),"
                        + " (2, 3, 2, 23.00, 1, 0.00, 0.00, 23.00, 'Pagado', '2025-03-04 08:00:00'),"
                        + " (3, 4, 1, 20.00, 1, 0.00, 0.00, 5.00, 'Pendiente', '2024-11-10 08:00:00'),"
                        + " (4, 2, 2, 30.00, 1, 0.00, 0.00, 0.00, 'Pendiente', '2025-03-25 08:00:00'),"
                        + " (5, 2, 2, 40.00, 1, 0.00, 0.00, 10.00, 'Pendiente', '2025-04-10 08:00:00')",

                "INSERT INTO transferencia_inventario(id, inventario_id, origen_sucursal_id,"
                        + " destino_sucursal_id, cantidad, estado, usuario_id, motivo, creado_en) VALUES"
                        + " (1, 1, 1, 2, 2, 'COMPLETADA', 1, 'Traslado a Norte', '2025-03-18 11:00:00')"
        );
    }

    // ------------------------------------------------------------------
    // Helpers de ejecucion / aserciones
    // ------------------------------------------------------------------

    private static void ejecutarAdmin(String sql) throws SQLException {
        try (Statement st = admin.createStatement()) {
            st.execute(sql);
        }
    }

    private static void eliminarBaseTemporal() throws SQLException {
        if (admin != null && dbName != null) {
            try (Statement st = admin.createStatement()) {
                st.execute("DROP DATABASE IF EXISTS \"" + dbName + "\" WITH (FORCE)");
            }
        }
    }

    private static void ejecutar(Connection con, String... statements) throws SQLException {
        try (Statement st = con.createStatement()) {
            for (String sql : statements) st.execute(sql);
        }
    }

    private static BigDecimal escalar(String sql, Object... params) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), "la consulta de control debe devolver una fila");
                BigDecimal valor = rs.getBigDecimal(1);
                return valor != null ? valor : BigDecimal.ZERO;
            }
        }
    }

    private static BigDecimal sumar(List<BigDecimal> valores) {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal v : valores) total = total.add(v != null ? v : BigDecimal.ZERO);
        return total;
    }

    private static BigDecimal sumar(BigDecimal a, BigDecimal b) {
        return a.add(b);
    }

    private static BigDecimal sumarCobrar(PaginaAntiguedadSaldo pagina) {
        return sumar(pagina.getItems().stream().map(AntiguedadSaldoFila::getTotal).toList());
    }

    private static BigDecimal sumarPagar(PaginaAntiguedadSaldo pagina) {
        return sumar(pagina.getItems().stream().map(AntiguedadSaldoFila::getTotal).toList());
    }

    private static BigDecimal sumarDocs(List<AntiguedadDocumento> docs) {
        return sumar(docs.stream().map(AntiguedadDocumento::getSaldo).toList());
    }

    private static AntiguedadSaldoFila buscarAntiguedad(PaginaAntiguedadSaldo pagina, String tercero) {
        return pagina.getItems().stream()
                .filter(f -> tercero.equals(f.getTercero()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No se encontro tercero " + tercero));
    }

    private static void assertProducto(VentasProductoReporte reporte, String codigo,
                                       String descripcion, int unidades, String venta) {
        VentasProductoItem item = reporte.getItems().stream()
                .filter(i -> descripcion.equals(i.getDescripcion())
                        && (codigo.isEmpty() || codigo.equals(i.getCodigo())))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No se encontro producto/marca/grupo " + descripcion));
        assertEquals(unidades, item.getUnidades(), "unidades de " + descripcion);
        assertMoney(venta, item.getVenta(), "venta de " + descripcion);
    }

    private static void assertCliente(VentasClienteReporte reporte, String nombre,
                                      int facturas, String venta) {
        VentasClienteItem item = reporte.getItems().stream()
                .filter(i -> nombre.equals(i.getNombre()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No se encontro cliente " + nombre));
        assertEquals(facturas, item.getFacturas(), "facturas de " + nombre);
        assertMoney(venta, item.getVenta(), "venta de " + nombre);
    }

    private static void assertVendedor(VentasVendedorReporte reporte, String nombre,
                                       int facturas, String venta) {
        VentasVendedorItem item = reporte.getItems().stream()
                .filter(i -> nombre.equals(i.getVendedor()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No se encontro vendedor " + nombre));
        assertEquals(facturas, item.getFacturas(), "facturas de " + nombre);
        assertMoney(venta, item.getVenta(), "venta de " + nombre);
    }

    private static void assertMovimiento(KardexMovimiento mov, String tipo,
                                         int entrada, int salida, int saldo) {
        assertEquals(tipo, mov.getTipo());
        assertEquals(entrada, mov.getEntrada(), "entrada de " + tipo);
        assertEquals(salida, mov.getSalida(), "salida de " + tipo);
        assertEquals(saldo, mov.getSaldo(), "saldo tras " + tipo);
        assertNotNull(mov.getFecha());
    }

    private static void assertMoney(String esperado, BigDecimal real) {
        assertMoney(esperado, real, null);
    }

    private static void assertMoney(String esperado, BigDecimal real, String mensaje) {
        assertNotNull(real, mensaje != null ? mensaje : "importe nulo");
        assertEquals(0, new BigDecimal(esperado).compareTo(real),
                (mensaje != null ? mensaje + ": " : "") + "esperado " + esperado + " pero fue " + real);
    }
}
