> ANTECEDENTE HISTÓRICO de la primera propuesta 7D.2, sustituida por el despliegue académico.
> No es una ruta operativa vigente. Se conservan resultados y decisiones anteriores; consultar README.md actual.

# Inventario completo y destino propuesto

18/11/2026. Inicio: **41 archivos**, dos definiciones completas de esquema.
Entrega: **42 archivos**, tres definiciones completas, **un instalador canónico
vigente**. Sin borrados, traslados ni regeneración de SQL histórico.
Rutas de la primera columna relativas a `/scripts`. Los destinos son propuestas,
no directorios ya creados. No hay archivos acreditados para retirada inmediata.

Clases: **1** canónico vigente (incluye su índice documental); **2** migración
necesaria según origen; **3** verificador/herramienta/fuente de desarrollo;
**4** fixture/evidencia histórica; **5** redundancia candidata tras equivalencia.

| Archivo exacto | Clase | Decisión y destino propuesto / condición |
|---|---|---|
| 01_instalacion_desde_cero.sql | 1 | Conservar: única fuente canónica actual; revisar y ensayar PostgreSQL |
| README.md | 1 | Conservar como índice de instalación y rutas de actualización |
| script-inicial-prueba.sql | 4 | Trasladar a docs/historico/sql/origen/ solo tras desacoplar generadores, adaptar caracterizaciones y comprobar referencias; no equivale al actual |
| V4_5_duracion_servicios.sql | 4 | Trasladar a docs/historico/sql/v4.5/ después de confirmar sustitución operativa por mapas V4.6; IDs 1–4 no autorizan su uso general |
| db/7b3/01_instantanea_comprobante.sql | 2 | Conservar; futuro docs/operacion/migraciones/7b3/, con referencias actualizadas y ensayo de actualización |
| db/7d1/00_preflight.sql | 3 | Conservar; futuro docs/operacion/migraciones/7d1/ junto a retirada; no es instalador |
| db/7d1/01_retirar_fecha_hora_entrega.sql | 2 | Conservar propuesta opcional condicionada; futuro docs/operacion/migraciones/7d1/; autorización separada |
| db/v4.6/00_diagnostico_previo.sql | 3 | Conservar para diagnosticar orígenes existentes; futuro docs/operacion/migraciones/v4.6/ |
| db/v4.6/01_creacion_desde_cero.sql | 4 | Sustituido como ruta nueva; futuro docs/historico/sql/v4.6/ después de comparar instalaciones y actualizar pruebas/generadores/referencias |
| db/v4.6/02_datos_catalogos.sql | 5 | Integrado en canónico; archivar en docs/historico/sql/v4.6/ tras verificar equivalencia de catálogos y eliminar consumo del generador; no retirarlo ahora |
| db/v4.6/03_demo_pequena.sql | 4 | Conservar fixture, futuro docs/historico/sql/v4.6/demos/; revisar demos después de etapa 7 |
| db/v4.6/04_demo_mediana.sql | 4 | Conservar fixture, mismo destino; no parte de instalación actual |
| db/v4.6/05_demo_grande.sql | 4 | Conservar fixture, mismo destino; no parte de instalación actual |
| db/v4.6/06_verificacion_postinstalacion.sql | 3 | Conservar cobertura V4.6 y migraciones; actual usa verificador 7D.2; futuro docs/operacion/migraciones/v4.6/ |
| db/v4.6/README.md | 4 | Conservar evidencia con aviso operativo 7D.2; futuro docs/historico/sql/v4.6/ al archivar paquete |
| db/v4.6/MATRIZ_JPA.md | 4 | Conservar matriz histórica de 78 columnas, futuro docs/historico/sql/v4.6/; no reescribirla como actual |
| db/v4.6/DISCREPANCIAS.md | 4 | Conservar decisiones históricas, mismo destino |
| db/v4.6/migraciones/00_preflight.sql | 3 | Conservar para origen reconocido; futuro docs/operacion/migraciones/v4.6/ |
| db/v4.6/migraciones/01_migracion_estructura.sql | 2 | Conservar adición de columnas; futuro docs/operacion/migraciones/v4.6/ |
| db/v4.6/migraciones/02_migracion_datos.sql | 2 | Conservar mapas con evidencia; mismo destino, nunca sustituir por semillas |
| db/v4.6/migraciones/03_funciones_triggers_indices.sql | 2 | Conservar normalización/reglas/índices transaccionales; mismo destino |
| db/v4.6/migraciones/04_verificacion_final.sql | 3 | Conservar verificación de actualización; mismo destino, no sustituir por verificador estricto de instalación nueva |
| db/v4.6/migraciones/README.md | 2 | Conservar contrato de secuencia y recuperación; mismo destino |
| db/v4.6/comun/contrato_claves.sql | 3 | Conservar fuente del ensamblador; futuro herramientas/sql/historico-v4.6/comun/ tras desacoplar y ensayar regeneración en copia |
| db/v4.6/comun/contrato_estructura.sql | 3 | Conservar contrato V4.6; mismo destino, no confundir con JPA 7B.3 |
| db/v4.6/comun/contrato_estructura_antigua.sql | 3 | Conservar compatibilidad de origen; mismo destino |
| db/v4.6/comun/coherencia_datos.sql | 3 | Conservar reglas para migración y demos; mismo destino |
| db/v4.6/comun/demo_cuerpo.sql | 4 | Conservar fuente de fixtures; futuro herramientas/sql/historico-v4.6/comun/; demos después de etapa 7 |
| db/v4.6/comun/funciones_triggers.sql | 3 | Conservar fuente de migración histórica; mismo destino; cambios futuros actuales parten del canónico |
| db/v4.6/comun/indice_producto.sql | 3 | Conservar validación de índice en migración; mismo destino |
| db/v4.6/comun/indices_consulta.sql | 3 | Conservar fuente de índices/validación; mismo destino |
| db/v4.6/comun/not_null.sql | 3 | Conservar fuente de migración; mismo destino |
| db/v4.6/comun/preflight_objetos.sql | 3 | Conservar bloqueo de objetos desconocidos; mismo destino |
| db/v4.6/comun/restricciones_adicionales.sql | 3 | Conservar fuente de CHECK para migraciones; mismo destino |
| db/v4.6/comun/retirar_check_antiguo.sql | 3 | Conservar fragmento de migración 03; mismo destino; no ejecutable aisladamente |
| db/v4.6/validacion/generar_base.py | 3 | No ejecutar: lee histórico y escribe al importar; sustituir por herramienta desacoplada o archivar en herramientas/sql/historico-v4.6/validacion/ tras prueba en copia |
| db/v4.6/validacion/ensamblar.py | 3 | No ejecutar: importa generador y reescribe SQL/demos; mismo destino, probar regeneración antes de retirar origen |
| db/v4.6/validacion/revisar.py | 3 | Conservar herramienta histórica: sin bytea actual, requiere pglast ausente; para actual se entrega barrera 7D.2, no afirmar que reemplaza un parser |
| db/v4.6/validacion/contrato_columnas.csv | 4 | Conservar evidencia V4.6; futuro docs/historico/sql/v4.6/validacion/; actual tiene CSV separado |
| db/v4.6/validacion/PLAN_ACEPTACION.md | 4 | Conservar plan histórico; mismo destino; actual amplía aceptación en README 7D.2 |
| db/v4.6/validacion/RESULTADO.md | 4 | Conservar resultados históricos sin reescribir; mismo destino |
| db/v4.6/validacion/resultado-estatico.txt | 4 | Conservar salida histórica; mismo destino |

