-- =============================================================
-- V49 — Permisos por categoría de Reportería.
-- Reportería es solo lectura. Estos permisos controlan qué secciones
-- del Centro de reportes ve cada rol y el acceso a cada pantalla.
-- Idempotente: puede reejecutarse sin duplicar filas.
-- =============================================================
BEGIN;

INSERT INTO permiso (codigo, descripcion, categoria) VALUES
  ('REPORTE_VENTAS','Ver reportes e historiales de ventas','REPORTES'),
  ('REPORTE_COMPRAS','Ver reportes e historiales de compras','REPORTES'),
  ('REPORTE_INVENTARIO','Ver reportes e historiales de inventario','REPORTES'),
  ('REPORTE_FINANCIERO','Ver reportes financieros, utilidad y margen','REPORTES'),
  ('REPORTE_TRIBUTARIO','Ver reportes tributarios y del SRI','REPORTES'),
  ('REPORTE_AUDITORIA','Ver la auditoría de acciones del sistema','REPORTES')
ON CONFLICT (codigo) DO NOTHING;

-- ADMINISTRADOR: todas las categorías nuevas.
INSERT INTO rol_permiso (rol_id, permiso_codigo)
SELECT r.id, p.codigo
FROM rol r CROSS JOIN permiso p
WHERE r.nombre = 'ADMINISTRADOR'
  AND p.codigo IN ('REPORTE_VENTAS','REPORTE_COMPRAS','REPORTE_INVENTARIO',
                   'REPORTE_FINANCIERO','REPORTE_TRIBUTARIO','REPORTE_AUDITORIA')
ON CONFLICT DO NOTHING;

-- Matriz inicial por rol (ajustable después desde Gestión de roles).
INSERT INTO rol_permiso (rol_id, permiso_codigo)
SELECT r.id, v.codigo
FROM rol r
JOIN (VALUES
  ('VENDEDOR','REPORTE_VENTAS'),
  ('VENDEDOR','REPORTE_COMPRAS'),
  ('VENDEDOR','REPORTE_INVENTARIO'),
  ('CAJERO','REPORTE_VENTAS'),
  ('CAJERO','REPORTE_FINANCIERO'),
  ('BODEGUERO','REPORTE_INVENTARIO'),
  ('BODEGUERO','REPORTE_COMPRAS')
) AS v(rol_nombre, codigo) ON v.rol_nombre = r.nombre
JOIN permiso p ON p.codigo = v.codigo
ON CONFLICT DO NOTHING;

-- Roles personalizados que ya podían ver reportes (REPORTE_VER) conservan
-- acceso a los reportes generales; no se les concede financiero ni auditoría.
INSERT INTO rol_permiso (rol_id, permiso_codigo)
SELECT r.id, p.codigo
FROM rol r
CROSS JOIN (VALUES ('REPORTE_VENTAS'),('REPORTE_COMPRAS'),('REPORTE_INVENTARIO')) AS p(codigo)
WHERE r.nombre NOT IN ('ADMINISTRADOR','VENDEDOR','CAJERO','BODEGUERO')
  AND EXISTS (SELECT 1 FROM rol_permiso rp
              WHERE rp.rol_id = r.id AND rp.permiso_codigo = 'REPORTE_VER')
ON CONFLICT DO NOTHING;

COMMIT;

-- Verificación:
-- SELECT r.nombre, p.codigo
-- FROM rol r JOIN rol_permiso rp ON rp.rol_id = r.id
-- JOIN permiso p ON p.codigo = rp.permiso_codigo
-- WHERE p.codigo LIKE 'REPORTE_%'
-- ORDER BY r.nombre, p.codigo;
