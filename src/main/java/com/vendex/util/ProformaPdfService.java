package com.vendex.util;

import com.vendex.model.Empresa;
import com.vendex.model.ProformaDoc;

import java.io.File;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Reimpresión de proformas desde los datos guardados en la base.
 * El PDF se regenera aunque el archivo original se haya borrado o la
 * proforma se haya emitido en otra PC.
 */
public final class ProformaPdfService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private ProformaPdfService() {}

    /** Genera el PDF en la carpeta de comprobantes de la empresa (fecha de la proforma). */
    public static File generar(ProformaDoc doc, Empresa empresa) throws Exception {
        LocalDate dia = doc.getFecha() != null ? doc.getFecha().toLocalDate() : LocalDate.now();
        File directorio = DirectorioComprobantes.dirTipoFile(DirectorioComprobantes.CARPETA_NOTA_VENTA, dia);
        return generar(doc, empresa, directorio);
    }

    /** Variante para pruebas: permite elegir el directorio de salida. */
    public static File generar(ProformaDoc doc, Empresa empresa, File directorio) throws Exception {
        if (doc == null) throw new IllegalArgumentException("La proforma no existe");
        if (directorio == null) throw new IllegalArgumentException("Directorio de salida requerido");
        directorio.mkdirs();

        String base = "Proforma_" + (doc.getCodigo() != null ? doc.getCodigo().replace("-", "") : String.valueOf(doc.getId()));
        File destino = new File(directorio, base + ".pdf");
        int copia = 1;
        while (destino.exists()) {
            destino = new File(directorio, base + "_r" + copia + ".pdf");
            copia++;
        }

        List<String[]> detalles = new ArrayList<>();
        for (ProformaDoc.Linea l : doc.getLineas()) {
            detalles.add(new String[]{
                    "",
                    l.getDescripcion() != null ? l.getDescripcion() : "",
                    String.valueOf(l.getCantidad()),
                    "$" + (l.getPrecioUnitario() != null ? l.getPrecioUnitario() : java.math.BigDecimal.ZERO)
                            .setScale(2, RoundingMode.HALF_UP),
                    "$" + (l.getTotal() != null ? l.getTotal() : java.math.BigDecimal.ZERO)
                            .setScale(2, RoundingMode.HALF_UP)
            });
        }

        String fecha = doc.getFecha() != null ? doc.getFecha().format(FECHA) : "";
        boolean mostrarIva = doc.getIva() != null && doc.getIva().signum() > 0;

        NotaVentaPDF.generar(
                destino.getAbsolutePath(),
                doc.getCodigo() != null ? doc.getCodigo() : String.valueOf(doc.getId()),
                fecha,
                valor(empresa != null ? empresa.getRazonSocial() : null),
                valor(empresa != null ? empresa.getRuc() : null),
                empresa != null ? valor(empresa.getDireccionCallePrincipal()) + " y " + valor(empresa.getDireccionCalleSecundaria()) : "",
                empresa != null ? valor(empresa.getTelefono()) + " / " + valor(empresa.getCelular()) : "",
                valor(empresa != null ? empresa.getCorreo() : null),
                valor(doc.getClienteNombre()),
                valor(doc.getClienteIdentificacion()),
                valor(doc.getClienteDireccion()),
                valor(doc.getClienteTelefono()),
                valor(doc.getClienteCorreo()),
                valor(doc.getFormaPago()),
                detalles,
                valor(doc.getSubtotal()),
                valor(doc.getIva()),
                valor(doc.getDescuento()),
                valor(doc.getTotal()),
                mostrarIva);
        return destino;
    }

    private static String valor(String s) {
        return s != null ? s : "";
    }

    private static java.math.BigDecimal valor(java.math.BigDecimal v) {
        return v != null ? v : java.math.BigDecimal.ZERO;
    }
}
