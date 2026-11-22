# Roadmap de integración de etapa 8

**RECOMENDACIÓN.** Se conserva el orden solicitado; se ajusta la secuencia interna y se explicitan puertas de decisión. El [diagnóstico](README.md) contiene evidencia Fxx de los componentes actuales; [modelo](modelo-datos-propuesto.md) especifica SQL/JPA y [matriz](matriz-impacto.md) identifica contratos C01–C08. No hay estimación de días sin resolver decisiones; complejidad describe esfuerzo relativo y superficie de regresión.

## Dependencias comprobadas y criterio de orden

- NF-04 puede realizarse sobre pago/método/orden actuales sin tablas nuevas (F11/F12); POI ya está disponible (F01). Conviene resolver primero períodos, DTO financiero y publicación para reutilizarlos en MF-02 y T17.
- T15 tiene cobertura parcial y sustancial en algunos campos: comenzar por caracterización, no reescribir todos los formatters. La precisión de insumos es una decisión de 8.4; no cambiar todo a decimal en 8.1.
- NF-01 se incorpora al agregado de guardado y descarte actual (F05/F07/F17). Es independiente del stock/equipo y permite probar la edición compuesta antes de otras ampliaciones.
- Equipo cambia lectura propia y autoridad en las dos rutas de finalización (F06/F08). Debe estabilizarse antes de que consumo/calidad usen identidad del participante.
- Insumos depende de unidades y ampliación de Almacén (F10), y se integra en finalizar. Calidad necesita poder consultar consumo real y sus desviaciones; por eso 8.4 precede a 8.5.
- Cierre depende de modelo financiero/exportación, no de Consulta/equipo/insumos. Su implementación podría adelantarse tras 8.1 si cambiara la prioridad académica; se mantiene en 8.6 para cerrar con regresión integral. Su política de períodos/concurrencia debe acordarse antes, no descubrirse al final.

```mermaid
flowchart LR
    A[8.0 revisión de arquitectura] --> B[8.1 períodos y exportadores]
    B --> C[8.2 consulta opcional]
    C --> D[8.3 equipo y permisos propios]
    D --> E[8.4 unidades y consumo confirmado]
    E --> F[8.5 calidad e historia]
    F --> G[8.6 cierre y regresión integral]
    B --> G
    U[Decidir unidades y momento de consumo] --> E
    Q[Decidir inspector y bloqueo de entrega] --> F
    T[Decidir día o turnos y pagos tardíos] --> G
```

Las flechas C→D y F→G representan secuencia de entrega y control de regresión, no FK obligatorias entre esas funcionalidades. No hay dependencia de datos que haga obligatorio guardar Consulta para asignar equipo o cerrar caja.

## Fases y entregables

### 8.0 — Diagnóstico y diseño (esta entrega)

- **Objetivo:** reconstrucción verificable de esquema/código y alternativas revisables, sin implementar.
- **Dependencias:** HEAD estable y permisos de lectura; diferencias entre denominación v0.1.0 y Git explicitadas.
- **Tablas/clases/FXML:** solo inspección F01–F20; ningún cambio.
- **Riesgo / complejidad / prioridad académica:** riesgo documental bajo, complejidad alta por auditoría transversal, prioridad bloqueante.
- **Automatización:** enlaces/rutas/métodos, coherencia de diagramas con SQL, diff --check y protección de archivos; sin RED ni suite funcional nueva.
- **Aceptación manual:** propietario y ChatGPT revisan alternativas y decisiones; esta revisión todavía no está aprobada.
- **Entregable:** cinco Markdown y diagramas Mermaid editables embebidos; ninguna migración ejecutable.

### 8.1 — Máscaras, XLSX y reportes financieros

