# Etapa 4A — auditoría y validación de Almacén

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Fecha: 10/11/2026. Rama: `refactor/validaciones-formularios`.
HEAD inicial: `df4b86b6714b10f0f76fb09371697cfadd24918b`. Worktree inicialmente limpio.

## Matriz de auditoría

Estado observado antes de implementar. Se revisaron los controladores, sus FXML y los servicios correspondientes. No hay formularios independientes de cliente, vehículo, usuario o cambio de contraseña: los primeros están en Atención y la cuenta/clave se gestionan en Empleado. Perfil es de lectura.

| Formulario / controlador | Validación y utilidades actuales | Duplicación y ciclo de vida | Prioridad / decisión |
| --- | --- | --- | --- |
| Orden / `AtencionFormController` | `ValidationUtils`, `FormValidator`, sesión por apertura; obligatorios, documento según tipo, teléfono, fechas, estimación, selección de servicios; correo/color como advertencias. | Prototype; `observe`/`observeList`, cierre en `WINDOW_HIDDEN` y ante fallo de inicialización. Conserva validaciones independientes de servicio. | Baja: conservar las correcciones previas. |
| Cliente y vehículo / mismo controlador | Nombre, documento, placa y marca; máscaras compartidas; dependencias de documento revalidadas. | No hay otro formulario que migrar. Los límites de nombre/marca/observaciones del servicio no se reproducen completamente en la UI. | Revisión futura de mensajes/límites; no reescribir en 4A. |
| Nuevo/editar producto / `ProductoFormController` | Máscaras numéricas compartidas; longitud, enteros, costo y duplicados manuales al guardar. | Prototype; no tenía listeners manuales de validación ni realimentación reactiva. Formateadores no equivalen a validación de rango. Categoría/proveedor y signo también se verifican en servicio, con normalización distinta. | Alta: seleccionado para adoptar sesión visual sin cambiar aceptación ni mensajes. |
| Movimiento / `MovimientoInventarioController` | Máscara compartida; selección, entero positivo y motivo hasta 250 manuales. | Singleton con campos, callback y Stage reemplazados por cada carga FXML. Defecto de aislamiento demostrado. No tenía listeners manuales de validación. | Alta: seleccionado; prototype y sesión por apertura. |
| Pago / `PagoFormController` | Servicio valida orden, método, operación hasta 30 y estado; UI presenta error al pie. Cliente/importe son de lectura. | Singleton; listener manual de orden usa los campos del controlador, sin retiro explícito al cerrar. Riesgo similar al de Movimiento, pendiente de reproducción propia. | Media: siguiente candidato; no alterar el flujo de pagos en 4A. |
| Empleado y cuenta / `EmpleadoFormController` | Utilidades compartidas y sesión; DNI, nombres/apellidos, cargo, usuario y clave; clave vacía en edición conserva el hash. | Prototype; observación de cuenta mediante sesión y cierre en `WINDOW_HIDDEN`. Hay comprobaciones independientes de UI/servicio con propósitos distintos. | Baja: conservar el estándar existente. |
| Perfil / `PerfilController` | Solo etiquetas y acciones de cierre/salida; no hay campos editables. | Singleton; no instala listeners de validación. | Ninguna migración de validación necesaria. |
| Login / `LoginController` | Obligatorios manuales, autenticación en servicio; mensajes se limpian al escribir. | Prototype; listeners locales, enlace bidireccional de contraseña y animaciones/pausa sin limpieza explícita. No se demostró acumulación entre cargas. | Baja: revisar ciclo de animaciones por separado. |
| Comprobante / `BoletaInternaController` | Vista previa y exportación coordinadas con servicio; valida Boleta/Factura y RUC antes de exportar. | Prototype; listeners locales de tipo y altura de ventana; sin limpieza explícita. | Conservar las mejoras fusionadas de Word; evaluar limpieza en otra etapa. |
| Filtros de Almacén / `FiltrosAlmacenController` | Máscaras compartidas, formato decimal y comparación desde/hasta manuales. | Singleton, callback/ventana mutables; no listeners de validación. Máscara decimal duplicada con Producto. | Baja: compartir solo si se aborda este formulario en otra etapa. |
| Filtros generales, cierre de caja y finalizar servicio | `FiltrosController` y `CierreCajaController` son presentación/acciones; `FinalizarServicioController` confirma y delega al servicio. | Singleton con estado de diálogo; no validación reactiva de entradas que migrar. | Fuera de implementación, especialmente finalización (4D). |

La ausencia de una utilidad no basta para justificar una migración. Perfil/cierre de caja no ganan nada con una sesión. Atención y Empleado ya cumplen el patrón. El aislamiento de Movimiento y la corrección reactiva de errores en los dos seleccionados son mejoras funcionales; no se modificaron apariencia general, FXML, CSS ni rutas.

## Implementación y contratos preservados

