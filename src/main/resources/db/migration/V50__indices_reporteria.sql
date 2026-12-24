-- =============================================================
-- V50 — Índices de Reportería (solo lectura, rendimiento).
-- Cubren fechas (incluidas las expresiones COALESCE usadas por los reportes),
-- sucursal, cliente, producto, estado SRI y uniones detalle-cabecera.
-- Idempotente: puede reejecutarse sin duplicar índices.
-- =============================================================

-- Ventas / facturación ------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_factura_registro_fecha
    ON factura_registro (fecha);
CREATE INDEX IF NOT EXISTS idx_factura_registro_fecha_coalesce
    ON factura_registro ((COALESCE(fecha, fecha_registro)::date));
CREATE INDEX IF NOT EXISTS idx_factura_registro_sucursal_fecha
    ON factura_registro (sucursal_id, fecha);
CREATE INDEX IF NOT EXISTS idx_factura_registro_cliente
    ON factura_registro (cliente_id);
CREATE INDEX IF NOT EXISTS idx_factura_registro_estado_sri
    ON factura_registro (estado_sri);

CREATE INDEX IF NOT EXISTS idx_factura_detalle_registro
    ON factura_detalle (factura_registro_id);
CREATE INDEX IF NOT EXISTS idx_factura_detalle_inventario
    ON factura_detalle (inventario_id);

-- Notas de crédito / débito ------------------------------------------
CREATE INDEX IF NOT EXISTS idx_nota_credito_fecha_emision
    ON nota_credito_registro (fecha_emision);
CREATE INDEX IF NOT EXISTS idx_nota_credito_fecha_coalesce
    ON nota_credito_registro ((COALESCE(fecha_emision, creado_en)::date));
CREATE INDEX IF NOT EXISTS idx_nota_credito_sucursal_fecha
    ON nota_credito_registro (sucursal_id, fecha_emision);
CREATE INDEX IF NOT EXISTS idx_nota_credito_cliente
    ON nota_credito_registro (cliente_id);
CREATE INDEX IF NOT EXISTS idx_nota_credito_detalle_nc
    ON nota_credito_detalle (nota_credito_id);
CREATE INDEX IF NOT EXISTS idx_nota_credito_detalle_factura
    ON nota_credito_detalle (factura_detalle_id);
CREATE INDEX IF NOT EXISTS idx_nota_credito_detalle_inventario
    ON nota_credito_detalle (inventario_id);

CREATE INDEX IF NOT EXISTS idx_nota_debito_fecha_emision
    ON nota_debito_registro (fecha_emision);
CREATE INDEX IF NOT EXISTS idx_nota_debito_sucursal_fecha
    ON nota_debito_registro (sucursal_id, fecha_emision);
CREATE INDEX IF NOT EXISTS idx_nota_debito_cliente
    ON nota_debito_registro (cliente_id);

-- Guías de remisión y retenciones ------------------------------------
CREATE INDEX IF NOT EXISTS idx_guia_remision_fecha_emision
    ON guia_remision_registro (fecha_emision);
CREATE INDEX IF NOT EXISTS idx_guia_remision_sucursal_fecha
    ON guia_remision_registro (sucursal_id, fecha_emision);

CREATE INDEX IF NOT EXISTS idx_retencion_fecha_id
    ON retencion_registro (fecha_emision DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_retencion_sucursal_fecha
    ON retencion_registro ((COALESCE(sucursal_id, 1)), fecha_emision DESC, id DESC);

-- Comprobantes electrónicos / estado SRI -----------------------------
CREATE INDEX IF NOT EXISTS idx_comprobantes_estado_fecha
    ON comprobantes_electronicos (estado_sri, fecha_emision);

-- Inventario / productos ---------------------------------------------
CREATE INDEX IF NOT EXISTS idx_inventario_codigo_normalizado
    ON inventario ((UPPER(TRIM(COALESCE(codigo, '')))))
    WHERE estado = true;

-- Compras ------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_factura_proveedor_fecha
    ON factura_proveedor (fecha);
CREATE INDEX IF NOT EXISTS idx_factura_proveedor_prov_fecha
    ON factura_proveedor (proveedor_id, fecha);
CREATE INDEX IF NOT EXISTS idx_factura_proveedor_codigo_normalizado
    ON factura_proveedor ((UPPER(TRIM(COALESCE(codigo_manual, codigo, '')))));

-- Cartera ------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_cpc_cliente
    ON cuentas_por_cobrar (cliente_id);
CREATE INDEX IF NOT EXISTS idx_cpc_estado_fecha
    ON cuentas_por_cobrar (estado, fecha_registro);

CREATE INDEX IF NOT EXISTS idx_cpp_proveedor
    ON cuentas_por_pagar (proveedor_id);
CREATE INDEX IF NOT EXISTS idx_cpp_estado_fecha
    ON cuentas_por_pagar (estado, fecha_registro);
CREATE INDEX IF NOT EXISTS idx_cpp_inventario
    ON cuentas_por_pagar (inventario_id);

-- Caja ---------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_caja_sesion_fecha
    ON caja_sesion (fecha_apertura DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_caja_sesion_usuario
    ON caja_sesion (usuario_id);
CREATE INDEX IF NOT EXISTS idx_caja_sesion_sucursal
    ON caja_sesion (sucursal_id);

-- Auditoría ----------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_auditoria_creado_id
    ON auditoria_accion (creado_en DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_auditoria_usuario_fecha
    ON auditoria_accion (usuario_id, creado_en DESC);
CREATE INDEX IF NOT EXISTS idx_auditoria_permiso_fecha
    ON auditoria_accion (permiso_codigo, creado_en DESC);
