package com.vendex.model;

/**
 * Producto seleccionable en el Kardex: código normalizado del inventario y su
 * descripción más reciente. El código es la clave del historial de movimientos.
 */
public class KardexProducto {

    private String codigo = "";
    private String descripcion = "";

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo != null ? codigo : ""; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion != null ? descripcion : "";
    }

    @Override
    public String toString() {
        String visible = codigo.isBlank() ? "(Sin código)" : codigo;
        if (descripcion.isBlank()) return visible;
        return visible + " · " + descripcion;
    }
}
