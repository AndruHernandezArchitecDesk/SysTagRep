package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Fila de la hoja Compras del Excel para el contador (agrupada por factura). */
public class CompraAnexoFila {

    private LocalDate fecha;
    private String numeroFactura;
    private String proveedor;
    private String identificacion;
    private BigDecimal baseImponible;
    private BigDecimal iva;
    private BigDecimal total;
    private int lineas;
    private String sucursal;

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public String getNumeroFactura() { return numeroFactura; }
    public void setNumeroFactura(String numeroFactura) { this.numeroFactura = numeroFactura; }

    public String getProveedor() { return proveedor; }
    public void setProveedor(String proveedor) { this.proveedor = proveedor; }

    public String getIdentificacion() { return identificacion; }
    public void setIdentificacion(String identificacion) { this.identificacion = identificacion; }

    public BigDecimal getBaseImponible() { return baseImponible; }
    public void setBaseImponible(BigDecimal baseImponible) { this.baseImponible = baseImponible; }

    public BigDecimal getIva() { return iva; }
    public void setIva(BigDecimal iva) { this.iva = iva; }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }

    public int getLineas() { return lineas; }
    public void setLineas(int lineas) { this.lineas = lineas; }

    public String getSucursal() { return sucursal; }
    public void setSucursal(String sucursal) { this.sucursal = sucursal; }
}
