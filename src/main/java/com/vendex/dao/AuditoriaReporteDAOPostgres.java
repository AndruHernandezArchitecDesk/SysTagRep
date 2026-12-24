package com.vendex.dao;

import com.vendex.config.DatabaseConnection;
import com.vendex.model.AuditoriaAccionItem;
import com.vendex.model.AuditoriaReporte;
import com.vendex.model.AuditoriaUsuarioOpcion;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consulta la tabla {@code auditoria_accion} con sus datos de usuario,
 * permiso/categoría (módulo) y sucursal. Solo lectura.
 *
 * <p>El módulo sale de {@code permiso.categoria} (con {@code OTROS} como
 * respaldo si el permiso ya no existe); la acción es
 * {@code auditoria_accion.permiso_codigo}. Las opciones de los filtros se
 * calculan sobre toda la tabla, mientras los totales y la página respetan los
 * filtros activos.</p>
 */
public class AuditoriaReporteDAOPostgres implements AuditoriaReporteDAO {

    private static final Logger LOG =
            Logger.getLogger(AuditoriaReporteDAO.class.getName());

    private static final int TAMANO_MAX = 1000;

    private static final String USUARIO_SQL =
            "COALESCE(NULLIF(TRIM(COALESCE(u.nombre, '') || ' ' || COALESCE(u.apellido, '')), ''),"
            + " COALESCE(NULLIF(TRIM(u.username), ''), 'Usuario #' || a.usuario_id))";

    private static final String MODULO_SQL =
            "COALESCE(NULLIF(TRIM(p.categoria), ''), 'OTROS')";

    private static final String SUCURSAL_SQL =
            "CASE WHEN a.sucursal_id IS NULL THEN ''"
            + " WHEN COALESCE(NULLIF(TRIM(s.nombre), ''), '') <> '' THEN s.nombre"
            + " ELSE 'Sucursal #' || a.sucursal_id END";

    private static final String FROM_SQL =
            " FROM auditoria_accion a"
            + " LEFT JOIN usuarios u ON u.id = a.usuario_id"
            + " LEFT JOIN permiso p ON p.codigo = a.permiso_codigo"
            + " LEFT JOIN sucursal s ON s.id = a.sucursal_id";

    private static final String CAMPOS_SQL =
            "SELECT a.id, a.usuario_id, a.permiso_codigo, p.descripcion AS accion_descripcion,"
            + " " + MODULO_SQL + " AS modulo, a.resultado, a.detalle, a.creado_en,"
            + " a.sucursal_id, " + USUARIO_SQL + " AS usuario, " + SUCURSAL_SQL + " AS sucursal"
            + FROM_SQL;

    private static final String BUSQUEDA_SQL =
            "LOWER(COALESCE(a.permiso_codigo, '') || ' ' || COALESCE(a.detalle, '')"
            + " || ' ' || COALESCE(a.resultado, '') || ' ' || COALESCE(u.nombre, '')"
            + " || ' ' || COALESCE(u.apellido, '') || ' ' || COALESCE(u.username, '')"
            + " || ' ' || COALESCE(p.categoria, '') || ' ' || COALESCE(p.descripcion, '')"
            + " || ' ' || COALESCE(s.nombre, ''))";

