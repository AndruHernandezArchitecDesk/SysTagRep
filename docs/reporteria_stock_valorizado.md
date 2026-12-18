# Reportería — Stock valorizado (Paso 16)

## Objetivo
Mostrar cuánto dinero hay en inventario, agrupado por producto, marca, grupo o
sucursal, con el total general al pie.

## Decisión de costo: costo promedio ponderado de las existencias
Se valoriza **lote a lote** con el costo de compra registrado en
`inventario.costo_sin_iva` y la cantidad que queda en cada lote:

```
valor del lote   = cantidad_del_lote × costo_sin_iva_del_lote
valor total      = Σ valor de todos los lotes activos
costo promedio   = valor total ÷ unidades netas
```

El costo unitario que se muestra por producto, marca, grupo o sucursal es el
promedio ponderado resultante (`valor / cantidad`).

### Por qué no el último costo
El último costo revalorizaría todas las existencias al precio de la compra más
reciente: mezclaría unidades compradas a costos anteriores con costos nuevos y
el total dejaría de cuadrar con el dinero realmente invertido en las compras
menos las ventas descontadas. El costo promedio ponderado de las existencias sí
mantiene esa consistencia porque cada lote conserva el costo con el que ingresó.

## Compras y ventas
Cada fila de `inventario` es un lote de compra; las ventas descuentan la cantidad
del lote vendido y las notas de crédito/ajustes la reponen o la disminuyen. Por
eso `Σ(cantidad × costo)` de los lotes activos equivale a las compras ingresadas
menos las ventas descontadas, sin recalcular costos históricos.

- Se consideran solo lotes con `estado = true` y `cantidad <> 0`.
- Los lotes con cantidad negativa (faltantes por venta sin compra previa) se
  incluyen con su cantidad y costo para que el total neto siga cuadrando. El
  resumen indica cuántos lotes y qué valor representan.
- Los lotes con existencia positiva y costo cero se informan como “Lotes sin
  costo”; no se les inventa un costo.
- Los lotes con existencia cero (totalmente vendidos) no forman parte del stock
  actual y no se listan.

## Pantalla y permisos
- Ruta: `/view/StockValorizadoView.fxml`.
- Controller: `StockValorizadoController` (extiende `ReporteBaseController`).
- Permiso: `REPORTE_INVENTARIO`.
- Tarjeta: **Inventario → Stock valorizado** en el Centro de reportes.
- Filtros: sucursal, agrupación (Producto / Marca / Grupo / Sucursal) y búsqueda
  por código, descripción, marca, grupo o sucursal. La búsqueda filtra las filas
  visibles sin alterar los totales generales.
- Exportación a Excel/PDF: recorre todas las páginas del filtro actual; el
  encabezado indica la agrupación y que el costo usado es el promedio ponderado.
- API REST: `GET /api/reportes/stock-valorizado?agrupacion=...&sucursalId=...`.

## Validación contra las bases reales
Consultas directas a `dbTag_prd` y `dbTag` (todos los lotes activos):

| Base | Unidades netas | Valor total | Lotes | Productos | Lotes con stock negativo |
|---|---:|---:|---:|---:|---:|
| `dbTag_prd` | 867 | $10,430.86 | 725 | 666 | 249 |
| `dbTag` | 1,066 | $9,422.82 | 353 | 327 | 4 |

En ambas bases y para las cuatro agrupaciones:
- `Σ valor de las filas = valor total` y `Σ cantidad = unidades netas`.
- `costo promedio = valor / cantidad` en todas las filas.
- El filtro por sucursal `1` devuelve los mismos totales (únicas sucursales con
  stock en las bases de prueba); una sucursal inexistente devuelve vacío.
- El valor total coincide con `SUM(cantidad × costo_sin_iva)` sobre los lotes
  activos, que es el saldo de compras ingresadas menos ventas descontadas.
