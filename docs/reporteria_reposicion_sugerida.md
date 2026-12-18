# Reportería — Reposición sugerida (Paso 18)

## Objetivo
Sacar la lista de compras del día: productos activos cuyo stock actual está por
debajo del mínimo configurado, priorizando los faltantes (stock negativo) y
sugiriendo cuánto comprar según las ventas de los últimos N días.

## Cálculo
- **Stock actual del producto:** suma de `inventario.cantidad` de sus lotes
  activos (`estado = true`) en la sucursal filtrada. Incluye lotes en cero y
  negativos. Se excluyen los servicios (código `000` y descripción
  `SERVICIO LOGISTICO`).
- **Clave de producto:** `UPPER(TRIM(codigo))`; los lotes sin código se tratan
  por separado con `ID:<id>` para no mezclar productos distintos.
- **Mínimo:** parámetro configurable en pantalla (por defecto 5 unidades). Se
  listan únicamente los productos con `stock < mínimo`.
- **Ventas de los últimos N días:** unidades facturadas en el período de N días
  que termina hoy, menos las notas de crédito con `reingresa_stock = true` del
  mismo período para el producto/sucursal. N es configurable (15/30/60/90,
  por defecto 30).
- **Cantidad sugerida:**
  ```
  sugerido = max(0, max(mínimo, ventasÚltimosNDías) - stock)
  ```
  Es decir, cubre al menos volver al mínimo y, si las ventas recientes son
  mayores, reponer lo vendido en la ventana para cubrir el siguiente período.
- **Prioridad:** `Urgente` si el stock es negativo; `Alta` si es cero; `Normal`
  si está entre 1 y el mínimo.
- **Proveedor habitual:** el proveedor con más lotes activos del producto
  (empate: el lote más reciente). Si no tiene, se muestra `(Sin proveedor)`.
- **Costo estimado:** costo del último lote activo (`costo_sin_iva`) por la
  cantidad sugerida.

## Pantalla y permisos
- Ruta: `/view/ReposicionSugeridaView.fxml`.
- Controller: `ReposicionSugeridaController` (extiende `ReporteBaseController`).
- Permiso: `REPORTE_INVENTARIO`.
- Tarjeta: **Inventario → Reposición sugerida** en el Centro de reportes.
- Filtros: sucursal, mínimo, días de ventas, agrupación (Proveedor / Prioridad)
  y búsqueda por código, descripción, proveedor, sucursal o prioridad.
- Agrupación por proveedor: ordena la lista por proveedor habitual; la opción
  Prioridad ordena por urgencia.
- Columnas: Prioridad, Código, Descripción, Proveedor, Sucursal, Stock, Mínimo,
  Ventas N días, Sugerido, Costo unitario y Costo estimado.
- Exportación Excel/PDF: recorre todas las páginas, conserva encabezado, logo,
  marca de agua y resumen general.
- API REST: `GET /api/reportes/reposicion-sugerida?minimo=5&dias=30&agrupacion=PROVEEDOR&sucursalId=`.
