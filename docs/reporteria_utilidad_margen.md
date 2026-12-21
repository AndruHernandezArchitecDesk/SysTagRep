# Reportería — Utilidad y margen (Paso 24)

## Objetivo
Ver la venta neta, el costo de venta, la utilidad y el margen porcentual del
período **por producto** y **por factura**, con resumen del período y notas de
crédito descontadas. El margen usa exactamente la misma fórmula y redondeo que
el asistente de IA.

## Cálculo
### Base de ventas
- **Venta neta:** misma base que Clasificación ABC y los reportes de ventas:
  valor sin IVA de `factura_detalle` (`subtotal`, con respaldo en
  `precio_total` y `cantidad * precio_unitario`) menos el valor sin IVA de
  `nota_credito_detalle` (`precio_total_sin_impuesto`, con respaldo en
  `cantidad * precio_unitario - descuento`), excluyendo notas de crédito,
  facturas y comprobantes `ANULADO`/`ANULADA` y servicios (código `000` y
  descripción `SERVICIO LOGISTICO`).
- **Costo de venta:** `factura_detalle.cantidad * inventario.costo_sin_iva`
  del lote vendido; la nota de crédito revierte cantidad, venta y costo con el
  `costo_sin_iva` del inventario de la línea.
- **Período y sucursal:** las facturas se filtran por
  `COALESCE(fecha, fecha_registro)` y las notas de crédito por
  `COALESCE(fecha_emision, creado_en)` dentro del rango elegido; la sucursal
  usa `COALESCE(i.sucursal_id, fr.sucursal_id, 1)` (y
  `COALESCE(i.sucursal_id, ncr.sucursal_id, 1)` para notas de crédito). El
  selector de sucursal permite consolidar todas.
- **Utilidad:** `venta - costo`, redondeada a 2 decimales (`HALF_UP`).
- **Margen %:** `(venta - costo) / venta * 100`, con un decimal y redondeo
  `HALF_UP` (`MargenUtil`). Es la misma fórmula del asistente de IA:
  `AnalisisEmpresarialService.agregarMargenes`,
  `HerramientasAgenteDAOPostgres.mejorMargen`/`mapearProducto` y
  `GeminiChatbotService.formatearRentabilidad`. Si la venta es cero, el margen
  es `0.0 %`.

### Agrupaciones
- **Por producto:** agrupa los movimientos por
  `UPPER(TRIM(inventario.codigo))` (respaldo `ID:<id>`, `FD:<id>`, `NC:<id>`),
  igual que Clasificación ABC y Ventas por producto. Ordena por utilidad
  descendente, venta descendente y descripción.
- **Por factura:** agrupa los movimientos por la factura original
  (`COALESCE(ncr.factura_registro_id, fd.factura_registro_id)`). Una nota de
  crédito del período se descuenta de su factura aunque la factura original
  sea de un período anterior, para que los totales por factura cuadren con el
  resumen y con la vista por producto. Ordena por fecha descendente y
  comprobante.
- **Resumen del período:** productos, facturas, unidades netas, venta neta,
  costo, utilidad y margen % generales; se muestra en la fila de totales y en
  la exportación. Los totales de ambas vistas cuadran entre sí.

### Comparación con el asistente de IA
El asistente calcula el margen con el precio y el costo actuales del
inventario y la misma fórmula; el reporte lo calcula con la venta neta
realizada y el costo del lote vendido (que en los casos con los mismos datos
—mismo precio de venta y mismo `costo_sin_iva`— coincide). En la validación
local:
- `dbTag` (2026): 74/74 productos con el mismo precio y costo coinciden al
  décimo con `HerramientasAgenteDAOPostgres.mejorMargen`.
- `dbTag_prd` (2026): 284/285 productos con el mismo precio coinciden. El
  único caso restante (`93298712K`) tiene dos registros de inventario con el
  mismo código y distinto costo; el reporte los consolida por código (como el
  resto de reportes) y el asistente muestra cada lote por separado, aplicando
  ambos la misma fórmula.

## Pantalla y permisos
- Ruta: `/view/UtilidadMargenView.fxml`.
- Controller: `UtilidadMargenController` (extiende `ReporteBaseController`).
- **Acceso restringido al dueño/administrador** (`ADMINISTRADOR`, `DUENO`,
  `DUEÑO`) **y** al permiso `REPORTE_FINANCIERO` del Paso 2
  (`PermisosReporte.puedeVerUtilidadYMargen()`). Un rol operativo que tenga
  `REPORTE_FINANCIERO` (por ejemplo `CAJERO` en la matriz inicial) no ve la
  tarjeta ni puede abrir la vista; `MainController.tienePermisoParaRuta` valida
  la ruta antes de abrirla. El controller muestra “Reporte restringido al
  dueño/administrador.” si se invoca sin autorización.
- Tarjeta: **Ventas → Utilidad y margen** en el Centro de reportes (solo se
  agrega para dueño/administrador con el permiso).
- Filtros: sucursal, rango de fechas/presets (abre en el mes en curso),
  búsqueda por código/descripción/comprobante/cliente y selector **Ver por:
  Producto / Factura**.
- Tabla por producto: #, Código, Descripción, Unidades, Venta, Costo,
  Utilidad y Margen %.
- Tabla por factura: #, Comprobante, Fecha, Cliente, Unidades, Venta, Costo,
  Utilidad y Margen %.
- Exportación Excel/PDF: recorre todas las páginas del filtro actual,
  conserva encabezado de empresa, logo y marca de agua, incluye el modo y el
  resumen del período.
- API REST:
  `GET /api/reportes/utilidad-margen?desde=&hasta=&sucursalId=&modo=PRODUCTO|FACTURA`.
  Responde `403` si el usuario no es dueño/administrador o no tiene
  `REPORTE_FINANCIERO`.

## Validación de cifras (2026 completo)
| Base | Productos | Facturas | Unidades | Venta neta | Costo | Utilidad | Margen |
|------|-----------|----------|----------|------------|-------|----------|--------|
| `dbTag_prd` | 510 | 232 | 874 | $18,844.88 | $11,211.94 | $7,632.94 | 40.5 % |
| `dbTag` | 77 | 36 | 95 | $2,145.75 | $1,808.51 | $337.24 | 15.7 % |

Ambas bases cuadran con la venta neta de los Pasos 21–23; la vista por
producto y la vista por factura suman exactamente los mismos totales.
