# Reportería — Flujo de caja (Paso 27)

## Objetivo
Ver, en un rango de fechas, los **ingresos y egresos de caja por rubro**
(ventas en efectivo, cobros, gastos, retiros, pagos a proveedores, cuotas,
notas de crédito/débito, ajustes y otros) con **saldo acumulado**, y verificar
que el saldo final coincida con los **cierres de caja** del período. Es un
reporte de **solo lectura**.

## Cálculo
### Fuente y período
- Fuente: `caja_sesion` y `caja_movimiento`. No modifica datos.
- Se incluyen las sesiones cuya `fecha_apertura` cae entre `desde` y `hasta`
  (ambos inclusive), con el mismo criterio de fechas que
  `CierreCajaReporteDAOPostgres`. Los movimientos de esas sesiones se incluyen
  todos, aunque su `fecha` sea posterior a `hasta` (por ejemplo una sesión
  abierta el 17 y movimientos el 22), para no romper el cuadre de la sesión.
- Filtro opcional por `cs.sucursal_id`; sin sucursal (o `0`/null) consolida
  todas.
- Orden: sesiones por `fecha_apertura ASC, id ASC`; dentro de cada sesión,
  movimientos por `fecha ASC NULLS LAST, id ASC`; si un movimiento no tiene
  fecha se usa la apertura de su sesión.

### Filas y saldo acumulado
- Por cada sesión se agrega una **fila sintética de apertura**
  (`tipo = APERTURA`, `rubro = Apertura de caja`, `ingreso = monto_inicial`,
  descripción `Monto inicial de la sesión #<id>`), seguida de sus movimientos.
- El saldo acumulado se calcula corrido desde `0`:
  - `APERTURA` e `INGRESO`: suman.
  - `EGRESO`: resta.
  - `RETIRO`: resta (se muestra en la columna Egreso y en el total de retiros).
  - `AJUSTE`: resta (se muestra en la columna Egreso y en el total de ajustes).
  - Cualquier otro tipo distinto de `INGRESO` resta.
  Es la misma regla de signos que `CajaService` y
  `CajaSesionDAOPostgres.calcularTotalMovimientos`.
- El **incremento** de saldo producido durante cada sesión (desde su apertura
  hasta su último movimiento) es exactamente el esperado del cierre de esa
  sesión: `monto_inicial + Σ(INGRESO) − Σ(EGRESO, RETIRO, AJUSTE)`.
- El **saldo final** del período es la suma de los esperados de todas las
  sesiones incluidas, y se compara con
  `saldoSegunCierres = Σ(monto_inicial + neto de movimientos)` calculado con
  la misma regla en SQL. La bandera `cuadra` es verdadera cuando coinciden; si
  no, se muestra la diferencia.

### Rubros
Los movimientos manuales no guardan referencias estructuradas (`referencia_id`
y `referencia_tipo` son nulos en las bases reales), por lo que la clasificación
(`FlujoCajaRubroUtil`) usa primero `tipo` y `referencia_tipo`, y luego palabras
clave de la descripción (sin acentos ni mayúsculas). El importe de ingreso o
egreso **no depende del rubro**, así el saldo siempre cuadra con los cierres.

| Regla (en orden) | Rubro |
|------------------|-------|
| `tipo = RETIRO` | Retiros |
| `tipo = AJUSTE` | Ajustes |
| `referencia_tipo = NOTA_CREDITO` o descripción `NC ...` / `NOTA DE CREDITO` | Notas de crédito |
| `referencia_tipo = NOTA_DEBITO` o descripción `ND ...` / `NOTA DE DEBITO` | Notas de débito |
| `INGRESO` con `COBRO`, `ABONO`, `RECIBO`, `ADELANTO`, `PAGO CLIENTE`, `CUOTA` | Cobros |
| `INGRESO` con `INICIO`, `APERTURA`, `FONDO`, `APORTE` | Otros ingresos |
| resto de `INGRESO` | Ventas en efectivo |
| resta con `PRESTAMO` o `CUOTA` | Cuotas |
| resta con `PROVEEDOR`, `DISTRIBUIDOR`, `FACTURA`, `COMPRA`, `ABONO` | Pagos a proveedores |
| resto de egresos | Gastos |

- Los abonos a préstamos insertados desde el cierre de caja (`Abono préstamo
  <entidad> — cuota #N`) caen en **Cuotas**.
- Las notas de crédito (EGRESO) y débito (INGRESO) caen en sus rubros por
  `referencia_tipo` y por el prefijo `NC`/`ND`.