    @Override
    public AuditoriaReporte cargar(LocalDate desde, LocalDate hasta, Integer usuarioId,
                                   String accion, String modulo, boolean incluirDenegados,
                                   String texto, int pagina, int tamano) {
        int pag = Math.max(1, pagina);
        int tam = Math.min(TAMANO_MAX, Math.max(1, tamano));

        AuditoriaReporte reporte = new AuditoriaReporte();
        reporte.setDesde(desde);
        reporte.setHasta(hasta);
        reporte.setPagina(pag);
        reporte.setTamano(tam);
        try (Connection con = DatabaseConnection.getConnection()) {
            cargar(con, reporte, desde, hasta, usuarioId, accion, modulo,
                    incluirDenegados, texto, pag, tam);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "No se pudo cargar el reporte de auditoría", e);
        }
        return reporte;
    }

    private void cargar(Connection con, AuditoriaReporte reporte,
                        LocalDate desde, LocalDate hasta, Integer usuarioId,
                        String accion, String modulo, boolean incluirDenegados,
                        String texto, int pagina, int tamano) throws SQLException {
        cargarTotales(con, reporte, desde, hasta, usuarioId, accion,
                modulo, incluirDenegados, texto);
        cargarItems(con, reporte, desde, hasta, usuarioId, accion,
                modulo, incluirDenegados, texto, pagina, tamano);
        cargarOpciones(con, reporte);
    }

    private static void cargarTotales(Connection con, AuditoriaReporte reporte,
                                      LocalDate desde, LocalDate hasta, Integer usuarioId,
                                      String accion, String modulo, boolean incluirDenegados,
                                      String texto) throws SQLException {
        String where = construirWhere(desde, hasta, usuarioId, accion, modulo,
                incluirDenegados, texto);
        String sql = "SELECT COUNT(*) AS total,"
                + " COALESCE(SUM(CASE WHEN UPPER(COALESCE(a.resultado, '')) = 'DENEGADO'"
                + " THEN 1 ELSE 0 END), 0) AS denegadas,"
                + " COALESCE(SUM(CASE WHEN UPPER(COALESCE(a.resultado, '')) <> 'DENEGADO'"
                + " THEN 1 ELSE 0 END), 0) AS permitidas,"
                + " COUNT(DISTINCT a.usuario_id) AS usuarios,"
                + " COUNT(DISTINCT a.permiso_codigo) AS acciones"
                + FROM_SQL + where;
        List<Object> params = new ArrayList<>();
        agregarFiltros(params, desde, hasta, usuarioId, accion, modulo,
                incluirDenegados, texto);
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    reporte.setTotal(rs.getInt("total"));
                    reporte.setDenegadas(rs.getInt("denegadas"));
                    reporte.setPermitidas(rs.getInt("permitidas"));
                    reporte.setUsuariosDistintos(rs.getInt("usuarios"));
                    reporte.setAccionesDistintas(rs.getInt("acciones"));
                }
            }
        }
    }

    private static void cargarItems(Connection con, AuditoriaReporte reporte,
                                    LocalDate desde, LocalDate hasta, Integer usuarioId,
                                    String accion, String modulo, boolean incluirDenegados,
                                    String texto, int pagina, int tamano) throws SQLException {
        String where = construirWhere(desde, hasta, usuarioId, accion, modulo,
                incluirDenegados, texto);
        String sql = CAMPOS_SQL + where
                + " ORDER BY a.creado_en DESC NULLS LAST, a.id DESC LIMIT ? OFFSET ?";
        List<Object> params = new ArrayList<>();
        agregarFiltros(params, desde, hasta, usuarioId, accion, modulo,
                incluirDenegados, texto);
        params.add(tamano);
        params.add(Math.max(0, (pagina - 1) * tamano));

        List<AuditoriaAccionItem> items = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            aplicar(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AuditoriaAccionItem item = new AuditoriaAccionItem();
                    item.setId(rs.getInt("id"));
                    item.setUsuarioId(rs.getInt("usuario_id"));
                    item.setAccion(rs.getString("permiso_codigo"));
                    item.setDescripcionAccion(rs.getString("accion_descripcion"));
                    item.setModulo(rs.getString("modulo"));
                    item.setResultado(rs.getString("resultado"));
                    item.setDetalle(rs.getString("detalle"));
                    Timestamp creado = rs.getTimestamp("creado_en");
                    if (creado != null) item.setFecha(creado.toLocalDateTime());
                    int sucursalId = rs.getInt("sucursal_id");
                    item.setSucursalId(rs.wasNull() ? null : sucursalId);
                    item.setUsuario(rs.getString("usuario"));
                    item.setSucursal(rs.getString("sucursal"));
                    items.add(item);
                }
            }
        }
        reporte.setItems(items);
    }

    private static void cargarOpciones(Connection con, AuditoriaReporte reporte)
            throws SQLException {
        List<AuditoriaUsuarioOpcion> usuarios = new ArrayList<>();
        String sqlUsuarios = "SELECT DISTINCT a.usuario_id AS id, " + USUARIO_SQL + " AS nombre"
                + FROM_SQL + " ORDER BY 2 ASC, 1 ASC";
        try (PreparedStatement ps = con.prepareStatement(sqlUsuarios);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                usuarios.add(new AuditoriaUsuarioOpcion(
                        rs.getInt("id"), rs.getString("nombre")));
            }
        }
        reporte.setUsuarios(usuarios);

        List<String> acciones = new ArrayList<>();
        String sqlAcciones = "SELECT DISTINCT a.permiso_codigo AS accion"
                + " FROM auditoria_accion a"
                + " WHERE a.permiso_codigo IS NOT NULL AND TRIM(a.permiso_codigo) <> ''"
                + " ORDER BY a.permiso_codigo ASC";
        try (PreparedStatement ps = con.prepareStatement(sqlAcciones);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String accion = rs.getString("accion");
                if (accion != null && !accion.isBlank()) acciones.add(accion);
            }
        }
        reporte.setAcciones(acciones);

        List<String> modulos = new ArrayList<>();
        String sqlModulos = "SELECT DISTINCT " + MODULO_SQL + " AS modulo"
                + " FROM auditoria_accion a"
                + " LEFT JOIN permiso p ON p.codigo = a.permiso_codigo"
                + " ORDER BY modulo ASC";
        try (PreparedStatement ps = con.prepareStatement(sqlModulos);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String modulo = rs.getString("modulo");
                if (modulo != null && !modulo.isBlank()) modulos.add(modulo);
            }
        }
        reporte.setModulos(modulos);
    }

    private static String construirWhere(LocalDate desde, LocalDate hasta,
                                         Integer usuarioId, String accion, String modulo,
                                         boolean incluirDenegados, String texto) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (desde != null) where.append(" AND a.creado_en >= ?");
        if (hasta != null) where.append(" AND a.creado_en < ?");
        if (usuarioId != null && usuarioId > 0) where.append(" AND a.usuario_id = ?");
        if (accion != null && !accion.isBlank()
                && !"TODAS".equalsIgnoreCase(accion.trim())) {
            where.append(" AND a.permiso_codigo = ?");
        }
        if (modulo != null && !modulo.isBlank()
                && !"TODOS".equalsIgnoreCase(modulo.trim())) {
            where.append(" AND ").append(MODULO_SQL).append(" = ?");
        }
        if (!incluirDenegados) {
            where.append(" AND UPPER(COALESCE(a.resultado, '')) <> 'DENEGADO'");
        }
        if (texto != null && !texto.isBlank()) {
            where.append(" AND ").append(BUSQUEDA_SQL).append(" LIKE ?");
        }
        return where.toString();
    }

    private static void agregarFiltros(List<Object> params, LocalDate desde, LocalDate hasta,
                                       Integer usuarioId, String accion, String modulo,
                                       boolean incluirDenegados, String texto) {
        if (desde != null) params.add(Timestamp.valueOf(desde.atStartOfDay()));
        if (hasta != null) params.add(Timestamp.valueOf(hasta.plusDays(1).atStartOfDay()));
        if (usuarioId != null && usuarioId > 0) params.add(usuarioId);
        if (accion != null && !accion.isBlank()
                && !"TODAS".equalsIgnoreCase(accion.trim())) {
            params.add(accion.trim().toUpperCase(Locale.ROOT));
        }
        if (modulo != null && !modulo.isBlank()
                && !"TODOS".equalsIgnoreCase(modulo.trim())) {
            params.add(modulo.trim().toUpperCase(Locale.ROOT));
        }
        if (texto != null && !texto.isBlank()) {
            params.add("%" + texto.trim().toLowerCase(Locale.ROOT) + "%");
        }
    }

    private static void aplicar(PreparedStatement ps, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) ps.setObject(idx++, p);
    }
}
