# Reportería — Ventas por producto, marca y grupo (Paso 21)

## Objetivo
Ver qué productos, marcas o grupos generaron las ventas del período, con la
cantidad vendida, el monto y un ranking de más y menos vendidos.

## Cálculo
- **Período:** rango de fechas común del reporte; abre con el mes en curso
  (`ESTE_MES`).
- **Venta neta:** valor sin IVA de `factura_detalle` (`subtotal`, con respaldo
  en `precio_total` y `cantidad * precio_unitario`) dentro del rango de
  `factura_registro`, menos el valor sin IVA de las notas de crédito no
  anuladas del rango (`nota_credito_detalle`, usando
  `precio_total_sin_impuesto` o `cantidad * precio_unitario - descuento`).
  Es la misma base que la clasificación ABC y que el reporte de ventas
  (`facturas - notas de crédito`), por lo que el total cuadra con ambos para
  el mismo período y sucursal.
- **Unidades:** `factura_detalle.cantidad` menos `nota_credito_detalle.cantidad`
  del período; el ranking se ordena por unidades vendidas (desempate por monto,
  descripción y código).
- **Agrupaciones:**
  - `PRODUCTO`: clave `UPPER(TRIM(codigo))`; los lotes sin código se agrupan
    por separado con `ID:<id>`.
  - `MARCA`: nombre de `marca` del lote de inventario vendido; los productos
    sin marca se muestran como `(Sin marca)`.
  - `GRUPO`: nombre de `grupo` del lote de inventario vendido; los productos
    sin grupo se muestran como `(Sin grupo)`.
- **Exclusiones:** servicios (código `000` y descripción `SERVICIO LOGISTICO`)
  y comprobantes con `estado_sri` `ANULADO`/`ANULADA`.
- **Ranking:** `DESC` = más vendidos y `ASC` = menos vendidos. El reporte
  muestra la posición `#` resultante de cada fila.
- **Totales:** cantidad y venta neta del período completo; la búsqueda filtra
  solo las filas visibles sin alterar los totales generales.

## Pantalla y permisos
- Ruta: `/view/VentasProductoView.fxml`.
- Controller: `VentasProductoController` (extiende `ReporteBaseController`).
- Permiso: `REPORTE_VENTAS`.
- Tarjeta: **Ventas → Ventas por producto, marca y grupo** en el Centro de
  reportes.
- Filtros: sucursal, rango de fechas/presets, agrupación (Producto, Marca,
  Grupo), ranking (Más vendidos, Menos vendidos) y búsqueda por código o
  descripción.
- Columnas: #, Código, Descripción (producto, marca o grupo), Unidades y
  Venta.
- Exportación Excel/PDF: recorre todas las páginas del filtro actual, conserva
  encabezado, logo, marca de agua y el resumen con registros, unidades, venta
  neta, agrupación y ranking.
- API REST:
  `GET /api/reportes/ventas-producto?desde=&hasta=&sucursalId=&agrupacion=PRODUCTO|MARCA|GRUPO&orden=DESC|ASC`.