## Actualizaciones que permanecen ejecutables bajo sus propias guardas

- V4.6: `migraciones/01_migracion_estructura.sql`, `02_migracion_datos.sql` y
  `03_funciones_triggers_indices.sql`, precedidas por diagnóstico/preflight y
  seguidas por `04_verificacion_final.sql`. Solo para estructuras reconocidas,
  mapas acreditados, respaldo restaurado y ventana autorizada. No reejecutar
  sobre una base ya migrada. Cada archivo tiene su propia transacción.
- 7B.3: `db/7b3/01_instantanea_comprobante.sql` si falta instantanea.
- 7D.1: `db/7d1/01_retirar_fecha_hora_entrega.sql` es propuesta de retirada,
  no actualización obligatoria; exige revisión/autorización propia y columna
  totalmente NULL y sin dependencias. Conservar el preflight asociado.
- V4.5 se conserva como antecedente con escrituras; no se recomienda como ruta
  genérica de actualización porque identifica servicios por IDs fijos.

## Referencias entrantes y dependencias verificadas

Se buscaron rutas y nombres con `rg` en AGENTS, scripts, src y docs. Salida de esta
etapa en [referencias-entrantes.txt](referencias-entrantes.txt). No se movió ningún
archivo, de modo que los enlaces de evidencia y los consumidores siguen resolviendo.

