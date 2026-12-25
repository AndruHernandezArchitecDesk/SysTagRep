# Reportería — Pruebas de cuadre (Paso 30)

## Objetivo
Comprobar, con un mismo período de prueba, que los totales de reportes que
describen la misma realidad coinciden entre sí y con las tablas de origen:

| Cruce | Reportes / fuentes |
|---|---|
| Ventas = facturas netas − notas de crédito | `VentasProducto`, `VentasCliente`, `VentasVendedor`, `ClasificacionAbc`, `UtilidadMargen`, `AnexoContador` |
| Antigüedad de saldos = cartera | `AntiguedadSaldoReporte` (COBRAR/PAGAR) contra `cuentas_por_cobrar` / `cuentas_por_pagar` y `EstadoCuentaReporte` |
| Kardex = stock actual | `KardexReporte` contra la suma de lotes activos de `inventario` |
| Resumen de IVA = ventas y compras del período | `ResumenIvaReporte` contra reportes de ventas, anexo de compras y cabeceras de facturas/NC |

La reportería sigue siendo **solo lectura**.

## Prueba automatizada
`src/test/java/com/vendex/dao/CuadreReportesPostgresTest.java`

La prueba requiere PostgreSQL real (los DAOs usan SQL específico de PostgreSQL:
`::date`, `ILIKE`, `make_interval`). Se puede configurar con:

```
mvn -q -Dtest=CuadreReportesPostgresTest test \
  -Dvendex.test.pg.host=localhost -Dvendex.test.pg.port=5432 \
  -Dvendex.test.pg.user=postgres -Dvendex.test.pg.password=admin
```

Si PostgreSQL no está disponible, la clase se omite con `Assumptions`
(`assumeTrue`), no falla por falta de infraestructura.

Por cada ejecución se crea una base temporal única
`testdb_cuadre_<uuid>` a partir de un esquema vacío, se aplican las migraciones
Flyway **hasta V49** y se completa con el DDL suplementario equivalente a los
`ensure*` de producción (`cuentas_por_cobrar`, `cuentas_por_pagar` y columnas
de detalle/inventario/comprobantes), porque las migraciones V1–V49 no crean
esas tablas y V50 no aplica sobre una base vacía (ver Hallazgos). Al terminar
se cierra el pool, se restaura `DatabaseConnection` y se elimina la base con
`DROP DATABASE ... WITH (FORCE)`.

El fixture es controlado: dos sucursales, clientes/proveedores/productos,
facturas de venta con detalle y cabecera consistentes, factura anulada,
servicio `000`/`SERVICIO LOGISTICO`, notas de crédito con y sin reingreso de
stock (una anulada y una de una factura de febrero anterior), compras, cartera
pendiente/pagada con adelantos y fechas de corte en marzo/abril, stock
negativo, lote inactivo y transferencia completada.

Cada cruce se contrasta también contra SQL directo sobre las tablas de origen,
porque los DAOs capturan `SQLException` y devuelven páginas/listas vacías: una
prueba que solo comparara DAOs entre sí podría pasar en verde si todos fallan
silenciosamente.

## Resultados del período de prueba (marzo 2025 y comparativos)

### 1) Ventas = facturas netas − notas de crédito
Fixture de marzo (detalle sin IVA):

- Facturas no anuladas (sin servicio): `80.00`
- Notas de crédito autorizadas: `-24.00` (dos de `12.00` sobre la factura 1)
- **Venta neta = `56.00`**

Todos los reportes de ventas coinciden en `56.00` global y reparten:

| Reporte | Global | Sucursal 1 | Sucursal 2 |
|---|---:|---:|---:|
| `VentasProducto` (PRODUCTO/MARCA/GRUPO) | 56.00 | 32.00 | 24.00 |
| `VentasCliente` | 56.00 | 32.00 | 24.00 |
| `VentasVendedor` | 56.00 | 32.00 | 24.00 |
| `ClasificacionAbc` | 56.00 | 32.00 | 24.00 |
| `UtilidadMargen` (PRODUCTO/FACTURA) | 56.00 | 32.00 | 24.00 |

