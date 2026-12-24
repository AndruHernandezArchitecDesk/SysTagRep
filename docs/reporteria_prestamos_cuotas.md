# Reportería — Préstamos y cuotas (Paso 26)

## Objetivo
Ver el **listado de préstamos** con cuotas pagadas y pendientes, saldo y
próximas fechas, y el **detalle de cuotas pendientes** de préstamos activos
clasificadas como vencidas o por vencer. Es un reporte de **solo lectura** que
coincide con las alertas de cuotas del sistema.

## Cálculo
### Listado de préstamos
- Se toman todos los préstamos con `estado IS DISTINCT FROM 'ELIMINADO'`
  (mismo criterio que `PrestamoDAOPostgres.listarActivos` / `PrestamoView`),
  unidos a `entidad_financiera` por `entidad_id`.
- Orden: activos primero (`estado = 'ACTIVO'`), luego `fecha_registro DESC` e
  `id DESC`.
- **Principal / tasa / periodicidad / cuota:** valores del préstamo
  (`monto_principal`, `tasa_periodo_pct`, `periodicidad`, `cuota_monto`,
  `total_a_pagar`, `total_interes`).
- **Pagadas:** cuotas del préstamo con `estado = 'PAGADA'`.
- **Pendientes:** `numero_cuotas - pagadas` (también coincide con la cantidad
  de cuotas no pagadas).
- **Saldo pendiente:** `SUM(monto - monto_pagado)` de las cuotas no pagadas.
  Para los totales del reporte se suma el saldo de todos los préstamos no
  eliminados.
- **Próxima cuota:** cuota no pagada con menor `fecha_vencimiento` (desempate
  por `numero`); se muestran su número, fecha de vencimiento y `falta`
  (`monto - monto_pagado`).

### Cuotas pendientes
- Se toman cuotas de préstamos en estado `ACTIVO` con `estado <> 'PAGADA'` y
  `(monto - monto_pagado) > 0`, igual que
  `PrestamoDAOPostgres.listarCuotasPendientes()` usado por las alertas.
- Clasificación frente a la **fecha de corte** usando `AlertaCuotaUtil`, la
  misma regla que `AlertaService`:
  - **VENCIDA:** `fecha_vencimiento < corte` (alerta
    `PRESTAMO_CUOTA_VENCIDA`).
  - **POR VENCER:** `corte <= fecha_vencimiento <= corte + 2 días`
    (`DIAS_CUOTA_PROXIMA = 2`, alerta `PRESTAMO_CUOTA_PROXIMA`).
  - **PENDIENTE:** resto de cuotas (más de 2 días).
- Orden: `fecha_vencimiento ASC`, `numero ASC`, `prestamo_id`, `cuota_id`.
- Por cada préstamo y en el total del reporte se cuentan y suman las cuotas
  **vencidas** y **por vencer**, con el importe faltante de cada una.

### Resumen y exportación
- Resumen en pantalla/exportación: préstamos totales y activos, saldo
  pendiente, cuotas vencidas con monto, cuotas por vencer (≤ 2 días) con monto;
  en modo cuotas también el total de cuotas pendientes de préstamos activos.
- La exportación Excel/PDF recorre todas las páginas del filtro actual, conserva
  encabezado de empresa, logo y marca de agua, e incluye modo y fecha de corte.

## Pantalla y permisos
- Ruta: `/view/PrestamosCuotasView.fxml`.
- Controller: `PrestamosCuotasController` (extiende `ReporteBaseController`).
- **Permiso requerido:** `REPORTE_FINANCIERO`
  (`PermisosReporte.puedeVerFinanciero()`). `MainController.tienePermisoParaRuta`
  valida la ruta; sin el permiso no se muestra la tarjeta ni se abre la vista.
- Tarjeta: **Financiero → Préstamos y cuotas** en el Centro de reportes.
- Filtros: modo (**Préstamos** o **Cuotas pendientes**), **fecha de corte**
  (abre con hoy) y búsqueda por entidad, estado, periodicidad, estado/situación
  de cuota o identificadores.
