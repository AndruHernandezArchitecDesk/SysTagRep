# Vendex — Catálogo de Funcionalidades

Sistema de punto de venta y gestión comercial (ERP ligero) orientado al sector de **repuestos y componentes automotrices**. Desarrollado en Java + JavaFX, base de datos PostgreSQL, arquitectura multi-sucursal, con modalidad online, offline y sincronización automática. Incluye agente de inteligencia artificial (Vetxi/Vendexi), facturación electrónica con el SRI de Ecuador y control de inventario en tiempo real.

---

## 1. Funcionalidades completas por módulo

### 1.1 Ventas y facturación electrónica (SRI — Ecuador)

| Funcionalidad | Descripción |
|---|---|
| **Factura de Venta** | Emisión de facturas con cliente, productos, cantidades, precios, descuentos e IVA automático (15 %). |
| **Precio sin IVA en pantalla y XML** | El precio unitario se captura y muestra sin IVA; el 15 % se suma automáticamente sobre la base menos descuento. Los totales coinciden exactamente con el comprobante electrónico y el RIDE. |
| **Proforma / Nota de Venta** | Documento comercial sin efectos tributarios inmediatos, editable y convertible. |
| **Nota de Crédito** | Devoluciones o bonificaciones vinculadas a una factura de origen. Verificación de cliente, líneas y precios; no exige stock (no consume existencias). |
| **Nota de Débito** | Aumentos o ajustes sobre facturas emitidas. |
| **Guía de Remisión** | Traslado de mercadería con destinatario, líneas y detalles de transporte. |
| **Retención en la fuente** | Comprobantes de retención asociados a documentos de sustento (facturas). |
| **Firma electrónica de comprobantes** | Generación de clave de acceso válida al firmar; el cliente recibe el PDF en el mostrador sin esperar la autorización del SRI. |
| **RIDE (Resumen de Comprobante Electrónico)** | Generación y regeneración del RIDE autorizado. |
| **Envío por correo** | Notificación automática al cliente al autorizar (según `debeEnviarNotificacion`). |

### 1.2 Integración con el SRI (Servicio de Rentas Internas — Ecuador)

| Funcionalidad | Descripción |
|---|---|
| **Cola persistente de comprobantes (`comprobante_pendiente_sri`)** | Toda factura/NC/ND/GR/retención se genera como PDF **provisional PENDIENTE** y se encola inmediatamente. No hay modal de "Consultando al SRI 60 s" que bloquee el mostrador. |
| **Envío inmediato al SRI** | Al firmar, el comprobante se envía al SRI; el cliente ya tiene su documento con clave de acceso firmada. |
| **Job de reintento automático (`ServicioReintentoSri`)** | Ejecutor en segundo plano cada 2 min que consulta `SRIWebService.consultarAutorizacion(clave)` solo para los pendientes cuya hora de próximo intento ya llegó. |
| **Backoff creciente hasta 24 h** | Intentos 1–5 cada 2 min; 6–15 cada 15 min; 16–30 cada 1 h; a partir de 30, estado `AGOTADA` (stop) con notificación por correo al administrador. |
| **Distingue rechazo vs. caída** | `AUTORIZADO` → actualiza comprobante, registra, regenera RIDE y envía correo. `RECHAZADA/DEVUELTA/NO AUTORIZADO` → no reencola, marca rechazada y notifica de inmediato (requiere corrección manual). `RECIBIDA/PENDIENTE/ERROR/timeout` → reintenta con backoff. |
| **Modo contingencia** | Con `sri.contingencia.modo=true`, Nota de Crédito/Débito y Guía de Remisión aceptan sustento `PENDIENTE/RECIBIDA/ERROR` además de `AUTORIZADO`, permitiendo seguir emitiendo durante caída prolongada del SRI. |
| **Banner amarillo de estado SRI** | En la ventana principal muestra "X comprobantes esperando autorización — servicio con demoras, se reintenta cada 2 min", visible sin entrar al seguimiento. |
| **Seguimiento SRI** | Vista de la cola con botón "Consultar SRI" que fuerza un ciclo inmediato (`proximo_intento = NOW`). |
| **Email parametrizado por cliente** | Archivo `~/.vendex/contingencia.properties` con `sri.contingencia.email` y `sri.contingencia.modo`. UI: Administración → SRI Contingencia (email). Alertas inmediatas por `RECHAZADA` y por `AGOTADA 24 h`. |
| **Plazo legal alineado** | `AGOTADA` a las 24 h, ajustable si cambia la normativa. |

