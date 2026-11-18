> NOTA HISTÓRICA 7D.2: las rutas antiguas de scripts citadas aquí se retiraron del árbol actual.
> Se recuperan con `git show a3e1b60:RUTA`. Este informe conserva resultados de su etapa;
> sus comandos ya no son instrucciones de instalación vigentes. Consultar el README principal
> para los dos SQL académicos actuales. No existe actualización automatizada de bases antiguas.

# Inventario de scripts y propuesta 7D.2

Inventario del 18/11/2026. Había **38 archivos versionados** en `scripts/` al
iniciar. 7D.1 añade `scripts/README.md` y dos SQL en `db/7d1/`: **41 archivos**
en total. No se elimina ni regenera ningún archivo. Rutas de la tabla relativas
a `scripts/`.

| Archivo exacto | Clase / función | Decisión propuesta para 7D.2 |
|---|---|---|
| `README.md` | Índice actual de rutas | Actualizar al instalador canónico |
| `script-inicial-prueba.sql` | Esquema histórico completo + semillas + actualizaciones; no equivalente al actual | Archivar como fixture histórico; retirar de rutas de instalación solo después de desacoplar el generador |
| `V4_5_duracion_servicios.sql` | Migración histórica de duración; rellena IDs 1–4 | Conservar historia; sustituir su recomendación de ejecución por mapa revisado V4.6; no eliminar sin alternativa |
| `db/7b3/01_instantanea_comprobante.sql` | Migración aditiva para bases existentes | Conservar; incorporar columna al instalador nuevo |
| `db/7d1/00_preflight.sql` | Diagnóstico de solo lectura, nuevo | Conservar |
| `db/7d1/01_retirar_fecha_hora_entrega.sql` | Propuesta de retirada condicionada, nueva | Conservar separada, nunca incluir en instalación nueva |
| `db/v4.6/00_diagnostico_previo.sql` | Diagnóstico de estructura/datos | Conservar o sustituir por verificador con cobertura equivalente demostrada |
| `db/v4.6/01_creacion_desde_cero.sql` | Instalador mantenido V4.6 | Base del nuevo `scripts/01_instalacion_desde_cero.sql`; archivar versión anterior tras verificar equivalencia |
| `db/v4.6/02_datos_catalogos.sql` | Catálogos nuevos | Proponer integrar solo estos catálogos en la transacción del instalador canónico |
| `db/v4.6/03_demo_pequena.sql` | Datos sintéticos pequeños | Mantener opcional, fuera del instalador |
| `db/v4.6/04_demo_mediana.sql` | Datos sintéticos medianos | Mantener opcional, fuera del instalador |
| `db/v4.6/05_demo_grande.sql` | Datos sintéticos grandes | Mantener opcional, fuera del instalador |
| `db/v4.6/06_verificacion_postinstalacion.sql` | Verificador solo lectura | Actualizar para incluir 7B.3; preservar antecedente |
| `db/v4.6/README.md` | Ruta de instalación y restricciones | Actualizar enlaces, preservar evidencia histórica |
| `db/v4.6/MATRIZ_JPA.md` | Matriz de 12 entidades / 78 columnas de esa etapa | Contrastar de nuevo; ahora existe además `comprobante.instantanea` |
| `db/v4.6/DISCREPANCIAS.md` | Diferencias histórico/modelo | Preservar y enlazar decisiones nuevas |
| `db/v4.6/migraciones/00_preflight.sql` | Preflight de migración antigua | Conservar para bases de origen compatibles |
| `db/v4.6/migraciones/01_migracion_estructura.sql` | Añade columnas, conserva fecha antigua | Conservar |
| `db/v4.6/migraciones/02_migracion_datos.sql` | Mapas explícitos de datos e historia | Conservar; nunca sustituir por inferencias automáticas |
| `db/v4.6/migraciones/03_funciones_triggers_indices.sql` | Reglas y normalización controlada | Conservar |
| `db/v4.6/migraciones/04_verificacion_final.sql` | Verificación de migración | Conservar; extender por versiones sin perder cobertura |
| `db/v4.6/migraciones/README.md` | Secuencia y recuperación | Mantener separado del instalador nuevo |
| `db/v4.6/comun/contrato_claves.sql` | Fuente de contrato PK/FK/UNIQUE | Mantener mientras la consuma el ensamblador |
| `db/v4.6/comun/contrato_estructura.sql` | Fuente de tipos/columnas vigentes V4.6 | Revisar con JPA actual antes de reutilizar |
| `db/v4.6/comun/contrato_estructura_antigua.sql` | Fuente de compatibilidad de origen | Conservar para migración |
| `db/v4.6/comun/coherencia_datos.sql` | Fuente de reglas temporales y financieras | Mantener fuente, sin duplicación manual nueva |
| `db/v4.6/comun/demo_cuerpo.sql` | Fuente compartida de las tres demos | Conservar mientras se generen perfiles |
| `db/v4.6/comun/funciones_triggers.sql` | Fuente de cuatro funciones/triggers | Reutilizar o mover en una sustitución verificada |
| `db/v4.6/comun/indice_producto.sql` | Fuente de índice normalizado | Mantener garantía en instalador y migración |
| `db/v4.6/comun/indices_consulta.sql` | Fuente de índices de consulta | Mantener cobertura |
| `db/v4.6/comun/not_null.sql` | Fuente de obligatoriedad | Mantener cobertura |
| `db/v4.6/comun/preflight_objetos.sql` | Fuente de control de objetos conocidos | Conservar para migración |
| `db/v4.6/comun/restricciones_adicionales.sql` | Fuente de CHECK actuales | Mantener cobertura |
| `db/v4.6/comun/retirar_check_antiguo.sql` | Retira solo CHECK histórico reconocido, conserva columna | Conservar para migración V4.6; no ejecutar aisladamente |
| `db/v4.6/validacion/generar_base.py` | Genera DDL/contratos leyendo el histórico | Desacoplar de `script-inicial-prueba.sql` antes de archivar ese archivo |
| `db/v4.6/validacion/ensamblar.py` | Importa generador y ensambla SQL autónomo | Adaptar después del desacoplamiento, con pruebas de regeneración |
| `db/v4.6/validacion/revisar.py` | Parser estático y contraste JPA | Actualizar contrato y herramientas; actualmente asume 78 columnas y tipos anteriores |
| `db/v4.6/validacion/contrato_columnas.csv` | Contrato generado V4.6 | Nuevo contrato completo sin sobrescribir evidencia anterior |
| `db/v4.6/validacion/PLAN_ACEPTACION.md` | Plan de pruebas PostgreSQL | Extender a esquema canónico y migraciones |
| `db/v4.6/validacion/RESULTADO.md` | Evidencia histórica estática | Conservar sin reescribir resultados |
| `db/v4.6/validacion/resultado-estatico.txt` | Salida histórica del parser | Conservar sin mezclar nuevas ejecuciones |

