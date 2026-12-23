# Reportería — Compras por proveedor (Paso 25)

## Objetivo
Ver, por proveedor y en un rango de fechas, el **monto comprado**, el **número
de facturas**, el **crédito pendiente** y la **última compra**. Es un reporte de
solo lectura.

## Cálculo
### Base de compras
- Se toma `factura_proveedor` filtrando `fp.fecha::date` entre `desde` y
  `hasta` (ambos inclusive).
- **Monto:** `SUM(COALESCE(fp.total_linea, 0))`; `total_linea = base + IVA`, por
  lo que el monto incluye IVA, igual que `FacturaProveedorDAOPostgres` e
  `HistorialCompraController`. `factura_proveedor.iva` es el valor del impuesto,
  no una tasa, por lo que no se usa para recalcular.
- **Número de facturas:** facturas distintas **dentro de cada proveedor**
  (`COUNT(DISTINCT numero_factura)`); si `numero_factura` está vacío se usa
  `ID:<id>`. Un mismo número de factura de proveedores distintos cuenta una vez
  por proveedor en sus respectivas filas (por eso el total del reporte puede ser
  mayor que los números de factura distintos globales).
- **Crédito pendiente:** saldo de `cuentas_por_pagar` con
  `estado = 'Pendiente'`, `fecha_registro::date <= hasta` y
  `total - adelanto > 0`, agrupado por `proveedor_id`. Es el saldo vigente al
  corte, no solo las compras del rango. Si un proveedor no tiene compras en el
  período no aparece en el reporte.
- **Última compra:** `MAX(fp.fecha)::date` de las compras del proveedor en el
  período.
- **Sucursal:** con `factura_proveedor.sucursal_id` o
  `inventario.sucursal_id` (vía `inventario_id`) cuando existen; en esquemas
  legacy sin esas columnas se deduce del lote de inventario que coincide en
  `numero_factura`, `proveedor_id` y código normalizado, y si no hay
  coincidencia se usa la sucursal 1. El crédito pendiente usa
  `COALESCE(inventario.sucursal_id, 1)`. El selector permite consolidar todas
  las sucursales.

### Orden y resumen
- Filas ordenadas por monto descendente y nombre del proveedor.
- El proveedor sin `proveedor_id` se muestra como `(Sin proveedor)`.
- Resumen del período: proveedores, facturas, monto compras y crédito
  pendiente; se muestra en la fila de totales y en la exportación.
- El total de crédito pendiente suma el de los proveedores con compras en el
  rango.

### Compatibilidad de esquema
- `dbTag_prd` (moderno): `factura_proveedor` tiene `sucursal_id` e
  `inventario_id`; se usan con respaldo en `inventario`.
- `dbTag` (legacy, 13 columnas): sin `sucursal_id` ni `inventario_id`; se
  detecta por metadatos (`columnaExiste`) y se aplica la deducción por lote o
  sucursal 1.
- No requiere migración Flyway.

## Pantalla y permisos
- Ruta: `/view/ComprasProveedorView.fxml`.
- Controller: `ComprasProveedorController` (extiende `ReporteBaseController`).
- **Permiso requerido:** `REPORTE_COMPRAS`
  (`PermisosReporte.puedeVerCompras()`). `MainController.tienePermisoParaRuta`
  valida la ruta; sin el permiso no se muestra la tarjeta ni se abre la vista.
- Tarjeta: **Compras → Compras por proveedor** en el Centro de reportes.
- Filtros: sucursal, rango de fechas/presets (abre en el mes en curso) y
  búsqueda por proveedor o identificación.
- Tabla: #, Proveedor, Identificación, Facturas, Monto compras, Crédito
  pendiente y Última compra.
- Exportación Excel/PDF: recorre todas las páginas del filtro actual, conserva
  encabezado de empresa, logo y marca de agua, e incluye el resumen del
  período.
- API REST: `GET /api/reportes/compras-proveedor?desde=&hasta=&sucursalId=`.
  Responde `403` si el usuario no tiene `REPORTE_COMPRAS`.

## Validación de cifras (2026 completo)
| Base | Proveedores | Facturas | Monto compras | Crédito pendiente |
|------|-------------|----------|---------------|-------------------|
| `dbTag_prd` | 52 (incluye 1 sin proveedor) | 179 | $9,793.74 | $3,078.69 |
| `dbTag` | 48 (incluye 1 sin proveedor) | 124 | $7,743.18 | $2,630.53 |

- `dbTag_prd`: 357 líneas de compra; 176 números de factura distintos en
  global, 179 al contar por proveedor; 86 cuentas por pagar pendientes por
  $3,078.69 al corte.
- `dbTag`: 275 líneas; 121 números distintos en global, 124 por proveedor; 74
  cuentas pendientes por $2,630.53 al corte.
- El monto coincide exactamente con `SUM(total_linea)` de `factura_proveedor`
  y el crédito con la suma de saldos pendientes (`total - adelanto`) de
  `cuentas_por_pagar`.

## Archivos principales
- `ComprasProveedorReporteDAO`, `ComprasProveedorReporteDAOPostgres`,
  `ComprasProveedorReporteDAORest`.
- `CompraProveedorItem`, `ComprasProveedorReporte`.
- `ComprasProveedorController`, `ReporteComprasProveedorApiController`.
- `ComprasProveedorView.fxml`.
