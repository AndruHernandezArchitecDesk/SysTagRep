package com.vendex.remote;

import com.vendex.dao.AuditoriaReporteDAO;
import com.vendex.model.AuditoriaAccionItem;
import com.vendex.model.AuditoriaReporte;
import com.vendex.model.AuditoriaUsuarioOpcion;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cliente REST del reporte de auditoría de acciones. */
public class AuditoriaReporteDAORest implements AuditoriaReporteDAO {

    private final RestClient rest;

    public AuditoriaReporteDAORest(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public AuditoriaReporte cargar(LocalDate desde, LocalDate hasta, Integer usuarioId,
                                   String accion, String modulo, boolean incluirDenegados,
                                   String texto, int pagina, int tamano) {
        AuditoriaReporte reporte = new AuditoriaReporte();
        reporte.setDesde(desde);
        reporte.setHasta(hasta);
        reporte.setPagina(Math.max(1, pagina));
        reporte.setTamano(Math.max(1, tamano));
        try {
            StringBuilder qs = new StringBuilder();
            agregar(qs, "desde", desde != null ? desde.toString() : null);
            agregar(qs, "hasta", hasta != null ? hasta.toString() : null);
            if (usuarioId != null && usuarioId > 0) {
                agregar(qs, "usuarioId", String.valueOf(usuarioId));
            }
            if (accion != null && !accion.isBlank()) agregar(qs, "accion", accion.trim());
            if (modulo != null && !modulo.isBlank()) agregar(qs, "modulo", modulo.trim());
            agregar(qs, "incluirDenegados", String.valueOf(incluirDenegados));
            if (texto != null && !texto.isBlank()) agregar(qs, "q", texto.trim());
            agregar(qs, "page", String.valueOf(Math.max(1, pagina)));
            agregar(qs, "size", String.valueOf(Math.max(1, tamano)));

            var resp = rest.get("/api/reportes/auditoria?" + qs, Map.class);
            if (!(resp instanceof Map<?, ?> mapa)) return reporte;

            reporte.setDesde(fecha(mapa.get("desde"), desde));
            reporte.setHasta(fecha(mapa.get("hasta"), hasta));
            reporte.setTotal(entero(mapa.get("total"), 0));
            reporte.setPermitidas(entero(mapa.get("permitidas"), 0));
            reporte.setDenegadas(entero(mapa.get("denegadas"), 0));
            reporte.setUsuariosDistintos(entero(mapa.get("usuariosDistintos"), 0));
            reporte.setAccionesDistintas(entero(mapa.get("accionesDistintas"), 0));
            reporte.setPagina(entero(mapa.get("pagina"), pagina));
            reporte.setTamano(entero(mapa.get("tamano"), tamano));

            List<AuditoriaAccionItem> items = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("items"))) {
                AuditoriaAccionItem item = new AuditoriaAccionItem();
                item.setId(entero(m.get("id"), 0));
                item.setFecha(fechaHora(m.get("fecha")));
                item.setUsuarioId(entero(m.get("usuarioId"), 0));
                item.setUsuario(texto(m.get("usuario")));
                item.setAccion(texto(m.get("accion")));
                item.setDescripcionAccion(texto(m.get("descripcionAccion")));
                item.setModulo(texto(m.get("modulo")));
                item.setResultado(texto(m.get("resultado")));
                item.setDetalle(texto(m.get("detalle")));
                item.setSucursalId(enteroOpcional(m.get("sucursalId")));
                item.setSucursal(texto(m.get("sucursal")));
                items.add(item);
            }
            reporte.setItems(items);

            List<AuditoriaUsuarioOpcion> usuarios = new ArrayList<>();
            for (Map<?, ?> m : mapas(mapa.get("usuarios"))) {
                usuarios.add(new AuditoriaUsuarioOpcion(
                        entero(m.get("id"), 0), texto(m.get("nombre"))));
            }
            reporte.setUsuarios(usuarios);
            reporte.setAcciones(listaTextos(mapa.get("acciones")));
            reporte.setModulos(listaTextos(mapa.get("modulos")));
        } catch (Exception e) {
            return reporte;
        }
        return reporte;
    }

    private static void agregar(StringBuilder qs, String clave, String valor) {
        if (valor == null) return;
        if (qs.length() > 0) qs.append('&');
        qs.append(clave).append('=').append(
                URLEncoder.encode(valor, StandardCharsets.UTF_8));
    }

    private static List<Map<?, ?>> mapas(Object valor) {
        List<Map<?, ?>> lista = new ArrayList<>();
        if (valor instanceof List<?> items) {
            for (Object o : items) {
                if (o instanceof Map<?, ?> m) lista.add(m);
            }
        }
        return lista;
    }

    private static List<String> listaTextos(Object valor) {
        List<String> lista = new ArrayList<>();
        if (valor instanceof List<?> items) {
            for (Object o : items) {
                if (o != null) {
                    String t = String.valueOf(o);
                    if (!t.isBlank()) lista.add(t);
                }
            }
        }
        return lista;
    }

    private static String texto(Object o) {
        return o != null ? String.valueOf(o) : "";
    }

    private static int entero(Object o, int defecto) {
        if (o instanceof Number n) return n.intValue();
        try {
            return o != null ? Integer.parseInt(String.valueOf(o)) : defecto;
        } catch (NumberFormatException e) {
            return defecto;
        }
    }

    private static Integer enteroOpcional(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.valueOf(String.valueOf(o));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate fecha(Object o, LocalDate defecto) {
        if (o == null) return defecto;
        try {
            String valor = String.valueOf(o);
            return valor.isBlank() ? defecto : LocalDate.parse(valor);
        } catch (Exception e) {
            return defecto;
        }
    }

    private static LocalDateTime fechaHora(Object o) {
        if (o == null) return null;
        try {
            String valor = String.valueOf(o);
            if (valor.isBlank()) return null;
            try {
                return LocalDateTime.parse(valor);
            } catch (Exception e) {
                return LocalDate.parse(valor).atStartOfDay();
            }
        } catch (Exception e) {
            return null;
        }
    }
}
