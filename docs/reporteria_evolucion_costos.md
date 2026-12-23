# Reportería — Evolución de costos (Paso 25)

## Objetivo
Comparar el **costo actual** de cada producto con sus **compras anteriores** y
ver el historial cronológico de compras con la variación contra la compra
previa. Es un reporte de solo lectura. Permite responder si el costo actual
subió, bajó o quedó igual frente a lo que se compraba antes.

## Cálculo
### Compras consideradas
- Se toma `factura_proveedor` entre `desde` y `hasta` (`fp.fecha::date`,
  inclusive), ordenado por `fecha ASC, id ASC`.
- El código del producto se normaliza como
  `UPPER(TRIM(COALESCE(NULLIF(TRIM(fp.codigo_manual), ''), NULLIF(TRIM(fp.codigo), ''), '')))`.
- Se excluyen servicios: código vacío, código `000` y descripción
  `SERVICIO LOGISTICO`.
- El costo de cada compra es `fp.costo_sin_iva` (costo unitario sin IVA).
- La sucursal se resuelve igual que en Compras por proveedor: con
  `sucursal_id`/`inventario_id` cuando existen y, en legacy, deduciendo la
  sucursal del lote de inventario que coincide en factura, proveedor y código
  (o sucursal 1).

### Costo actual y costo anterior
- **Costo actual:** costo `inventario.costo_sin_iva` del lote activo
  (`COALESCE(i.estado, true) = true`) más reciente con stock
  (`cantidad > 0`), por código normalizado `UPPER(TRIM(i.codigo))` y sucursal.
  Si el producto no tiene lote activo con stock, se usa el último lote activo
  (aunque tenga cantidad 0). Si tampoco hay lote en inventario, se usa el costo
  de la última compra del período.
- **Costo anterior de referencia:** último costo de compra del período distinto
  al costo actual (recorriendo las compras de la más reciente a la más
  antigua); si todos los costos coinciden, la compra inmediatamente anterior.
  Sin compra anterior de referencia, la variación es “—”.
- **Variación $:** `costo_actual - costo_anterior`, redondeada a 2 decimales
  (`HALF_UP`).
- **Variación %:** `(costo_actual - costo_anterior) / costo_anterior * 100`,
  con 1 decimal (`HALF_UP`) y signo positivo/negativo (`VariacionCostoUtil`).
  Si el costo anterior es cero no hay porcentaje.

### Modos de visualización
- **Resumen por producto** (por defecto): una fila por código en el período con
  #, Código, Descripción, Costo actual, Costo anterior, Variación $,
  Variación %, Últ. compra, Últ. costo y Compras. Se ordena por mayor variación
  porcentual, luego variación en $ y código; los productos sin referencia van al
  final.
- **Historial de compras:** una fila por línea de compra con #, Fecha, Código,
  Descripción, Proveedor, Factura, Cantidad, Costo unitario, Costo anterior,
  Variación $ y Variación %. La variación de cada fila se calcula contra la
  compra inmediatamente anterior del mismo producto en el período.
- **Resumen del período:** productos, compras, con alza, con baja, sin cambio y
  sin referencia; se muestra en la fila de totales y en la exportación.
  La clasificación usa la variación del resumen por producto.

### Compatibilidad de esquema
- En `dbTag_prd` se usan las columnas modernas de `factura_proveedor`
  (`sucursal_id`, `inventario_id`).
- En `dbTag` (legacy) se detecta la ausencia por metadatos y se deduce la
  sucursal sin modificar el esquema. No requiere migración Flyway.

## Pantalla y permisos
- Ruta: `/view/EvolucionCostosView.fxml`.
- Controller: `EvolucionCostosController` (extiende `ReporteBaseController`).
- **Permiso requerido:** `REPORTE_COMPRAS`
  (`PermisosReporte.puedeVerCompras()`). `MainController.tienePermisoParaRuta`
  valida la ruta; sin el permiso no se muestra la tarjeta ni se abre la vista.
- Tarjeta: **Compras → Evolución de costos** en el Centro de reportes.
- Filtros: sucursal, rango de fechas/presets (abre en el mes en curso),
  búsqueda por código, descripción, proveedor o factura, y selector
  **Ver por: Resumen por producto / Historial de compras**.
- Exportación Excel/PDF: recorre todas las páginas del filtro actual, conserva
  encabezado de empresa, logo y marca de agua, e incluye el modo y el resumen
  del período.
- API REST:
  `GET /api/reportes/evolucion-costos?desde=&hasta=&sucursalId=&modo=RESUMEN|HISTORIAL`.
  Responde `403` si el usuario no tiene `REPORTE_COMPRAS`.

## Validación de cifras (2026 completo)
| Base | Productos | Compras (líneas) | Con alza | Con baja | Sin cambio | Sin referencia |
|------|-----------|------------------|----------|----------|------------|----------------|
| `dbTag_prd` | 312 | 341 | 16 | 3 | 17 | 276 |
| `dbTag` | 240 | 264 | 9 | 3 | 13 | 215 |

- En `dbTag_prd` hay 357 líneas de compra en 2026; se excluyen 16 de
  servicios/código `000` y quedan 341 líneas y 312 códigos.
- En `dbTag` hay 275 líneas; se excluyen 11 y quedan 264 líneas y 240 códigos.
- Casos de control: `4PK1210` con 5 compras y costos 12.00..80.00 tiene costo
  actual 67.00 frente a 23.00 (+191.3 %); `BPR5EYE` con costos 1.60, 1.39 y
  1.43 muestra actual 1.43 frente a 1.39 (+2.9 %); `54501H7000` pasa de 21.00
  a 26.52 (+26.3 %); `5452443000` (10.70 → 13.91) y `39235ASTD`
  (50.99 → 85.22) reflejan el costo del lote de inventario actual.

## Archivos principales
- `EvolucionCostoReporteDAO`, `EvolucionCostoReporteDAOPostgres`,
  `EvolucionCostoReporteDAORest`.
- `EvolucionCostoItem`, `EvolucionCostoReporte`.
- `EvolucionCostosController`, `ReporteEvolucionCostosApiController`.
- `EvolucionCostosView.fxml`.
- `VariacionCostoUtil`.
