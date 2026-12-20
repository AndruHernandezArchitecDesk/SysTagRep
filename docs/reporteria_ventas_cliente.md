# Reportería — Ventas por cliente (Paso 22)

## Objetivo
Conocer a los mejores clientes del período (monto, número de facturas, ticket
promedio y última compra) y detectar a quienes dejaron de comprar.

## Cálculo
- **Período:** rango de fechas común del reporte; abre con el mes en curso
  (`ESTE_MES`).
- **Venta neta:** misma base que la clasificación ABC y las ventas por producto
  y marca: valor sin IVA de `factura_detalle` (`subtotal`, con respaldo en
  `precio_total` y `cantidad * precio_unitario`) dentro del rango de
  `factura_registro`, menos el valor sin IVA de las notas de crédito no
  anuladas del rango (`nota_credito_detalle`, usando
  `precio_total_sin_impuesto` o `cantidad * precio_unitario - descuento`).
  Excluye servicios (código `000` y descripción `SERVICIO LOGISTICO`) y
  comprobantes con `estado_sri` `ANULADO`/`ANULADA`.
- **Número de facturas:** facturas no anuladas del período por cliente, con la
  sucursal seleccionada.
- **Ticket promedio:** venta neta del cliente dividida para su número de
  facturas; el general del período usa el mismo cociente sobre los totales.
- **Última compra:** fecha de la factura no anulada más reciente del cliente
  hasta el fin del rango (`hasta`), considerando la sucursal del filtro.
- **Días sin comprar:** días entre la última compra y el fin del rango; si el
  cliente nunca compró se muestra `Sin compras`.
- **Clientes sin compras en el período:** se listan todos los clientes, incluso
  los que no facturaron en el rango, para poder identificar a quienes dejaron
  de comprar. Los totales de venta neta cuadran con ventas por producto,
  marca y grupo y con la clasificación ABC.

## Ranking
- `MEJORES` — **Mejores clientes:** ordena por venta neta descendente, luego
  número de facturas y nombre.
- `INACTIVOS` — **Más tiempo sin comprar:** ordena primero a quienes tienen más
  días desde su última compra; los clientes sin compras quedan al final.
- La posición `#` corresponde al orden elegido; la búsqueda filtra por nombre o
  identificación sin alterar los totales del período.

## Pantalla y permisos
- Ruta: `/view/VentasClienteView.fxml`.
- Controller: `VentasClienteController` (extiende `ReporteBaseController`).
- Permiso: `REPORTE_VENTAS`.
- Tarjeta: **Ventas → Ventas por cliente** en el Centro de reportes.
- Filtros: sucursal, rango de fechas/presets, orden (Mejores clientes / Más
  tiempo sin comprar) y búsqueda por nombre o identificación.
- Columnas: #, Cliente, Identificación, Facturas, Venta, Ticket prom.,
  Última compra y Días sin comprar.
- Exportación Excel/PDF: recorre todas las páginas del filtro actual, conserva
  encabezado, logo, marca de agua y el resumen con clientes, con compras, sin
  compras en el período, facturas, venta neta, ticket promedio y orden.
- API REST:
  `GET /api/reportes/ventas-cliente?desde=&hasta=&sucursalId=&orden=MEJORES|INACTIVOS`.
