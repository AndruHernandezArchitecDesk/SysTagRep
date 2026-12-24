package com.vendex.controller.api;

import com.vendex.api.ApiAuthException;
import com.vendex.config.AppContext;
import com.vendex.config.DatabaseConnection;
import com.vendex.model.Usuario;
import com.vendex.remote.AuditoriaReporteDAORest;
import com.vendex.remote.RestClient;
import com.vendex.util.SesionActual;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** API y cliente REST de la auditoría: solo dueño/administrador con REPORTE_AUDITORIA. */
class ReporteAuditoriaApiControllerTest {

    private Connection con;
    private Javalin app;
    private String base;

    @BeforeEach
    void setUp() throws Exception {
        String dbName = "testdb_auditoria_api_" + UUID.randomUUID().toString().replace("-", "");
        con = DriverManager.getConnection("jdbc:hsqldb:mem:" + dbName, "sa", "");
        DatabaseConnection.setConnectionParams("jdbc:hsqldb:mem:" + dbName, "sa", "");
        try (Statement st = con.createStatement()) {
            st.execute("CREATE TABLE usuarios (id INT PRIMARY KEY, nombre VARCHAR(80), "
                    + "apellido VARCHAR(80), username VARCHAR(80))");
            st.execute("CREATE TABLE sucursal (id INT PRIMARY KEY, nombre VARCHAR(100))");
            st.execute("CREATE TABLE permiso (codigo VARCHAR(50) PRIMARY KEY, "
                    + "descripcion VARCHAR(200), categoria VARCHAR(50))");
            st.execute("CREATE TABLE auditoria_accion (id INT PRIMARY KEY, usuario_id INT, "
                    + "permiso_codigo VARCHAR(50), resultado VARCHAR(15), detalle VARCHAR(300), "
                    + "creado_en TIMESTAMP, sucursal_id INT)");
            st.execute("INSERT INTO usuarios(id, nombre, apellido, username) VALUES "
                    + "(1, 'Ana', 'Pérez', 'ana'), (2, 'Luis', 'Gómez', 'luis')");
            st.execute("INSERT INTO sucursal(id, nombre) VALUES (1, 'Matriz'), (2, 'Norte')");
            st.execute("INSERT INTO permiso(codigo, descripcion, categoria) VALUES "
                    + "('USUARIO_GESTIONAR', 'Gestionar usuarios y roles', 'USUARIOS'),"
                    + "('PRESTAMO_ABONAR', 'Abonar una cuota de préstamo', 'PRESTAMOS')");
            st.execute("INSERT INTO auditoria_accion(id, usuario_id, permiso_codigo, resultado, "
                    + "detalle, creado_en, sucursal_id) VALUES "
                    + "(1, 1, 'USUARIO_GESTIONAR', 'PERMITIDO', 'Alta de usuario', TIMESTAMP '2026-10-16 09:15:00', 1),"
                    + "(2, 2, 'PRESTAMO_ABONAR', 'DENEGADO', 'Intento sin permiso', TIMESTAMP '2026-10-17 10:30:00', 2),"
                    + "(3, 2, 'PRESTAMO_ABONAR', 'PERMITIDO', 'Abono cuota #1', TIMESTAMP '2026-10-17 11:00:00', 2)");
        }

        AppContext.reset();
        AppContext ctx = AppContext.getInstance();
        ReporteAuditoriaApiController ctrl = new ReporteAuditoriaApiController(ctx);
        app = Javalin.create(cfg -> cfg.jetty.defaultHost = "127.0.0.1");
        app.exception(ApiAuthException.class, (e, c) ->
                c.status(e.status).json(java.util.Map.of("error", e.getMessage())));
        app.get("/api/reportes/auditoria", ctrl::listar);
        app.start(0);
        base = "http://127.0.0.1:" + app.port();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (app != null) app.stop();
        SesionActual.cerrar();
        RestClient.clearToken();
        AppContext.reset();
        if (con != null && !con.isClosed()) con.close();
        DatabaseConnection.resetToDefault();
    }

