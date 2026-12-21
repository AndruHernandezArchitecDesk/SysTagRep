package com.vendex.util;

import com.vendex.model.Usuario;

import java.util.Locale;

/**
 * Reglas de acceso específicas de Reportería. Utilidad y margen queda
 * restringido al dueño/administrador y requiere el permiso
 * {@code REPORTE_FINANCIERO} del paso 2.
 */
public final class PermisosReporte {

    public static final String PERMISO_UTILIDAD = "REPORTE_FINANCIERO";

    private PermisosReporte() {}

    public static boolean esDuenoOAdministrador() {
        Usuario u = SesionActual.getUsuario();
        if (u == null || u.getRol() == null) return false;
        String rol = u.getRol().trim().toUpperCase(Locale.ROOT);
        return "ADMINISTRADOR".equals(rol) || "DUENO".equals(rol) || "DUEÑO".equals(rol);
    }

    public static boolean puedeVerUtilidadYMargen() {
        return esDuenoOAdministrador() && SesionActual.tienePermiso(PERMISO_UTILIDAD);
    }
}