- `VentasProducto` excluye la factura de servicio `000`/`SERVICIO LOGISTICO`,
  la factura `ANULADA` y la NC `ANULADA`; la NC de febrero sobre una factura de
  enero se imputa a febrero (`-8.00`), lo que confirma que el corte es por fecha
  del comprobante y no por la factura original.
- `AnexoContador` usa cabeceras: hoja Ventas base `95.00` / IVA `12.00` /
  total `107.00` (incluye la factura de servicio `15.00` al 0% y excluye
  anulados). El cruce con ventas netas es:
  `95.00 − 15.00 servicio − 24.00 NC = 56.00`.
- `AnexoContador` hoja Compras: base `70.00`, IVA `10.50`, total `80.50`;
  hoja Anulados: 2 documentos (factura anulada y NC anulada), total `82.80`.

### 2) Antigüedad de saldos = cuentas por cobrar / pagar
Corte al 31/03/2025:

- Cartera pendiente por cobrar = `134.00`
  (Juan Pérez `106.40` + María López `27.60`).
  - `AntiguedadSaldoReporte` COBRAR = `134.00`; sucursal 1 `106.40`,
    sucursal 2 `27.60`.
  - Al 30/04/2025 suma `144.00` (incluye el crédito de abril de `10.00`).
- Cartera pendiente por pagar = `85.00`
  (Distribuidora Andina `55.00` + Repuestos Norte `30.00`).
  - `AntiguedadSaldoReporte` PAGAR = `85.00`; sucursal 1 `55.00`,
    sucursal 2 `30.00`.
  - Al 30/04/2025 suma `115.00` (incluye `30.00` de abril).
- `detalle()` por tercero suma el saldo de los documentos y coinciden los
  adelantos (`PROF-001`: total `100.00`, adelanto `30.00`, saldo `70.00`).
- `EstadoCuentaReporte`:
  - María López marzo: cargos `67.60` (incluye la cuenta pagada que se cancela
    con abono de `40.00`), abonos `40.00`, saldo final `27.60`, igual a la
    antigüedad. Abril: saldo inicial `27.60` + cargo `10.00` = `37.60`.
  - Andina marzo: saldo inicial `15.00` + cargos `57.50` − abonos `17.50` =
    saldo final `55.00`, igual a la antigüedad.
  - Juan Pérez marzo: saldo final `78.80` = cartera pendiente `106.40` − NC
    autorizadas `27.60` (el estado de cuenta sí descuenta las notas de crédito
    asociadas a facturas con cuenta por cobrar; la antigüedad muestra el saldo
    de la cuenta).
- `CuentaPorCobrarDAO.listarCreditosActivos()` devuelve 4 pendientes (excluye
  la cuenta `Pagado`) y `CuentaPorPagarDAO` devuelve 4 pendientes.

### 3) Kardex = stock actual
La suma de lotes activos de `inventario` coincide con el saldo final del
Kardex, con `diferenciaStock = 0`, en todas las consultas:

| Producto / sucursal | Stock actual | Saldo inicial | Entradas | Salidas | Saldo final | Diferencia |
|---|---:|---:|---:|---:|---:|---:|
| P001 / sucursal 1 | 8 | 7 | 6 | 5 | 8 | 0 |
| P001 / sucursal 2 | 2 | 2 | 2 | 2 | 2 | 0 |
| P001 / global | 10 | 9 | 8 | 7 | 10 | 0 |
| P002 / sucursal 1 | 3 | 0 | 5 | 2 | 3 | 0 |
| P003 / sucursal 1 (stock negativo) | -1 | 0 | 0 | 1 | -1 | 0 |

- P001 sucursal 1: compra `+5`, venta `-3`, NC con reingreso `+1`,
  transferencia `-2`; la factura `ANULADA` y la NC sin reingreso no mueven el
  Kardex. El residual `+7` se presenta como `Ajuste` antes del rango.
