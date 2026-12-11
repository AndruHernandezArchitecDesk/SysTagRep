package com.vendex.util;

import com.vendex.model.Empresa;
import com.vendex.model.ProformaDoc;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

class ProformaPdfServiceTest {

    @Test
    void regeneraPDFDesdeDatosGuardados() throws Exception {
        ProformaDoc doc = new ProformaDoc();
        doc.setId(1);
        doc.setCodigo("001-001-000000123");
        doc.setFecha(java.time.LocalDateTime.of(2026, 12, 11, 10, 30));
        doc.setFormaPago("Efectivo");
        doc.setClienteNombre("Cliente Prueba");
        doc.setClienteIdentificacion("1790000000002");
        doc.setClienteDireccion("Quito");
        doc.setClienteTelefono("0988888888");
        doc.setClienteCorreo("cliente@example.com");

        ProformaDoc.Linea l1 = new ProformaDoc.Linea();
        l1.setDescripcion("Aceite 5W30");
        l1.setCantidad(2);
        l1.setPrecioUnitario(new BigDecimal("15.50"));
        l1.setTotal(new BigDecimal("35.65"));
        doc.getLineas().add(l1);

        doc.setSubtotal(new BigDecimal("31.00"));
        doc.setIva(new BigDecimal("4.65"));
        doc.setDescuento(BigDecimal.ZERO);
        doc.setTotal(new BigDecimal("35.65"));

        Empresa empresa = new Empresa();
        empresa.setRazonSocial("TAG REPUESTOS");
        empresa.setRuc("1790000000001");
        empresa.setDireccionCallePrincipal("Av. Principal");
        empresa.setDireccionCalleSecundaria("Secundaria");
        empresa.setTelefono("0999999999");
        empresa.setCorreo("tag@example.com");

        File dir = Files.createTempDirectory("proforma_pdf_test_").toFile();
        File pdf = ProformaPdfService.generar(doc, empresa, dir);

        assertTrue(pdf.exists(), "El PDF regenerado debería existir en " + pdf.getAbsolutePath());
        assertTrue(pdf.length() > 0, "El PDF debería tener contenido");

        File segunda = ProformaPdfService.generar(doc, empresa, dir);
        assertTrue(segunda.exists(), "La segunda reimpresión debería crear un archivo extra");
        assertNotEquals(pdf.getName(), segunda.getName(), "No debe sobrescribir el PDF anterior");
    }
}
