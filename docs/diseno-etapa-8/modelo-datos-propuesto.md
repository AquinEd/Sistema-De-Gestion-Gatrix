# Modelo de datos — observado y propuesto

Complemento del [diagnóstico](README.md). **A es estructura actual verificada en archivos; B es recomendación sin implementar.** No se conectó a una base. Fuente de autoridad: [SQL 01](../../scripts/01_instalacion_desde_cero.sql), contrastado con [entidades JPA](../../src/main/java/com/gatrix/sistemaGatrix/model/entity); datos de ejemplo en [SQL 02](../../scripts/02_datos_prueba.sql). Las referencias Fxx remiten al inventario del diagnóstico.

## A. Esquema actualmente implementado

### Inventario de las doce tablas

**HECHOS VERIFICADOS.** Todas las PK simples son INTEGER identity. Cliente, vehículo, empleado, usuario, servicio, método, orden, pago y comprobante usan GENERATED ALWAYS; producto y movimiento, BY DEFAULT. `detalle_orden` usa PK compuesta. Todas las FK actuales omiten ON DELETE CASCADE: rige NO ACTION por defecto; no asumir cascada JPA (no declarada en las asociaciones observadas).

En la tabla siguiente, `?` indica columna SQL nullable; las demás son NOT NULL, además de PK. No se omiten las columnas que afectan identidad, estado, importes, fechas o vínculo; los tamaños detallados permanecen en SQL 01.

| Tabla / entidad | PK; FK y cardinalidad | Columnas relevantes y restricciones |
|---|---|---|
| cliente / Cliente | `id_cliente`; padre 1:N vehículo y 1:N orden | nombre_razon(150), tipo_documento(3), nro_documento(15), telefono(15), correo(100)?; `uq_cliente_documento(tipo_documento,nro_documento)`; CHECK documento según DNI/RUC/CE, teléfono 9 dígitos empezando 9 |
| vehiculo / Vehiculo | `id_vehiculo`; `id_cliente` FK cliente N:1 | placa(10) UNIQUE `uq_vehiculo_placa`, marca(50), modelo(50)?, color(30)?, tipo_vehiculo(30)? |
| empleado / Empleado | `id_empleado`; padre de usuarios, órdenes en dos roles | dni(8) UNIQUE `uq_empleado_dni`, nombres(80), apellidos(80), cargo(20), activo BOOLEAN; CHECK DNI y cargo ADMINISTRADOR/RECEPCIONISTA/OPERARIO |
| usuario / Usuario | `id_usuario`; `id_empleado` FK UNIQUE → cada empleado 0..1 usuario | nombre_usuario(30) UNIQUE, clave_hash(255), activo, fecha_creacion TIMESTAMP default CURRENT_TIMESTAMP, ultimo_acceso TIMESTAMP?; CHECK usuario 4..30 ASCII letras/dígitos/`._-` |
| servicio / Servicio | `id_servicio`; N:M con orden a través de detalle | nombre(80) UNIQUE, descripcion(250)?, precio_base NUMERIC(10,2), duracion_estimada_minutos INTEGER, activo; CHECK precio ≥0 y duración >0 |
| metodo_pago / MetodoPago | `id_metodo`; 1:N pago | nombre(20) UNIQUE; SQL 01 carga cinco métodos, no un CHECK que limite para siempre a esos cinco |
| orden_atencion / OrdenAtencion | `id_orden`; `id_cliente`, `id_vehiculo`, `id_recepcionista`, `id_operario` FK obligatorias | ingreso TIMESTAMP default CURRENT_TIMESTAMP; estimada?, finalización?, entrega real? TIMESTAMP; estado(15) default REGISTRADA; observaciones(250)?; total NUMERIC(10,2) default 0, CHECK ≥0. Roles de empleado son dos N:1, sin UNIQUE |
| detalle_orden / DetalleOrden + DetalleOrdenId | PK `(id_orden,id_servicio)`; ambas FK obligatorias | cantidad SMALLINT CHECK >0, precio_aplicado NUMERIC(10,2) CHECK ≥0, subtotal NUMERIC(12,2) GENERATED STORED (`cantidad * precio_aplicado`); subtotal no declara NOT NULL explícito, aunque sus operandos sí. JPA `@EmbeddedId/@MapsId`, subtotal no insertable/actualizable |
| pago / Pago | `id_pago`; `id_orden` FK UNIQUE `uq_pago_orden`; `id_metodo` FK | fecha_hora TIMESTAMP default CURRENT_TIMESTAMP; monto NUMERIC(10,2) CHECK >0; estado_pago(12) default PENDIENTE, CHECK PENDIENTE/CONFIRMADO/ANULADO; nro_operacion(30)? **sin UNIQUE**. Orden 0..1 pago; método 1:N pago |
| comprobante / Comprobante | `id_comprobante`; `id_pago` FK UNIQUE `uq_comprobante_pago` | tipo(7) BOLETA/FACTURA, serie(4), numero INTEGER >0, fecha_emision TIMESTAMP default CURRENT_TIMESTAMP, monto_total NUMERIC(10,2)>0, instantanea BYTEA?; `uq_comprobante_numero(tipo,serie,numero)` |
| producto / Producto | `id_producto`; 1:N movimiento | nombre(120), categoria(60), stock INTEGER ≥0 default 0, minimo INTEGER ≥0 default 0, costo NUMERIC(12,2) ≥0 default 0, proveedor(120)?; índice UNIQUE `uq_producto_nombre_normalizado(lower(btrim(nombre)))` |
| movimiento_inventario / MovimientoInventario | `id_movimiento`; `id_producto` FK obligatoria | tipo(12) CHECK ENTRADA/SALIDA/AJUSTE; cantidad INTEGER CHECK >0; motivo(250)?; fecha_hora TIMESTAMP default CURRENT_TIMESTAMP. Sin orden/empleado/unidad asociados |