### 1.3 Agente de Inteligencia Artificial — Vetxi / Vendexi

| Funcionalidad | Descripción |
|---|---|
| **Asistente flotante (Capibara Vetxi)** | Mascota vectorial propia con animaciones (respiración, rascado, tomando notas, paseando). Se arrastra para colocarla donde se prefiera; recuerda su posición. Al pulsarla se abre el chat o se recuperan las sugerencias pendientes. |
| **Chat conversacional** | Preguntas en lenguaje natural sobre inventario, ventas, saldos, rentabilidad y repuestos. Respuestas en máximo 3 líneas. |
| **Clasificador de intenciones** | Una llamada al modelo de IA devuelve JSON con `accion` y parámetros (descripción, cliente, marca, modelo, año, motivo, síntoma). Si no se clasifica, degrada a búsqueda clásica de repuesto. |
| **Herramientas de lectura sobre el ERP (solo-SELECT)** | - `BUSCAR_REPUESTO`: código, stock, precio.<br>- `CONSULTAR_PRODUCTO`: stock, precio, costo, margen %.<br>- `VENTAS_CLIENTE`: facturas, total, última compra.<br>- `CUENTAS_COBRAR`: saldo = facturas − adelantos (pendiente).<br>- `RENTABILIDAD`: ranking de mejores márgenes y más vendidos.<br>- `GENERAL`: redacción libre de la IA. |
| **Roles contextuales de IA (por licencia)** | `VENTAS` (asesor comercial), `INVENTARIO` (especialista en inventario), `FINANCIERO` (analista financiero). Cada acción requiere el rol correspondiente; sin rol permitido se muestra aviso de bloqueo sin ejecutar herramienta ni gastar la segunda llamada de IA. |
| **Venta cruzada justificada** | Sugerencias de productos complementarios con nivel de evidencia: `CONFIRMADA` (verde), `PROBABLE` (ámbar), `ASOCIACIÓN` (gris). Máximo 3 sugerencias; se descartan códigos inventados por la IA. |
| **Productos complementarios locales** | Hasta dos referencias activas con stock del mismo grupo, marca o coincidencia de tokens; se muestran con precios reales. |
| **Investigación web** | Búsqueda en internet con `google_search` (grounding) de Gemini; devuelve solo enlaces reales http(s) verificables (máx. 8 fuentes). Diferencia compatibilidad confirmada vs. coincidencia probable vs. sin evidencia. |
| **Verificación de documento desde el chat** | En Factura, Proforma y Nota de Crédito: verifica cliente, líneas, precios y stock. Disponible sin licencia IA ni API key (verificaciones locales). |
| **Historial de conversaciones** | Recupera la conversación más reciente del usuario y sucursal actuales; opciones "Conversaciones anteriores" y "Nueva". Guarda preguntas, respuestas, roles y fuentes web. No consume tokens al recuperarse. |
| **Sugerencias contextuales en globos** | En Factura y Proforma: una sugerencia a la vez con título, código, stock, precio, motivo y nivel de evidencia. Acciones: Agregar 1, Descartar, Siguiente, Ver detalles, Copiar, Abrir chat. |
| **Configuración de IA** | Menú lateral → Configurar IA: elige proveedor (Gemini o OpenAI/ChatGPT), pega la API key y guarda. La key queda cifrada en el perfil local. |
| **Medición de tokens y capacidad** | Registra `promptTokenCount` + `candidatesTokenCount` por operación (chatbot, venta cruzada, análisis, web). La licencia v2 define `capacidadIA` (tokens totales por periodo; 0 = sin límite). Si se agota, el ERP sigue funcionando con búsqueda local. |
| **Panel de Consumo de IA** | Capacidad, consumido, restante, costo acumulado, inicio de periodo, precios de referencia y últimas operaciones. Botones Actualizar y Renovar periodo (permiso `USUARIO_GESTIONAR`). |
| **Resiliencia del proveedor IA** | Pausa por modelo ante HTTP 500/502/503/504 (60 s) y 404 (10 min). Si todos fallan, vuelve inmediatamente al fallback local sin bloquear la UI. HTTP 401/403/429 se tratan como problema de clave o cuota. |
| **NVIDIA (generación de código)** | Proveedor independiente para generación de código, mantenido por separado del chat. |

