# Deudas, riesgos y límites para la aceptación académica

Registro 7F.3. No se implementan estas propuestas en esta etapa. El propietario
y ChatGPT decidirán después de la revisión global qué resolver y qué aceptar.
Una deuda o riesgo descrito no equivale a un defecto reproducido en esta sesión.
ALTA prioriza aceptación/consistencia; MEDIA, capacidad y experiencia; BAJA,
mejoras condicionadas a una necesidad demostrada.

| ID / prioridad | Estado y evidencia verificable | Evaluación futura propuesta |
|---|---|---|
| D01 ALTA | Limitación conocida: dos formularios antiguos pueden sobrescribir campos de catálogo. `ProductoService.guardarProducto` bloquea y conserva stock pero no compara versión de catálogo; [7A.4](tdd/catalogo-edicion-obsoleta-7a4/README.md). No es pérdida de stock demostrada. | Reproducir edición contra edición; evaluar versión optimista/conflicto explícito. |
| D02 MEDIA | Riesgo de crecimiento: `PagoService.listarPagos`, `ProductoService.listarProductos` y filtros locales cargan listas completas; [7E.1](tdd/consultas-rendimiento-7e1/README.md), mediciones N=20/200 de [7F.1](tdd/regresion-integral-7f1/README.md). | Medir volúmenes representativos; evaluar paginación/proyecciones antes de caché. |
| D03 MEDIA | Cobertura de rendimiento parcial: Atención, movimientos/pagos, formularios/cuentas de empleados, CSV, cierre de caja, historial y autorización/notificaciones en navegación tienen operaciones no medidas; coste local de tablas/gráficos/filtros sin caracterizar. [7E.2, riesgos](tdd/javafx-hilo-interfaz-7e2/README.md). | Medir hilo FX y latencia por operación; ampliar asincronía solo con evidencia. |
| D04 ALTA | Riesgo no ensayado: conexión lenta, timeout real y caída durante commit. Dobles prueban presentación, no desenlace físico; [7F.2](tdd/errores-registros-7f2/README.md). | Diseñar ensayo autorizado con clúster/red aislados y límites JDBC; observar commit real sin datos operativos. |
| D05 ALTA | Limitación: resultado de escritura incierto se protege en memoria, sin recuperación persistente ni clave de idempotencia después de reiniciar; [7F.2](tdd/errores-registros-7f2/README.md). | Evaluar reconciliación por identificador y deduplicación; verificar el registro antes de repetir desde otra apertura. |
| D06 MEDIA | Atención usa ingreso en Hoy/Semana/Mes; sin consulta histórica/rango personalizado. Paginación por offset puede repetir/omitir posiciones si cambian filas entre consultas; [5C](tdd/atencion-filtros-periodo-5c/ajustes-cabeceras-busqueda/README.md). | Definir necesidad docente/operativa; evaluar rango y cursor si se requiere recorrido estable. |
| D07 ALTA | Aceptación pendiente: instalación manual mediante pgAdmin, recorrido por cargos, Word en procesador real y arranque exitoso fuera del repositorio en otro Windows. [7F.1](tdd/regresion-integral-7f1/README.md), [7F.3](tdd/cierre-academico-7f3/README.md). | Ejecutar checklist en base NUEVA/VACÍA y equipo de destino; registrar versión, resultado y responsable. |
| D08 MEDIA | Distribución depende de Java 21 y PostgreSQL instalados/accesibles; solo JAR, sin EXE/MSI ni runtime integrado. [README](../README.md). | Evaluar requisitos del destino; cualquier instalador requiere autorización y aceptación separada. |
| D09 MEDIA | Síntoma pendiente de aislar: consulta/refresco de Almacén percibido durante alerta de producto. `ProductoFormController` consulta duplicados y el callback de guardado actualiza; [AGENTS](../AGENTS.md). No se reproduce aquí ni se atribuye causa. | Instrumentar secuencia con datos sintéticos y medir durante alerta; decidir si existe defecto. |
| D10 MEDIA | Cancelar una lectura no garantiza interrumpir JDBC; `FxExecutor.close()` espera trabajos sin plazo global. [7E.2](tdd/javafx-hilo-interfaz-7e2/README.md), código `util.concurrent`. | Ensayar I/O detenido y salida con límites reales; conservar confirmación de escrituras. |
| D11 MEDIA | Cuentas académicas conocidas; no se obliga al cambio inicial de contraseña. SQL 01/02 y [README](../README.md). | Cambiar claves antes de cualquier uso fuera de laboratorio; evaluar política de credenciales si cambia el alcance. |
| D12 MEDIA | Pruebas JavaFX con dobles y tamaño limitado no cubren todo DPI, monitores, permisos de filesystem o archivo Word abierto en otro Windows. [7F.2](tdd/errores-registros-7f2/README.md). | Aceptación humana con escalado, fuentes y carpetas del destino. |
| D13 BAJA | Decisión deliberada: 7E.3 cerrada sin caché porque no se midió beneficio suficiente; [7F.1](tdd/regresion-integral-7f1/README.md). | Reabrir únicamente con medición y diseño de invalidación/permisos. |
| D14 BAJA | Fuera de alcance: emisión tributaria electrónica SUNAT; el DOCX es comprobante interno. [7B.3](tdd/comprobantes-historico-7b3/README.md). | Proyecto independiente si se solicita integración tributaria. |
| D15 MEDIA | Límite de diagnóstico seguro: mensajes nuevos de validación deben evitar datos sensibles; otras entidades tienen toString con datos personales, sin uso de logging encontrado en 7F.2. Si falla el sistema de alertas puede faltar el aviso, quedando diagnóstico seguro. [7F.2](tdd/errores-registros-7f2/README.md). | Revisar nuevos puntos de log/validación y probar fallos de presentación sin habilitar trazas con datos reales. |
| D16 BAJA | Advertencias de compilación por API JavaFX obsoleta (`HistorialProductoController`) y operaciones no comprobadas (`FinanzasController`), observadas en compile 7F.3. | Revisar tipos/API en una tarea separada con regresión; no eliminar funcionalidad para silenciar avisos. |
| D17 MEDIA | Revisión de tamaño de modales 8.1D: Pago, Cierre de caja y Reportes adoptan tamaño por contenido y tarjeta sin estiramiento. El resto conserva su viewport anterior; inventario en [8.1D](tdd/reportes-exportaciones-8-1/README.md). Filtros, Empleado, Movimiento y Producto tienen tarjeta sin máximo de alto preferido; Atención, Historial, Notificaciones y Boleta tienen tamaños o desplazamiento propios. No se declara corregida su presentación normal/maximizada. | Revisar cada vista con errores visibles, tablas, scroll y descarte; decidir adopción del opt-in de DialogManager o mantener overlay completo. Ensayar DPI y pantallas pequeñas antes de ampliar la política. No cambiar globalmente el tamaño de formularios grandes. |

No se abrió un defecto nuevo de reglas de negocio en 7F.3. D-7F3-01 (alerta de
arranque con propietario sin Scene) sí se reprodujo y corrigió: RED 1/1 fallido,
GREEN focal 28/28 y regresión final 920/920, más arranque externo sin conexión
con salida 0. El detalle está en [7F.3](tdd/cierre-academico-7f3/README.md).
Los pendientes de distribución son condiciones de aceptación, no comprobaciones hechas en otro
ordenador. El arnés PostgreSQL de 7F.1 permite únicamente sus ramas autorizadas;
esta etapa no evade esa guarda para completar una casilla.