Nombres completos de fechas de orden: `fecha_hora_ingreso`, `fecha_hora_entrega_estimada`, `fecha_hora_finalizacion`, `fecha_hora_entrega_real`. CHECK `ck_v46_orden_atencion_estimada`: estimada nula o ≥ ingreso; `..._finalizacion`: nula o ≥ ingreso; `..._entrega`: nula o finalización no nula y entrega ≥ finalización. CHECK estado: REGISTRADA, EN_PROCESO, FINALIZADA, PAGADA, ENTREGADA. No existe CANCELADA, DEVUELTA ni REABIERTA (SQL 01, `EstadoOrden`).

Los CHECK de SQL 01 son la familia `ck_v46_*`; el [contrato estático](../../src/test/resources/schema/contrato-v46.properties) enumera nombres y huellas históricas. No ampliar/reemplazar ese contrato durante 8.0. En fases futuras deberá distinguir lo preservado de deltas de etapa 8, sin falsificar el V4.6 original.

Índices secundarios observados: `ix_vehiculo_cliente`, `ix_orden_cliente`, `ix_orden_vehiculo`, `ix_orden_recepcion`, `ix_orden_operario`, `ix_orden_fecha`, `ix_detalle_servicio`, `ix_pago_metodo`, `ix_pago_fecha`, `idx_movimiento_producto`; además de PK, UNIQUE e índice de nombre normalizado. No hay índice de participantes/receta/calidad/cierre porque esas tablas no existen.

### Diagrama ER actual (12 tablas)

**HECHO VERIFICADO.** Las asociaciones se derivan de las FK, incluyendo opcionalidad desde el padre. No representa clases auxiliares ni propuestas.

```mermaid
erDiagram
    cliente ||--o{ vehiculo : posee
    cliente ||--o{ orden_atencion : solicita
    vehiculo ||--o{ orden_atencion : recibe
    empleado ||--o| usuario : dispone
    empleado ||--o{ orden_atencion : recepciona
    empleado ||--o{ orden_atencion : operario_principal
    orden_atencion ||--o{ detalle_orden : contiene
    servicio ||--o{ detalle_orden : seleccionado
    orden_atencion ||--o| pago : cobro_unico
    metodo_pago ||--o{ pago : medio
    pago ||--o| comprobante : emision_unica
    producto ||--o{ movimiento_inventario : historial
```

Aunque el servicio exige al menos un detalle, la FK/PK no impone que toda orden tenga detalle: el diagrama refleja mínimo SQL 0, no una obligación inversa inexistente. Análogamente empleado puede no tener cuenta; toda cuenta sí tiene empleado. Orden y producto **no están relacionados actualmente**; servicio tampoco tiene FK a producto.

### Funciones y triggers actuales