- Columnas modo **Préstamos** (14): Entidad, Estado, Principal, Tasa %,
  Periodicidad, Cuota, Pagadas, Pendientes, Saldo, Próx. cuota, Próx.
  vencimiento, Falta próx., Vencidas y Por vencer.
- Columnas modo **Cuotas pendientes** (9): Entidad, Préstamo, Cuota,
  Vencimiento, Monto, Pagado, Falta, Estado y Situación.
- No filtra por sucursal: el préstamo no pertenece a una sucursal; el selector
  queda deshabilitado mostrando la sucursal de la sesión como contexto.
- API REST: `GET /api/reportes/prestamos-cuotas?corte=YYYY-MM-DD` (corte
  opcional, por defecto hoy). Incluye `prestamos[]`, `cuotas[]` y totales.
  Responde `403` si el usuario no tiene `REPORTE_FINANCIERO`.

## Validación de cifras (corte 2026-12-23)
| Base | Préstamos | Activos | Saldo pendiente | Cuotas vencidas | Cuotas por vencer | Cuotas pendientes activas |
|------|-----------|---------|-----------------|-----------------|-------------------|---------------------------|
| `dbTag_prd` | 1 | 1 | $10,314.80 | 0 ($0.00) | 0 ($0.00) | 30 |
| `dbTag` | 1 | 1 | $8,023.00 | 0 ($0.00) | 0 ($0.00) | 71 |

- `dbTag_prd`: préstamo 2 (`PICHINCHA`, ACTIVO): principal $9,000.00, 36
  cuotas, 6 pagadas, 30 pendientes, cuota $355.55, saldo $10,314.80, próxima
  cuota #7 vence 2027-06-05 con falta $3.85 (estado PARCIAL). El préstamo 1
  está `ELIMINADO` y no aparece.
- `dbTag`: préstamo 3 (`Pacifico`, ACTIVO): principal $7,000.00, 72 cuotas, 1
  pagada, 71 pendientes, cuota $113.26, saldo $8,023.00, próxima cuota #2 vence
  2027-01-05 con falta $94.52 (estado PARCIAL). Los préstamos 1 y 2 están
  `ELIMINADO`.
- Coincidencia con alertas (misma consulta que `listarCuotasPendientes` y misma
  regla `AlertaCuotaUtil`):
  - Al corte 2026-12-23: **0 vencidas / 0 por vencer** en ambas bases (no hay
    alertas de préstamos pendientes ese día).
  - `dbTag_prd` al corte 2027-06-03 y 2027-06-05: **1 por vencer por $3.85**
    (cuota #7), 0 vencidas; al corte 2027-06-06: **1 vencida por $3.85**.
  - `dbTag` al corte 2027-01-03: **1 por vencer por $94.52** (cuota #2), 0
    vencidas; al corte 2027-06-06: **6 vencidas por $660.82**.
- Los totales de saldo y cuotas coinciden con la consulta SQL directa sobre
  `prestamo` / `prestamo_cuota`.

## Compatibilidad de esquema
- Usa `prestamo`, `prestamo_cuota` y `entidad_financiera`, presentes en
  `dbTag_prd` y `dbTag`; no requiere migración Flyway.
- Si las tablas no existen, intenta `DatabaseConnection.ensurePrestamoSchema()`
  y devuelve un reporte vacío ante error, sin modificar datos.

## Archivos principales
- `PrestamosCuotasReporteDAO`, `PrestamosCuotasReporteDAOPostgres`,
  `PrestamosCuotasReporteDAORest`.
- `PrestamoCuotaReporteItem`, `PrestamosCuotasReporte`.
- `AlertaCuotaUtil` (regla compartida con `AlertaService`).
- `PrestamosCuotasController`, `ReportePrestamosCuotasApiController`.
- `PrestamosCuotasView.fxml`.
