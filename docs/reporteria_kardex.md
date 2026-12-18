# Reportería — Kardex (Paso 17)

## Objetivo
Mostrar el historial de entradas y salidas de un producto en una sucursal, con
el saldo acumulado después de cada movimiento. El saldo final del período debe
coincidir con el stock actual (`SUM(inventario.cantidad)` de los lotes activos
del código en la sucursal) cuando el rango llega hasta hoy.

## Fuentes de movimientos
Se reconstruyen los movimientos observables del sistema, todos en solo lectura:

- **Compra**: `factura_proveedor` (se excluyen servicios: código `000`,
  descripción `SERVICIO LOGISTICO` e inventario inactivo). En bases con las
  columnas de la V42 se enlaza por `inventario_id`; en bases antiguas se ubica
  el producto por `codigo_manual` (o `codigo`) y la sucursal por el lote de
  `inventario` que coincide en factura, proveedor y código (respaldo sucursal 1).
- **Venta**: `factura_detalle` + `factura_registro`. Todas las ventas descuentan
  stock al emitirse, sin importar el estado SRI. La sucursal es la del lote
  vendido.
- **Nota de crédito**: `nota_credito_detalle` + `nota_credito_registro` cuando
  `reingresa_stock = true` (entrada al inventario). Los detalles sin reingreso
  no mueven stock.
- **Transferencia**: `transferencia_inventario` en estado `COMPLETADA`, si la
  tabla existe (la V25 puede faltar en bases antiguas). Genera una salida en la
  sucursal de origen y una entrada en la de destino con el mismo código.
- **Ajuste**: el sistema no guarda bitácora de ajustes manuales, ediciones
  directas ni del stock inicial legado. Por eso, para cada producto/sucursal se
  calcula:

  ```
  neto observado = compras - ventas + notas de crédito con reingreso ± transferencias
  ajuste         = stock actual - neto observado
  ```

  Si el ajuste es distinto de cero se muestra como un movimiento de tipo
  `Ajuste` fechado antes del primer movimiento conocido (o en la fecha de
  ingreso más antigua del inventario del producto), de modo que

  ```
  saldo inicial + entradas - salidas = saldo final
  ```

  y, cuando el rango llega hasta hoy, `saldo final = stock actual`.

## Filtros y presentación
- Selector de producto (código normalizado a mayúsculas y sin espacios),
  sucursal y rango de fechas con los presets comunes (abre en **Este año**).
- Búsqueda por tipo, documento o descripción; filtra filas sin alterar los
  totales ni el saldo acumulado.
- Columnas: fecha, tipo, documento, descripción, entrada, salida y saldo.
- Fila de totales: saldo inicial, total de entradas, total de salidas, saldo
  final y stock actual; indica si cuadra con el stock actual o la diferencia.
- Paginación en segundo plano y exportación completa a Excel/PDF con el mismo
  encabezado, logo y marca de agua de los demás reportes.
- Permiso: `REPORTE_INVENTARIO`.
- API REST: `GET /api/reportes/kardex/productos` y
  `GET /api/reportes/kardex?codigo=&sucursalId=&desde=&hasta=`.

## Validación contra las bases reales
Se recorrieron todos los productos activos de `dbTag_prd` y `dbTag` con rango
desde 2000-01-01 hasta hoy y sucursal Matriz:

| Base | Códigos activos | Fallos de cuadre | Con ajuste residual | Con compras | Con ventas | Stock negativo |
|---|---:|---:|---:|---:|---:|---:|
| `dbTag_prd` | 855 | 0 | 446 | 310 | 510 | 226 |
| `dbTag` | 382 | 0 | 159 | 237 | 77 | 3 |

En todos los casos:
- `saldo inicial + entradas - salidas = saldo final = stock actual`.
- Cada fila conserva el saldo acumulado correcto.
- Una sucursal inexistente, un código inexistente y un rango sin movimientos
  devuelven un Kardex vacío con stock 0 (o el saldo inicial del período).
- El producto con código vacío de ambas bases cuadra con su stock actual (4) y
  muestra su compra heredada y su ajuste inicial.
- Se probó además en una base temporal con dos sucursales: compra moderna y
  heredada, venta, nota de crédito con y sin reingreso, transferencia completada
  y anulada, servicio excluido y rango parcial por fechas.