| Trigger → función (SQL 01) | Momento / efecto | Implicación para etapa 8 |
|---|---|---|
| `trg_orden_valida` → `fn_validar_roles_orden` | BEFORE INSERT/UPDATE; valida cargos/activo al alta o cambiar cada FK; `FOR SHARE` sobre empleado | Mantener semántica histórica; añadir equipo no debe revalidar todos los históricos como nuevas asignaciones |
| `trg_orden_validar_ingreso` → `fn_validar_fecha_ingreso_orden` | BEFORE INSERT; no admite ingreso anterior a CURRENT_TIMESTAMP menos 1 minuto | Datos de prueba/convertidos no se pueden reinsertar como si fueran altas antiguas. No extender a UPDATE incidentalmente |
| `trg_detalle_total` → `fn_recalcular_total_orden` | AFTER INSERT/UPDATE/DELETE de detalle; bloquea padres por ID ascendente y recalcula SUM subtotal en comando posterior | No cambiar servicios/precios de órdenes pagadas/consumidas; sumar detalle desde reporte multiplica pagos si se hace join incorrecto |
| `trg_comprobante_valida` → `fn_validar_comprobante` | BEFORE INSERT/UPDATE; pago CONFIRMADO, `FOR SHARE` pago/orden/cliente, detalle no vacío e importes completos; FACTURA exige RUC 11 dígitos | Nuevos locks financieros deben analizar interacción, conservar BYTEA/identidad de comprobante y no acoplar exportación al commit |

No hay trigger de stock (Java lo actualiza), pago que cambie automáticamente orden a PAGADA, inmutabilidad general de pago/cierre ni comprobación SQL completa de entrega. Los checks de fechas no prueban que una PAGADA tenga pago ni que cliente de orden sea propietario de su vehículo. Esa coherencia la vigila `AtencionService.resolverVehiculo/verificarTitular` y la entrega/pago por servicios (F05/F11). Las FK por sí solas permiten combinar IDs válidos pero semánticamente ajenos; mantener estas validaciones en futuras entradas.

### JPA y limitaciones físicas observadas

- `OrdenAtencion` usa ManyToOne LAZY para cliente/vehículo/recepcionista/operario y OneToMany de detalles; `DetalleOrden` mapea subtotal generado como solo lectura. `Pago` y `Comprobante` usan OneToOne LAZY conforme a UNIQUE; `Usuario` usa OneToOne EAGER. No añadir ManyToMany directo si la asociación necesita atributos/historial.
- `Producto.stock/minimo` y `MovimientoInventario.cantidad` son Integer; `DetalleOrden.cantidad` Short. Las cantidades monetarias son BigDecimal. `@PrePersist` de Pago/Orden/Movimiento usa LocalDateTime.now cuando faltan fechas; servicios de Atención sí inyectan Clock (F04/F05/F10/F11). La propuesta temporal exige coherencia nueva sin asumir que toda fecha actual ya usa Clock.
- `Comprobante.instantanea` es nullable en SQL para legados, pero la entidad exige snapshot y fecha en `prePersist`, conserva bytes una vez y no actualiza la columna. Reexportar un reporte no debe crear otro comprobante (F14).
- No se observó `@Version` en estas entidades. Locks de orden/producto evitan carreras concretas, pero no comparan automáticamente el borrador antiguo con la versión actual (F05/F10; D01 en deudas).
- El margen de NUMERIC(10,2) es 8 enteros/2 decimales para total/pago; producto.costo tiene 10 enteros/2. SUM de muchos pagos puede exceder un importe individual: cierres/totales propuestos deben tener mayor precisión y validar antes de persistir.

## B. Estructura nueva propuesta

**RECOMENDACIONES.** Nombres/tipos son contrato de revisión, no DDL listo para ejecutar. Salvo indicación, nuevas PK identity INTEGER; relaciones con las doce tablas conservan sus tipos. Todas las FK nuevas son restrictivas al borrar (NO ACTION), con índice si son usadas para filtro/join y no están cubiertas por PK izquierda. Evitar cascadas de borrado hacia historia financiera, movimientos o inspecciones.

### NF-01 — Dos tablas relacionales

| Tabla propuesta | Columnas mínimas | Integridad/JPA recomendada |
|---|---|---|
| `consulta_orientacion` | id_consulta PK; id_orden FK NOT NULL UNIQUE; activa BOOLEAN NOT NULL; version_formulario INTEGER NOT NULL >0; version BIGINT NOT NULL ≥0; observaciones_manuales_previas TEXT?; creado_por FK empleado NOT NULL; actualizado_por FK empleado NOT NULL; fecha_creacion/fecha_actualizacion TIMESTAMP NOT NULL | Orden 0..1 consulta; entidad ConsultaOrientacion con OneToOne LAZY y `@Version`; autor de sesión, no del formulario |
| `consulta_respuesta` | id_consulta FK; codigo_pregunta VARCHAR(60); PK de ambas; texto_pregunta VARCHAR(250) NOT NULL; tipo_respuesta VARCHAR(15) NOT NULL; orden_visual INTEGER NOT NULL ≥0; respuesta_texto TEXT?; respuesta_boolean BOOLEAN?; respuesta_opcion VARCHAR(100)? | Entidad de asociación con EmbeddedId/MapsId; CHECK tipo TEXTO/BOOLEANO/OPCION y como máximo la columna compatible; campos obligatorios por versión validados en servicio; UNIQUE código impide pregunta duplicada |

