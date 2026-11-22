# Decisiones funcionales antes de programar

Complemento del [diagnóstico](README.md), [modelo](modelo-datos-propuesto.md) y [roadmap](roadmap.md). Ninguna recomendación de 8.0 se considera aprobada por ausencia de respuesta.

## Decisiones ya fijadas por el propietario

| ID | Decisión vigente | Consecuencia |
|---|---|---|
| Fijada-01 | 8.0 solo documentación y diagramas; revisión con propietario y ChatGPT antes de cambios productivos/BD | Sin Java/FXML/CSS/POM/SQL/migraciones, commit ni push en esta entrega |
| Fijada-02 | Consulta opcional para dudas/necesidades del vehículo | Lavado sencillo puede registrarse sin consulta; no convertirla en requisito universal |
| Fijada-03 | Seleccionar un servicio no equivale a consumir físicamente productos | Previsión no mueve stock; debe existir confirmación explícita del consumo |
| Fijada-04 | Cierre real persistente con período, responsable, totales, confirmación y estado | No basta cerrar el diálogo ni guardar un total global sin composición auditable |
| Fijada-05 | Cierre exportable a PDF o Excel con infraestructura NF-04 | Publicar archivo después del commit y permitir reexportación histórica |
| Fijada-06 | XLSX no sustituye automáticamente CSV; sin caché/refactor general | Mantener CSV y una infraestructura de exportación pequeña y concreta |

## Registro para revisión

**DECISIONES PENDIENTES.** La opción recomendada está justificada en el diagnóstico; se requiere validación funcional antes de programar su fase. «Bloquea» indica dependencia, no una solicitud para cambiar código ahora.