- P001 sucursal 2: venta `-2` y transferencia recibida `+2`; stock inicial `2`.
- P001 global incluye origen y destino de la transferencia (efecto neto 0) y
  cuadra con la suma de sucursales.
- Se excluyen el servicio `000`/`SERVICIO LOGISTICO` y los lotes/inventarios
  inactivos; `productos()` lista solo P001, P002 y P003.
- Al consultar desde 1900 hasta hoy, P001 sucursal 1 incluye el movimiento
  `Ajuste` y también cuadra (`saldoFinal = stockActual = 8`).

**Corrección aplicada:** al construir la prueba se detectó que
`KardexReporteDAOPostgres` cargaba detalles de facturas de venta y notas de
crédito en estado `ANULADO`/`ANULADA`. Se agregó el filtro de estado SRI a
`cargarVentas` y `cargarNotasCredito` para que un comprobante anulado no mueva
el Kardex. Con la corrección, las entradas/salidas y el `Ajuste` residual
reflejan solo documentos vigentes.

### 4) Resumen de IVA = ventas y compras del período
Marzo 2025, global:

- Ventas base gravada `80.00`, base 0% `15.00`, IVA `12.00`.
- NC base gravada `24.00`, IVA `3.60`.
- Compras base `70.00`, IVA `10.50`.
- Base neta gravada `56.00`, igual a la venta neta de `VentasProducto`.
- IVA a pagar `-2.10` (`12.00 − 3.60 − 10.50`).

Por sucursal:

| Sucursal | Ventas gravadas | Ventas 0% | IVA ventas | NC gravada | IVA NC | Compras base | IVA compras | Base neta | IVA a pagar |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 56.00 | 15.00 | 8.40 | 24.00 | 3.60 | 70.00 | 10.50 | 32.00 | -5.70 |
| 2 | 24.00 | 0.00 | 3.60 | 0.00 | 0.00 | 0.00 | 0.00 | 24.00 | 3.60 |

- La base neta gravada de cada sucursal coincide con el total de
  `VentasProducto` de esa sucursal (`32.00` y `24.00`).
- Las compras base del IVA (`70.00`) coinciden con la base imponible de la
  hoja Compras de `AnexoContador`.
- Por mes: febrero tiene solo la NC de `8.00` (IVA `1.20`) y neto `-8.00`;
  enero tiene la venta de `8.00` (IVA `1.20`) y neto `8.00`. El resumen agrupa
  las NC por su fecha de emisión (febrero), por lo que el neto de febrero
  coincide con los reportes de ventas aunque la factura original sea de enero.

## Hallazgos / notas
1. **Kardex y comprobantes anulados:** corregido en
   `KardexReporteDAOPostgres` (se excluyen ventas y NC con estado SRI
   `ANULADO`/`ANULADA`).
2. **Cabeceras vs. detalle en ventas:** los reportes de ventas y el Kardex usan
   el detalle neto (`factura_detalle`/`nota_credito_detalle` sin IVA y sin
   servicios), mientras `AnexoContador` y `ResumenIvaReporte` agregan
   cabeceras (`factura_registro`/`nota_credito_registro`). En el fixture
   controlado se dejaron cabeceras consistentes con el detalle; en una base con
   cabeceras históricamente inconsistentes el cruce debe hacerse con las
   definiciones anteriores.
3. **Flyway en base vacía (pendiente de decisión):** `V50__indices_reporteria.sql`
   falla al aplicarse sobre una base vacía porque crea un índice sobre
   `comprobantes_electronicos.fecha_emision`, columna que no crean V1–V49. Las
   migraciones tampoco crean `cuentas_por_cobrar`/`cuentas_por_pagar` ni varias
   columnas suplementarias que sí aplican los `ensure*` de `DatabaseConnection`
   en producción. Por eso la prueba usa `Flyway.target("49")` + DDL
   suplementario y no modifica V50; queda pendiente decidir si se corrige V50 o
   se formaliza una línea base de esquema completa.

## Ejecución
```
mvn -q -Dtest=CuadreReportesPostgresTest test
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
```