Ampliar `orden_atencion.observaciones` a TEXT, JPA y límites UI/servicio coherentes. Límite funcional de respuesta y resumen debe fijarse (4 000 como propuesta inicial para resumen, no para cada columna indiscriminadamente). La consulta es estructura fuente mientras está activa; resumen derivado guarda también el texto manual previo. No guardar JSONB además de las respuestas como segunda fuente de verdad. Si se elige JSONB en revisión, sustituir respuestas por documento versionado y especificar validación/mapeo, no mantener ambos modelos sin necesidad.

Guardado por agregado de orden, lock padre, versión esperada y validación antes de escribir. Datos existentes: orden sin consulta conserva texto manual; no crear filas vacías para todos los lavados.

### NF-02B — Principal conservado y adicionales

| Tabla propuesta | Columnas | Integridad/JPA |
|---|---|---|
| `orden_participante` | id_orden FK, id_empleado FK, PK `(id_orden,id_empleado)`; fecha_asignacion TIMESTAMP NOT NULL; asignado_por FK empleado NOT NULL | OrdenAtencion 1:N OrdenParticipante; Empleado 1:N asociaciones; no ManyToMany opaco; índice `(id_empleado,id_orden)` para Mis Atenciones |

No cambiar `id_recepcionista` ni `id_operario`. Adicionales no contienen el principal. El servicio bloquea primero la orden y valida conjunto completo; principal y puente se guardan en una sola transacción. Para proteger también la regla entre tablas, proponer función de validación con **constraint triggers diferibles** sobre cambios de `id_operario` y puente, que al final comprueben que principal no figura como adicional. Los escritores del puente deben bloquear padre antes de cambiar filas (trigger BEFORE de puente o contrato equivalente de DB), para serializar cambios cruzados. Un simple CHECK de una fila no puede consultar otra tabla; no prometer esa garantía con CHECK. Probar cambio de principal que antes era adicional y reorganización dentro de una transacción.

Para nuevos miembros, validación de cargo OPERARIO/activo y bloqueo compartido de empleado como patrón de `fn_validar_roles_orden`; conservar asignaciones existentes si luego se desactiva/cambia cargo. La fecha/actor de asignación aporta rastro del vínculo conservado; no se propone historia completa de todas las reasignaciones eliminadas sin requisito. Si se necesita esa historia, acordar vigencia/revocación antes de programar.

### NF-02A — Unidad, receta, confirmación y movimiento

**DECISIÓN PENDIENTE bloqueante:** qué significa hoy una unidad de cada producto y cómo se compra/dosifica. El SQL y los nombres demo no permiten inferir que `stock=20` sean litros, botellas o mililitros. No realizar conversiones automáticas basadas en nombre/categoría.

Comparación de precisión:

| Modelo | Cambio | Evaluación |
|---|---|---|
| Entero en unidad base pequeña (ml/g/unidad) | Conserva Integer pero convierte saldos, mínimos, recetas, costos y presentación; habría que definir envase→base y controlar overflow | Válido si nunca hay fracciones de unidad base; no es automáticamente menor riesgo para históricos ambiguos |
| Decimal en unidad base fija (L/kg/unidad) | NUMERIC(14,3) y BigDecimal en stock, mínimo y movimiento; validación explícita de escala | **Recomendado** para dosificación y legibilidad; exige cambio coordinado de Almacén, no solo receta |

Propuesta mínima sin catálogo genérico de conversiones:

- `producto.unidad_medida VARCHAR(10) NOT NULL` con CHECK UNIDAD/L/KG; `tipo_producto VARCHAR(15) NOT NULL` con CHECK CONSUMIBLE/REUTILIZABLE. No deducir clasificación de `categoria`. Unidad inmutable después de movimientos, salvo procedimiento de conversión separado autorizado.
- `producto.stock`, `producto.minimo`, `movimiento_inventario.cantidad` pasan a NUMERIC(14,3); conservar ≥0 para saldos/mínimos y >0 para movimientos. Para UNIDAD exigir valores enteros; producto puede imponer CHECK local, movimiento/receta necesitan validar contra producto en servicio/trigger de unidad. No usar double ni redondear cantidades silenciosamente.
- `producto.costo NUMERIC(12,2)` se mantiene como costo por **unidad base definida**, no por envase ambiguo. Conversiones de costo/saldo de una base existente necesitan decisión por producto y validación de exactitud. Si se requiere mayor precisión del costo por base, es delta adicional pendiente, no asumir que dos decimales bastan para toda compra.
- No implementar tabla de unidades y conversiones universales ni convertir botellas/paquetes automáticamente. Un futuro envase comercial requeriría factor explícito y pruebas de reversibilidad.

