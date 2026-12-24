package com.vendex.config;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IndicesReporteriaTest {

    private static final List<String> INDICES_CLAVE = List.of(
            "idx_factura_registro_fecha",
            "idx_factura_registro_fecha_coalesce",
            "idx_factura_registro_sucursal_fecha",
            "idx_factura_registro_cliente",
            "idx_factura_registro_estado_sri",
            "idx_factura_detalle_registro",
            "idx_factura_detalle_inventario",
            "idx_nota_credito_fecha_coalesce",
            "idx_nota_credito_detalle_inventario",
            "idx_nota_debito_fecha_emision",
            "idx_guia_remision_fecha_emision",
            "idx_retencion_fecha_id",
            "idx_inventario_codigo_normalizado",
            "idx_factura_proveedor_fecha",
            "idx_cpc_estado_fecha",
            "idx_cpp_estado_fecha",
            "idx_caja_sesion_fecha",
            "idx_auditoria_creado_id",
            "idx_comprobantes_estado_fecha"
    );

    @Test
    void migracionV50CreaIndicesDeFormaIdempotente() throws Exception {
        String sql;
        try (InputStream in = getClass().getResourceAsStream("/db/migration/V50__indices_reporteria.sql")) {
            assertNotNull(in, "Debe existir la migración V50");
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        for (String indice : INDICES_CLAVE) {
            assertTrue(sql.contains("CREATE INDEX IF NOT EXISTS " + indice),
                    "Falta el índice idempotente " + indice);
        }
        assertFalse(sql.contains("CREATE INDEX idx_"), "Todos los índices deben usar IF NOT EXISTS");
    }

    @Test
    void ensureIndicesReporteriaPuedeEjecutarseVariasVeces() {
        DatabaseConnection.setConnectionParams(
                "jdbc:hsqldb:mem:indices_reporteria_" + UUID.randomUUID() + ";sql.syntax_pgs=true",
                "sa", "");
        try {
            assertDoesNotThrow(DatabaseConnection::ensureIndicesReporteria);
            assertDoesNotThrow(DatabaseConnection::ensureIndicesReporteria);
        } finally {
            DatabaseConnection.resetToDefault();
        }
    }
}
