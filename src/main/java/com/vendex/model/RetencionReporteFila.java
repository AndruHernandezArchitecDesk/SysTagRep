package com.vendex.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Línea del reporte de retenciones emitidas (una por impuesto retenido). */
public class RetencionReporteFila {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private LocalDateTime fechaEmision;
    private String comprobante;
    private String sujeto;
    private String identificacion;
    private String numDocSustento;
    private LocalDate fechaDocSustento;
    private String tipo; // 1 = Renta, 2 = IVA
    private String codigoRetencion;
    private String descripcion;
    private BigDecimal baseImponible;
    private BigDecimal porcentaje;
    private BigDecimal valorRetenido;
    private String estadoSri;
    private String sucursal;

    public LocalDateTime getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(LocalDateTime fechaEmision) { this.fechaEmision = fechaEmision; }

    public String getComprobante() { return comprobante; }
    public void setComprobante(String comprobante) { this.comprobante = comprobante; }

    public String getSujeto() { return sujeto; }
    public void setSujeto(String sujeto) { this.sujeto = sujeto; }

    public String getIdentificacion() { return identificacion; }
    public void setIdentificacion(String identificacion) { this.identificacion = identificacion; }

    public String getNumDocSustento() { return numDocSustento; }
    public void setNumDocSustento(String numDocSustento) { this.numDocSustento = numDocSustento; }

    public LocalDate getFechaDocSustento() { return fechaDocSustento; }
    public void setFechaDocSustento(LocalDate fechaDocSustento) { this.fechaDocSustento = fechaDocSustento; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getCodigoRetencion() { return codigoRetencion; }
    public void setCodigoRetencion(String codigoRetencion) { this.codigoRetencion = codigoRetencion; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public BigDecimal getBaseImponible() { return baseImponible; }
    public void setBaseImponible(BigDecimal baseImponible) { this.baseImponible = baseImponible; }

    public BigDecimal getPorcentaje() { return porcentaje; }
    public void setPorcentaje(BigDecimal porcentaje) { this.porcentaje = porcentaje; }

    public BigDecimal getValorRetenido() { return valorRetenido; }
    public void setValorRetenido(BigDecimal valorRetenido) { this.valorRetenido = valorRetenido; }

    public String getEstadoSri() { return estadoSri; }
    public void setEstadoSri(String estadoSri) { this.estadoSri = estadoSri; }

    public String getSucursal() { return sucursal; }
    public void setSucursal(String sucursal) { this.sucursal = sucursal; }

    /** Renta (1) o IVA (2), tal como los clasifica el SRI. */
    public String getTipoLabel() {
        return switch (tipo != null ? tipo : "") {
            case "1" -> "Renta";
            case "2" -> "IVA";
            default -> tipo != null ? tipo : "";
        };
    }

    /** Código con su descripción: "Renta · 303 · Honorarios profesionales". */
    public String getCodigoResumen() {
        String desc = descripcion != null && !descripcion.isBlank() ? " · " + descripcion : "";
        return getTipoLabel() + " · " + (codigoRetencion != null ? codigoRetencion : "") + desc;
    }

    /** Documento de sustento con su fecha, para no ocupar una columna extra. */
    public String getDocSustentoResumen() {
        String doc = numDocSustento != null ? numDocSustento : "";
        if (fechaDocSustento == null) return doc;
        return doc + " · " + fechaDocSustento.format(FECHA);
    }

    public String getPorcentajeTexto() {
        return porcentaje != null ? porcentaje.toPlainString() + " %" : "";
    }
}