| Tabla nueva | Columnas mínimas | Garantías |
|---|---|---|
| `servicio_insumo` | id_servicio FK + id_producto FK como PK; cantidad_estandar NUMERIC(14,3) NOT NULL >0; version BIGINT NOT NULL ≥0; activo BOOLEAN NOT NULL | Receta por unidad base del producto; solo consumibles; índice producto; JPA ServicioInsumo/ID con `@Version` o versión explícita de receta |
| `consumo_atencion` | id_consumo PK; id_orden FK UNIQUE NOT NULL; solicitud UUID UNIQUE NOT NULL; confirmado_por FK empleado NOT NULL; fecha_confirmacion TIMESTAMP NOT NULL; sin_consumo BOOLEAN NOT NULL; motivo_sin_consumo VARCHAR(250)? | Una confirmación por orden; existe solo confirmada, borrador en memoria. `sin_consumo=true` exige motivo y ningún movimiento; no inventar estados de orden |
| `consumo_atencion_detalle` | id_detalle_consumo PK; id_consumo FK NOT NULL; id_producto FK NOT NULL; UNIQUE `(id_consumo,id_producto)`; cantidad_prevista NUMERIC(14,3) NOT NULL ≥0; cantidad_real NUMERIC(14,3) NOT NULL ≥0; unidad_snapshot VARCHAR(10) NOT NULL; nombre_producto_snapshot VARCHAR(120) NOT NULL; costo_base_snapshot NUMERIC(12,2) NOT NULL ≥0; origen_prevision TEXT NOT NULL; motivo_desviacion VARCHAR(250)? | Una línea consolidada por producto, incluso extraordinario con previsto 0; snapshot del cálculo por servicio/cantidad/estándar como explicación acotada; no reconstruir previsto usando receta futura |

Ampliar `movimiento_inventario`: `id_detalle_consumo` FK nullable (manuales/legados no tienen), `registrado_por` FK empleado nullable solo para legados, `origen VARCHAR(20)` NOT NULL (MANUAL/APERTURA/CONSUMO/CORRECCION), `id_movimiento_origen` FK a movimiento nullable y `solicitud UUID` nullable para deduplicar correcciones. La relación formal orden→consumo→detalle→movimiento evita `id_orden` redundante potencialmente contradictorio en movimiento. Índices por detalle y corrección, UNIQUE solicitud no nula.

Proponer índice UNIQUE parcial sobre `id_detalle_consumo` para `origen='CONSUMO'` (una SALIDA inicial como máximo por detalle); CHECK origen CONSUMO implica detalle no nulo y tipo SALIDA; corrección requiere detalle, origen referenciado, motivo y actor. FK sola no prueba que el producto de movimiento sea el mismo del detalle: validar en servicio y trigger específico, o FK compuesta `(id_detalle_consumo,id_producto)` con clave única de soporte en detalle. **Recomendada FK compuesta** por simplicidad verificable. La misma regla rige devoluciones. No agregar trigger que actualice stock otra vez: el único escritor del saldo sigue siendo el dominio transaccional.

La cantidad real confirmada se conserva como snapshot. Cantidad efectiva posterior se obtiene de SALIDAS menos ENTRADAS correctivas vinculadas; no editar historia inicial. Cada corrección es solicitud idempotente separada, bloquea orden/consumo y productos, valida que devolución acumulada no exceda salidas y persiste motivo/fecha/actor. Un AJUSTE manual mantiene su significado de saldo absoluto y no sustituye compensaciones. Diferenciar costo de referencia de receta, costo confirmado y cualquier valoración futura; NF-04 no calcula rentabilidad desde estos campos.

**Locks/atomicidad propuestos:** orden → consumo → servicios de receta por ID ascendente → productos por ID ascendente → movimientos. Para obtener una receta coherente, confirmar mantiene lock compartido de los servicios y la configuración adquiere lock exclusivo de esos mismos padres antes de editar/insertar/desactivar sus líneas; bloquear solo líneas existentes no protege la ausencia de receta frente a una inserción concurrente. Comparar versión/huella del previsto mostrado con el snapshot recargado: si cambió, devolver a revisión antes de descontar. En consumo+finalización todo pertenece a una transacción; no REQUIRES_NEW por producto. El movimiento manual y edición de catálogo mantienen lock de producto sin adquirir orden/servicio después. Al borrar producto/servicio referenciados, rechazar o desactivar; no borrar historia en cascada.

### NF-03 — Criterios e intentos históricos

