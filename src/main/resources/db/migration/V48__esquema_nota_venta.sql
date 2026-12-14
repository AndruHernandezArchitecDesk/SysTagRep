-- =============================================================
-- V48 — Esquema de proformas (nota_venta) autocontenido.
-- La V1 original creó nota_venta_detalle.nota_venta_id y no incluía
-- subtotal/iva/descuento/total/fecha_registro. El código actual inserta
-- y relee esas columnas (historial + reimpresión), así que una BD creada
-- solo con migraciones quedaba incompleta. Este script es idempotente y
-- también repara bases existentes con drift.
-- =============================================================

-- 1) Cabecera: fecha de registro (la V1 no la trae).
ALTER TABLE public.nota_venta_registro ADD COLUMN IF NOT EXISTS fecha_registro TIMESTAMP;
UPDATE public.nota_venta_registro SET fecha_registro = fecha WHERE fecha_registro IS NULL;

-- 2) Renombrar la FK antigua si aún existe y falta la nueva.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'public' AND table_name = 'nota_venta_detalle'
                 AND column_name = 'nota_venta_id')
       AND NOT EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'public' AND table_name = 'nota_venta_detalle'
                 AND column_name = 'nota_venta_registro_id') THEN
        ALTER TABLE public.nota_venta_detalle RENAME COLUMN nota_venta_id TO nota_venta_registro_id;
    END IF;
END
$$;

-- 3) Detalle: columnas que usa NotaVentaDetalleDAOPostgres / historial.
ALTER TABLE public.nota_venta_detalle ADD COLUMN IF NOT EXISTS nota_venta_registro_id INTEGER;
ALTER TABLE public.nota_venta_detalle ADD COLUMN IF NOT EXISTS subtotal NUMERIC(12,2);
ALTER TABLE public.nota_venta_detalle ADD COLUMN IF NOT EXISTS iva NUMERIC(12,2) DEFAULT 0;
ALTER TABLE public.nota_venta_detalle ADD COLUMN IF NOT EXISTS descuento NUMERIC(12,2) DEFAULT 0;
ALTER TABLE public.nota_venta_detalle ADD COLUMN IF NOT EXISTS total NUMERIC(12,2);
ALTER TABLE public.nota_venta_detalle ADD COLUMN IF NOT EXISTS forma_pago_id INTEGER;
ALTER TABLE public.nota_venta_detalle ADD COLUMN IF NOT EXISTS fecha_registro TIMESTAMP;

-- 4) Relleno de filas antiguas (no toca las que ya tienen datos).
UPDATE public.nota_venta_detalle
SET subtotal     = COALESCE(subtotal, precio_total),
    iva          = COALESCE(iva, 0),
    descuento    = COALESCE(descuento, 0),
    total        = COALESCE(total, precio_total),
    fecha_registro = COALESCE(fecha_registro, now())
WHERE subtotal IS NULL OR iva IS NULL OR descuento IS NULL
   OR total IS NULL OR fecha_registro IS NULL;

-- 5) Índices del historial (el de fecha ya lo crea V47).
CREATE INDEX IF NOT EXISTS idx_nota_venta_detalle_registro
    ON public.nota_venta_detalle (nota_venta_registro_id);

-- 6) Permisos mínimos para el rol de la aplicación.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'app_vendex') THEN
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.nota_venta_registro TO app_vendex;
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.nota_venta_detalle TO app_vendex;
        GRANT USAGE, SELECT ON SEQUENCE public.nota_venta_registro_id_seq TO app_vendex;
        GRANT USAGE, SELECT ON SEQUENCE public.nota_venta_detalle_id_seq TO app_vendex;
    END IF;
END
$$;
