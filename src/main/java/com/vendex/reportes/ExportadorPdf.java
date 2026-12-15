package com.vendex.reportes;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfStamper;
import com.lowagie.text.pdf.PdfWriter;
import com.vendex.model.Empresa;
import com.vendex.util.EmpresaLogo;
import com.vendex.util.MarcaAguaPDF;

import java.awt.Color;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Exportador genérico a PDF. Usa las columnas del reporte y agrega encabezado
 * de empresa, período, sucursal, usuario, totales, numeración y la marca de
 * agua configurada para los documentos de la empresa.
 */
public final class ExportadorPdf {

    private static final Color AZUL = new Color(44, 62, 80);
    private static final Color GRIS = new Color(105, 113, 124);
    private static final Color FILA_ALTERNA = new Color(245, 247, 250);
    private static final Color BORDE = new Color(220, 224, 230);

    private ExportadorPdf() {
    }

    public static <T> void exportar(File destino, ContextoExportacion ctx,
                                    List<ColumnaReporte<T>> columnas, List<T> datos,
                                    String resumen) throws Exception {
        exportar(destino, ctx, columnas, datos, resumen, true);
    }

    /**
     * @param usarConfiguracionCompartida false en pruebas para no consultar la
     *                                    base ni el logo compartido.
     */
    static <T> void exportar(File destino, ContextoExportacion ctx,
                             List<ColumnaReporte<T>> columnas, List<T> datos,
                             String resumen, boolean usarConfiguracionCompartida) throws Exception {
        if (destino == null) throw new IllegalArgumentException("Destino de exportación requerido");
        if (columnas == null || columnas.isEmpty()) {
            throw new IllegalArgumentException("El reporte no tiene columnas para exportar");
        }
        File padre = destino.getParentFile();
        if (padre != null) padre.mkdirs();

        Path base = destino.toPath().resolveSibling(destino.getName() + ".base.tmp");
        Path conPie = destino.toPath().resolveSibling(destino.getName() + ".pie.tmp");
        try {
            try (OutputStream salida = Files.newOutputStream(base)) {
                Document documento = new Document(PageSize.A4.rotate(), 24, 24, 26, 32);
                PdfWriter writer = PdfWriter.getInstance(documento, salida);
                // Los reportes usan la misma marca de agua configurada para los
                // documentos de la empresa; si está desactivada, el PDF sale limpio.
                if (usarConfiguracionCompartida) {
                    MarcaAguaPDF.configurar(writer, MarcaAguaPDF.TipoDocumento.FACTURA);
                }
                documento.open();
                try {
                    cabecera(documento, ctx, usarConfiguracionCompartida);
                    tabla(documento, columnas, datos);
                    if (resumen != null && !resumen.isBlank()) {
                        Paragraph totales = new Paragraph(resumen, fuente(9, Font.BOLD, AZUL));
                        totales.setAlignment(Element.ALIGN_RIGHT);
                        totales.setSpacingBefore(8);
                        documento.add(totales);
                    }
                } finally {
                    documento.close();
                }
            }

            numerarPaginas(base, conPie);
            Files.move(conPie, destino.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(base);
            Files.deleteIfExists(conPie);
        }
    }

    private static <T> void cabecera(Document documento, ContextoExportacion ctx,
                                     boolean usarConfiguracionCompartida) throws Exception {
        PdfPTable cabecera = new PdfPTable(new float[]{16, 84});
        cabecera.setWidthPercentage(100);
        cabecera.setSpacingAfter(6);

        PdfPCell celdaLogo = new PdfPCell();
        celdaLogo.setBorder(Rectangle.NO_BORDER);
        celdaLogo.setVerticalAlignment(Element.ALIGN_MIDDLE);
        byte[] logo = ctx.empresa() != null ? ctx.empresa().getLogoBytes() : null;
        if ((logo == null || logo.length == 0) && usarConfiguracionCompartida) {
            try (InputStream entrada = EmpresaLogo.abrirLogoStream(
                    ctx.empresa() != null ? ctx.empresa().getLogoUrl() : null)) {
                if (entrada != null) logo = entrada.readAllBytes();
            } catch (Exception ignored) {
                // Sin logo el reporte sigue siendo válido.
            }
        }
        if (logo != null && logo.length > 0) {
            try {
                Image imagen = Image.getInstance(logo);
                imagen.scaleToFit(64, 52);
                celdaLogo.addElement(imagen);
            } catch (Exception ignored) {
                // Formato de logo no soportado por PDF: se omite.
            }
        }
        cabecera.addCell(celdaLogo);

        PdfPCell celdaEmpresa = new PdfPCell();
        celdaEmpresa.setBorder(Rectangle.NO_BORDER);
        celdaEmpresa.setVerticalAlignment(Element.ALIGN_MIDDLE);
        Empresa empresa = ctx.empresa();
        if (empresa != null) {
            celdaEmpresa.addElement(new Paragraph(
                    texto(empresa.getRazonSocial()), fuente(14, Font.BOLD, AZUL)));
            String datos = unir("   ·   ",
                    empresa.getRuc() != null && !empresa.getRuc().isBlank()
                            ? "RUC: " + empresa.getRuc() : "",
                    unir(" y ", empresa.getDireccionCallePrincipal(), empresa.getDireccionCalleSecundaria()),
                    unir(" · ", empresa.getTelefono(), empresa.getCelular(), empresa.getCorreo()));
            if (!datos.isBlank()) {
                celdaEmpresa.addElement(new Paragraph(datos, fuente(8, Font.NORMAL, GRIS)));
            }
        } else {
            celdaEmpresa.addElement(new Paragraph("Vendex", fuente(14, Font.BOLD, AZUL)));
        }
        cabecera.addCell(celdaEmpresa);
        documento.add(cabecera);

        Paragraph titulo = new Paragraph(ctx.titulo(), fuente(13, Font.BOLD, AZUL));
        titulo.setAlignment(Element.ALIGN_CENTER);
        titulo.setSpacingBefore(4);
        titulo.setSpacingAfter(2);
        documento.add(titulo);

        Paragraph filtros = new Paragraph(ctx.filtros(), fuente(8, Font.NORMAL, GRIS));
        filtros.setAlignment(Element.ALIGN_CENTER);
        documento.add(filtros);

        Paragraph generado = new Paragraph("Generado por: " + ctx.generado(),
                fuente(8, Font.NORMAL, GRIS));
        generado.setAlignment(Element.ALIGN_CENTER);
        generado.setSpacingAfter(10);
        documento.add(generado);
    }

    private static <T> void tabla(Document documento, List<ColumnaReporte<T>> columnas,
                                  List<T> datos) throws Exception {
        if (datos == null || datos.isEmpty()) {
            Paragraph vacio = new Paragraph(
                    "Sin resultados para los filtros seleccionados.", fuente(10, Font.NORMAL, GRIS));
            vacio.setAlignment(Element.ALIGN_CENTER);
            vacio.setSpacingBefore(18);
            documento.add(vacio);
            return;
        }

        float[] anchos = new float[columnas.size()];
        for (int i = 0; i < columnas.size(); i++) {
            anchos[i] = (float) Math.max(8, columnas.get(i).ancho());
        }
        PdfPTable tabla = new PdfPTable(anchos);
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1);

        Font fuenteEncabezado = fuente(7.5f, Font.BOLD, Color.WHITE);
        for (ColumnaReporte<T> columna : columnas) {
            PdfPCell celda = new PdfPCell(new Phrase(columna.titulo(), fuenteEncabezado));
            celda.setBackgroundColor(AZUL);
            celda.setHorizontalAlignment(Element.ALIGN_CENTER);
            celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
            celda.setPadding(4);
            celda.setBorderColor(AZUL);
            tabla.addCell(celda);
        }

        Font fuenteDatos = fuente(7.5f, Font.NORMAL, new Color(40, 40, 40));
        int indiceFila = 0;
        for (T item : datos) {
            for (int i = 0; i < columnas.size(); i++) {
                ColumnaReporte<T> columna = columnas.get(i);
                String valor = ColumnaReporte.formatear(columna.valor().apply(item), columna.tipo());
                PdfPCell celda = new PdfPCell(new Phrase(valor, fuenteDatos));
                celda.setPadding(3);
                celda.setBorderColor(BORDE);
                celda.setHorizontalAlignment(alineacion(columna.tipo()));
                celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
                if (indiceFila % 2 == 1) celda.setBackgroundColor(FILA_ALTERNA);
                tabla.addCell(celda);
            }
            indiceFila++;
        }
        documento.add(tabla);
    }

