package com.vendex.reportes;

import com.vendex.model.Empresa;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/**
 * Exportador genérico a Excel. Toma las mismas columnas y datos que pinta la
 * tabla del reporte, por lo que un reporte nuevo no necesita código de
 * exportación propio.
 */
public final class ExportadorExcel {

    private ExportadorExcel() {
    }

    /** Una hoja del libro Excel: nombre de pestaña, título visible y contenido. */
    public record HojaExportacion<T>(String nombre, String titulo,
                                     List<ColumnaReporte<T>> columnas, List<T> datos,
                                     String resumen) {
    }

    public static <T> void exportar(File destino, ContextoExportacion ctx,
                                    List<ColumnaReporte<T>> columnas, List<T> datos,
                                    String resumen) throws IOException {
        HojaExportacion<T> hoja = new HojaExportacion<>(
                nombreHoja(ctx.titulo()), ctx.titulo(), columnas, datos, resumen);
        exportarLibro(destino, ctx, List.of(hoja));
    }

    /**
     * Genera un libro con varias hojas. Cada hoja conserva el encabezado de
     * empresa, período, sucursal, filtros, estilos y totales del reporte.
     */
    public static void exportarLibro(File destino, ContextoExportacion ctx,
                                     List<HojaExportacion<?>> hojas) throws IOException {
        if (destino == null) throw new IllegalArgumentException("Destino de exportación requerido");
        if (hojas == null || hojas.isEmpty()) {
            throw new IllegalArgumentException("El libro no tiene hojas para exportar");
        }
        for (HojaExportacion<?> hoja : hojas) {
            if (hoja == null || hoja.columnas() == null || hoja.columnas().isEmpty()) {
                throw new IllegalArgumentException("Una hoja del libro no tiene columnas para exportar");
            }
        }
        File padre = destino.getParentFile();
        if (padre != null) padre.mkdirs();

        Path temporal = destino.toPath().resolveSibling(destino.getName() + ".tmp");
        try (Workbook wb = new XSSFWorkbook()) {
            for (HojaExportacion<?> hoja : hojas) {
                escribirHoja(wb, ctx, hoja);
            }
            if (wb.getNumberOfSheets() > 0) wb.setActiveSheet(0);

            try (OutputStream salida = Files.newOutputStream(temporal)) {
                wb.write(salida);
            }
            Files.move(temporal, destino.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Files.deleteIfExists(temporal);
            throw e;
        }
    }

    private static <T> void escribirHoja(Workbook wb, ContextoExportacion ctx,
                                         HojaExportacion<T> hoja) {
        Sheet sheet = wb.createSheet(nombreHoja(hoja.nombre()));
        List<ColumnaReporte<T>> columnas = hoja.columnas();
        List<T> datos = hoja.datos() != null ? hoja.datos() : List.of();
        int totalColumnas = columnas.size();
        int fila = 0;

        CellStyle estiloTitulo = titulo(wb);
        CellStyle estiloMeta = meta(wb);
        CellStyle estiloEncabezado = encabezado(wb);
        CellStyle estiloTotal = total(wb);

        String tituloHoja = hoja.titulo() != null && !hoja.titulo().isBlank()
                ? hoja.titulo() : ctx.titulo();
        fila = linea(sheet, fila, totalColumnas, tituloHoja, estiloTitulo);
        fila = linea(sheet, fila, totalColumnas, empresa(ctx.empresa()), estiloMeta);
        fila = linea(sheet, fila, totalColumnas, ctx.filtros(), estiloMeta);
        fila = linea(sheet, fila, totalColumnas, "Generado por: " + ctx.generado(), estiloMeta);
        fila++; // fila en blanco

        int filaEncabezado = fila;
        Row cabecera = sheet.createRow(filaEncabezado);
        cabecera.setHeightInPoints(26);
        for (int i = 0; i < totalColumnas; i++) {
            ColumnaReporte<T> columna = columnas.get(i);
            Cell celda = cabecera.createCell(i);
            celda.setCellValue(columna.titulo());
            celda.setCellStyle(estiloEncabezado);
            sheet.setColumnWidth(i, ancho(columna.ancho()));
        }
        fila++;

        CellStyle[] estilosDatos = estilosDatos(wb);
        for (T item : datos) {
            Row filaDatos = sheet.createRow(fila++);
            for (int i = 0; i < totalColumnas; i++) {
                ColumnaReporte<T> columna = columnas.get(i);
                Cell celda = filaDatos.createCell(i);
                escribirValor(celda, columna, item);
                celda.setCellStyle(estilosDatos[indiceEstilo(columna.tipo())]);
            }
        }

        if (hoja.resumen() != null && !hoja.resumen().isBlank()) {
            fila++;
            Row filaResumen = sheet.createRow(fila);
            Cell celda = filaResumen.createCell(0);
            celda.setCellValue(hoja.resumen());
            celda.setCellStyle(estiloTotal);
            sheet.addMergedRegion(new CellRangeAddress(fila, fila, 0, totalColumnas - 1));
            filaResumen.setHeightInPoints(20);
        }

        sheet.createFreezePane(0, filaEncabezado + 1);
        sheet.setAutoFilter(new CellRangeAddress(
                filaEncabezado, filaEncabezado, 0, totalColumnas - 1));
        sheet.getPrintSetup().setLandscape(true);
    }

    private static <T> void escribirValor(Cell celda, ColumnaReporte<T> columna, T item) {
        Object valor = columna.valor().apply(item);
        if (valor == null) return;
        switch (columna.tipo()) {
            case MONEDA -> celda.setCellValue(numero(valor).doubleValue());
            case ENTERO -> celda.setCellValue(numero(valor).doubleValue());
            case FECHA, FECHA_HORA -> {
                Date fecha = fecha(valor);
                if (fecha != null) celda.setCellValue(fecha);
            }
            case TEXTO -> celda.setCellValue(String.valueOf(valor));
        }
    }

    private static Number numero(Object valor) {
        return valor instanceof Number n ? n : BigDecimal.ZERO;
    }

    private static Date fecha(Object valor) {
        if (valor instanceof LocalDateTime ldt) {
            return Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant());
        }
        if (valor instanceof LocalDate ld) {
            return Date.from(ld.atStartOfDay(ZoneId.systemDefault()).toInstant());
        }
        return valor instanceof Date d ? d : null;
    }

