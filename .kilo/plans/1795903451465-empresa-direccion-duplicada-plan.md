# Corregir duplicación de dirección en pantalla "Mi Empresa"

## Problema
En `EmpresaView`, el campo "Dirección" muestra la dirección con partes repetidas. Causa raíz identificada en los datos reales de la BD (`dbVendex.empresa`, id=1):

- `direccion_calle_principal` = `Av. De los Pinos y Av. 6 de Diciembre y Av. 6 de Diciembre`
- `direccion_calle_secundaria` = `Av. 6 de Diciembre`

La principal ya contiene a la secundaria (dos veces). `juntarDireccion()` (src/main/java/com/vendex/controller/EmpresaController.java:225-230) vuelve a concatenar la secundaria con `" y "`, produciendo:

> `Av. De los Pinos y Av. 6 de Diciembre y Av. 6 de Diciembre y Av. 6 de Diciembre`

## Cambio requerido (código)

**Archivo:** `src/main/java/com/vendex/controller/EmpresaController.java`, método `juntarDireccion` (líneas 225-230).

**Regla nueva:** si la secundaria NO es vacía y YA está contenida dentro de la principal (`p.contains(s)`), devolver solo `p` sin volver a concatenarla. El resto de casos se mantienen igual:

```java
private static String juntarDireccion(Empresa e) {
    String p = nulo(e.getDireccionCallePrincipal());
    String s = nulo(e.getDireccionCalleSecundaria());
    if (!p.isEmpty() && !s.isEmpty() && !s.equals(p) && !p.contains(s)) return p + " y " + s;
    return p.isEmpty() ? s : p;
}
```

Con los datos actuales devolverá: `Av. De los Pinos y Av. 6 de Diciembre y Av. 6 de Diciembre` (sin la tercera repetición).

## Cambio opcional (limpieza de datos, solo con confirmación)

UPDATE para normalizar la fila afectada:

```sql
UPDATE empresa
SET direccion_calle_principal = 'Av. De los Pinos y Av. 6 de Diciembre'
WHERE id = 1;
```

Dejaría la BD consistente para otras vistas que lean los campos por separado (guías de remisión, PDFs, SRI). **Preguntar al usuario antes de ejecutar.**

## Consideraciones / riesgos

- La corrección de código protege el `TextField` de la UI, pero el dato "sucio" sigue en la BD; cualquier otro lugar que componga dirección (PDFs, guías, otros controllers) seguiría viendo la duplicación interna de la principal. Buscar otros usos de `getDireccionCallePrincipal/Secundaria` antes de dar por cerrado el fix completo (fuera del alcance de este plan si el usuario solo pidió la pantalla Mi Empresa).
- `guardar()` (línea 173) guarda todo el contenido de `txtDireccion` en `direccionCallePrincipal`; el campo secundaria se conserva como estaba. Con la corrección de `juntarDireccion`, guardar ya no arrastra duplicación nueva.
- Case-insensitive: si se desea tolerancia a mayúsculas/minúsculas usar `p.toLowerCase().contains(s.toLowerCase())`. Recomendado incluirlo.

## Validación

1. `mvn compile` exitoso.
2. Abrir "Mi Empresa" y verificar que el campo Dirección muestra la dirección sin la secundaria repetida al final.
3. Probar escenarios en la lógica (unit-test rápido o verificación manual):
   - p vacío, s con valor → muestra s.
   - s vacío → muestra p.
   - p y s distintos sin contención → `p y s`.
   - s contenido en p → solo p.
4. Guardar cambios y recargar la pantalla; la dirección no debe crecer al reabrir.