| ID / bloquea | Decisión | Recomendación inicial | Qué cambia si se elige otra opción |
|---|---|---|---|
| D8-01 / identificación de entrega | ¿HEAD auditado se denominará v0.1.0 y debe existir un tag remoto? | Revisar denominación; documentar HEAD exacto sin crear tags | La ausencia de tags locales no prueba inexistencia remota; etiquetado/publicación queda fuera de 8.0 |
| D8-02 / 8.1 | Zona de negocio y comienzo de semana | America/Lima, lunes; escribir y consultar con Clock de negocio explícito | Otra zona obliga a definir interpretación de TIMESTAMP existentes y límites, no solo cambiar etiquetas |
| D8-03 / 8.1 | PDF y distribución de bibliotecas/fuentes | PDFBox con licencia Apache 2.0 y avisos aplicables; confirmar versión en implementación | iText requiere evaluar AGPL/comercial; no se aprueba dependencia en 8.0 |
| D8-04 / 8.1 T15 | Pegado numérico mixto: normalizar fragmento o rechazar edición completa | Caracterizar actual y acordar rechazo de entradas monetarias ambiguas; no cambiar DNI cubierto sin fallo | `-5` o `1,5` normalizados por máscara de enteros pueden expresar intención distinta; se necesita requisito antes de llamarlo defecto |
| D8-05 / 8.1 MF-02 | Alcance de exportación de empleados | Misma lista filtrada y mismas columnas de CSV, con revalidación admin | Todas las filas o datos adicionales exigen una opción explícita y revisión de privacidad |
| D8-06 / 8.2 | Relacional frente a JSONB de Consulta | Dos tablas, sin editor de catálogo de preguntas inicialmente | JSONB requiere contrato de versión/esquema y mapeo/pruebas; catálogo editable exigiría diseño adicional |
| D8-07 / 8.2 | Preguntas, tipos, obligatoriedad y orientación | Códigos/versiones estables; solo respuestas aplicables, sin consulta obligatoria | Variantes libres por servicio/cliente podrían requerir catálogo/configuración persistente |
| D8-08 / 8.2 | Relación manual/consulta y límite de resumen | Conservar manual previo editable dentro del diálogo, resumen derivado solo lectura en padre, TEXT con límite funcional 4 000 sin truncar; desactivar restaura manual y conserva respuestas | Mantener VARCHAR(250) requiere un resumen estrictamente más breve aprobado y otra forma de consultar respuestas completas |
| D8-09 / 8.2 | Edición de Consulta después de finalizar | Seguir restricción actual: solo REGISTRADA/EN_PROCESO; después lectura | Corrección histórica requeriría versiones/auditoría independientes del guardado ordinario |
| D8-10 / 8.3 | Principal y cargos participantes | Conservar id_operario principal y tabla solo de operarios adicionales activos al asignar | Sustitución completa exige backfill de todas las órdenes y reescribir más consultas/triggers |
| D8-11 / 8.3 | ¿Quién puede finalizar desde Mis Atenciones? | Principal; adicionales consultan sus trabajos; recepción/admin siguen Atención | Cualquier participante requiere comprobar pertenencia vigente bajo lock y ampliar pruebas de autoridad |
| D8-12 / 8.3 | ¿Guardar toda historia de reasignaciones? | Conservar vínculos actuales y asignaciones que no cambian al desactivar; sin bitácora completa adicional | Auditoría completa exige vigencias/revocaciones y decidir quién sigue viendo una orden tras perder asignación |
| D8-13 / 8.4 | Unidades reales y clasificación por producto | L/KG/UNIDAD y NUMERIC(14,3), consumible/reutilizable explícitos; cantidad UNIDAD entera | Entero ml/g también viable, pero requiere conversión fiable de históricos/costos y límites de overflow |
| D8-14 / 8.4 | Momento del consumo físico y registro | Confirmación explícita de cantidades reales junto a finalizar, si se registra al terminar | Si los productos salen antes, confirmar al iniciar y finalizar sin nuevo descuento; afecta momento de disponibilidad y bloqueo de edición |
| D8-15 / 8.4 | Sin receta, consumo real cero y extraordinarios | Previsualización vacía permitida; confirmación sin consumo exige motivo; extraordinarios con motivo y permiso limitado | Bloquear toda finalización sin receta exigiría configurar primero todos los servicios y contemplar históricos/reutilizables |
| D8-16 / 8.4 | ¿Quién configura recetas y corrige/devolver consumo? | Configura administrador; consumo por actor autorizado de esa orden; correcciones admin u operario autorizado según política explícita | Recepción no tiene ALMACEN; ampliar acceso general rompería matriz actual. Necesita operación acotada, no bypass |
| D8-17 / 8.4 | Costos por unidad y tratamiento de existentes | Conservar costo por unidad base explícita y revisar escala 2; no convertir envases por nombre | Mayor precisión o factores de envase exigen columnas y reglas adicionales, ensayadas con saldos y valorización |
| D8-18 / 8.4+ | ¿Se requiere cancelar/reabrir órdenes? | No añadirlo en esta integración; estados actuales no lo permiten | Exige estado nuevo, transición/autorización, conservación de pagos/comprobantes y compensación física explícita de insumos |
| D8-19 / 8.5 | Criterios y cuándo N/A es aceptable | Catálogo global/específico, obligatorio por criterio y N/A con justificación cuando aplique | Si hay criterios críticos no dispensables, N/A o no conformidad impedirán aprobación según regla aprobada |
| D8-20 / 8.5 | Inspector y separación del equipo | Empleado activo con permiso específico; acordar si puede inspeccionar su propio trabajo | Exigir independencia requiere disponibilidad de otro empleado/cargo; no inventar cargo INSPECTOR sin decisión |
| D8-21 / 8.5 | ¿Calidad bloquea finalizar, cobrar o entregar? | Inspección posterior a finalizar; aprobar antes de entregar; pago conserva flujo actual | Calidad previa a finalizar cambia consumo+finalización y orden del trabajo; bloquear cobro cambia Finanzas |
| D8-22 / 8.5 | Aplicación a órdenes históricas y reinspección pendiente | Marcador de aplicabilidad al alta; legados sin exigencia retroactiva; no entregar con nueva inspección pendiente si es aplicable | Exigencia retroactiva necesita campaña/backfill y responsable; no fingir aprobaciones antiguas |
| D8-23 / 8.5 | Acciones correctivas simples vs seguimiento múltiple | Textos/empleado/fecha por respuesta, cierre inmutable y nuevo intento que documenta correcciones | Tareas múltiples con estado independiente justificarían tabla adicional y permisos propios |
| D8-24 / 8.6 | Período del cierre y alcance de caja | Una caja del negocio, cierre diario Lima de días terminados; desglose todos los medios | Turnos/rangos/cajas múltiples exigen exclusión de solapamientos y política de corte más amplia; el cierre ya no es solo UNIQUE fecha |
| D8-25 / 8.6 | Quién confirma/consulta/anula | Admin/recepción confirman y consultan; anulación solo admin si se aprueba | Solo admin para confirmar es viable con permiso de operación distinto del módulo Finanzas |
| D8-26 / 8.6 | Borrador/anulado/reemplazo | Borrador en memoria, CONFIRMADO persistente; no anulación inicial salvo necesidad aprobada | Si se admite ANULADO, preservar detalle/fecha ocupada; reemplazo requiere diseño de revisiones y pertenencia única de pagos |
| D8-27 / 8.6 | Pagos tardíos y retrofecha | Pago de orden antigua pertenece al día de cobro; rechazar fecha hacia cierre confirmado | Reapertura o ajuste del día abierto requiere rastro y reglas contables concretas; no mutar cierre histórico |
| D8-28 / 8.6 | Cierre de ingresos vs arqueo físico | Cierre de ingresos confirmados; efectivo separado en desglose | Fondo inicial, efectivo contado, egresos y diferencias de caja son otro requisito con estructura propia; no afirmar que existe arqueo real |
| D8-29 / antes de cualquier BD | ¿Base nueva o conservación de datos? | Bases nuevas para desarrollo académico y validate; conservar existentes solo con proyecto separado aprobado | Backup/restauración, conversión de unidades, backfill, ensayo y ventana deben resolverse antes de aplicar DDL al destino |

## Criterios mínimos para autorizar implementación

Revisar D8-02–05 antes de 8.1; D8-06–09 antes de 8.2; D8-10–12 antes de 8.3; D8-13–18 antes de 8.4; D8-19–23 antes de 8.5; D8-24–28 antes de 8.6. D8-29 se resuelve por separado si se desea actuar sobre una base con datos. La prioridad y el tamaño del alcance se pueden reducir aprobando un subconjunto coherente; no reducir las garantías de stock, permisos, pago/comprobante/entrega o composición del cierre.

La siguiente acción es **revisión de arquitectura**, no implementación automática. La etapa 8.0 queda preparada para discutir estos contratos con evidencia de archivos actuales y alternativas explícitas.