    private static CellStyle[] estilosDatos(Workbook wb) {
        CellStyle texto = baseDatos(wb);
        texto.setAlignment(HorizontalAlignment.LEFT);

        CellStyle entero = baseDatos(wb);
        entero.setAlignment(HorizontalAlignment.RIGHT);
        entero.setDataFormat(wb.createDataFormat().getFormat("#,##0"));

        CellStyle moneda = baseDatos(wb);
        moneda.setAlignment(HorizontalAlignment.RIGHT);
        moneda.setDataFormat(wb.createDataFormat().getFormat("$#,##0.00"));

        CellStyle fecha = baseDatos(wb);
        fecha.setAlignment(HorizontalAlignment.CENTER);
        fecha.setDataFormat(wb.createDataFormat().getFormat("dd/mm/yyyy"));

        CellStyle fechaHora = baseDatos(wb);
        fechaHora.setAlignment(HorizontalAlignment.CENTER);
        fechaHora.setDataFormat(wb.createDataFormat().getFormat("dd/mm/yyyy hh:mm"));

        return new CellStyle[]{texto, entero, moneda, fecha, fechaHora};
    }

    private static int indiceEstilo(ColumnaReporte.Tipo tipo) {
        return switch (tipo) {
            case TEXTO -> 0;
            case ENTERO -> 1;
            case MONEDA -> 2;
            case FECHA -> 3;
            case FECHA_HORA -> 4;
        };
    }

    private static CellStyle baseDatos(Workbook wb) {
        CellStyle estilo = wb.createCellStyle();
        estilo.setVerticalAlignment(VerticalAlignment.CENTER);
        estilo.setBorderBottom(BorderStyle.HAIR);
        estilo.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        return estilo;
    }

    private static CellStyle titulo(Workbook wb) {
        CellStyle estilo = wb.createCellStyle();
        Font fuente = wb.createFont();
        fuente.setBold(true);
        fuente.setFontHeightInPoints((short) 14);
        fuente.setColor(IndexedColors.GREY_80_PERCENT.getIndex());
        estilo.setFont(fuente);
        estilo.setVerticalAlignment(VerticalAlignment.CENTER);
        return estilo;
    }

    private static CellStyle meta(Workbook wb) {
        CellStyle estilo = wb.createCellStyle();
        Font fuente = wb.createFont();
        fuente.setFontHeightInPoints((short) 10);
        fuente.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
        estilo.setFont(fuente);
        return estilo;
    }

    private static CellStyle encabezado(Workbook wb) {
        CellStyle estilo = wb.createCellStyle();
        estilo.setFillForegroundColor(IndexedColors.GREY_80_PERCENT.getIndex());
        estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font fuente = wb.createFont();
        fuente.setBold(true);
        fuente.setFontHeightInPoints((short) 10);
        fuente.setColor(IndexedColors.WHITE.getIndex());
        estilo.setFont(fuente);
        estilo.setAlignment(HorizontalAlignment.CENTER);
        estilo.setVerticalAlignment(VerticalAlignment.CENTER);
        estilo.setWrapText(true);
        estilo.setBorderBottom(BorderStyle.THIN);
        return estilo;
    }

    private static CellStyle total(Workbook wb) {
        CellStyle estilo = wb.createCellStyle();
        estilo.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font fuente = wb.createFont();
        fuente.setBold(true);
        fuente.setFontHeightInPoints((short) 10);
        estilo.setFont(fuente);
        estilo.setBorderTop(BorderStyle.THIN);
        estilo.setVerticalAlignment(VerticalAlignment.CENTER);
        return estilo;
    }

    private static int linea(Sheet hoja, int fila, int totalColumnas, String texto, CellStyle estilo) {
        if (texto == null || texto.isBlank()) return fila;
        Row row = hoja.createRow(fila);
        Cell celda = row.createCell(0);
        celda.setCellValue(texto);
        celda.setCellStyle(estilo);
        if (totalColumnas > 1) {
            hoja.addMergedRegion(new CellRangeAddress(fila, fila, 0, totalColumnas - 1));
        }
        return fila + 1;
    }

    private static String empresa(Empresa empresa) {
        if (empresa == null) return "";
        String direccion = unir(" y ",
                empresa.getDireccionCallePrincipal(), empresa.getDireccionCalleSecundaria());
        String contacto = unir(" · ",
                empresa.getTelefono(), empresa.getCelular(), empresa.getCorreo());
        String ruc = empresa.getRuc() != null && !empresa.getRuc().isBlank()
                ? "RUC: " + empresa.getRuc() : "";
        return unir("   ·   ", empresa.getRazonSocial(), ruc, direccion, contacto);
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

    private static int ancho(double ancho) {
        int caracteres = (int) Math.round(Math.max(10, Math.min(45, ancho / 7.0)));
        return caracteres * 256;
    }

    private static String nombreHoja(String titulo) {
        String nombre = titulo != null ? titulo.replaceAll("[\\\\/*?:\\[\\]]", "-").trim() : "";
        if (nombre.isBlank()) nombre = "Reporte";
        return nombre.length() > 31 ? nombre.substring(0, 31) : nombre;
    }
}
