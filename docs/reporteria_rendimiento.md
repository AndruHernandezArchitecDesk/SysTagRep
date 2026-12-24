# Reportería — Rendimiento (Paso 29)

## Objetivo
Revisar los índices de las columnas usadas como filtro por los reportes
(fecha, sucursal, cliente/proveedor, producto y estado SRI) y comprobar, con
un volumen de datos grande, que los 21 reportes respondan en pocos segundos y
sin bloquear la ventana.

La reportería sigue siendo **solo lectura**: este paso agrega únicamente
índices y no modifica datos ni la lógica de cálculo de ningún reporte.

## Índices agregados
Se creó la migración idempotente
`src/main/resources/db/migration/V50__indices_reporteria.sql` y su contraparte
`DatabaseConnection.ensureIndicesReporteria()`, invocada desde `MainApp` al
arrancar (después de los `ensure*` que agregan columnas, como V42/V48). En
bases sin Flyway el método asegura los mismos índices en cada arranque; en
PostgreSQL usa `CREATE INDEX IF NOT EXISTS` y en HSQLDB (pruebas) los índices
de expresión/parciales que no aplican se ignoran.

| Tabla | Índices nuevos | Uso principal |
|---|---|---|
| `factura_registro` | `(fecha)`, `((COALESCE(fecha, fecha_registro)::date))`, `(sucursal_id, fecha)`, `(cliente_id)`, `(estado_sri)` | Rango directo (Anexo/Resumen IVA) y rango con `COALESCE` de los reportes de ventas, utilidad, ABC, stock sin rotación, reposición y cartera. |
| `factura_detalle` | `(factura_registro_id)`, `(inventario_id)` | JOIN cabecera-detalle y búsqueda de movimientos por producto (Kardex). |
| `nota_credito_registro` | `(fecha_emision)`, `((COALESCE(fecha_emision, creado_en)::date))`, `(sucursal_id, fecha_emision)`, `(cliente_id)` | Rango de notas de crédito y Estado de cuenta. |
| `nota_credito_detalle` | `(nota_credito_id)`, `(factura_detalle_id)`, `(inventario_id)` | JOIN de detalle y devolución por producto. |
| `nota_debito_registro` | `(fecha_emision)`, `(sucursal_id, fecha_emision)`, `(cliente_id)` | Comprobantes por estado SRI y filtros de cliente/sucursal. |
| `guia_remision_registro` | `(fecha_emision)`, `(sucursal_id, fecha_emision)` | Comprobantes por estado SRI. |
| `retencion_registro` | `(fecha_emision DESC, id DESC)`, `((COALESCE(sucursal_id, 1)), fecha_emision DESC, id DESC)` | Rango + orden paginado del reporte de retenciones y anexo del contador. |
| `inventario` | `((UPPER(TRIM(COALESCE(codigo, ''))))) WHERE estado = true` | Búsqueda normalizada por código de producto (Kardex), compatible con el índice existente por sucursal. |
| `factura_proveedor` | `(fecha)`, `(proveedor_id, fecha)`, `((UPPER(TRIM(COALESCE(codigo_manual, codigo, '')))))` | Compras por proveedor, evolución de costos y Kardex legado por código. |
| `cuentas_por_cobrar` | `(cliente_id)`, `(estado, fecha_registro)` | Antigüedad de saldos y estado de cuenta por cliente. |
| `cuentas_por_pagar` | `(proveedor_id)`, `(estado, fecha_registro)`, `(inventario_id)` | Antigüedad de saldos, compras por proveedor y estado de cuenta. |
| `caja_sesion` | `(fecha_apertura DESC, id DESC)`, `(usuario_id)`, `(sucursal_id)` | Cierres de caja y flujo de caja por rango/usuario/sucursal. |
| `comprobantes_electronicos` | `(estado_sri, fecha_emision)` | Soporte a filtros tributarios por estado SRI. |
| `auditoria_accion` | `(creado_en DESC, id DESC)`, `(usuario_id, creado_en DESC)`, `(permiso_codigo, creado_en DESC)` | Paginación por fecha, filtros por usuario y acción; el índice de fecha permite `Index Only Scan` para el listado paginado. |

