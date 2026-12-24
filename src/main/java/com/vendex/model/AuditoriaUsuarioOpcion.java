package com.vendex.model;

/** Opción de usuario para los filtros del reporte de auditoría. */
public class AuditoriaUsuarioOpcion {

    private int id;
    private String nombre = "";

    public AuditoriaUsuarioOpcion() {
    }

    public AuditoriaUsuarioOpcion(int id, String nombre) {
        this.id = id;
        this.nombre = nombre != null ? nombre : "";
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) {
        this.nombre = nombre != null ? nombre : "";
    }

    @Override
    public String toString() {
        return nombre;
    }
}