    @Test
    void requiereDuenoOAdministradorYPermisoAuditoria() {
        Usuario adminSinPermiso = new Usuario();
        adminSinPermiso.setId(1);
        adminSinPermiso.setRol("ADMINISTRADOR");
        SesionActual.setUsuarioForTest(adminSinPermiso);
        SesionActual.setPermisosForTest(Set.of("REPORTE_FINANCIERO"));
        ReporteAuditoriaApiController ctrl = new ReporteAuditoriaApiController(AppContext.getInstance());
        ApiAuthException sinPermiso = assertThrows(ApiAuthException.class,
                () -> ctrl.listar(mock(io.javalin.http.Context.class)));
        assertEquals(403, sinPermiso.status);

        Usuario vendedorConPermiso = new Usuario();
        vendedorConPermiso.setId(2);
        vendedorConPermiso.setRol("VENDEDOR");
        SesionActual.setUsuarioForTest(vendedorConPermiso);
        SesionActual.setPermisosForTest(Set.of("REPORTE_AUDITORIA"));
        ApiAuthException noDueno = assertThrows(ApiAuthException.class,
                () -> ctrl.listar(mock(io.javalin.http.Context.class)));
        assertEquals(403, noDueno.status);
    }

    @Test
    void endpointYClienteRestDevuelvenAuditoriaFiltrada() throws Exception {
        Usuario admin = new Usuario();
        admin.setId(1);
        admin.setRol("ADMINISTRADOR");
        SesionActual.setUsuarioForTest(admin);
        SesionActual.setPermisosForTest(Set.of("REPORTE_AUDITORIA"));

        HttpResponse<String> resp = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(base
                                + "/api/reportes/auditoria?desde=2026-01-01&hasta=2026-12-31"))
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode(), resp.body());
        assertTrue(resp.body().contains("\"total\":3"), resp.body());
        assertTrue(resp.body().contains("\"permitidas\":2"), resp.body());
        assertTrue(resp.body().contains("\"denegadas\":1"), resp.body());
        assertTrue(resp.body().contains("\"usuario\":\"Luis Gómez\""), resp.body());
        assertTrue(resp.body().contains("\"accion\":\"PRESTAMO_ABONAR\""), resp.body());
        assertTrue(resp.body().contains("\"modulo\":\"PRESTAMOS\""), resp.body());
        assertTrue(resp.body().contains("\"sucursal\":\"Norte\""), resp.body());
        assertTrue(resp.body().contains("\"acciones\":[\"PRESTAMO_ABONAR\",\"USUARIO_GESTIONAR\"]"),
                resp.body());
        assertTrue(resp.body().contains("\"modulos\":[\"PRESTAMOS\",\"USUARIOS\"]"), resp.body());

        RestClient rest = new RestClient(base);
        AuditoriaReporteDAORest dao = new AuditoriaReporteDAORest(rest);
        var todos = dao.cargar(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                null, null, null, true, null, 1, 25);
        assertEquals(3, todos.getTotal());
        assertEquals(2, todos.getPermitidas());
        assertEquals(1, todos.getDenegadas());
        assertEquals(3, todos.getItems().size());
        assertEquals("Luis Gómez", todos.getItems().get(0).getUsuario());
        assertEquals("PRESTAMOS", todos.getItems().get(0).getModulo());
        assertEquals(2, todos.getUsuarios().size());
        assertEquals(2, todos.getAcciones().size());
        assertEquals(2, todos.getModulos().size());

        var sinDenegados = dao.cargar(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                null, null, null, false, null, 1, 25);
        assertEquals(2, sinDenegados.getTotal());
        assertEquals(0, sinDenegados.getDenegadas());

        var filtrado = dao.cargar(LocalDate.of(2026, 10, 17), LocalDate.of(2026, 10, 17),
                2, "PRESTAMO_ABONAR", "PRESTAMOS", true, "abono cuota #1", 1, 25);
        assertEquals(1, filtrado.getTotal());
        assertEquals("Abono cuota #1", filtrado.getItems().get(0).getDetalle());

        Usuario vendedor = new Usuario();
        vendedor.setId(2);
        vendedor.setRol("VENDEDOR");
        SesionActual.setUsuarioForTest(vendedor);
        SesionActual.setPermisosForTest(Set.of("REPORTE_AUDITORIA"));
        HttpResponse<String> denegado = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(base + "/api/reportes/auditoria"))
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, denegado.statusCode());
    }
}