| Tabla nueva | Columnas mínimas | Garantías |
|---|---|---|
| `criterio_calidad` | id_criterio PK; codigo VARCHAR(60) NOT NULL UNIQUE; id_servicio FK nullable (nulo = global); texto VARCHAR(500) NOT NULL; version INTEGER NOT NULL >0; obligatorio BOOLEAN NOT NULL; orden_visual INTEGER NOT NULL ≥0; activo BOOLEAN NOT NULL | Criterios actuales/futuros; permitir solo un alcance por criterio. Código es único globalmente; no usar UNIQUE con servicio nullable esperando igualdad de NULL |
| `inspeccion_atencion` | id_inspeccion PK; id_orden FK NOT NULL; intento INTEGER NOT NULL >0; UNIQUE `(id_orden,intento)`; id_inspeccion_anterior FK nullable; inspector FK empleado NOT NULL; nombre_inspector_snapshot VARCHAR(170) NOT NULL; fecha_creacion TIMESTAMP NOT NULL; fecha_confirmacion TIMESTAMP?; estado VARCHAR(12) NOT NULL; version BIGINT NOT NULL ≥0; observaciones TEXT?; acciones_previas TEXT? | CHECK BORRADOR/APROBADA/OBSERVADA y correspondencia fecha/estado; índice UNIQUE parcial una BORRADOR por orden; anterior debe ser de misma orden y menor intento, validar con FK compuesta/servicio bajo lock; snapshot confirmado inmutable |
| `inspeccion_respuesta` | id_inspeccion FK + id_criterio FK PK; codigo/texto/version/obligatorio/orden_visual snapshot NOT NULL; id_servicio_snapshot FK nullable; resultado VARCHAR(12)?; observacion TEXT?; danos_detectados TEXT?; accion_correctiva TEXT?; responsable_accion FK empleado?; fecha_objetivo TIMESTAMP?; resolucion TEXT?; id_detalle_consumo FK? | CHECK resultado CONFORME/NO_CONFORME/NO_APLICA o nulo de borrador; servicio impone completitud al confirmar. El detalle de consumo, si está, debe pertenecer a la misma orden (FK compuesta con soporte o validación transaccional/trigger), no basta FK por ID |

JPA: CriterioCalidad, InspeccionAtencion (`@Version`), InspeccionRespuesta/ID con ManyToOne/MapsId; usar records de lectura. `version` de criterio registra edición del catálogo; la respuesta guarda una instantánea, por lo que no exige una tabla de versiones adicional. Servicio debe marcar catálogo inactivo en lugar de borrar si está referenciado.

Confirmar inspección bajo lock de orden, verificar BORRADOR/version/campos; SQL CHECK no consulta otras filas para comprobar todas las respuestas. Proponer trigger de cierre que valide completitud/estado si se exige garantía ante SQL externo y protección de UPDATE/DELETE de intentos/respuestas confirmados. La relación de aplicabilidad histórica, si calidad bloquea entrega, requiere columna nueva `orden_atencion.requiere_inspeccion BOOLEAN NOT NULL` con valor explícito al alta y falso para legados mediante procedimiento separado. Se decide antes de agregarla: no aprobar retroactividad por omisión. Tras inspección OBSERVADA, el intento nuevo referencia al anterior y conserva ambos; entrega consulta última inspección confirmada aplicable, además de rechazar borrador/reinspección pendiente según política aprobada.

### NF-04 y MF-02

**Sin tablas nuevas.** Reporte consultivo usa pago, método y orden. XLSX de empleados usa DTO de empleado/usuario ya autorizado. Proponer índice por `(estado_pago,fecha_hora,id_pago)` solo si medición/EXPLAIN en entorno autorizado lo justifica; `ix_pago_fecha` ya existe. No añadirlo por reflejo ni cachear reportes.

### T17 — Cierre diario y composición

| Tabla nueva | Columnas mínimas | Garantías |
|---|---|---|
| `cierre_caja` | id_cierre PK; fecha_operativa DATE UNIQUE NOT NULL; inicio/fin TIMESTAMP NOT NULL; zona VARCHAR(50) NOT NULL; responsable FK empleado NOT NULL; nombre_responsable_snapshot VARCHAR(170) NOT NULL; fecha_confirmacion TIMESTAMP NOT NULL; estado VARCHAR(12) NOT NULL; total NUMERIC(18,2) NOT NULL ≥0; cantidad_pagos INTEGER NOT NULL ≥0; solicitud UUID UNIQUE NOT NULL; fecha_anulacion TIMESTAMP?; anulado_por FK empleado?; motivo_anulacion VARCHAR(250)? | CHECK inicio < fin; inicio = medianoche fecha_operativa, fin = inicio + un día, zona America/Lima para esta política; CHECK estado CONFIRMADO/ANULADO y metadatos de anulación completos; fecha confirmación ≥ fin si solo días terminados. UNIQUE fecha se mantiene también al anular |
| `cierre_caja_pago` | id_cierre FK + id_pago FK PK; `id_pago UNIQUE`; id_orden_snapshot INTEGER NOT NULL; fecha_pago_snapshot TIMESTAMP NOT NULL; id_metodo FK NOT NULL; metodo_snapshot VARCHAR(20) NOT NULL; monto_snapshot NUMERIC(10,2) NOT NULL >0; estado_pago_snapshot VARCHAR(12) NOT NULL = CONFIRMADO; nro_operacion_snapshot VARCHAR(30)? | Evidencia por pago, sin cascada; FK pago impide borrar origen; monto/método/fecha del cierre son snapshot, no delegados a futuras lecturas de pago |

