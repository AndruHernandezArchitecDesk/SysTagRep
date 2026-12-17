package com.vendex.model;

/** Cliente o proveedor con cuenta corriente disponible para el estado de cuenta. */
public class TerceroEstadoCuenta {

    private int id;
    private String nombre = "";
    private String identificacion = "";

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre != null ? nombre : ""; }

    public String getIdentificacion() { return identificacion; }
    public void setIdentificacion(String identificacion) {
        this.identificacion = identificacion != null ? identificacion : "";
    }

    @Override
    public String toString() {
        String ident = identificacion.isBlank() ? "" : " — " + identificacion;
        return nombre + ident;
    }
}