- Se modifican únicamente dos formularios de producción: Producto y Movimiento. No se modifican servicios, entidades, SQL, permisos, stock, pagos, estados, Word, AlertManager ni atajos.
- Las reglas visuales quedan registradas en `FormValidationSession`, con el resultado de `FormValidator.validateAll()` antes de guardar. Se reutilizan `selected()`, `ValidationUtils.isPositive`, `isNonNegative` y las máscaras existentes. Nombre conserva `strip().isEmpty()` porque `notEmpty()` usa `trim()` y no tiene exactamente la misma semántica. No se agregan utilidades ni dependencias.
- Producto conserva nombre hasta 120, categoría hasta 60, proveedor opcional hasta 120 (tras `strip`), enteros no negativos dentro de `int` y costo no negativo con hasta diez enteros y dos decimales. Editar no valida/reenvía stock como saldo nuevo. La consulta de duplicados se conserva al guardar; no se ejecuta al escribir.
- Movimiento conserva la selección de tipo/producto, cantidad entera positiva y motivo opcional hasta 250 caracteres antes de normalizarlo. `leerCantidad()` sirve a la validación visual y al envío, conservando los mensajes distintos para formato inválido y cantidad no positiva.
- Se conserva el primer mensaje y su precedencia al guardar, incluida la comprobación conjunta de nombre/categoría de Producto. Los opcionales largos siguen siendo bloqueantes; no se convirtieron en advertencias. Los errores al pie y los avisos existentes permanecen para 4B/4D.
- Cada carga FXML obtiene su propio controlador prototype y su propia sesión mediante la fábrica Spring. Los listeners y temporizadores reactivos usan el debounce existente de 300 ms. La sesión se cierra de forma idempotente al guardar/cancelar y en `WINDOW_HIDDEN` para cierres externos. La reapertura de la aplicación carga un FXML y una sesión nuevos; no se reutiliza una sesión cerrada.
- Se evaluó compartir reglas UI/servicio: las normalizaciones, mensajes y límites no son completamente equivalentes. Se conserva el límite de servicio independiente y se reutilizan las reglas puras que ya existen; no se mueve lógica de negocio al controlador.

## Evidencia y ejecución

JDK efectivo: Eclipse Temurin **21.0.12.1**; Maven Wrapper **3.9.16**, JavaFX **21.0.6**. Los comandos usan `JAVA_HOME` local al proceso; no se modificó la configuración del equipo.

| Fase | Resultado real |
| --- | --- |
| Caracterización sobre producción original | 6 casos JavaFX + 8 casos existentes de servicio: **14/14**. |
| RED | `dosAperturasDeMovimientoNoCompartenControladorNiVentana`: **1 fallo** porque ambas cargas recibían exactamente el mismo controlador. |
| GREEN mínimo | Solo agregar `@Scope(PROTOTYPE)` a Movimiento: **1/1**. |
| Refactor inicial | Sesiones integradas y adaptación de fábrica simulada en regresión: **21/21**. |
| Focalizadas finales | **30/30**: 8 casos de formulario, 16 de servicio, 4 de regresión de formularios y 2 de sesión. |
| Compilación Java 21 | **BUILD SUCCESS**. |
| Regresión sin datasource | **292/292**, cero fallos, errores u omitidos dentro de la selección ejecutada. |

Los casos nuevos usan FXML real y `AnnotationConfigApplicationContext` limitado a los controladores, fábrica y configuración de validación; `FXMLLoader.setControllerFactory(context::getBean)`. Se prueban vacíos/espacios, límites y desbordamiento de enteros, pegado completo con caracteres inválidos, costo con coma, duplicados, edición sin stock, confirmación cancelada y nuevo intento. Se comprueba la corrección de estilos tras el debounce y tres aperturas por formulario con cancelación/cierre externo y timers pendientes que no vuelven a marcar campos. Los mocks verifican los datos entregados al servicio y las escrituras de repositorio; esto **no acredita persistencia PostgreSQL real**.

Los ocho casos adicionales de servicio son caracterización: el servicio permanece idéntico a HEAD. El primer intento de caracterización requirió corregir un dato sintético que duplicaba el nombre existente; ese fallo de fixture no se presenta como RED del producto.

No se ejecutaron `SistemaGatrixApplicationTests` ni `ProductoStockPostgresIT`: requieren un datasource/base aislada autorizada y no se preparó ni utilizó ninguna. Regresión ejecutada con exclusión explícita; no se ejecutaron migraciones. Véase [resumen histórico: ejecuciones.log](../cierre-academico-7f3/archivos-retirados.tsv) para comandos y resultados depurados.

El aislamiento Windows bloqueó la conexión local del agente Mockito (pipe de attach denegado); se repitieron las pruebas fuera del aislamiento con aprobación automática. La revisión rechazó inicialmente detener procesos sin evidencia completa; tras identificar sus comandos, se detuvieron solo Maven/Surefire/Attacher de esta tarea. La avería ambiental no se contabiliza como RED.

## Pendientes fuera del alcance

- **4B:** revisar los errores al pie y homogeneizar la presentación, preservando los mensajes funcionales.
- **4C / 4D / 4E:** mantener separadas las revisiones de atajos, alertas/finalización y eventual Bean Validation.
- Pago: reproducir el riesgo de reutilización del singleton y gestionar su listener de selección antes de migrarlo.
- Servicio de Producto: no comprueba explícitamente longitud de nombre ni precisión/escala del costo; Movimiento no comprueba longitud de motivo. Son brechas preexistentes respecto de la UI y los mapeos; requerirían pruebas RED propias y una decisión de alcance, sin depender de errores del motor de persistencia.
- Máscara numérica compartida: revisar pegado parcial. El filtro cambia `change.text` usando los dígitos de todo `controlNewText` sin ajustar el rango; puede duplicar contenido en ediciones intermedias. En esta etapa solo se caracterizó pegado completo y se conservó la utilidad, cuyo cambio afectaría más formularios.
- No se cambia la diferencia preexistente entre normalización de duplicados en UI (compacta espacios) y repositorio (`LOWER(TRIM(...))`), ni el pendiente del refresco durante el aviso de guardado.

Cambios listos para revisión, sin commit ni push. `git diff --check` sin incidencias.
