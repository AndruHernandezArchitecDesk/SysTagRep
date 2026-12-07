-- La app usa ubicacion.cantidad como stock asignado a cada lugar (ver UbicacionDetalleDAOPostgres).
-- Producción ya contaba con la columna aplicada manualmente; se formaliza para instalaciones nuevas.
ALTER TABLE ubicacion ADD COLUMN IF NOT EXISTS cantidad INTEGER;