### 1.4 Control de Inventario

| Funcionalidad | Descripción |
|---|---|
| **Catálogo de productos (inventario)** | Código, descripción, grupo, marca, precio de venta, costo sin IVA, stock por sucursal, ubicación (perchero/percha). |
| **Stock por sucursal** | Cada movimiento se registra contra la sucursal activa de la sesión. Consulta de disponibilidad en tiempo real. |
| **Entrada de mercadería** | Ingreso de facturas de proveedor que aumentan el stock. Incluye crédito al proveedor (TAG Crédito), edición única y rechazo de factura duplicada. |
| **Descuento de stock al vender** | Al guardar una factura, el stock se descuenta automáticamente por cada línea vendida. |
| **Producto temporal en factura** | Captura código nuevo, descripción, cantidad y precio unitario sin IVA directamente en la factura sin salir del flujo. Al guardar, el producto se registra en el inventario de la sucursal y su stock se descuenta (ej. vender 3 unidades de referencia nueva deja stock −3). Cancelar o quitar la línea antes de guardar no crea el producto. |
| **Stock negativo permitido a propósito** | Venta sobre stock pendiente de ingreso (decisión de negocio documentada); la transferencia entre sucursales sí valida stock en Java dentro de transacción. |
| **Panel de stock negativo** | En Ingreso de Facturas muestra productos activos con saldo bajo cero, ordenados por fecha de alta descendente. Botón para ocultar/mostrar el panel. |
| **Transferencias entre sucursales** | Movimiento de inventario de origen a destino con motivo, dentro de transacción (`origen − cantidad`, `destino + cantidad`). Valida stock disponible. |
| **Ajustes de inventario** | Operación de ajuste manual con registro de auditoría (permiso `INVENTARIO_AJUSTAR`). |
| **Ubicación física** | Percheros y perchas para ubicar cada producto en el almacén. |
| **Historial de producto** | Movimientos de entrada/salida por producto. |
| **Análisis de rotación y agotamiento** | Unidades vendidas por periodo, capital inmovilizado (stock sin ventas), stock bajo y stock negativo. |

### 1.5 Clientes, cuentas por cobrar y por pagar

| Funcionalidad | Descripción |
|---|---|
| **Gestión de clientes** | Registro, edición y consulta de clientes con datos de contacto y fiscal. |
| **Cuentas por cobrar** | Saldo por cliente = facturas pendientes − adelantos. Registro de adelantos. |
| **Cuentas por pagar** | Registro de deudas con proveedores y adelantos. |
| **Historial de compras por cliente** | Facturas, totales y última compra por cliente. |
| **Préstamos financieros** | Gestión de préstamos, cuotas y pagos; panel de ingresos recientes. |

### 1.6 Caja y arqueo

| Funcionalidad | Descripción |
|---|---|
| **Apertura y cierre de caja** | Con usuario, fecha y monto inicial. |
| **Movimientos de caja** | Ventas (efectivo), gastos y retiros. |
| **Servicio de caja (`CajaService`)** | Control de sesiones de caja y movimientos. |

### 1.7 Proveedores

| Funcionalidad | Descripción |
|---|---|
| **Gestión de proveedores** | Registro y consulta de proveedores de repuestos. |
| **Ingreso de facturas de proveedor** | Registro de compras, actualización de stock y generación de crédito al proveedor. |

### 1.8 Vehículos y compatibilidad

