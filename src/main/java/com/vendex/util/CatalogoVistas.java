package com.vendex.util;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Catálogo título de botón del sidebar → vista FXML navegable.
 * Usado por los accesos directos arrastrables (barra superior).
 * Solo incluye vistas que cargan en el contenedor central (cargarVista);
 * se excluyen modales (Cola Offline, Asistente), diálogos, Inicio/Tema y Cerrar Sesión.
 */
public final class CatalogoVistas {

    private static final Map<String, String> RUTA_POR_TITULO;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("Comprobantes", "/view/NotaVentaView.fxml");
        m.put("Reportería", "/view/ReportesHomeView.fxml");
        m.put("Centro de reportes", "/view/ReportesHomeView.fxml");
        m.put("Ingreso de Facturas", "/view/IngresoMercaderiaView.fxml");
        m.put("Compras Registradas", "/view/FacturasIngresadasView.fxml");
        m.put("Proformas", "/view/NotaVentaView.fxml");
        m.put("Historial Proformas", "/view/HistorialProformaView.fxml");
        m.put("Historial de Proformas", "/view/HistorialProformaView.fxml");
        m.put("Cierres de Caja", "/view/CierreCajaView.fxml");
        m.put("Cierres de caja", "/view/CierreCajaView.fxml");
        m.put("Flujo de caja", "/view/FlujoCajaView.fxml");
        m.put("Antigüedad de saldos", "/view/AntiguedadSaldoView.fxml");
        m.put("Antiguedad de saldos", "/view/AntiguedadSaldoView.fxml");
        m.put("Estado de cuenta", "/view/EstadoCuentaView.fxml");
        m.put("Stock valorizado", "/view/StockValorizadoView.fxml");
        m.put("Kardex", "/view/KardexView.fxml");
        m.put("Reposición sugerida", "/view/ReposicionSugeridaView.fxml");
        m.put("Productos sin rotación", "/view/ProductosSinRotacionView.fxml");
        m.put("Clasificación ABC", "/view/ClasificacionAbcView.fxml");
        m.put("Ventas por producto", "/view/VentasProductoView.fxml");
        m.put("Ventas por producto, marca y grupo", "/view/VentasProductoView.fxml");
        m.put("Ventas por cliente", "/view/VentasClienteView.fxml");
        m.put("Ventas por vendedor y metas", "/view/VentasVendedorView.fxml");
        m.put("Ventas por vendedor", "/view/VentasVendedorView.fxml");
        m.put("Utilidad y margen", "/view/UtilidadMargenView.fxml");
        m.put("Auditoría", "/view/AuditoriaView.fxml");
        m.put("Auditoria", "/view/AuditoriaView.fxml");
        m.put("Auditoría de acciones", "/view/AuditoriaView.fxml");
        m.put("Compras por proveedor", "/view/ComprasProveedorView.fxml");
        m.put("Evolución de costos", "/view/EvolucionCostosView.fxml");
        m.put("Préstamos y cuotas", "/view/PrestamosCuotasView.fxml");
        m.put("Comprobantes por estado", "/view/ComprobanteEstadoView.fxml");
        m.put("Resumen de IVA", "/view/ResumenIvaView.fxml");
        m.put("Retenciones emitidas", "/view/RetencionReporteView.fxml");
        m.put("Exportación para contador (ATS)", "/view/AnexoContadorView.fxml");
        m.put("Exportación para contador / ATS", "/view/AnexoContadorView.fxml");
        m.put("Anexo transaccional (ATS)", "/view/AnexoContadorView.fxml");
        m.put("Facturas de Venta", "/view/FacturaView.fxml");
        m.put("Notas de Crédito", "/view/NotaCreditoView.fxml");
        m.put("Notas de Débito", "/view/NotaDebitoView.fxml");
        m.put("Guías de Remisión", "/view/GuiaRemisionView.fxml");
        m.put("Retenciones", "/view/RetencionView.fxml");
        m.put("Seguimiento SRI", "/view/SeguimientoSriView.fxml");
        m.put("Reporte de Ventas", "/view/ComprobanteVentaReporteView.fxml");
        m.put("Inventario", "/view/InventarioView.fxml");
        m.put("Ubicaciones", "/view/UbicacionPercheroView.fxml");
        m.put("Productos", "/view/InventarioView.fxml");
        m.put("Stock", "/view/GestionStockView.fxml");
        m.put("Crédito", "/view/PorCobrarView.fxml");
        m.put("Cuentas por Cobrar", "/view/PorCobrarView.fxml");
        m.put("Cuentas por Pagar", "/view/PorPagarView.fxml");
        m.put("Préstamos", "/view/PrestamoView.fxml");
        m.put("Caja", "/view/CajaView.fxml");
        m.put("Historial", "/view/HistorialVentaView.fxml");
        m.put("Historial de Productos", "/view/HistorialProductoView.fxml");
        m.put("Historial de Ventas", "/view/HistorialVentaView.fxml");
        m.put("Historial de Compras", "/view/HistorialCompraView.fxml");
        m.put("Alertas", "/view/AlertaView.fxml");
        m.put("Administración", "/view/ClienteView.fxml");
        m.put("Mi Empresa", "/view/EmpresaView.fxml");
        m.put("Marca de agua PDF", "/view/MarcaAguaView.fxml");
        m.put("Clientes", "/view/ClienteView.fxml");
        m.put("Usuarios", "/view/UsuariosView.fxml");
        m.put("Roles y Permisos", "/view/GestionRolesView.fxml");
        m.put("Proveedores", "/view/ProveedorView.fxml");
        m.put("Códigos", "/view/CodigoView.fxml");
        m.put("Grupos", "/view/GrupoView.fxml");
        m.put("Marcas", "/view/MarcaView.fxml");
        m.put("Numeración", "/view/NumeracionView.fxml");
        m.put("Firma Electrónica", "/view/FirmaView.fxml");
        m.put("Correo Electrónico", "/view/ConfiguracionEmailView.fxml");
        m.put("Respaldos", "/view/BackupView.fxml");
        m.put("Consumo de IA", "/view/ConsumoIaView.fxml");
        m.put("Análisis IA", "/view/AnalisisIaView.fxml");
        m.put("Apariencia", "/view/AparienciaView.fxml");
        RUTA_POR_TITULO = Collections.unmodifiableMap(m);
    }

    private CatalogoVistas() {}

    public static String rutaDe(String titulo) {
        if (titulo == null) return null;
        return RUTA_POR_TITULO.get(titulo.trim());
    }

    public static boolean esArrastrable(String titulo) {
        return rutaDe(titulo) != null;
    }
}