    private static void numerarPaginas(Path origen, Path destino) throws Exception {
        PdfReader lector = new PdfReader(origen.toString());
        try (OutputStream salida = Files.newOutputStream(destino)) {
            PdfStamper stamper = new PdfStamper(lector, salida);
            try {
                int paginas = lector.getNumberOfPages();
                Font pie = fuente(7, Font.NORMAL, GRIS);
                for (int pagina = 1; pagina <= paginas; pagina++) {
                    PdfContentByte lienzo = stamper.getOverContent(pagina);
                    Rectangle tamano = lector.getPageSizeWithRotation(pagina);
                    ColumnText.showTextAligned(lienzo, Element.ALIGN_CENTER,
                            new Phrase("Página " + pagina + " de " + paginas, pie),
                            tamano.getWidth() / 2f, 14, 0);
                }
            } finally {
                stamper.close();
            }
        } finally {
            lector.close();
        }
    }

    private static Font fuente(float tamano, int estilo, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, tamano, estilo, color);
    }

    private static int alineacion(ColumnaReporte.Tipo tipo) {
        return switch (tipo) {
            case MONEDA, ENTERO -> Element.ALIGN_RIGHT;
            case FECHA, FECHA_HORA -> Element.ALIGN_CENTER;
            case TEXTO -> Element.ALIGN_LEFT;
        };
    }

    private static String texto(String valor) {
        return valor != null ? valor : "";
    }

    private static String unir(String separador, String... partes) {
        StringBuilder sb = new StringBuilder();
        for (String parte : partes) {
            if (parte == null || parte.isBlank()) continue;
            if (sb.length() > 0) sb.append(separador);
            sb.append(parte.trim());
        }
        return sb.toString();
    }
}
