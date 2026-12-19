# Reportería — Productos sin rotación (Paso 19)

## Objetivo
Detectar dinero parado: existencias con stock disponible que no se vendieron en
los últimos N días y el costo inmovilizado que representan.

## Cálculo
- **Stock actual del producto:** suma de `inventario.cantidad` de sus lotes
  activos (`estado = true`) con cantidad distinta de cero en la sucursal
  filtrada. Se excluyen los servicios (código `000` y descripción
  `SERVICIO LOGISTICO`).
- **Clave de producto:** `UPPER(TRIM(codigo))`; los lotes sin código se tratan
  por separado con `ID:<id>`.
- **Sin ventas en N días:** se suman las unidades de `factura_detalle` unidas a
  `factura_registro` dentro de la ventana de N días que termina hoy, y se restan
  las notas de crédito con `reingresa_stock = true` del mismo período. Se
  listan los productos con stock mayor a cero y ventas netas menores o iguales
  a cero.
- **Costo inmovilizado del producto:** suma de `cantidad * costo_sin_iva` de sus
  lotes activos. El costo unitario mostrado es el promedio ponderado
  (costo inmovilizado / stock, 4 decimales).
- **Ventana N:** parámetro en pantalla con opciones 60, 90 y 180 días; por
  defecto 90.
- **Total general:** suma del costo inmovilizado y de las unidades de todos los
  productos listados; las filas se ordenan por costo inmovilizado descendente.

## Pantalla y permisos
- Ruta: `/view/ProductosSinRotacionView.fxml`.
- Controller: `ProductosSinRotacionController` (extiende `ReporteBaseController`).
- Permiso: `REPORTE_INVENTARIO`.
- Tarjeta: **Inventario → Productos sin rotación** en el Centro de reportes.
- Filtros: sucursal, días sin ventas (60/90/180) y búsqueda por código,
  descripción, proveedor o sucursal.
- Columnas: Código, Descripción, Proveedor, Sucursal, Lotes, Stock, Costo unit.
  y Costo inmovilizado.
- Exportación Excel/PDF: recorre todas las páginas, conserva encabezado, logo,
  marca de agua y el resumen con el valor total inmovilizado.
- API REST: `GET /api/reportes/productos-sin-rotacion?dias=90&sucursalId=`.
