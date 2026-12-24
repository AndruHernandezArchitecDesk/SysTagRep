# Reportería — Auditoría de acciones (Paso 28)

## Objetivo
Responder **quién hizo qué y cuándo** desde una pantalla de solo lectura sobre
la tabla `auditoria_accion`: usuario, acción/permiso, módulo, resultado
(`PERMITIDO`/`DENEGADO`), detalle, fecha y sucursal. Permite filtrar por
usuario, acción, módulo y rango de fechas, e incluir o excluir las
denegaciones de permiso. Restringido al **dueño/administrador** con el permiso
`REPORTE_AUDITORIA`.

## Cálculo
### Fuente y unión de datos
- Fuente principal: `auditoria_accion` (`a`).
- `LEFT JOIN usuarios u ON u.id = a.usuario_id`: el nombre visible se arma con
  `nombre + apellido`; si está vacío usa `username` y, como respaldo,
  `Usuario #<id>`.
- `LEFT JOIN permiso p ON p.codigo = a.permiso_codigo`:
  - **Acción** = `a.permiso_codigo`.
  - **Descripción de la acción** = `p.descripcion` (informativa).
  - **Módulo** = `COALESCE(NULLIF(TRIM(p.categoria), ''), 'OTROS')`. Si el
    permiso ya no existe en el catálogo, el módulo queda `OTROS` sin perder la
    fila.
- `LEFT JOIN sucursal s ON s.id = a.sucursal_id`: si `sucursal_id` es nulo se
  muestra vacío; si la sucursal no tiene nombre se usa `Sucursal #<id>`.
- No se modifica ningún dato (`SELECT` y conteos únicamente).

### Filtros y orden
- **Rango de fechas** sobre `a.creado_en`: `>= desde 00:00:00` y
  `< (hasta + 1 día) 00:00:00`; ambos extremos son inclusive en días. Si falta
  una fecha, no se aplica ese límite.
- **Usuario**: `a.usuario_id = ?` cuando se elige uno; vacío/null = todos.
- **Acción**: `a.permiso_codigo = ?` exacto; vacío o `TODAS` = todas.
- **Módulo**: `COALESCE(NULLIF(TRIM(p.categoria), ''), 'OTROS') = ?`; vacío o
  `TODOS` = todos.
- **Incluir denegaciones**: con `incluirDenegados = false` se agrega
  `UPPER(COALESCE(a.resultado, '')) <> 'DENEGADO'`. Con `true` se muestran
  permitidas y denegadas.
- **Búsqueda libre** (`texto`/`q`): `LIKE %texto%` en minúsculas sobre
  `permiso_codigo`, `detalle`, `resultado`, nombre/apellido/username del
  usuario, categoría y descripción del permiso, y nombre de sucursal.
- **Orden**: `a.creado_en DESC NULLS LAST, a.id DESC`.
- **Paginación**: `LIMIT ? OFFSET ?` (tamaño máximo 1000 por página en el DAO;
  pantalla 25/50/100).

### Totales y opciones
- Sobre el mismo filtro (sin paginar):
  - `total` = cantidad de acciones.
  - `permitidas` = filas cuyo `resultado` no es `DENEGADO`.
  - `denegadas` = filas con `resultado = DENEGADO`.
  - `usuariosDistintos` = `COUNT(DISTINCT usuario_id)`.
  - `accionesDistintas` = `COUNT(DISTINCT permiso_codigo)`.
- Las **opciones** de los selectores se calculan sobre toda la tabla, no solo
  sobre el filtro activo: usuarios distintos con su nombre visible, acciones
  (`permiso_codigo`) y módulos (`p.categoria` o `OTROS`), ordenados.
- Resumen de pantalla/exportación: acciones, permitidas, denegaciones
  (incluidas o excluidas según la casilla), usuarios distintos y acciones
  distintas. Con total 0 indica que no hay registros para los filtros.
- La exportación Excel/PDF recorre todas las páginas del filtro actual,
  conserva encabezado de empresa, logo y marca de agua, y describe los filtros
  (usuario, módulo, acción e inclusión de denegaciones) y la regla de negocio.

## Pantalla y permisos
- Ruta: `/view/AuditoriaView.fxml`.
- Controller: `AuditoriaController` (extiende `ReporteBaseController`).
- **Permiso requerido:** `REPORTE_AUDITORIA` y rol dueño/administrador
  (`PermisosReporte.puedeVerAuditoria()` = `esDuenoOAdministrador()` +
  `SesionActual.tienePermiso("REPORTE_AUDITORIA")`).
