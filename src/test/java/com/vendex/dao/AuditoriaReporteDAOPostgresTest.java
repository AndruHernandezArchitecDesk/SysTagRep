package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.AuditoriaAccionItem;
import com.vendex.model.AuditoriaReporte;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Auditoría de acciones sobre auditoria_accion/usuarios/sucursal/permiso:
 * filtros, orden descendente, exclusión de denegaciones, paginación y
 * opciones para los selectores. Solo lectura.
 */
class AuditoriaReporteDAOPostgresTest {

    private Connection con;

    @BeforeEach
    void setUp() throws Exception {
        String dbName = "testdb_auditoria_" + UUID.randomUUID().toString().replace("-", "");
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
                    + "('PRESTAMO_ABONAR', 'Abonar una cuota de préstamo', 'PRESTAMOS'),"
                    + "('REPORTE_VER', 'Ver dashboard y reportes', 'REPORTES')");
            st.execute("INSERT INTO auditoria_accion(id, usuario_id, permiso_codigo, resultado, "
                    + "detalle, creado_en, sucursal_id) VALUES "
                    + "(1, 1, 'USUARIO_GESTIONAR', 'PERMITIDO', 'Alta de usuario', TIMESTAMP '2026-10-16 09:15:00', 1),"
                    + "(2, 2, 'PRESTAMO_ABONAR', 'DENEGADO', 'Intento sin permiso', TIMESTAMP '2026-10-17 10:30:00', 2),"
                    + "(3, 2, 'PRESTAMO_ABONAR', 'PERMITIDO', 'Abono cuota #1', TIMESTAMP '2026-10-17 11:00:00', NULL),"
                    + "(4, 1, 'REPORTE_VER', 'PERMITIDO', NULL, TIMESTAMP '2026-11-01 08:00:00', 1),"
                    + "(5, 1, 'PERMISO_INEXISTENTE', 'DENEGADO', 'Permiso desconocido', TIMESTAMP '2026-11-02 09:00:00', 1),"
                    + "(6, 2, 'USUARIO_GESTIONAR', 'DENEGADO', 'Sin permiso', TIMESTAMP '2026-11-02 10:00:00', 2)");
        }
    }

    @AfterEach
    void tearDown() throws Exception {
        if (con != null && !con.isClosed()) con.close();
        DatabaseConnection.resetToDefault();
    }

    @Test
    void cargaConJoinOrdenDescendenteYResumen() {
        AuditoriaReporte r = new AuditoriaReporteDAOPostgres().cargar(
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31),
                null, null, null, true, null, 1, 25);

        assertEquals(3, r.getTotal());
        assertEquals(2, r.getPermitidas());
        assertEquals(1, r.getDenegadas());
        assertEquals(2, r.getUsuariosDistintos());
        assertEquals(2, r.getAccionesDistintas());
        assertEquals(3, r.getItems().size());

        AuditoriaAccionItem primero = r.getItems().get(0);
        assertEquals(3, primero.getId());
        assertEquals(LocalDateTime.of(2026, 10, 17, 11, 0), primero.getFecha());
        assertEquals("Luis Gómez", primero.getUsuario());
        assertEquals("PRESTAMO_ABONAR", primero.getAccion());
        assertEquals("Abonar una cuota de préstamo", primero.getDescripcionAccion());
        assertEquals("PRESTAMOS", primero.getModulo());
        assertEquals("PERMITIDO", primero.getResultado());
        assertEquals("Abono cuota #1", primero.getDetalle());
        assertEquals("", primero.getSucursal());

        AuditoriaAccionItem segundo = r.getItems().get(1);
        assertEquals(2, segundo.getId());
        assertEquals("DENEGADO", segundo.getResultado());
        assertEquals("Intento sin permiso", segundo.getDetalle());
        assertEquals(2, segundo.getSucursalId());
        assertEquals("Norte", segundo.getSucursal());

        AuditoriaAccionItem tercero = r.getItems().get(2);
        assertEquals(1, tercero.getId());
        assertEquals("Ana Pérez", tercero.getUsuario());
        assertEquals("USUARIOS", tercero.getModulo());
        assertEquals("Matriz", tercero.getSucursal());
    }

    @Test
    void excluyeDenegacionesYRespetaFiltrosDeUsuarioAccionModuloYTexto() {
        AuditoriaReporteDAOPostgres dao = new AuditoriaReporteDAOPostgres();
        LocalDate desde = LocalDate.of(2026, 10, 1);
        LocalDate hasta = LocalDate.of(2026, 11, 30);

        AuditoriaReporte sinDenegados = dao.cargar(desde, hasta,
                null, null, null, false, null, 1, 25);
        assertEquals(3, sinDenegados.getTotal());
        assertEquals(3, sinDenegados.getPermitidas());
        assertEquals(0, sinDenegados.getDenegadas());
        assertTrue(sinDenegados.getItems().stream()
                .noneMatch(i -> "DENEGADO".equals(i.getResultado())));

        AuditoriaReporte porUsuario = dao.cargar(desde, hasta,
                2, null, null, true, null, 1, 25);
        assertEquals(3, porUsuario.getTotal());
        assertEquals(1, porUsuario.getPermitidas());
        assertEquals(2, porUsuario.getDenegadas());

        AuditoriaReporte porAccionModulo = dao.cargar(desde, hasta,
                null, "PRESTAMO_ABONAR", "PRESTAMOS", true, null, 1, 25);
        assertEquals(2, porAccionModulo.getTotal());
        assertEquals(2, porAccionModulo.getItems().size());

        AuditoriaReporte porTexto = dao.cargar(desde, hasta,
                null, null, null, true, "alta de usuario", 1, 25);
        assertEquals(1, porTexto.getTotal());
        assertEquals("Ana Pérez", porTexto.getItems().get(0).getUsuario());

        AuditoriaReporte porSucursalTexto = dao.cargar(desde, hasta,
                null, null, null, true, "norte", 1, 25);
        assertEquals(2, porSucursalTexto.getTotal());

        AuditoriaReporte permisoInexistente = dao.cargar(desde, hasta,
                null, "PERMISO_INEXISTENTE", null, true, null, 1, 25);
        assertEquals(1, permisoInexistente.getTotal());
        assertEquals("OTROS", permisoInexistente.getItems().get(0).getModulo());
    }

    @Test
    void rangoIncluyeDiaCompletoPaginaYDevuelveOpciones() {
        AuditoriaReporteDAOPostgres dao = new AuditoriaReporteDAOPostgres();
        LocalDate dia = LocalDate.of(2026, 10, 17);
        AuditoriaReporte soloDia = dao.cargar(dia, dia, null, null, null, true, null, 1, 25);
        assertEquals(2, soloDia.getTotal());
        assertEquals(2, soloDia.getItems().size());
        assertFalse(soloDia.getItems().stream().anyMatch(i -> i.getId() == 1));

        AuditoriaReporte pagina2 = dao.cargar(LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 31), null, null, null, true, null, 2, 2);
        assertEquals(3, pagina2.getTotal());
        assertEquals(2, pagina2.getPagina());
        assertEquals(2, pagina2.getTamano());
        assertEquals(1, pagina2.getItems().size());
        assertEquals(1, pagina2.getItems().get(0).getId());

        AuditoriaReporte opciones = dao.cargar(LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 31), null, null, null, true, null, 1, 25);
        assertEquals(2, opciones.getUsuarios().size());
        assertTrue(opciones.getUsuarios().stream()
                .anyMatch(u -> u.getId() == 1 && "Ana Pérez".equals(u.getNombre())));
        assertTrue(opciones.getUsuarios().stream()
                .anyMatch(u -> u.getId() == 2 && "Luis Gómez".equals(u.getNombre())));
        assertTrue(opciones.getAcciones().contains("USUARIO_GESTIONAR"));
        assertTrue(opciones.getAcciones().contains("PRESTAMO_ABONAR"));
        assertTrue(opciones.getAcciones().contains("REPORTE_VER"));
        assertTrue(opciones.getAcciones().contains("PERMISO_INEXISTENTE"));
        assertTrue(opciones.getModulos().contains("USUARIOS"));
        assertTrue(opciones.getModulos().contains("PRESTAMOS"));
        assertTrue(opciones.getModulos().contains("REPORTES"));
        assertTrue(opciones.getModulos().contains("OTROS"));
    }

    @Test
    void tablaFaltanteDevuelveReporteVacioSinExcepcion() throws Exception {
        try (Statement st = con.createStatement()) {
            st.execute("DROP TABLE auditoria_accion");
        }
        AuditoriaReporte r = new AuditoriaReporteDAOPostgres().cargar(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                null, null, null, true, null, 1, 25);
        assertEquals(0, r.getTotal());
        assertTrue(r.getItems().isEmpty());
        assertTrue(r.getUsuarios().isEmpty());
        assertTrue(r.getAcciones().isEmpty());
        assertTrue(r.getModulos().isEmpty());
    }
}
