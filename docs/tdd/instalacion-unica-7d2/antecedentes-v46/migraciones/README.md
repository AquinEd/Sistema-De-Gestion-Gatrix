> EVIDENCIA HISTÓRICA V4.6. Rutas SQL retiradas; recuperables en Git a3e1b60. No seguir como instalación actual.

# Migrar una base histórica a V4.6

**Scripts preparados, no ejecutados.** No mezclar esta ruta con instalación nueva ni demos. Leer antes el README general (antecedente: `git show a3e1b60:scripts/db/v4.6/README.md`) y las discrepancias (antecedente: `git show a3e1b60:scripts/db/v4.6/DISCREPANCIAS.md`).

## Checklist previo

- [ ] Base objetivo y propietario confirmados; modificar `CAMBIAR_BASE_OBJETIVO` en cada copia local.
- [ ] Respaldo completo verificado. Ejemplo a cargo del operador: `pg_dump -Fc -d BASE_ELEGIDA -f respaldo-pre-v46.dump`; `pg_restore --list respaldo-pre-v46.dump` solo verifica el catálogo del archivo, no sustituye un ensayo de restauración autorizado.
- [ ] Aplicación cerrada, sin escritores ni tareas de fondo durante toda la secuencia.
- [ ] Guardar resultados del diagnóstico fuera de Git si contienen datos identificables.
- [ ] Tipos, claves, generación de subtotal, funciones, triggers e índices revisados.
- [ ] Sin duplicados normalizados de productos. Si los hay, detenerse: no hay un borrado/merge automático de registros.
- [ ] Preparar evidencia de duraciones faltantes, teléfonos y fechas históricas; no usar IDs 1–4 como identidad del servicio.
- [ ] Tener una estrategia de recuperación y ventana suficiente para locks/validación. `lock_timeout=10s`, `statement_timeout=120s`; ajustar tiempos solo tras estimar el volumen.

## Secuencia obligatoria

| Orden | Archivo | Precondición / efecto | Recuperación |
| --- | --- | --- | --- |
| 0 | `../00_diagnostico_previo.sql` | Solo lectura; incluye columnas antiguas/nuevas, funciones, triggers, restricciones, índices y dependencias de la fecha antigua | Sin cambios; si hay error de consulta, ROLLBACK y revisar compatibilidad |
| 1 | `00_preflight.sql` | Solo lectura; exige estructura histórica reconocida, claves validadas y ausencia de triggers no previstos/duplicados | No continuar si falla |
| 2 | `01_migracion_estructura.sql` | Repite controles, añade las cuatro columnas si faltan, sin defaults ficticios. Corrige función de roles antes de los UPDATE de fechas | Un error revierte ese archivo; después de COMMIT las columnas añadidas permanecen. No se ofrece DROP automático |
| 3 | `02_migracion_datos.sql` | Completar mapas temporales en copia revisada. Rellena solo NULL tras cotejar identidad y valores originales. Exige duraciones/teléfonos/historia mínima completos antes de COMMIT | Si falta evidencia, toda esta fase falla. Tras COMMIT la reversión requiere respaldo/mapa aprobado, no sobrescritura ciega |
| 4 | `03_funciones_triggers_indices.sql` | Repite contrato, bloquea escrituras, normaliza movimientos conocidos, verifica coherencia, establece NOT NULL/CHECK, índice único, índices de consulta y triggers | Todo el archivo es transaccional. Si falla un índice/check/lock, ROLLBACK conserva el estado de las fases anteriores |
| 5 | `04_verificacion_final.sql` | Solo lectura; contrato de columnas, claves, datos, NOT NULL, CHECK validados, índice exacto y triggers activos; muestra definiciones para cotejarlas | Ante discrepancias no abrir la aplicación; revisar o restaurar en entorno autorizado |
| 6 | Aplicación y pruebas | Hibernate validate y plan de aceptación en base de pruebas autorizada | Sin afirmar éxito solo por ausencia de errores de DDL |