### Resumen y búsqueda
- Resumen en pantalla/exportación: sesiones (y cerradas), aperturas, ingresos,
  egresos, retiros, ajustes, neto de movimientos (`ingresos − egresos −
  retiros − ajustes`), saldo final, saldo según cierres y resultado del cuadre
  (`cuadra` o diferencia), más el detalle de rubros con movimiento.
- La búsqueda de texto libre filtra las filas por rubro, descripción, tipo,
  usuario, sucursal, referencia y número de sesión. Los totales y saldos se
  calculan sobre todas las sesiones del período antes de aplicar la búsqueda.
- La exportación Excel/PDF recorre todas las páginas del filtro actual,
  conserva encabezado de empresa, logo y marca de agua, e incluye la nota de
  semántica del período y de la regla de signos.

## Pantalla y permisos
- Ruta: `/view/FlujoCajaView.fxml`.
- Controller: `FlujoCajaController` (extiende `ReporteBaseController`).
- **Permiso requerido:** `REPORTE_FINANCIERO`
  (`PermisosReporte.puedeVerFinanciero()`). `MainController.tienePermisoParaRuta`
  valida la ruta; sin el permiso no se muestra la tarjeta ni se abre la vista.
- Tarjeta: **Financiero → Flujo de caja** en el Centro de reportes.
- Filtros: rango de fechas (abre con el preset **Este mes**), sucursal y
  búsqueda.
- Columnas (10): Fecha, Sesión, Tipo, Rubro, Descripción, Referencia, Ingreso,
  Egreso, Saldo acumulado y Usuario.
- API REST: `GET /api/reportes/flujo-caja?desde=YYYY-MM-DD&hasta=YYYY-MM-DD&sucursalId=`
  (`desde`/`hasta` opcionales; por defecto mes en curso y hoy). Devuelve
  `sesiones`, `sesionesCerradas`, `totalMovimientos`, `totalAperturas`,
  `totalIngresos`, `totalEgresos`, `totalRetiros`, `totalAjustes`,
  `totalSalidas`, `netoMovimientos`, `saldoFinal`, `saldoSegunCierres`,
  `diferenciaCierres`, `cuadra`, `rubros[]` e `items[]`. Responde **403** si el
  usuario no tiene `REPORTE_FINANCIERO`.

## Validación de cifras (período 2026-01-01 a 2026-12-31)
| Base | Sesiones | Movs. | Aperturas | Ingresos | Egresos | Retiros | Ajustes | Neto | Saldo final | Cierres | Cuadra |
|------|----------|-------|-----------|----------|---------|---------|---------|------|-------------|---------|--------|
| `dbTag_prd` | 6 (6 cerr.) | 14 | $220.00 | $218.43 | $187.77 | $2.00 | $12.00 | $16.66 | $236.66 | $236.66 | Sí |
| `dbTag` | 5 (4 cerr.) | 11 | $220.00 | $198.43 | $66.37 | $2.00 | $12.00 | $118.06 | $338.06 | $338.06 | Sí |

- `dbTag_prd` rubros: Ventas en efectivo $179.06, Otros ingresos $39.37,
  Gastos $48.40, Pagos a proveedores $139.37, Retiros $2.00, Ajustes $12.00.
- `dbTag` rubros: Ventas en efectivo $159.06, Otros ingresos $39.37, Gastos
  $7.00, Pagos a proveedores $59.37, Retiros $2.00, Ajustes $12.00.
- En `dbTag_prd` la Σ de esperados por sesión (3 a 8) es
  `$200.00 + $23.00 − $24.00 + $108.90 + $30.16 − $101.40 = $236.66`,
  igual al saldo final del reporte y a la consulta directa sobre
  `caja_sesion`/`caja_movimiento`.
- En `dbTag` la Σ de esperados por sesión (3 a 7) es
  `$200.00 + $23.00 − $24.00 + $108.90 + $30.16 = $338.06`; la sesión #7 está
  `ABIERTA` y se incluye igual (el cierre esperado es su saldo actual).

## Compatibilidad de esquema
- Usa `caja_sesion`, `caja_movimiento`, `usuarios` y `sucursal`, presentes en
  `dbTag_prd` y `dbTag`; no requiere migración Flyway.
- Si la consulta falla (tabla o columna faltante, sin conexión), devuelve un
  reporte vacío con `cuadra = true` y saldo `0`, sin modificar datos.

## Archivos principales
- `FlujoCajaReporteDAO`, `FlujoCajaReporteDAOPostgres`,
  `FlujoCajaReporteDAORest`.
- `FlujoCajaMovimiento`, `FlujoCajaReporte`.
- `FlujoCajaRubroUtil` (clasificación de rubros).
- `FlujoCajaController`, `ReporteFlujoCajaApiController`.
- `FlujoCajaView.fxml`.
