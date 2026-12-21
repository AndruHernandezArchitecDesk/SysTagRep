# Reportería — Ventas por vendedor y metas (Paso 23)

## Objetivo
Ver el ranking de ventas por vendedor del período y el cumplimiento de las
metas diarias/semanales configuradas en los préstamos activos, con los mismos
números que muestran las alertas de metas.

## Cálculo
### Ventas por vendedor
- **Vendedor:** usuario emisor de la factura (`factura_registro.usuario_id`).
  El catálogo `vendedor` no está enlazado a las ventas históricas; las ventas
  registradas sin usuario se agrupan en una fila **Sin vendedor** para que los
  totales no se pierdan.
- **Período y sucursal:** rango de fechas común del reporte (abre con el mes en
  curso) y sucursal seleccionada.
- **Venta neta:** misma base que los demás reportes de ventas: valor sin IVA de
  `factura_detalle` (`subtotal`, con respaldo en `precio_total` y
  `cantidad * precio_unitario`) menos el valor sin IVA de las notas de crédito
  no anuladas. Excluye servicios (código `000` y descripción
  `SERVICIO LOGISTICO`) y comprobantes `ANULADO`/`ANULADA`. La nota de crédito
  se atribuye al vendedor de la factura original.
- **Facturas:** facturas no anuladas del período por vendedor.
- **Ticket promedio:** venta neta del vendedor dividida para su número de
  facturas; el general usa el mismo cociente sobre los totales.
- **Ranking:** mayor venta neta primero; desempate por número de facturas y
  nombre. La búsqueda filtra por vendedor sin alterar los totales.

### Cumplimiento de metas (misma lógica que Alertas)
- **Fuente:** préstamos en estado `ACTIVO` con `meta_periodicidad` y
  `meta_monto` configurados (`PrestamoDAO.listarPrestamosConMeta()`).
- **Período evaluado:** período anterior completo respecto a la fecha actual,
  con `PrestamoService.rangoPeriodoAnterior()`: `DIARIA` = ayer; `SEMANAL` =
  últimos 7 días terminando ayer.
- **Ventas comparadas:** exactamente las que usa
  `PrestamoService.verificarMeta()` sobre
  `VentaResumenDAO.listarPorRango()`: totales de `factura_registro.total`
  (con IVA) más totales de `nota_venta_detalle.total` de proformas, sin filtro
  de sucursal ni estado SRI, igual que la alerta `META_NO_ALCANZADA`.
- **Indicadores:** ventas del período, objetivo (`meta_monto`), faltante y
  porcentaje de avance; una meta queda **Cumplida** cuando las ventas son
  mayores o iguales al objetivo.
- Las metas no se filtran por sucursal ni por el rango de fechas del reporte
  porque las alertas tampoco lo hacen; así ambos muestran siempre los mismos
  números. El panel indica la fecha de referencia usada.

## Pantalla y permisos
- Ruta: `/view/VentasVendedorView.fxml`.
- Controller: `VentasVendedorController` (extiende `ReporteBaseController`).
- Permiso: `REPORTE_VENTAS`.
- Tarjeta: **Ventas → Ventas por vendedor y metas** en el Centro de reportes.
- Filtros: sucursal, rango de fechas/presets y búsqueda por vendedor.
- Tabla principal: #, Vendedor, Facturas, Venta neta y Ticket prom.
- Panel inferior de metas: Entidad, Tipo, Período, Ventas, Objetivo, Faltante,
  Avance y Estado, con resumen de metas activas/cumplidas/no cumplidas.
- Exportación Excel/PDF: recorre todas las páginas del filtro actual, conserva
  encabezado, logo, marca de agua y el resumen de vendedores y metas.
- API REST:
  `GET /api/reportes/ventas-vendedor?desde=&hasta=&sucursalId=`.