| Consumidor | Dependencia y decisión |
|---|---|
| AGENTS.md | Actualizado para indicar canónico y verificador; mantiene rutas de migración |
| scripts/README.md | Actualizado como índice actual; distingue instalador, migraciones e históricos |
| db/v4.6/README.md | Aviso de sustitución; secuencia original conservada como historia |
| docs/tdd/comprobantes-historico-7b3/README.md | Añadida fila de instalación canónica; conserva migración y evidencia previa |
| docs/tdd/esquema-fecha-entrega-7d1/{README.md,inventario-scripts.md} | Evidencia histórica, sin reescribir sus propuestas/resultados |
| docs/tdd/{busqueda-cliente-6a,validaciones-guardado-7c4}/README.md | Refieren al DDL auditado de su etapa; mantener enlaces históricos |
| docs/tdd/estimacion-atencion/README.md y hashes | Refieren al histórico/V4.5; no alterar origen ni hashes |
| generar_base.py | Lee scripts/script-inicial-prueba.sql; escribe DDL, catálogos, CSV y fragmentos al importar |
| ensamblar.py | Importa generar_base; lee comun y reescribe migraciones, verificadores y demos |
| revisar.py y validacion/*.md | Dependen de estructura/rutas/CSV V4.6; parser ya no disponible y mapeo bytea no contemplado |
| EsquemaFechaEntregaTest | Caracteriza expresamente DDL V4.6 y retirada 7D.1; conservar antecedente |
| InstalacionUnicaTest | Caracteriza histórico/V4.6/7B.3 y verifica canónico actual; adaptar rutas cuando se archive |

## Condición para terminar la limpieza

1. Aceptar instalación canónica real y rechazo de repetición/rollback en PostgreSQL
   aislado, comprobar Hibernate y flujos. Comparar con instalación V4.6 + 7B.3 y
   con una actualización de origen reconocido, incluyendo diferencias históricas
   permitidas. No exigir identidad falsa: la migración puede conservar columna
   antigua y CHECK compatibles adicionales; 7D.1 sigue siendo opcional.
2. Desacoplar o archivar como unidad los generadores y sus entradas; demostrar
   regeneración controlada en copia sin reescribir evidencias versionadas ni
   introducir nuevas rutas operativas. La importación con efectos laterales
   impide borrar el histórico ahora.
3. Trasladar migraciones con sus diagnósticos, verificadores, documentación y
   fuentes necesarias fuera de scripts; actualizar todos los consumidores y
   comprobar enlaces, pruebas y ensayos de actualización. El instalador desde
   cero no las sustituye.
4. Archivar antecedentes/demos y retirar solo redundancias acreditadas. Volver a
   contar archivos y buscar CREATE TABLE. Objetivo: un SQL operativo de esquema
   en scripts, con README y rutas de actualización conservadas fuera.

**Pendientes concretos:** todos los archivos históricos/herramientas/migraciones
de esta tabla permanecen en su ruta actual; ninguno se declara ya eliminable.
Esta etapa prepara la limpieza y reduce a una la recomendación operativa; no
afirma que la carpeta física ya contenga un solo SQL.