## Diferencias entre los dos esquemas completos

Solo `script-inicial-prueba.sql` y `db/v4.6/01_creacion_desde_cero.sql`
crean esquemas completos. No son duplicados equivalentes:

- Histórico: fecha mezclada y `ck_orden_fechas`, sin estimada/finalización/entrega
  real; sí recibió `instantanea` en 7B.3. Tiene semillas, identificadores y
  actualizaciones mezclados. No ofrece la guarda de base/public vacío de V4.6.
- V4.6: cuatro fechas JPA y tres CHECK temporales separados, duración positiva,
  teléfono obligatorio, reglas/índices actualizados y guardas transaccionales.
  No recibió `instantanea`; necesita la adición 7B.3 antes de validar todo JPA.
- `comun/` son fuentes parciales; las demos no crean esquemas completos.
  Las migraciones son actualizaciones de bases existentes, no instaladores alternos.

## Referencias entrantes verificadas

| Consumidor | Archivos referidos / efecto antes de retirar o mover |
|---|---|
| `AGENTS.md` | Paquete V4.6 y `V4_5_duracion_servicios.sql`; actualizar guía |
| `docs/tdd/comprobantes-historico-7b3/README.md` | Histórico, instalador V4.6, migración 7B.3; 7D.1 aclara compatibilidad |
| `docs/tdd/busqueda-cliente-6a/README.md` | DDL V4.6 como evidencia; conservar enlace histórico |
| `docs/tdd/validaciones-guardado-7c4/README.md` | DDL V4.6 como contrato auditado; conservar evidencia |
| `docs/tdd/estimacion-atencion/README.md` | Histórico y V4.5; conservar antecedente y hashes |
| `db/v4.6/README.md` y `migraciones/README.md` | Secuencias numeradas y documentación de validación; actualizar rutas operativas |
| `validacion/generar_base.py` | Lectura directa del histórico; su importación escribe artefactos |
| `validacion/ensamblar.py` | Importa `generar_base`, lee fragmentos y escribe scripts autónomos |
| `validacion/revisar.py`, `RESULTADO.md`, `PLAN_ACEPTACION.md` | Rutas locales, CSV y paquete SQL; preservar evidencias y adaptar nueva validación |
| `EsquemaFechaEntregaTest` (nuevo) | Lee DDL V4.6 y SQL 7D.1; adaptar cuando exista canónico |
| Nuevos `scripts/README.md` y documentación 7D.1 | Índice de rutas y plan; actualizar en 7D.2 |

La búsqueda inicial de referencias queda en `target/7d1-referencias-scripts.txt`.
No había pruebas Java que leyeran rutas de `scripts/` antes de esta subfase.

## Propuesta concreta para 7D.2, sin aplicarla ahora

1. Crear `scripts/01_instalacion_desde_cero.sql` a partir de V4.6 y catálogos,
   con `comprobante.instantanea BYTEA` en su CREATE TABLE, cuatro fechas vigentes,
   guardas de base/public vacío y transacción. No incluir demos ni operaciones de
   retirada sobre bases existentes. No cambiar otras reglas de negocio.
2. Crear `scripts/02_verificacion_instalacion.sql` solo lectura, con contrato JPA
   actual completo. Probar correspondencia independiente, CHECK, FK, triggers,
   índices y precisión temporal. Ensayar instalación e Hibernate validate solo
   con autorización DDL específica para una base aislada.
3. Desacoplar y probar `generar_base.py`/`ensamblar.py`; después archivar
   `script-inicial-prueba.sql` y el instalador V4.6 como antecedentes, sin
   presentarlos como rutas nuevas. Son candidatos a salir de la carpeta operativa,
   **no a desaparecer sin alternativa**. Revisar también el uso antiguo de V4.5.
4. Mantener `db/v4.6/migraciones/00_preflight.sql` a `04_verificacion_final.sql`,
   `db/7b3/01_instantanea_comprobante.sql` y los dos SQL 7D.1 como rutas de
   actualización con documentación de compatibilidad. Un instalador desde cero
   no sustituye esas rutas ni recupera historia.
5. Actualizar consumidores y verificar regeneración/diffs. Comparar instalaciones
   canónica y actualizada en entornos aislados autorizados antes de retirar
   duplicaciones. Ninguna eliminación se ejecuta en 7D.1.
