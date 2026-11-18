# Comparación final: V4.6, mejoras posteriores e instalación académica

Comparación local de solo lectura con `git show a3e1b60:scripts/db/v4.6/01_creacion_desde_cero.sql`.
No se ejecutó SQL. 55/55 contratos estructurales cotejados, además de reflexión JPA sobre 79 columnas.
No se conserva otro instalador ni SQL histórico como fixture: las pruebas guardan hashes de definiciones.

## Deltas explícitos

| Elemento | Decisión y justificación |
|---|---|
| comprobante.instantanea | Añadida en CREATE TABLE: BYTEA nullable sin default, delta 7B.3 vigente; no relleno histórico |
| FK detalle_orden→orden_atencion | Conservada, retirado ON DELETE CASCADE por prohibición expresa; NO ACTION impide borrado del padre con detalles. No hay eliminación de órdenes en AtencionService |
| Guardas iniciales | Eliminadas las variables, marcadores y guardas de servidor/base/usuario/autorización. CREATE TABLE ordinario falla ante una tabla previa; transacción conserva atomicidad |
| Cuenta académica | Un empleado ADMINISTRADOR y su usuario activo; CTE RETURNING, BCrypt del PasswordEncoder real |
| Catálogos | Mismos cuatro servicios y cinco métodos, mismos nombres/precios/duraciones/descripciones |
| Datos opcionales | Cinco órdenes relacionadas y dos pagos, sin cabeceras/instantáneas de comprobante; no actualización de registros previos |

La comparación elimina únicamente comentarios/espacios, la columna bytea integrada y la acción de borrado retirada antes de comparar cuerpos de tabla.
Para funciones, CHECK, índices y eventos de trigger no hay delta semántico previsto; sus definiciones son iguales tras quitar comentarios/espacios.
Esta igualdad estática no certifica resolución ni comportamiento de PostgreSQL; la aceptación real permanece pendiente.

## Inventario cotejado

| Objeto | Resultado |
|---|---|
| `CHECK ck_v46_cliente_documento` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_cliente_telefono` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_comprobante_importe` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_comprobante_numero` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_comprobante_tipo` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_detalle_orden_cantidad` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_detalle_orden_precio` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_empleado_cargo` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_empleado_dni` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_movimiento_inventario_cantidad` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_movimiento_inventario_tipo` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_orden_atencion_entrega` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_orden_atencion_estado` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_orden_atencion_estimada` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_orden_atencion_finalizacion` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_orden_atencion_total` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_pago_estado` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_pago_monto` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_producto_costo` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_producto_minimo` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_producto_stock` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_servicio_duracion` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_servicio_precio` | Conservado; comparación satisfactoria |
| `CHECK ck_v46_usuario_nombre` | Conservado; comparación satisfactoria |
| `función fn_recalcular_total_orden` | Conservado; comparación satisfactoria |
| `función fn_validar_comprobante` | Conservado; comparación satisfactoria |
| `función fn_validar_fecha_ingreso_orden` | Conservado; comparación satisfactoria |
| `función fn_validar_roles_orden` | Conservado; comparación satisfactoria |
| `tabla cliente` | Conservado; comparación satisfactoria |
| `tabla comprobante` | Conservado; comparación satisfactoria |
| `tabla detalle_orden` | Conservado; comparación satisfactoria |
| `tabla empleado` | Conservado; comparación satisfactoria |
| `tabla metodo_pago` | Conservado; comparación satisfactoria |
| `tabla movimiento_inventario` | Conservado; comparación satisfactoria |
| `tabla orden_atencion` | Conservado; comparación satisfactoria |
| `tabla pago` | Conservado; comparación satisfactoria |
| `tabla producto` | Conservado; comparación satisfactoria |
| `tabla servicio` | Conservado; comparación satisfactoria |
| `tabla usuario` | Conservado; comparación satisfactoria |
| `tabla vehiculo` | Conservado; comparación satisfactoria |
| `trigger trg_comprobante_valida` | Conservado; comparación satisfactoria |
| `trigger trg_detalle_total` | Conservado; comparación satisfactoria |
| `trigger trg_orden_valida` | Conservado; comparación satisfactoria |
| `trigger trg_orden_validar_ingreso` | Conservado; comparación satisfactoria |
| `índice idx_movimiento_producto` | Conservado; comparación satisfactoria |
| `índice ix_detalle_servicio` | Conservado; comparación satisfactoria |
| `índice ix_orden_cliente` | Conservado; comparación satisfactoria |
| `índice ix_orden_fecha` | Conservado; comparación satisfactoria |
| `índice ix_orden_operario` | Conservado; comparación satisfactoria |
| `índice ix_orden_recepcion` | Conservado; comparación satisfactoria |
| `índice ix_orden_vehiculo` | Conservado; comparación satisfactoria |
| `índice ix_pago_fecha` | Conservado; comparación satisfactoria |
| `índice ix_pago_metodo` | Conservado; comparación satisfactoria |
| `índice ix_vehiculo_cliente` | Conservado; comparación satisfactoria |
| `índice uq_producto_nombre_normalizado` | Conservado; comparación satisfactoria |

## Elementos históricos excluidos

- fecha_hora_entrega y ck_orden_fechas del esquema inicial: obsoletos, sustituidos por cuatro fechas y tres CHECK temporales. V4.6 ya los excluía en creación nueva.
- Triggers originales anteriores a V4.6: no se reintroducen; se conservan las mejoras de roles activos/asignación histórica, locks de total y validación de pago/RUC.
- Entrada/Salida/Ajuste antiguos: no se crean; CHECK y enum vigentes usan ENTRADA/SALIDA/AJUSTE.
- Demos antiguas y claves/IDs presupuestos: sustituidos por fixture pequeño con RETURNING y hashes reales. Sin falsas instantáneas 7B.3.
- Migraciones, preflight y verificadores SQL separados: retirados por cambio expreso de alcance; no hay actualización automatizada de bases antiguas.
- Generadores Python antiguos: retirados junto con sus entradas y consumidores de tests. No quedan imports activos que dependan del histórico.
- DROP TRIGGER y OR REPLACE de paquetes históricos: no forman parte de la instalación académica nueva ni sustituyen objetos de una instalación previa.
- No se crea trigger de stock, tabla de numeración tributaria ni facturación SUNAT: Java mantiene stock/transacciones y numeración interna actuales.

Las doce PK, diez UNIQUE, doce FK, 24 CHECK y once índices explícitos permanecen. Subtotal GENERATED STORED, longitudes, precisión, nulabilidad y generación identity no cambian.
Las cuatro funciones y cuatro triggers conservan cuerpos/eventos. La acción NO ACTION del detalle es el único endurecimiento referencial documentado.