JPA CierreCaja y CierreCajaPago/ID, asociaciones LAZY, sin setters públicos de totales confirmados. Sin tabla de desglose: agrupar snapshot de detalles por ID/nombre de método; conservar nombre aunque cambie el catálogo. Total calculado dentro del dominio con BigDecimal y validación NUMERIC(18,2). Para integridad DB entre filas, proponer constraint trigger diferible de suma/count y verificación al confirmar; cada detalle debe coincidir con el pago confirmado en ese instante y estar en `[inicio,fin)`. Cabecera y detalle se insertan en una transacción. Una cabecera no puede «confirmarse» con cifra ingresada manualmente.

Inmutabilidad de cabecera/detalle confirmados debe imponerse por servicio y trigger (excepto transición autorizada a ANULADO con metadatos si se aprueba). ANULADO no libera detalles ni día para un segundo cierre; si se necesita reemplazo, habrá que diseñar revisiones y reconsiderar UNIQUE de pago expresamente. No almacenar PDF/XLSX ni ruta absoluta como fuente de totales.

Coordinación propuesta de cobro/cierre mediante advisory lock transaccional de día descrita en diagnóstico, no como garantía ya existente. Debe cubrir **todos los escritores autorizados de pago**; el diseño mínimo controla servicio, no protege por sí mismo SQL directo ejecutado por un propietario PostgreSQL. Si se necesita ese contrato en DB, un trigger sobre pago tendrá que adquirir la misma clave y rechazar días cerrados; evaluar con IT, sin duplicar actualización de estado/stock. UNIQUE/cabecera no elimina el problema de pagos fantasma por sí solo.

## Diagrama conceptual propuesto (solo ampliaciones)

**RECOMENDACIÓN.** Prefijo `p_` identifica tablas **nuevas propuestas**; nodos sin prefijo son tablas actuales. Este prefijo es visual, no parte del nombre SQL. Las doce tablas/relaciones actuales del diagrama A se conservan, salvo columnas ampliadas expresamente. Las líneas no muestran todas las FK de autoría/snapshots para mantener legibilidad; esas FK figuran en las tablas de diseño anteriores.

```mermaid
erDiagram
    orden_atencion ||--o| p_consulta_orientacion : consulta_opcional
    p_consulta_orientacion ||--o{ p_consulta_respuesta : estructura
    orden_atencion ||--o{ p_orden_participante : adicionales
    empleado ||--o{ p_orden_participante : participa
    servicio ||--o{ p_servicio_insumo : receta
    producto ||--o{ p_servicio_insumo : consumible
    orden_atencion ||--o| p_consumo_atencion : confirmacion_unica
    p_consumo_atencion ||--o{ p_consumo_atencion_detalle : previsto_real
    producto ||--o{ p_consumo_atencion_detalle : producto
    p_consumo_atencion_detalle o|--o{ movimiento_inventario : trazabilidad
    servicio o|--o{ p_criterio_calidad : especifico_o_global
    orden_atencion ||--o{ p_inspeccion_atencion : intentos
    empleado ||--o{ p_inspeccion_atencion : inspector
    p_inspeccion_atencion ||--o{ p_inspeccion_respuesta : snapshot
    p_criterio_calidad ||--o{ p_inspeccion_respuesta : origen
    p_consumo_atencion_detalle o|--o{ p_inspeccion_respuesta : desviacion
    empleado ||--o{ p_cierre_caja : responsable
    p_cierre_caja ||--o{ p_cierre_caja_pago : composicion
    pago ||--o| p_cierre_caja_pago : incluido_una_vez
    metodo_pago ||--o{ p_cierre_caja_pago : medio_snapshot
```

