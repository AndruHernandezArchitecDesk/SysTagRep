-- Acelera el historial de proformas paginado y ordenado por fecha.
CREATE INDEX IF NOT EXISTS idx_nota_venta_registro_fecha
    ON nota_venta_registro (fecha DESC, id DESC);