Los índices de expresión replican exactamente las expresiones usadas por los
DAO (`COALESCE(fecha, fecha_registro)::date`,
`COALESCE(fecha_emision, creado_en)::date`, etc.). El índice de
`nota_venta_registro(fecha DESC, id DESC)` ya existía (V47) y se conserva; no se
eliminó ningún índice existente.

> Nota de despliegue: en tablas de producción muy grandes conviene crear estos
> índices previamente con `CREATE INDEX CONCURRENTLY` (fuera de transacción). Al
> ser `IF NOT EXISTS`, V50 y `ensureIndicesReporteria()` no hacen nada si ya
> existen.

## Volumen de prueba
Se clonó la base local `dbTag` en una base temporal `dbTag_perf`
(`CREATE DATABASE "dbTag_perf" TEMPLATE "dbTag"`) y se sembró con
`generate_series` para simular un año de operación con dos sucursales. La base
`dbTag`/`dbTag_prd` real no fue modificada. Volumen principal usado:

| Tabla | Filas aprox. |
|---|---:|
| `factura_detalle` | 300 000 |
| `auditoria_accion` | 200 000 |
| `comprobantes_electronicos` | 82 000 |
| `factura_registro` | 60 000 |
| `factura_proveedor` | 30 000 |
| `cuentas_por_cobrar` | 30 000 |
| `caja_movimiento` | 30 000 |
| `nota_credito_detalle` | 24 000 |
| `prestamo_cuota` | 24 000 |
| `nota_venta_detalle` | 20 000 |
| `prestamo_pago` | 20 000 |
| `cuentas_por_pagar` | 15 000 |
| `nota_credito_registro` | 12 000 |
| `retencion_detalle` | 6 000 |
| `inventario` | 5 400 |
| `nota_venta_registro` | 5 300 |
| `guia_remision_registro` / destinatarios / detalles | 5 000 c/u |
| `transferencia_inventario` | 5 000 |
| `retencion_registro` / documentos sustento | 3 000 c/u |
| `caja_sesion` | 2 000 |
| `prestamo` | 2 000 |
| `nota_debito_registro` | 2 000 |

Además: 50 clientes de prueba, 20 proveedores, 10 vendedores, dos sucursales y
metas de préstamo limitadas durante la prueba para evitar cálculos de metas
ajenos a los reportes.

## Resultados antes y después
Un harness Java temporal invocó los 21 DAOs con 29 llamadas representativas
(rango `2025-01-01` a `2025-12-31`, sin filtro de sucursal salvo los casos
indicados). Tiempos en milisegundos; todas las llamadas terminaron `ok`
(`fails=0`).

| Llamada | Antes | Después |
|---|---:|---:|
| AnexoContador | 1444 | 1433 |
| AntiguedadSaldo COBRAR | 51 | 51 |
| AntiguedadSaldo PAGAR | 21 | 22 |
| AntiguedadSaldo detalle COBRAR | 6 | 2 |
| Auditoria | 395 | 381 |
| CierreCaja | 18 | 18 |
| ClasificacionAbc | 690 | 433 |
| ComprasProveedor | 126 | 123 |
| ComprobanteEstado (TODOS) | 353 | 361 |
| ComprobanteEstado (SIN AUTORIZAR) | 330 | 335 |
| EstadoCuenta terceros COBRAR | 12 | 12 |
| EstadoCuenta COBRAR | 47 | 37 |
| EstadoCuenta PAGAR | 31 | 28 |
| EvolucionCosto HISTORIAL | 281 | 251 |
| EvolucionCosto RESUMEN | 142 | 138 |
| FlujoCaja | 210 | 191 |
| Kardex productos | 26 | 26 |
| Kardex `P00001` | 249 | 59 |
| PrestamosCuotas | 206 | 194 |
| ProductosSinRotacion | 233 | 149 |
| ReposicionSugerida | 143 | 84 |
| ResumenIva | 127 | 126 |
| Retencion | 12 | 6 |
| StockValorizado PRODUCTO | 72 | 69 |
| UtilidadMargen PRODUCTO | 1539 | 1074 |
| VentasCliente | 396 | 229 |
| VentasProducto | 594 | 342 |
| VentasVendedor | 3058 | 293 |