Son **11 tablas nuevas** en la recomendación completa: 2 Consulta + 1 participantes + 3 receta/consumo + 3 calidad + 2 cierre. Catálogos de preguntas NF-01, unidades/conversiones genéricas, tareas correctivas múltiples y tablas de reportes no se añaden sin nueva decisión. Las tablas de consumo y cierre no implican persistir borradores. Cardinalidad 0 de detalles permite consumo/cierre vacío según reglas funcionales explícitas.

## C. Instalación, datos sintéticos y conservación

**RECOMENDACIONES futuras, no realizadas.** Los dos SQL vigentes solo sirven para base NUEVA/VACÍA, como documentan README y 7D.2. Ninguna propuesta vuelve esos archivos una migración; en 8.0 permanecen byte a byte respecto a HEAD. No crear tercer SQL de migración ni ejecutar DDL aquí.

| Fase | Delta futuro en SQL 01 | Adaptación futura de SQL 02 | JPA y verificación futura |
|---|---|---|---|
| 8.1 T15/MF-02/NF-04 | Ninguno requerido; índice solo con evidencia posterior | Casos de pagos en bordes y estados se preparan como fixtures aislados, no forzar cambios innecesarios al demo de una sola carga | Sin entidades nuevas; DTO/proyecciones, cálculos con Clock; validate debe seguir pasando contra 12 tablas |
| 8.2 Consulta | Crear consulta/respuesta, FK/UNIQUE/checks; observaciones TEXT | Una orden abierta con consulta sintética y otra manual; código/version/textos consistentes; no activar en todas | Nuevas entidades, columna TEXT y límites coherentes; probar alta/lectura/edición y resumen, no solo validate |
| 8.3 equipo | Crear orden_participante e índices/triggers necesarios; conservar las dos FK actuales de orden | Añadir segundo operario a una orden y dejar otra sin adicionales; excluir principal; mantener cuentas históricas sintéticas | Entidad puente e IDs; consultas propias/empleado; validate más prueba de exclusión principal y rol nuevo/inactivo |
| 8.4 insumos | Columnas unidad/tipo en producto; NUMERIC(14,3) en saldo/mínimo/movimiento; receta/consumo/detalle y FK de movimiento; checks/índices | Clasificar explícitamente productos demo y unidad; mantener ENTRADA de apertura coherente; recetas conocidas, reusable sin consumo; consumos solo si se generan salidas y saldos correspondientes | Sustituir Integer por BigDecimal en toda la ruta afectada; entidades de asociación/consumo; validate más pruebas de escala, unidad, locks y rollback |
| 8.5 calidad | Crear catálogo/intentos/respuestas; checks/versiones/índices; marcador de aplicabilidad solo si se aprueba | Criterios globales/específicos y caso observado/reinspección sintéticos; no exigir calidad a toda orden demo cerrada sin snapshot | Entidades/ID/enum y snapshots; validate más historia inmutable y entrega condicionada si se decide |
| 8.6 cierre | Crear cierre/detalle y restricciones; protección de integridad acordada; coordinación financiera sin tabla adicional | Preferir generar cierre desde servicio en aceptación; si se agregan cierres SQL, fechas/pagos/snapshot deben concordar y no duplicarse; no cerrar automáticamente todos los días demo | Entidades financieras nuevas y DTO común; validate más concurrencia cobro/cierre, suma/detail e idempotencia |

Todos los deltas pueden incorporarse **a una base nueva** editando de forma coordinada SQL 01, SQL 02 cuando aplique y JPA en la fase autorizada, sin migración porque no hay datos previos que conservar. Después: ejecutar instalador completo y demo opcional en clúster/base nueva aislada autorizada, arrancar Hibernate con `ddl-auto=validate` y contrastar catálogos del sistema. Validate comprueba mapeo de tablas/columnas/tipos, **no certifica todos los CHECK, triggers, índices, invariantes entre filas o política histórica**; requieren contrato estático y pruebas PostgreSQL.

Para **conservar datos existentes** será necesario un trabajo separado aprobado: inventariar versión real de esquema y datos sin exponer información sensible; backup y ensayo de restauración; diseñar deltas y conciliación en copia aislada; resolver clasificación/unidades por producto, conservar principal/roles, observaciones y BYTEA; poblar adicionales solo si hay evidencia (no inventarlos), marcar legados de calidad y verificar pagos históricos; aplicar backfill y restricciones en orden validado; comparar conteos, totales, saldos y referencias; superar validate e IT; definir ventana, reversión/restauración y aceptación del propietario antes de aplicar al destino. La ausencia de consultas/consumos/inspecciones antiguas se registra como legado sin dato, no como confirmaciones ficticias. No ejecutar SQL 01 sobre una base con datos ni simular conservación borrando/reinsertando órdenes, lo que activaría validación de ingreso y rompería identidades.
