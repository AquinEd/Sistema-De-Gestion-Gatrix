> EVIDENCIA HISTÓRICA V4.6. Rutas SQL retiradas; recuperables en Git a3e1b60. No seguir como instalación actual.

# Auditoría de discrepancias

Fuentes leídas: las 12 entidades JPA y sus enums/clave embebida, todos los repositorios, servicios de Atención/Pago/Comprobante/Exportación/Producto/Empleados/Autenticación, configuración BCrypt y `ddl-auto`, los dos SQL históricos del repositorio y los tres adjuntos del usuario. No se consultó el esquema desplegado.

| Tema | Histórico/adjuntos | Aplicación integrada / decisión | Tratamiento V4.6 |
| --- | --- | --- | --- |
| Fechas | Una `fecha_hora_entrega` con significado mezclado | Ingreso, estimada, finalización y entrega real separados | Crear las tres nuevas; conservar antigua y valores. Migrar mediante mapa explícito con evidencia. No deducir finalización de PAGADA ni entrega de ENTREGADA. |
| CHECK antiguo | `ck_orden_fechas` compara antigua con ingreso | Puede impedir editar ingreso aunque la estimación nueva sea correcta | Retirar solo esa definición exacta en paso 03, sustituida por tres CHECK nuevos. No borrar columna/vistas/dependencias. |
| Duración | DDL inicial sin duración; migración V4.5 usa IDs 1–4 | Campo INTEGER obligatorio positivo; cálculo desde catálogo recargado | Instalación: valores de catálogo por nombre. Migración: mapa id + nombre cotejado, solo NULL. No reasignar duraciones existentes. |
| Teléfono | Histórico nullable; servicio convierte vacío a NULL | JPA `nullable=false`; usuario eligió obligatorio | NOT NULL y formato local de nueve dígitos empezando en 9. Datos existentes deben obtenerse con evidencia. El formulario ya rechaza vacío; corregir el servicio y verificar la regresión del formulario en otro commit. |
| Roles | Trigger comprueba ambos cargos en toda actualización | Se conservan asignaciones históricas; nueva asignación requiere empleado activo | Corregir función antes de actualizar fechas en migración 02; validar solo las asignaciones realmente modificadas. |
| Total | Suma de subtotal después de cambios de detalle | Guardado reemplaza detalles; cantidad actual 1 por servicio | Ramas separadas por evento, recalcular ambos padres al mover detalle, locks de padres y nueva lectura tras bloqueo. No usar incremento sobre total preestablecido por Java. |
| Movimientos | `Entrada/Salida/Ajuste`; script posterior normaliza | Enum `ENTRADA/SALIDA/AJUSTE`; ajuste absoluto | Normalizar solo esos tres valores conocidos dentro de la transacción que reemplaza sus CHECK conocidos. Bloquear desconocidos. |
| Stock | Históricos mezclan stock inicial sin historial | Servicio escribe stock y movimiento conjuntamente | Sin trigger adicional de stock. DEMO comienza en cero y su historial reproduce el saldo final. Historia real no se reconstruye sin saldo inicial acreditado. |
| Producto | No declara índice normalizado en repositorio SQL histórico | Duplicado = `lower(trim(nombre))` | Detectar conflictos y bloquear, instalar índice exacto `lower(btrim(nombre))`; comprobar definición/validez/tabla/unicidad si el nombre ya existe. No colapsa espacios interiores ni elimina tildes. |
| Pago | Un pago único por orden, tres estados | Solo pago completo confirmado de FINALIZADA; no pagos parciales | Mantener PK/FK/UNIQUE y enums. Auditoría de importes/fechas/estados; no confirmar pendientes ni cambiar estados automáticamente. |
| Comprobante | FACTURA solo comprobaba tipo RUC | Servicio requiere RUC válido, pago confirmado y coincidencia con detalles | Trigger comprueba también número y montos. Sin tablas `comprobante_venta`/SUNAT. Las series BI01/FI01 son internas en servicio/DEMO, no una nueva regla tributaria. |
| Claves DEMO | Adjuntos copian hash del admin y dependen de ID 1 | BCrypt, claves no vacías/no solo espacios | Tres hashes nuevos suministrados por el operador; ninguna contraseña/hash real copiado ni semilla de cuentas en catálogo general. |
| Diagnóstico | Adjuntado como diagnóstico, pero incluye CREATE OR REPLACE, UPDATE y ROLLBACK | Diagnóstico debe ser solo lectura | Archivo nuevo `BEGIN READ ONLY`, solo SELECT y DO de informes. Un UPDATE con ROLLBACK sigue siendo una escritura y no se ejecutó. |
| `IF NOT EXISTS` | Puede ocultar índice/columna con definición distinta | Validación estricta y `ddl-auto=validate` | Contrato de tipos antes de ADD COLUMN; índice se compara por su definición. Restricciones V4.6 existentes detienen repetición de migración. |

## Base soportada para migrar

Debe tener las 12 tablas y todas las columnas del contrato antiguo, salvo duración y tres fechas nuevas que pueden faltar. Debe conservar PK/FK/UNIQUE equivalentes por columnas y relaciones. Preflight no asume nombres para esas claves. Tipos/longitudes incompatibles, tablas ausentes, subtotal no generado, checks/triggers no reconocidos o claves ausentes requieren una migración específica revisada; no se improvisan conversiones potencialmente destructivas.

No se conocen los valores actuales de duraciones, duplicados, pagos, constraints o triggers en la base del usuario. El éxito del arranque observado en otra tarea no valida este DDL nuevo ni acredita el índice normalizado.

## Decisiones que no se automatizan

1. Qué representa cada fecha antigua y cómo completar fechas ausentes. Se exige fuente verificable por orden; se conservan estados.
2. Qué producto prevalece si existen duplicados normalizados. No se borra, renombra ni fusiona un producto ni sus movimientos.
3. Cómo resolver diferencias entre totales, detalles, pagos y comprobantes. No cambiar importes para hacer pasar un CHECK.
4. Qué teléfono real falta o es inválido. El script no genera teléfonos para registros existentes.
5. Cómo adaptar tipos, claves y triggers de una base distinta del histórico reconocido.

Estas decisiones requieren revisión/autorización del dueño de los datos antes de ejecutar cualquier corrección individual. La entrega actual conserva los datos y se detiene en los casos pendientes; no ejecuta ni solicita autorizar una operación destructiva concreta inexistente.