- **Objetivo:** T15 con evidencia; NF-04 día/semana/mes/rango y MF-02 XLSX conservando CSV.
- **Dependencias:** aprobar período/zona, reglas de normalización numérica, biblioteca PDF y alcance de exportación. No depende de nuevas tablas.
- **Tablas:** lectura pago/metodo_pago/orden_atencion y empleado/usuario. SQL 01/02 sin cambios necesarios.
- **Clases/FXML:** F11/F12, PagoRepository, FinanzasController/finanzas.fxml; EmpleadosController/empleados.fxml y DTO EmpleadoVista; nuevos ReporteIngresosService/DTO y exportadores; F19/ProductoForm/Movimiento/FiltrosAlmacen solo para corrección demostrada de T15. Compartir publicación de archivos pequeña; no tocar emisión Word.
- **Secuencia interna:** caracterizar máscaras → contrato de período/consulta/DTO → exportador XLSX financiero y publicador → PDF → XLSX empleados. Se puede probar texto/estilos del XLSX empleado mientras se decide PDF.
- **Riesgo:** medio (zonas, joins, filtros, archivo y permiso revocado); **complejidad:** alta por dos formatos/asincronía; T15 focal baja/media; **prioridad académica:** alta por entregables visibles reutilizables.
- **Automatización:** C05/C07/C08, montos BigDecimal exactos, igualdad de totales PDF/XLSX, permisos vigentes, publicación fallida y FX/JAR; caracterización no presentada como RED si ya pasa.
- **Aceptación manual:** pegar/reemplazar numéricos; abrir CSV/XLSX/PDF con los mismos filtros; comparar períodos y métodos con pagos sintéticos conocidos; revisar páginas y carpeta de destino.
- **Entregable:** consultas/exportaciones sin persistencia nueva y matriz T15 cerrada solo sobre casos ensayados; evidencia nueva resumida y salidas en target.

### 8.2 — Consulta y Orientación

- **Objetivo:** diálogo opcional y consulta estructurada con resumen/manual previo, edición y cancelación seguras.
- **Dependencias:** aprobar alternativa relacional, preguntas/versiones, límites del resumen y desactivación. Infraestructura F17–F19 ya existe; no depende funcionalmente de NF-04.
- **Tablas:** nuevas consulta_orientacion/respuesta; ampliar observaciones de orden.
- **Clases/FXML:** AtencionService.guardarOrden, AtencionFormController/atencion-form.fxml; entidades/repositorios/servicio Consulta; diálogo nuevo consulta-orientacion.fxml y controlador prototype.
- **Riesgo:** medio/alto (estado del formulario y atomicidad); **complejidad:** media; **prioridad académica:** alta de orientación al cliente.
- **Automatización:** C01; guardar/cancelar/subdiálogo, versión obsoleta, rollback y longitudes; instalación nueva + validate de sus columnas, FXML/JAR y autorizaciones.
- **Aceptación manual:** alta sencilla sin consulta, consulta compleja, editar registrada, cancelar y cerrar sin perder manual previo ni respuestas anteriores.
- **Entregable:** consulta opcional integrada al mismo guardado, sin persistir borradores al abrir diálogos.

### 8.3 — Asignación de varios empleados

- **Objetivo:** conservar principal y permitir adicionales con acceso propio sin duplicados.
- **Dependencias:** decidir quién participa/finaliza y si se requiere historia de reasignaciones. Estabilizar guardado del formulario de 8.2 antes de añadir selección múltiple.
- **Tablas:** orden_participante nueva; conservar orden_atencion/empleado y FK originales.
- **Clases/FXML:** AtencionService/AtencionForm; MisAtencionesService/Controller, TrabajosAsignadosRepository; OrdenAtencionRepository y ficha de EmpleadoGestionService; atencion-form, atencion y mis-atenciones, ficha Empleados si muestra equipo.
- **Riesgo:** alto por autoridad de finalización y lecturas; **complejidad:** alta; **prioridad académica:** alta de trabajo en equipo.
- **Automatización:** C02 y matriz de permisos; SQL duplicados/exclusión principal, actor reasignado concurrentemente, catálogo activo/histórico, selección obsoleta y recuentos sin multiplicación; validate e historia sin puente.
- **Aceptación manual:** dos operarios y un tercero ajeno, desactivar/cambiar cargo, consultar histórico; verificar principal/adicional al finalizar.
- **Entregable:** N:M adicional con permisos acotados y órdenes históricas funcionales sin backfill inventado.

### 8.4 — Insumos por servicio y consumo real

- **Objetivo:** receta → previsto → confirmación explícita real → stock/historial atómicos y trazables.
- **Dependencias:** unidad/escala por producto, costo por unidad, momento de consumo, autoridad de correcciones; 8.3 para equipo; política preliminar de calidad si se relaciona con finalización.
- **Tablas:** producto y movimiento ampliados; servicio_insumo, consumo_atencion y detalle nuevos; detalle_orden/orden como fuentes. No introducir cancelación/reapertura implícitas.
- **Clases/FXML:** Producto/Movimiento y repositorios/proyecciones; ProductoService; ruta completa Almacén/ProductoForm/Movimiento/Filtros/Historial/Notificaciones; finalización Atención/MisAtenciones; nuevos servicios/entidades/diálogos servicio-insumos.fxml y consumo-atencion.fxml.
- **Secuencia interna obligatoria:** inventario de unidad histórica y decisión → contrato decimal SQL/JPA/validaciones → regresión Almacén y migración separada si se conserva base → configurar receta → previsualizar sin stock → confirmar/idempotencia → integrar finalizar → correcciones explícitas.
- **Riesgo:** muy alto por stock y concurrencia; **complejidad:** muy alta; **prioridad académica:** alta por integración operativa, con mayor coste de validación.
- **Automatización:** C03; más dos sesiones PostgreSQL para locks/rollback/doble envío, exactitud decimal, permisos de recepción sin listado Almacén, stock bajo dashboard/notificaciones y conversión de fixtures; validate más contrato de restricciones.
- **Aceptación manual:** dos servicios comparten insumo, previo sin descuento, cantidad real distinta con motivo, sin receta, insuficiencia sin parciales, movimiento automático visible por orden y devolución trazable.
- **Entregable:** consumo confirmado una sola vez y evidencia de stock/historial; procedimiento de conservación de datos separado y aprobado si se necesita.

