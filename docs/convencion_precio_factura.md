# Factura de Venta — precio unitario sin IVA (convención vigente)

**Fecha:** 22/10/2026

## Qué cambió

En **Factura de Venta** el precio unitario que se captura y se muestra es el
**precio sin IVA**. El IVA del 15 % se calcula automáticamente sobre la base menos el
descuento y se suma al total:

| Campo | Antes (precio con IVA incluido) | Ahora (precio sin IVA) |
| --- | --- | --- |
| 3 × 11.50 — precio unitario | 11.50 (ya traía IVA) | 11.50 (base) |
| Subtotal | 30.00 (11.50 ÷ 1.15 × 3) | **34.50** (3 × 11.50) |
| IVA 15 % | 4.50 (incluido en el precio) | **5.18** |
| Total | 34.50 | **39.68** |

Ejemplo de edición con doble clic: 11.50 → 12.00 ⇒ subtotal 36.00, IVA 5.40, total **41.40**.

Las fórmulas SRI **no cambian**: `Subtotal = Σ netos`, `IVA = 15 % × (base − adicional)`,
`Total = Subtotal − adicional + IVA`. Solo deja de dividirse el precio entre 1.15.

## Alcance

- **Sí cambia** (Factura de Venta):
  - UI: `FacturaController.sumaBasesSinIva`/`calcularTotales`, diálogo de producto
    temporal («P. unitario (sin IVA)») y columna `colInvPrecio` «Precio Unit. (sin IVA)».
  - Servicio/XML: `FacturaService.sumarBasesSinIva`, `armarDetalles`,
    `regenerarRide` y `ElectronicoUtil.precioNeto2`.
  - Base de datos ya estaba alineada: `FacturaDetalleDAOPostgres.insertarDetalle` siempre
    guardó `subtotal = precio × cantidad`, `iva = 15 %`, `total = subtotal + iva`; el
    cambio **alinea** cabecera y XML con la BD.
- **No cambia:**
  - **Proforma (Nota de Venta)**: sigue con su checkbox/manual de IVA y sus totales.
  - Nota de Débito, retenciones, guías, ingresos de proveedor.
- **Nota de Crédito**: se alinea con la convención de la factura de origen. Detecta si
  la factura es antigua (precio con IVA incluido) o vigente (precio base) con
  `FacturaService.usaConvencionAntigua` y aplica `precioSinIva2` o `precioNeto2` en
  consecuencia, tanto en la vista previa (`NotaCreditoController.calcularTotales`) como
  en el XML/BD (`NotaCreditoService.emitirNotaCredito`). Así la NC acredita exactamente
  lo que cobró la factura.
- **Ingreso de mercadería**: `IngresoMercaderiaController.calcularPrecioVentaBase` genera
  el precio de venta como **base sin IVA** (`costo × (1 + margen/100)`); antes le incluía
  el 15 % dentro de la base. Los productos ya registrados **no se migran**.
- `ElectronicoUtil.precioSinIva2` queda para facturas antiguas; `precioNeto2` normaliza a
  2 decimales **sin dividir** (null ⇒ 0.00).

## Compatibilidad con facturas antiguas

- **RIDE regenerado** (`FacturaService.regenerarRide`): si el subtotal guardado en BD no
  coincide con la derivación vigente (tolerancia 0.05) —facturas antiguas emitidas con
  precio con IVA incluido—, las líneas se rederivan con la convención vieja vía
  `armarDetallesConIva` para no desalinear resumen y líneas. Detección: método
  `FacturaService.usaConvencionAntigua(subtotalGuardado, detalles)`.
- **Nota de Crédito sobre factura antigua**: detecta la convención con
  `FacturaService.usaConvencionAntigua` y divide entre 1.15 (`precioSinIva2`), por lo que
  acredita el mismo total que se emitió. Sobre facturas nuevas usa el precio tal cual
  (`precioNeto2`) y suma el IVA, igual que la factura.
- **Tope de Consumidor Final ($50)**: ahora evalúa totales 15 % mayores que antes.

## Despliegue conjunto

`FacturaApiController.emitir` (ApiServer, `/api/facturas`) y `SyncService` offline usan
el mismo `FacturaService.guardarFactura`: **cliente y servidor deben correr el mismo
build**; si no, un cliente nuevo y un servidor viejo emitirían totales distintos.

## Verificación

```bash
./mvnw -Dtest=FxmlSmokeTest,FacturaServiceTest,FacturaServiceRideTest,FacturaDescuentoSriTest,FacturaTemporalTransaccionTest,FacturaTemporalApiTest,FacturaCalculatorTest,ElectronicoUtilTest,XmlSriBuilderTest,PdfElectronicoTest,NotaCreditoServiceTest,IngresoMercaderiaPrecioTest test
```

Cobertura clave:

- Coherencia UI↔XML: `FacturaDescuentoSriTest.coherenciaUiXml_precioSinIva_3x1150_sub3450_iva518_tot3968`
  (mismos números en `sumarBasesSinIva`, `armarDetalles`, prevalidación SRI y `XmlSriBuilder`).
- Shim de facturas antiguas: `FacturaServiceTest.usaConvencionAntigua_*` y
  `FacturaServiceTest.armarDetallesConIva_facturaAntigua_divideEntre115`.
- Nota de Crédito: `NotaCreditoServiceTest.precioBaseParaNotaCredito_facturaNueva_noDivideYSumaIva`
  (37.03 → 42.58) y `..._facturaAntigua_divideEntreIva` (37.03 → 37.03).
- Generador de precio: `IngresoMercaderiaPrecioTest` (costo 23 + 40 % ⇒ base 32.20).
- `ElectronicoUtilTest.precioNeto2_precioYaSinIva_soloNormalizaASinDividir`.
- Totales de UI actualizados en `FxmlSmokeTest` (factura 39.68 / 41.40; proforma sin cambios).

Portable regenerado en `dist/Vendex-portable-win.zip` (JAR + `.bat` + SQL + LEEME). Sin commits.
