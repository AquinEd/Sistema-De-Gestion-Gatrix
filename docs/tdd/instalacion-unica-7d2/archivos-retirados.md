# Archivos retirados del árbol operativo

Retirada autorizada por el cambio de requisitos académicos de 7D.2. No se tocó PostgreSQL.
41 archivos versionados eliminados mediante Git; índice devuelto a su estado sin staging.
Cualquier archivo siguiente se consulta con `git show a3e1b60:RUTA`.

| Archivo retirado | Destino |
|---|---|
| `scripts/README.md` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/V4_5_duracion_servicios.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/7b3/01_instantanea_comprobante.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/7d1/00_preflight.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/7d1/01_retirar_fecha_hora_entrega.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/00_diagnostico_previo.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/01_creacion_desde_cero.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/02_datos_catalogos.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/03_demo_pequena.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/04_demo_mediana.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/05_demo_grande.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/06_verificacion_postinstalacion.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/DISCREPANCIAS.md` | Historial Git; informe/catálogo preservado en antecedentes-v46 |
| `scripts/db/v4.6/MATRIZ_JPA.md` | Historial Git; informe/catálogo preservado en antecedentes-v46 |
| `scripts/db/v4.6/README.md` | Historial Git; informe/catálogo preservado en antecedentes-v46 |
| `scripts/db/v4.6/comun/coherencia_datos.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/contrato_claves.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/contrato_estructura.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/contrato_estructura_antigua.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/demo_cuerpo.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/funciones_triggers.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/indice_producto.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/indices_consulta.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/not_null.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/preflight_objetos.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/restricciones_adicionales.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/comun/retirar_check_antiguo.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/migraciones/00_preflight.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/migraciones/01_migracion_estructura.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/migraciones/02_migracion_datos.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/migraciones/03_funciones_triggers_indices.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/migraciones/04_verificacion_final.sql` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/migraciones/README.md` | Historial Git; informe/catálogo preservado en antecedentes-v46 |
| `scripts/db/v4.6/validacion/PLAN_ACEPTACION.md` | Historial Git; informe/catálogo preservado en antecedentes-v46 |
| `scripts/db/v4.6/validacion/RESULTADO.md` | Historial Git; informe/catálogo preservado en antecedentes-v46 |
| `scripts/db/v4.6/validacion/contrato_columnas.csv` | Historial Git; informe/catálogo preservado en antecedentes-v46 |
| `scripts/db/v4.6/validacion/ensamblar.py` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/validacion/generar_base.py` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/db/v4.6/validacion/resultado-estatico.txt` | Historial Git; informe/catálogo preservado en antecedentes-v46 |
| `scripts/db/v4.6/validacion/revisar.py` | Historial Git; sin ruta ejecutable alternativa |
| `scripts/script-inicial-prueba.sql` | Historial Git; sin ruta ejecutable alternativa |

Además se retiró el verificador SQL independiente no versionado de la propuesta inicial 7D.2.
Se conservan sus resultados anteriores como evidencia; no se conserva una tercera ruta SQL.

Consumidores sustituidos: InstalacionUnicaTest, EsquemaFechaEntregaTest y verificar_estatico.py.
InstalacionAcademicaTest verifica que scripts tenga exactamente dos archivos, sin subdirectorios.
Se retiraron conjuntamente los generadores y sus entradas; no quedan herramientas activas que los importen.

## Documentos históricos aclarados (sin cambiar resultados)

- `docs/tdd/busqueda-cliente-6a/README.md`
- `docs/tdd/comprobantes-historico-7b3/README.md`
- `docs/tdd/esquema-fecha-entrega-7d1/inventario-scripts.md`
- `docs/tdd/esquema-fecha-entrega-7d1/README.md`
- `docs/tdd/estimacion-atencion/README.md`
- `docs/tdd/instalacion-unica-7d2/antecedente-inicial.md`
- `docs/tdd/instalacion-unica-7d2/antecedentes-v46/migraciones/README.md`
- `docs/tdd/instalacion-unica-7d2/antecedentes-v46/README.md`
- `docs/tdd/instalacion-unica-7d2/antecedentes-v46/validacion/RESULTADO.md`
- `docs/tdd/validaciones-guardado-7c4/README.md`