### 8.5 — Inspección de calidad

- **Objetivo:** criterios globales/específicos, resultados, daños, acciones y reinspección con historia.
- **Dependencias:** 8.4 para observar consumo real; decisiones de inspector, N/A, aplicación a legados y condición de entrega/finalización.
- **Tablas:** criterio_calidad, inspeccion_atencion y respuesta; marcador de aplicabilidad en orden solo si se aprueba bloqueo.
- **Clases/FXML:** entidades/repositorios/InspeccionCalidadService nuevos; AtencionController/atencion.fxml; InspeccionCalidadController/inspeccion-calidad.fxml, configuración CriterioCalidadController/criterios-calidad.fxml; AtencionService.entregarOrden si corresponde. No cambiar PagoService por defecto.
- **Riesgo:** alto por congelación histórica y entrega; **complejidad:** alta; **prioridad académica:** alta para gestión de calidad, sin afirmación de certificación.
- **Automatización:** C04; snapshot de catálogo y nuevos servicios, intentos, respuesta obligatoria/N/A, inmutabilidad, FK de desviación de la misma orden, entrega concurrente y excepciones históricas; FXML/JAR y validate.
- **Aceptación manual:** inspección aprobada/observada, acción y reinspección; daño vs contexto de recepción; bloqueo solo donde esté aprobado; consulta íntegra tras cambiar catálogo.
- **Entregable:** inspección auditable con política de salida aprobada, sin borrar no conformidades previas.

### 8.6 — Cierre persistente y regresión integral

- **Objetivo:** T17 confirma período/responsable/total/composición/estado y exporta/reexporta PDF/XLSX, más regresión de la etapa completa.
- **Dependencias:** 8.1 DTO financiero/publicación; política de día/turnos, tardíos/anulación, permisos de confirmar; fases 8.2–8.5 estabilizadas para regresión general.
- **Tablas:** cierre_caja/cierre_caja_pago; pago se coordina con cierre; sin tabla de reporte.
- **Clases/FXML:** CierreCajaService/Repository/entidades nuevos, PagoService.registrarPago, PagoRepository; FinanzasController/finanzas.fxml, CierreCajaController/cierre-caja.fxml prototype, acceso de historial; exportadores de 8.1.
- **Riesgo:** muy alto en concurrencia e inmutabilidad financiera; **complejidad:** alta para cierre, muy alta al incluir regresión integral; **prioridad académica:** obligatoria por decisión funcional del propietario.
- **Automatización:** C06 y todos C01–C08; día único/medio/detalle, commit antes de archivo, cobros concurrentes, recuperación por solicitud, lecturas con permisos, stock/atención/pago/comprobante/entrega, FXML/JAR y clúster efímero/validate autorizados. Sin sumar resultados históricos.
- **Aceptación manual:** instalación íntegra nueva con SQL 01/02, recorrido por tres cargos, fin de flujo atención-consumo-calidad-pago-entrega, cierre de día terminado y reexportación, documentos en lectores reales y JAR en equipo destino; recuperar pendientes D07/D12 explícitamente.
- **Entregable:** cierre auditable persistido y reporte histórico estable; informe de regresión con ejecución nueva, limitaciones y aceptación humana separadas.

## Puerta de salida por fase

Cada implementación autorizada entrega diff focal, comandos/resultados reales, decisión SQL/JPA y prueba de validate cuando haya esquema, regresión apropiada, aceptación manual pendiente o realizada y deudas restantes. Cambios de esquema en una base con datos requieren autorización/procedimiento independiente; aprobar el diseño no equivale a permitir DDL sobre cualquier base. No añadir caché, infraestructura genérica o refactors de todo el proyecto como prerrequisito.
