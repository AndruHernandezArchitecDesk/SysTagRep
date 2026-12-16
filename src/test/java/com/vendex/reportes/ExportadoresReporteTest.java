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
    void generaExcelContadorConCuatroHojas(@TempDir Path dir) throws Exception {
        com.vendex.model.AnexoContador anexo = new com.vendex.model.AnexoContador();

        com.vendex.model.VentaAnexoFila venta = new com.vendex.model.VentaAnexoFila();
        venta.setFecha(LocalDateTime.of(2026, 12, 10, 9, 30));
        venta.setComprobante("001-001-000000001");
        venta.setCliente("Cliente Demo");
        venta.setIdentificacion("0999999999001");
        venta.setSubtotal(new BigDecimal("30.00"));
        venta.setDescuento(new BigDecimal("4.50"));
        venta.setIva(new BigDecimal("4.08"));
        venta.setTotal(new BigDecimal("29.58"));
        venta.setFormaPago("Efectivo");
        venta.setEstadoSri("AUTORIZADO");
        venta.setClaveAcceso("clave-venta-1");
        venta.setSucursal("Matriz");
        anexo.setVentas(List.of(venta));

        com.vendex.model.CompraAnexoFila compra = new com.vendex.model.CompraAnexoFila();
        compra.setFecha(LocalDate.of(2026, 12, 11));
        compra.setNumeroFactura("001-001-000001231");
        compra.setProveedor("Proveedor Demo");
        compra.setIdentificacion("1799999999001");
        compra.setBaseImponible(new BigDecimal("100.00"));
        compra.setIva(new BigDecimal("15.00"));
        compra.setTotal(new BigDecimal("115.00"));
        compra.setLineas(3);
        compra.setSucursal("Matriz");
        anexo.setCompras(List.of(compra));

        com.vendex.model.RetencionReporteFila retencion = new com.vendex.model.RetencionReporteFila();
        retencion.setFechaEmision(LocalDateTime.of(2026, 12, 12, 10, 0));
        retencion.setComprobante("001-001-000000002");
        retencion.setSujeto("Proveedor Demo");
        retencion.setIdentificacion("1799999999001");
        retencion.setNumDocSustento("001-001-000001231");
        retencion.setFechaDocSustento(LocalDate.of(2026, 12, 11));
        retencion.setTipo("1");
        retencion.setCodigoRetencion("312");
        retencion.setDescripcion("Transporte privado pasajeros");
        retencion.setBaseImponible(new BigDecimal("100.00"));
        retencion.setPorcentaje(new BigDecimal("1.00"));
        retencion.setValorRetenido(new BigDecimal("1.00"));
        retencion.setEstadoSri("AUTORIZADO");
        retencion.setSucursal("Matriz");
        anexo.setRetenciones(List.of(retencion));

        com.vendex.model.SeguimientoSriItem anulado = new com.vendex.model.SeguimientoSriItem();
        anulado.setFecha(LocalDateTime.of(2026, 12, 9, 8, 15));
        anulado.setTipo("FACTURA");
        anulado.setNumComprobante("001-001-000000099");
        anulado.setNombreCliente("Cliente Anulado");
        anulado.setTotal(new BigDecimal("12.50"));
        anulado.setEstadoSri("ANULADO");
        anulado.setClaveAcceso("clave-anulada-1");
        anexo.setAnulados(List.of(anulado));

        File archivo = dir.resolve("anexo_contador.xlsx").toFile();
        ExportadorAnexoContador.exportar(archivo, contexto(), anexo);

        assertTrue(archivo.isFile() && archivo.length() > 0, "archivo xlsx generado");
        try (Workbook wb = WorkbookFactory.create(archivo)) {
            assertEquals(4, wb.getNumberOfSheets(), "cuatro hojas del exportable");
            assertEquals("Ventas", wb.getSheetName(0));
            assertEquals("Compras", wb.getSheetName(1));
            assertEquals("Retenciones", wb.getSheetName(2));
            assertEquals("Anulados", wb.getSheetName(3));

            var ventas = wb.getSheet("Ventas");
            assertEquals("Comprobante", ventas.getRow(5).getCell(1).getStringCellValue());
            assertEquals("Cliente Demo", ventas.getRow(6).getCell(2).getStringCellValue());
            assertEquals(25.50, ventas.getRow(6).getCell(6).getNumericCellValue(), 0.001);
            assertTrue(ventas.getRow(8).getCell(0).getStringCellValue().contains("Ventas: 1 facturas"));

            var compras = wb.getSheet("Compras");
            assertEquals("Número factura", compras.getRow(5).getCell(1).getStringCellValue());
            assertEquals("Proveedor Demo", compras.getRow(6).getCell(2).getStringCellValue());
            assertEquals(115.00, compras.getRow(6).getCell(6).getNumericCellValue(), 0.001);
            assertEquals(3.0, compras.getRow(6).getCell(7).getNumericCellValue(), 0.001);
            assertTrue(compras.getRow(8).getCell(0).getStringCellValue().contains("Total $115.00"));

            var retenciones = wb.getSheet("Retenciones");
            assertEquals("Base imponible", retenciones.getRow(5).getCell(8).getStringCellValue());
            assertEquals("Proveedor Demo", retenciones.getRow(6).getCell(2).getStringCellValue());
            assertEquals(1.00, retenciones.getRow(6).getCell(10).getNumericCellValue(), 0.001);
            assertTrue(retenciones.getRow(8).getCell(0).getStringCellValue().contains("Total retenido $1.00"));

            var anulados = wb.getSheet("Anulados");
            assertEquals("Número", anulados.getRow(5).getCell(2).getStringCellValue());
            assertEquals("Cliente Anulado", anulados.getRow(6).getCell(3).getStringCellValue());
            assertEquals(12.50, anulados.getRow(6).getCell(4).getNumericCellValue(), 0.001);
            assertTrue(anulados.getRow(8).getCell(0).getStringCellValue().contains("Anulados: 1 comprobantes"));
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
