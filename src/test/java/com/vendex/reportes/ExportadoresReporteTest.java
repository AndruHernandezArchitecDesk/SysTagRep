package com.vendex.reportes;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.vendex.model.Empresa;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportadoresReporteTest {

    private record Fila(String codigo, String cliente, LocalDateTime fecha, int items, BigDecimal total) {
    }

    private static final List<ColumnaReporte<Fila>> COLUMNAS = List.of(
            ColumnaReporte.texto("Código", 120, Fila::codigo),
            ColumnaReporte.texto("Cliente", 200, Fila::cliente),
            ColumnaReporte.fechaHora("Fecha", 140, Fila::fecha),
            ColumnaReporte.entero("Ítems", 60, Fila::items),
            ColumnaReporte.moneda("Total", 100, Fila::total));

    private static List<Fila> filas() {
        return List.of(
                new Fila("P-001", "Cliente Demo", LocalDateTime.of(2026, 12, 10, 9, 5), 3,
                        new BigDecimal("25.50")),
                new Fila("P-002", "Otro Cliente", LocalDateTime.of(2026, 12, 11, 15, 40), 5,
                        new BigDecimal("124.50")));
    }

    private static ContextoExportacion contexto() {
        Empresa empresa = new Empresa();
        empresa.setRazonSocial("Vendex Pruebas S.A.");
        empresa.setRuc("0999999999001");
        empresa.setDireccionCallePrincipal("Av. Siempre Viva");
        empresa.setTelefono("0999999999");
        empresa.setCorreo("pruebas@vendex.local");
        return new ContextoExportacion("Historial de Prueba",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 14),
                "Central - Matriz", "cliente demo", "Ana Pérez",
                LocalDateTime.of(2026, 12, 14, 10, 30), empresa);
    }

    @Test
    void generaExcelConEncabezadoDatosYtotales(@TempDir Path dir) throws Exception {
        File archivo = dir.resolve("reporte.xlsx").toFile();
        ExportadorExcel.exportar(archivo, contexto(), COLUMNAS, filas(),
                "Total del período: $150.00 · 2 proformas");

        assertTrue(archivo.isFile() && archivo.length() > 0, "archivo xlsx generado");
        try (Workbook wb = WorkbookFactory.create(archivo)) {
            var hoja = wb.getSheetAt(0);
            assertEquals("Historial de Prueba", hoja.getSheetName());
            assertEquals("Historial de Prueba", hoja.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Código", hoja.getRow(5).getCell(0).getStringCellValue());
            assertEquals("P-001", hoja.getRow(6).getCell(0).getStringCellValue());
            assertEquals("Cliente Demo", hoja.getRow(6).getCell(1).getStringCellValue());
            assertEquals(3, hoja.getRow(6).getCell(3).getNumericCellValue(), 0.001);
            assertEquals(25.50, hoja.getRow(6).getCell(4).getNumericCellValue(), 0.001);
            assertEquals("P-002", hoja.getRow(7).getCell(0).getStringCellValue());
            assertEquals("Total del período: $150.00 · 2 proformas",
                    hoja.getRow(9).getCell(0).getStringCellValue());
        }
    }

    @Test
    void generaPdfConEncabezadoDatosYNumeracion(@TempDir Path dir) throws Exception {
        File archivo = dir.resolve("reporte.pdf").toFile();
        // Sin configuración compartida para que la prueba no dependa de la base ni del logo.
        ExportadorPdf.exportar(archivo, contexto(), COLUMNAS, filas(),
                "Total del período: $150.00 · 2 proformas", false);

        assertTrue(archivo.isFile() && archivo.length() > 0, "archivo pdf generado");
        PdfReader lector = new PdfReader(archivo.getAbsolutePath());
        try {
            assertTrue(lector.getNumberOfPages() >= 1, "al menos una página");
            String texto = new PdfTextExtractor(lector).getTextFromPage(1);
            assertTrue(texto.contains("Historial de Prueba"), "título del reporte en el PDF");
            assertTrue(texto.contains("Vendex Pruebas S.A."), "empresa en el encabezado");
            assertTrue(texto.contains("P-001"), "datos del reporte en el PDF");
            assertTrue(texto.contains("Total del período"), "totales en el PDF");
            assertTrue(texto.contains("Página 1 de 1"), "numeración de páginas");
        } finally {
            lector.close();
        }
    }
}