- `MainController.tienePermisoParaRuta` valida la ruta con esa misma regla; sin
  ella no se abre la vista. En el Centro de reportes la tarjeta **Auditoría →
  Auditoría de acciones** usa `tarjetaDueno("REPORTE_AUDITORIA", ...)` y queda
  oculta para vendedores u otros roles aunque tengan el permiso.
- Preset inicial: **Este año**. Columnas (7): Fecha y hora, Usuario, Acción,
  Módulo, Resultado, Detalle y Sucursal. El selector de sucursal queda
  deshabilitado porque la consulta no filtra por sucursal (se muestra la
  sucursal de la sesión como contexto).
- Filtros propios en la barra: **Usuario**, **Módulo**, **Acción** y casilla
  **Incluir denegaciones** (marcada por defecto), más rango de fechas, preset,
  búsqueda, actualizar y paginación/exportación comunes.
- En la exportación y en el resumen, si la sesión pierde el permiso, se informa
  que el reporte está restringido y no se consultan datos.

## API REST
- `GET /api/reportes/auditoria?desde=YYYY-MM-DD&hasta=YYYY-MM-DD&usuarioId=&accion=&modulo=&incluirDenegados=true|false&q=&page=1&size=25`
- Valores por defecto: `hasta` = hoy, `desde` = 1 de enero del año de `hasta`,
  `incluirDenegados` = `true`, `page` = 1, `size` = 25.
- Respuesta JSON: `desde`, `hasta`, `total`, `permitidas`, `denegadas`,
  `usuariosDistintos`, `accionesDistintas`, `pagina`, `tamano`, `items[]`
  (`id`, `fecha`, `usuarioId`, `usuario`, `accion`, `descripcionAccion`,
  `modulo`, `resultado`, `detalle`, `sucursalId`, `sucursal`), `usuarios[]`
  (`id`, `nombre`), `acciones[]` y `modulos[]`.
- Responde **403** si `PermisosReporte.puedeVerAuditoria()` es falso (sin
  permiso o sin rol dueño/administrador). En modo remoto,
  `AuditoriaReporteDAORest` consume este endpoint y mapea la misma estructura.

## Validación en bases reales (período 2026-01-01 a 2026-12-31)
| Base | Total | Permitidas | Denegadas | Usuarios distintos | Acciones distintas | Sin denegaciones |
|------|-------|------------|-----------|--------------------|--------------------|------------------|
| `dbTag_prd` | 2 | 2 | 0 | 1 | 1 | 2 |
| `dbTag` | 10 | 0 | 10 | 1 | 1 | 0 |

- `dbTag_prd`: 2 filas de `USUARIO_GESTIONAR` (`USUARIOS`, `PERMITIDO`, sin
  detalle), usuario 1 **Victor Montaguano** (`ADMIN`): id 2 el
  `2026-11-16 11:17:41` en sucursal 1 (`Matriz`) y id 1 el
  `2026-10-16 17:07:36` sin sucursal (`null`, mostrada vacía). Orden
  descendente correcto (2, 1). Opciones: 1 usuario, `USUARIO_GESTIONAR`,
  `USUARIOS`.
- `dbTag`: 10 filas de `PRESTAMO_ABONAR` (`PRESTAMOS`, `DENEGADO`, detalle
  `Intento sin permiso`), usuario 1 **Victor Montaguano**, sucursal 1
  (`Matriz`), ids 10 a 1 del `2026-11-05 16:42:38` al `2026-11-01 01:40:58`.
  Opciones: 1 usuario, `PRESTAMO_ABONAR`, `PRESTAMOS`.
- El DAO se ejecutó contra ambas bases con `AuditoriaReporteDAOPostgres` y
  devolvió exactamente esos totales, opciones y filas ordenadas.

## Compatibilidad de esquema
- Usa `auditoria_accion`, `usuarios`, `permiso` y `sucursal`, presentes en
  `dbTag_prd` y `dbTag`; no requiere migración Flyway nueva.
- `permiso` se une con `LEFT JOIN` para no perder acciones cuyo permiso ya no
  exista (módulo `OTROS`).
- Ante `SQLException` (tabla/columna faltante o sin conexión) devuelve un
  reporte vacío con totales 0 y listas vacías, sin lanzar excepción a la UI.

## Archivos principales
- `AuditoriaReporteDAO`, `AuditoriaReporteDAOPostgres`,
  `AuditoriaReporteDAORest`.
- `AuditoriaAccionItem`, `AuditoriaReporte`, `AuditoriaUsuarioOpcion`.
- `AuditoriaController`, `ReporteAuditoriaApiController`.
- `AuditoriaView.fxml`.