Ejecutar cada archivo completo con psql `-X -v ON_ERROR_STOP=1 -d BASE_ELEGIDA -f RUTA` o desde Query Tool de pgAdmin. No ejecutar fragmentos de `comun/`. No envolver todos los scripts en otra transacción: cada uno posee su BEGIN/COMMIT. No reabrir la aplicación entre fases.

`00_preflight` pasa antes de rellenar datos, pero no asegura que 02/03 puedan completarse: los informes de nulos e historia deben revisarse previamente. Si la base ya tiene restricciones `ck_v46_*`, la ruta de migración se detiene para evitar una aplicación repetida o parcial; usar la verificación final y una revisión específica.

## Mapas del paso 02

Las tablas temporales `mapa_duracion`, `mapa_telefono`, `mapa_fechas` no son nuevas tablas de negocio y desaparecen al COMMIT. Sus INSERT están deliberadamente vacíos: no hay datos reales disponibles ni autorización para inventarlos.

- **Duración:** id persistido + nombre exacto + minutos positivos + evidencia. Si el valor ya existe y es distinto, se rechaza. Los valores 30/60/45/40 se ofrecen solo para el catálogo nuevo; no identifican por sí solos un servicio antiguo.
- **Teléfono:** id cliente + documento esperado + teléfono acreditado + evidencia. Solo rellena NULL. Un valor no nulo inválido debe corregirse mediante una decisión individual autorizada, no mediante truncamiento o relleno ficticio.
- **Fechas:** id orden + estado esperado + ingreso exacto + fecha antigua esperada + destinos propuestos + evidencia. Se cotejan timestamps completos; la columna antigua puede no existir y se considera NULL para el cotejo. Un destino existente distinto no se sobrescribe. Para entrega real el mapa debe incluir una finalización acreditada que no sea posterior.

Una estimación nula en una orden abierta sigue siendo válida. No se recalculan estimaciones históricas con duraciones actuales. Las órdenes cerradas sin evidencia de finalización/entrega bloquean la finalización de la migración: no se cambian sus estados para hacerlas pasar.

## Objetos antiguos y normalización

- `fecha_hora_entrega` se conserva, no se copia automáticamente y no se elimina. El diagnóstico muestra dependencias. Se retira únicamente `ck_orden_fechas` si su expresión es exactamente la histórica; las nuevas fechas tienen sus propios CHECK. Otra restricción que use la columna antigua detiene la fase 03.
- Solo `Entrada`, `Salida`, `Ajuste` pasan a mayúsculas. Se reemplazan únicamente los checks de tipo conocidos, dentro de la misma transacción y con tabla bloqueada. No cambia stock, cantidad ni motivo. Un CHECK adicional sobre `tipo` exige revisión; no se elimina automáticamente.
- Los CHECK `ck_v46_*` son aditivos respecto a otros checks antiguos compatibles. La migración no promete eliminar redundancias ni unificar nombres.
- El índice normalizado se crea si falta; si el nombre ya existe, se verifica tabla, expresión, unicidad, validez, disponibilidad y ausencia de filtro. No se usa `IF NOT EXISTS` como prueba de equivalencia.
- Las PK/FK/UNIQUE y tipos no reconocidos se rechazan; no se inventan ALTER TYPE, claves ni reconstrucciones de subtotal que puedan perder datos.
- No se modifica precio aplicado, pago, comprobante, total histórico ni credenciales. Las discrepancias se informan y bloquean.

## Recuperación y decisiones pendientes

La transacción protege cada archivo, **no** toda la secuencia de archivos ya confirmados. Tras un fallo posterior, conservar la aplicación cerrada y decidir entre completar la fase con datos revisados o restaurar el respaldo según el procedimiento autorizado. No ejecutar los históricos como supuesto rollback. No borrar columnas, tablas, movimientos, detalles ni pagos.

Queda pendiente la corrección de AtencionService para el teléfono obligatorio elegida por el usuario (el formulario ya lo valida). También debe ensayarse en PostgreSQL el efecto real de roles históricos, recálculo concurrente, bloqueo de entrega y exportación; el análisis estático no lo demuestra.
