# Reportería — Clasificación ABC (Paso 20)

## Objetivo
Identificar qué productos generan la mayor parte de la venta (o utilidad) del
período y clasificarlos acumuladamente en A, B y C.

## Cálculo
- **Período:** rango de fechas común del reporte; abre con el año en curso
  (`ESTE_ANO`).
- **Ventas:** productos con venta neta positiva. La venta sin IVA de
  `factura_detalle` (`subtotal`, con respaldo en `precio_total` y
  `cantidad * precio_unitario`) se suma en el rango de
  `factura_registro.fecha` y se le resta el valor sin IVA de las notas de
  crédito no anuladas del rango (`nota_credito_detalle`, usando
  `precio_total_sin_impuesto` o `cantidad * precio_unitario - descuento`).
- **Costo de venta y utilidad:** la cantidad vendida se valoriza al
  `costo_sin_iva` del lote de `inventario` vendido; las notas de crédito
  revierten cantidad y costo. `utilidad = venta - costo`.
- **Exclusiones:** servicios (código `000` y descripción `SERVICIO LOGISTICO`)
  y documentos con `estado_sri` `ANULADO`/`ANULADA`.
- **Clave de producto:** `UPPER(TRIM(codigo))`; los lotes sin código se tratan
  por separado con `ID:<id>`.
- **Orden:** por venta o por utilidad del período, de mayor a menor (empate:
  descripción y código).
- **Clasificación acumulada:** los umbrales son configurables en pantalla.
  Por defecto A hasta 80 % y B el siguiente 15 % (acumulado hasta 95 %); C es
  el resto. Un producto pertenece a la clase del tramo en el que inicia su
  acumulado, por lo que el primer producto siempre es A aunque solo supere el
  umbral A. Se muestran la participación individual y el porcentaje acumulado
  de la métrica elegida.
- **Utilidad restringida:** la opción de ordenar por utilidad y la columna de
  utilidad solo están disponibles para el dueño/administrador
  (`ADMINISTRADOR`). Para cualquier otro rol el reporte ordena por venta y no
  expone la utilidad en pantalla, exportación ni API.

## Pantalla y permisos
- Ruta: `/view/ClasificacionAbcView.fxml`.
- Controller: `ClasificacionAbcController` (extiende `ReporteBaseController`).
- Permiso: `REPORTE_INVENTARIO`.
- Tarjeta: **Inventario → Clasificación ABC** en el Centro de reportes.
- Filtros: sucursal, rango de fechas/presets, métrica (Venta; Utilidad solo
  dueño), umbrales A y B configurables y búsqueda por código, descripción o
  clase.
- Columnas: Clase, Código, Descripción, Unidades, Venta, Participación %,
  % Acumulado y Utilidad (solo dueño).
- Exportación Excel/PDF: recorre todas las páginas, conserva encabezado, logo,
  marca de agua y el resumen con conteos por clase, totales y umbrales.
- API REST: `GET /api/reportes/clasificacion-abc?desde=&hasta=&sucursalId=&metrica=VENTA|UTILIDAD&umbralA=80&umbralB=15`.
  La métrica `UTILIDAD` y el campo `utilidad` solo se exponen al dueño.