| Funcionalidad | Descripción |
|---|---|
| **Catálogo de vehículos** | Marca, modelo, año desde/hasta, motor, tipo combustible, VIN (17 caracteres). |
| **Búsqueda por VIN** | Lookup de VIN con fallback a importación desde API pública NHTSA vPIC. |
| **Importación de modelos** | Importa modelos de vehículos desde API pública NHTSA vPIC. |
| **Compatibilidad repuesto ↔ vehículo** | Relación estructurada `inventario_vehiculo ↔ vehiculo` con marca, modelo, intervalo de años, motor y descripción de pieza. Solo asociaciones explícitas del catálogo Vendex se comunican como confirmadas. |
| **Filtros de vehículo en venta** | Marca, modelo y año actúan como contexto para el agente IA y para filtrar inventario. |

### 1.9 Usuarios, permisos y roles

| Funcionalidad | Descripción |
|---|---|
| **Gestión de usuarios** | Alta, edición y desactivación de usuarios (desactivación surte efecto inmediato). |
| **Roles y permisos granulares** | `usuario_permiso` amplía o restringe los permisos del rol. Catálogo de permisos (`permiso`). |
| **Sucursales por usuario** | Un usuario puede operar en varias sucursales; si no tiene asignadas, usa la principal. |
| **Sesión por hilo (API)** | Aislamiento de sesión entre peticiones REST mediante `ThreadLocal`; la sesión global de la UI JavaFX no se ve afectada. |
| **Trazabilidad** | `factura_registro.usuario_id`, `nota_venta_registro.usuario_id` y `auditoria_accion.sucursal_id`. |
| **Gestión de roles** | UI para asignar permisos y sucursales a usuarios (permiso `USUARIO_GESTIONAR`). |

### 1.10 Sucursales y multiusuario

| Funcionalidad | Descripción |
|---|---|
| **Multi-sucursal** | Cada empresa tiene sucursales con código, nombre y dirección. `sucursal_id` por defecto 1. |
| **Sucursal actual** | Selector en la vista principal; deriva de la sesión del usuario al hacer login. |
| **Operaciones por sucursal** | Inventario, ventas, cuentas, rentabilidad y compatibilidades limitadas a la sucursal del token autenticado (API y modo remoto). |

### 1.11 API REST (Vendex V1, Javalin)

| Funcionalidad | Descripción |
|---|---|
| **Autenticación Bearer** | Token firmado HMAC-SHA256, TTL 12 h configurable, `jti` revocable en logout. Anti fuerza bruta (bloqueo 15 min tras 5 intentos). |
| **Autorización por módulo** | Escrituras requieren permiso del módulo ERP: `FACTURA_EMITIR`, `NOTA_CREDITO_EMITIR`, `NOTA_DEBITO_EMITIR`, `GUIA_REMISION_EMITIR`, `RETENCION_EMITIR`, `INVENTARIO_AJUSTAR`, `CAJA_ABRIR`, `USUARIO_GESTIONAR`. |
| **Endpoints públicos** | `GET /api/health`, `POST /api/auth/login`. |
| **Endpoints de sesión** | Login, logout (`revoca jti`) y `GET /api/auth/me`. |
| **Sucursales** | CRUD de sucursales. |
| **Inventario** | Listado por sucursal con filtro `q`, paginación y filtro por compatibilidad de vehículo (`vehMarca`, `vehModelo`, `vehAnio`). |
| **Vehículos** | Catálogo, búsqueda, creación, lookup por VIN e importación desde NHTSA vPIC. |
| **Compatibilidades** | Listar y asociar vehículos a un repuesto. |
| **Transferencias de inventario** | Creación y listado de transferencias entre sucursales (transaccional). |
| **Herramientas del agente Vetxi** | `/api/vetxi/herramientas/*`: productos, complementos, clientes, ventas, saldo, más vendidos, márgenes y compatibilidades (autenticado, sucursal derivada del token). |
| **Licencias centrales** | Emitir, revocar, validar y listar licencias (permiso `USUARIO_GESTIONAR`). |
| **Respaldos vía API** | Ejecutar respaldo (`pg_dump` + GPG + offsite) y listado de respaldos. |
| **Sincronización offline** | Endpoints para nota de débito, eliminación de inventario, ingreso de mercadería y adelantos de cuentas por cobrar/pagar. |
| **Idempotencia** | `Idempotency-Key` con TTL de 10 min para evitar duplicados al reintentar. |
| **Cliente REST** | Auto-login con credenciales configuradas; reintento automático ante 401 (token vencido) con header renovado. |

