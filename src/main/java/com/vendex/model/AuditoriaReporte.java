package com.vendex.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado paginado del reporte de auditoría: página de acciones con sus
 * totales del filtro (permitidas, denegadas, usuarios y acciones distintas) y
 * las opciones disponibles para los selectores de usuario, acción y módulo.
 */
public class AuditoriaReporte {

    private LocalDate desde;
    private LocalDate hasta;

    private int total;
    private int permitidas;
    private int denegadas;
    private int usuariosDistintos;
    private int accionesDistintas;
    private int pagina = 1;
    private int tamano = 25;

    private List<AuditoriaAccionItem> items = new ArrayList<>();
    private List<AuditoriaUsuarioOpcion> usuarios = new ArrayList<>();
    private List<String> acciones = new ArrayList<>();
    private List<String> modulos = new ArrayList<>();

    public LocalDate getDesde() { return desde; }
    public void setDesde(LocalDate desde) { this.desde = desde; }

    public LocalDate getHasta() { return hasta; }
    public void setHasta(LocalDate hasta) { this.hasta = hasta; }

    public int getTotal() { return total; }
    public void setTotal(int total) { this.total = Math.max(0, total); }

    public int getPermitidas() { return permitidas; }
    public void setPermitidas(int permitidas) { this.permitidas = Math.max(0, permitidas); }

    public int getDenegadas() { return denegadas; }
    public void setDenegadas(int denegadas) { this.denegadas = Math.max(0, denegadas); }

    public int getUsuariosDistintos() { return usuariosDistintos; }
    public void setUsuariosDistintos(int usuariosDistintos) {
        this.usuariosDistintos = Math.max(0, usuariosDistintos);
    }

    public int getAccionesDistintas() { return accionesDistintas; }
    public void setAccionesDistintas(int accionesDistintas) {
        this.accionesDistintas = Math.max(0, accionesDistintas);
    }

    public int getPagina() { return pagina; }
    public void setPagina(int pagina) { this.pagina = Math.max(1, pagina); }

    public int getTamano() { return tamano; }
    public void setTamano(int tamano) { this.tamano = Math.max(1, tamano); }

    public List<AuditoriaAccionItem> getItems() { return items; }
    public void setItems(List<AuditoriaAccionItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public List<AuditoriaUsuarioOpcion> getUsuarios() { return usuarios; }
    public void setUsuarios(List<AuditoriaUsuarioOpcion> usuarios) {
        this.usuarios = usuarios != null ? usuarios : new ArrayList<>();
    }

    public List<String> getAcciones() { return acciones; }
    public void setAcciones(List<String> acciones) {
        this.acciones = acciones != null ? acciones : new ArrayList<>();
    }

    public List<String> getModulos() { return modulos; }
    public void setModulos(List<String> modulos) {
        this.modulos = modulos != null ? modulos : new ArrayList<>();
    }
}
