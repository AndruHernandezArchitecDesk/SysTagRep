package com.vendex.model;

import java.time.LocalDateTime;

/**
 * Fila de la auditoría de acciones ({@code auditoria_accion}) con el usuario,
 * el módulo derivado de la categoría del permiso y la sucursal resueltos.
 */
public class AuditoriaAccionItem {

    private int id;
    private LocalDateTime fecha;
    private int usuarioId;
    private String usuario = "";
    private String accion = "";
    private String descripcionAccion = "";
    private String modulo = "";
    private String resultado = "";
    private String detalle = "";
    private Integer sucursalId;
    private String sucursal = "";

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }

    public int getUsuarioId() { return usuarioId; }
    public void setUsuarioId(int usuarioId) { this.usuarioId = usuarioId; }

    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) {
        this.usuario = usuario != null ? usuario : "";
    }

    /** Código del permiso o acción auditada (por ejemplo {@code USUARIO_GESTIONAR}). */
    public String getAccion() { return accion; }
    public void setAccion(String accion) {
        this.accion = accion != null ? accion : "";
    }

    /** Descripción del permiso asociado, si existe en el catálogo. */
    public String getDescripcionAccion() { return descripcionAccion; }
    public void setDescripcionAccion(String descripcionAccion) {
        this.descripcionAccion = descripcionAccion != null ? descripcionAccion : "";
    }

    /** Módulo/categoría del permiso (por ejemplo {@code USUARIOS} o {@code PRESTAMOS}). */
    public String getModulo() { return modulo; }
    public void setModulo(String modulo) {
        this.modulo = modulo != null ? modulo : "";
    }

    public String getResultado() { return resultado; }
    public void setResultado(String resultado) {
        this.resultado = resultado != null ? resultado : "";
    }

    public String getDetalle() { return detalle; }
    public void setDetalle(String detalle) {
        this.detalle = detalle != null ? detalle : "";
    }

    public Integer getSucursalId() { return sucursalId; }
    public void setSucursalId(Integer sucursalId) { this.sucursalId = sucursalId; }

    public String getSucursal() { return sucursal; }
    public void setSucursal(String sucursal) {
        this.sucursal = sucursal != null ? sucursal : "";
    }
}