### 1.12 Modo offline y sincronización

| Funcionalidad | Descripción |
|---|---|
| **OfflineModeManager** | Monitoreo automático de conectividad (HTTP ping a `/api/health` cada 15 s). Estados: ONLINE, OFFLINE, SYNCING. Cambio automático a OFFLINE tras 3 fallos consecutivos. |
| **Cola local de operaciones** | JSON persistente en `~/.vendex/offline_queue/operaciones.json`. Estados: PENDIENTE, ENVIADA, CONFLICTO, FALLIDA. Thread-safe. |
| **Reserva de bloques de secuencias** | `SecuenciaBloque` permite obtener el siguiente secuencial sin consultar al servidor; reserva bloques automáticamente al agotarse. |
| **SyncService** | Sincronización cada 30 s cuando hay conexión; procesa operaciones pendientes FIFO y marca resultado. |
| **Resolución de conflictos** | UI de cola de operaciones con contadores (Pendientes/En conflicto/Fallidas) y botones "Reintentar seleccionada" y "Descartar seleccionada". |
| **Operaciones offline** | Facturas, notas de venta, notas de débito, ingresos de mercadería y adelantos pueden guardarse localmente y sincronizarse al reconectar. |

### 1.13 Licencias y activación

| Funcionalidad | Descripción |
|---|---|
| **Licencia v1 (legado)** | Formato `<hmac20hex>-<YYYYMMDD|00000000>`, HMAC-SHA256. Mantiene compatibilidad: LOCAL + IA habilitada + todos los roles + capacidad sin límite. |
| **Licencia v2** | Formato con payload base64 firmado: modalidad (LOCAL/CENTRAL), IA (sí/no), roles CSV y capacidad. Cualquier alteración invalida la clave. |
| **Generación por CLI** | `LicenseGenerator` con flags `--local|--central`, `--ia|--no-ia`, `--roles=A,B`, `--capacidad=N`, `--registrar-central`, `--db-url`, `--db-user`. |
| **Activación en la app** | Pantalla de activación: pegar clave con guiones (`XXXXX-XXXXX-XXXXX-XXXXX-YYYYMMDD`). Vence en la fecha indicada; las vitalicias no generan aviso. |
| **Alerta de vencimiento** | Licencia válida con vencimiento en los próximos 10 días muestra alerta al arrancar. |
| **Validación de clientes remotos (CENTRAL)** | Cada PC cliente requiere licencia v2 CENTRAL registrada en `licencia_emitida` y no revocada. Si no puede consultar la BD central, el arranque se bloquea. |
| **Roles de IA por licencia** | `OPERATIVO, FACTURACION, PROFORMAS, VENTAS, INVENTARIO, FINANCIERO, ASESOR, INVESTIGADOR`. Vacío/`-` con IA = todos los roles. |
| **Marca de agua PDF** | Activar por separado para factura y proforma; elegir logo centrado o repetido y ajustar opacidad. Configuración y logo compartidos en `dbTag` (migración `V43__marca_agua_pdf.sql`). |

### 1.14 Seguridad, auditoría y respaldos

| Funcionalidad | Descripción |
|---|---|
| **Cifrado de secretos** | Claves API, HMAC de licencia y contraseñas de respaldo se guardan en `~/.vendex/secrets/` o variables de entorno/system props, nunca en el binario. |
| **Auditoría de acciones** | Tabla `auditoria_accion` registra eventos, incluyendo denegaciones vía API y cambios de permisos/sucursales. |
| **Respaldos (BackupService)** | `pg_dump` en formato custom + compresión + cifrado GPG AES-256 + copia offsite. Programable con Task Scheduler (`VendexBackup` a las 19:00) o ejecución manual al cierre de caja. |
| **Verificación de respaldo** | `pg_restore --list` y descifrado de prueba. Rotación de respaldos antiguos (`forfiles` > 7 días). |
| **Cold standby sin hardware** | Restauración en host temporal usando backup cifrado; los clientes siguen facturando mientras se repara el host original. |
| **Recuperación ante desastres (DR)** | Procedimiento documentado para punto de recuperación en 24 h. |