La mejora más marcada se da en los reportes que recorren todos los detalles de
ventas (`VentasVendedor`, `VentasProducto`, `VentasCliente`, `Kardex`): antes
la unión `factura_detalle → factura_registro` y las búsquedas por código de
producto obligaban a escanear la tabla completa; ahora entran por
`factura_detalle(factura_registro_id)` y por los índices de fecha/expresión.
`AnexoContador` en año completo (~1.4 s) está dominado por el armado y mapeo de
las 60 000 filas de ventas en Java, no por la consulta SQL.

## Pruebas con filtros y volumen
Se ejecutaron escenarios adicionales con rango de un mes, sucursal, cliente o
proveedor, código de producto, estado SRI, tipo de comprobante, usuario/acción
de auditoría y filtros de texto. Todos terminaron sin errores; los tiempos
máximos observados fueron:

| Escenario | Tiempo |
|---|---:|
| Anexo año completo con sucursal 1 | 1231 ms |
| Anexo filtro de texto `"Cliente Perf 5"` | 522 ms |
| Auditoría año completo texto `"factura_emitir"` | 445 ms |
| ComprobanteEstado año completo filtro `"Perf 5"` | 627 ms |
| UtilidadMargen junio sucursal 1 | 147 ms |
| VentasVendedor junio sucursal 1 | 122 ms |
| VentasCliente junio sucursal 1 | 64 ms |
| VentasProducto junio MARCA sucursal 1 | 34 ms |
| Clasificación ABC junio | 76 ms |
| Kardex `P00001` junio | 65 ms |
| ComprobanteEstado junio tipo NC | 39 ms |
| ComprobanteEstado junio `SIN AUTORIZAR` | 69 ms |
| ComprobanteEstado junio `ANULADO` | 102 ms |
| EstadoCuenta COBRAR cliente junio | 18 ms |
| EstadoCuenta PAGAR proveedor junio | 33 ms |
| Antigüedad COBRAR filtro cliente | 5 ms |
| ResumenIva junio sucursal 1 | 14 ms |
| Retención junio tipo 1 | 4 ms |
| Auditoría junio usuario 1 | 167 ms |
| Auditoría acción `FACTURA_EMITIR` | 195 ms |
| CierreCaja junio usuario/sucursal | 18 ms |
| FlujoCaja junio sucursal 1 | 66 ms |
| EvoluciónCosto junio sucursal 1 | 72 ms |
| StockValorizado MARCA sucursal 2 | 11 ms |
| ProductosSinRotacion sucursal 2 | 157 ms |
| ReposicionSugerida junio sucursal 1 | 56 ms |
| PrestamosCuotas corte junio | 239 ms |

Con datos de volumen grande todos los escenarios quedan por debajo de ~1.3 s
(en el peor caso, un año completo de Anexo al contador con 60 000 facturas).
Los filtros de texto libre usan `LIKE %texto%` y no pueden apoyarse en un
índice btree; aun así el peor caso medido (627 ms) es aceptable para el volumen
probado.

## Planes verificados con `EXPLAIN ANALYZE`
- Rango de facturas con `COALESCE(fecha, fecha_registro)::date`:
  `Bitmap Index Scan on idx_factura_registro_fecha_coalesce` y luego
  `Index Scan using idx_factura_detalle_registro`.
- Rango de notas de crédito:
  `Bitmap Index Scan on idx_nota_credito_fecha_coalesce`.
- Búsqueda de producto por código normalizado en Kardex:
  `Index Scan using idx_inventario_codigo_normalizado`.
- Listado paginado de auditoría por rango de fechas:
  `Index Only Scan using idx_auditoria_creado_id` (sin lecturas de heap para el
  orden solicitado).

## Reproducción y mantenimiento
- La base temporal `dbTag_perf`, el SQL de siembra y el harness Java se usaron
  fuera del repositorio (`/tmp`) para no contaminar la aplicación; pueden
  recrearse con el clon de `dbTag` y `generate_series`.
- Verificación rápida de la migración y del método de arranque:
  - aplicar `V50__indices_reporteria.sql` sobre una base de prueba y ejecutar
    `DatabaseConnection.ensureIndicesReporteria()` dos veces (idempotencia).
  - `SELECT indexname FROM pg_indexes WHERE indexname LIKE 'idx_%reporteria%'` o
    revisar los nombres de `V50__indices_reporteria.sql`.
- Los índices agregados incrementan levemente el costo de escritura de las
  tablas operativas; se recomienda medir el tiempo de alta de facturas/compras
  en producción y retirar índices no utilizados si el planificador no los usa.