### 1.15 Reportes y análisis empresarial (con IA)

| Funcionalidad | Descripción |
|---|---|
| **Dashboard** | Gráficos básicos de ventas y estado del negocio. |
| **Análisis IA empresarial** | Agregados locales (sin consulta directa al modelo a la BD): rotación, agotamiento, márgenes, tendencias y vista general por periodo (7–365 días). |
| **Panel de Análisis IA** | Combo de tipo de análisis, selector de periodo, botón Analizar, área de resultado y área de "Datos autorizados enviados" (transparencia de lo que se le envía a la IA). |
| **Prompts de análisis obligatorios** | Indican periodo, datos utilizados, supuestos, limitaciones e incertidumbre. Prohíben garantizar ganancias o presentar predicciones como hechos. |
| **Ventas por día y compras por día** | Tendencias del periodo con totales. |
| **Historial de ventas y productos** | Reportes de detalle de venta y movimiento de productos. |

### 1.16 Utilidades y experiencia de usuario

| Funcionalidad | Descripción |
|---|---|
| **Apariencia y tema** | Controller de apariencia para personalizar la UI. |
| **Mascota animada (Vetxi)** | Estados REPOSO, RASCANDO, ANOTANDO, PASEANDO. Las animaciones se pausan al ocultar/minimizar la ventana o al interactuar. |
| **Numeración de documentos** | Gestión de puntos de emisión y secuencias de comprobantes. |
| **Grupos y marcas** | Catálogos de grupos de productos y marcas. |
| **Vendedores** | Gestión de vendedores para asignar ventas. |
| **Entidades financieras** | Catálogo de entidades financieras para préstamos. |
| **Códigos** | Gestión de códigos auxiliares. |
| **Ayuda de factura** | Catálogo de ayuda para facturación. |
| **Términos y condiciones** | Pantalla de términos. |

---

## 2. Funcionalidades más importantes y relevantes para vender (prioridad comercial)

Para posicionar Vendex ante un cliente, estas son las funcionalidades clave, ordenadas por prioridad de venta según lo solicitado (agente IA, facturas, SRI, inventario):

### 🥇 Prioridad 1 — Agente de IA (Vetxi / Vendexi)

Es el diferencial competitivo de Vendex. Permite al vendedor operar más rápido y vender más sin saber SQL:

- **Consulta de inventario en lenguaje natural**: "¿Tienen amortiguadores para Hilux 2020?" → responde con stock, precio y margen real del ERP.
- **Asesor de ventas por cliente**: "¿Cuánto le debe Juan Pérez?" o "¿Cuál fue su última compra?" → saldo de cuentas por cobrar y historial de facturas.
- **Analista de rentabilidad**: "¿Qué repuestos me dan mejor margen?" o "¿Cuáles son los más vendidos?" → ranking real de productos.
- **Venta cruzada justificada**: al agregar un producto en la factura, Vetxi sugiere complementos con nivel de evidencia (confirmada/probable/asociación) para aumentar el ticket promedio.
- **Verificación de documento**: avisa si falta el cliente, si hay precio en cero o si se pasa del stock antes de emitir.
- **Asistente flotante siempre disponible**: el capibara Vetxi está en la ventana principal, no interrumpe el flujo y recuerda dónde lo dejó el usuario.
- **Sin IA el ERP sigue funcionando**: búsqueda local, verificaciones sin IA y degradación graceful si el proveedor de IA cae.

**Para cerrar la venta:** destacar que el vendedor deja de digitar y empieza a preguntar; reduce tiempo de atención, errores de precio y oportunidades perdidas de venta cruzada.

---

### 🥈 Prioridad 2 — Facturación electrónica y documentos de venta

El módulo de venta núcleo de Vendex:

- **Factura de Venta con precios sin IVA y IVA 15 % automático**: captura rápida, subtotal, IVA y total recalculados al instante (doble clic para editar precio unitario).
- **Producto temporal**: crear un repuesto nuevo y venderlo en el mismo acto sin salir de la factura; queda registrado en inventario automáticamente.
- **Proforma / Nota de Venta**: cotizaciones rápidas convertibles a venta.
- **Nota de Crédito y Nota de Débito**: devoluciones y ajustes vinculados a factura de origen.
- **Guía de Remisión**: transporte de mercadería con destinatario.
- **Retenciones en la fuente**: comprobantes de retención con documento de sustento.
- **Edición de precio con doble clic**: recálculo inmediato de línea, subtotal, IVA, descuento y total; el XML del comprobante usa las mismas fórmulas.
- **Edición flexible de documento**: agregar, quitar y editar líneas antes de guardar; aceptar o descartar sugerencias de IA explícitamente.

**Para cerrar la venta:** el cajero factura en segundos, el cliente recibe su comprobante firmado en el mostrador y los totales siempre cuadran con el SRI.

---

### 🥉 Prioridad 3 — Integración con el SRI (Ecuador)

Crítico para cualquier negocio en Ecuador que emita comprobantes electrónicos:

- **Emisión sin esperar al SRI**: se genera PDF provisional PENDIENTE y se encola; el cliente se va con su comprobante firmado en el mostrador.
- **Reintentos automáticos con backoff hasta 24 h**: si el SRI está caído, Vendex reintenta solo cada 2 min, 15 min o 1 h según la ocasión; no requiere intervención manual.
- **Distinción rechazo vs. caída**: si el SRI rechaza, se notifica de inmediato y no reencola (evita enviar comprobantes erróneos una y otra vez).
- **Modo contingencia**: durante caída prolongada del SRI, se pueden emitir Notas de Crédito, Débito y Guías con sustento pendiente.
- **Banner de estado y seguimiento SRI**: visibilidad clara de cuántos comprobantes esperan autorización y botón para forzar consulta inmediata.
- **RIDE y correo automático**: regeneración del RIDE autorizado y notificación al cliente por correo.
- **Email parametrizado por cliente**: cada instalación define su destinatario de alertas de contingencia.

**Para cerrar la venta:** el negocio nunca se detiene aunque el SRI falle; el cliente no espera y el contador no pierde facturas por caídas del servicio tributario.

---

### 🏅 Prioridad 4 — Control de inventario

Evita vender lo que no hay y saber exactamente qué hay en cada sucursal:

- **Stock en tiempo real por sucursal**: cada venta descanta stock; cada ingreso lo aumenta.
- **Producto temporal en factura**: alta de repuesto nuevo y venta simultánea, con descuento automático de stock.
- **Panel de stock negativo**: identifica productos con saldo bajo cero para priorizar su ingreso.
- **Entrada de mercadería de proveedores**: registro de compras con actualización de stock y crédito al proveedor.
- **Transferencias entre sucursales**: mueve inventario de una sede a otra validando disponibilidad.
- **Ajustes de inventario y ubicación física**: percheros/perchas para localizar productos en el almacén.
- **Historial de producto**: trazabilidad de entradas y salidas.

**Para cerrar la venta:** el dueño sabe qué se vende, qué se queda en bodega y cuándo reponer; evita pérdidas por stock inexistente y por rotación lenta.

---

## 3. Resumen del valor comercial de Vendex

| Dimensión | Qué ofrece Vendex |
|---|---|
| **Velocidad de venta** | Agente IA conversacional, producto temporal, edición de precio con doble clic y facturación sin esperas al SRI. |
| **Cumplimiento tributario (Ecuador)** | Facturación electrónica SRI completa, RIDE, retenciones, guías, notas de crédito/débito y contingencia de 24 h. |
| **Control del negocio** | Inventario por sucursal, stock negativo visible, transferencias, ajustes y análisis de rotación/márgenes. |
| **Inteligencia artificial** | Vetxi como asistente de ventas, analista de inventario y analista financiero con roles controlados por licencia. |
| **Continuidada operativa** | Modo offline, sincronización automática, respaldos cifrados y cold standby. |
| **Escalabilidad** | Multi-sucursal, multi-usuario con permisos granulares y API REST para integraciones. |

---

*Documento generado a partir del código fuente y documentación técnica del proyecto SysTagRep / Vendex (Java, JavaFX, PostgreSQL).*
