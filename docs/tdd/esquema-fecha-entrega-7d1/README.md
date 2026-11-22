> NOTA HISTÓRICA 7D.2: las rutas antiguas de scripts citadas aquí se retiraron del árbol actual.

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.
> Se recuperan con `git show a3e1b60:RUTA`. Este informe conserva resultados de su etapa;
> sus comandos ya no son instrucciones de instalación vigentes. Consultar el README principal
> para los dos SQL académicos actuales. No existe actualización automatizada de bases antiguas.

# 7D.1 — Auditoría y retirada controlada de fecha_hora_entrega

## 1. Contexto, alcance y punto de partida

Auditoría del **18/11/2026, America/Lima**, en
`C:\Users\Eduardo\GitHub-Proyectos\sistemaGatrix`.
Rama obligatoria `chore/esquema-fecha-entrega-7d1`;
HEAD inicial `e645d4528e6420726290551e15881c1c325a2491`.
`git rev-parse --show-toplevel`, `git branch --show-current`, `git rev-parse HEAD`
y `git status --short` confirmaron ubicación, rama, HEAD y árbol limpio.
Se leyó `AGENTS.md`; no se encontró otro AGENTS en el repositorio.

Objetivo: determinar la función real de `public.orden_atencion.fecha_hora_entrega`,
preparar una retirada mínima revisable y separar instalación nueva de actualización.
No se cambian Java de producción, FXML, CSS, pagos, stock, Word, CSV, permisos,
estados, numeración ni otras fechas. No se ejecuta SQL, no se abre conexión a
PostgreSQL, no se arranca Spring Boot completo, no se ejecuta DDL ni se crea otra
rama. No hay commit, push, staging ni limpieza de scripts.

## 2. Inventario de referencias y fechas que deben mantenerse

La búsqueda distingue palabras completas: `\bfecha_hora_entrega\b` y
`\bfechaHoraEntrega\b`, además de los nombres de estimación, finalización,
ingreso y entrega real. Se revisaron `src/main`, `src/test`, `scripts` y `docs`,
incluidas evidencias históricas; no se leyó ni publicó configuración local con
credenciales. Comando reproducible:

```powershell
rg -n -i '\bfecha_hora_entrega\b|\bfechaHoraEntrega\b' src scripts docs
rg -n 'fecha_hora_|fechaHora|FechaHora' src/main scripts
rg -n 'nativeQuery|createNativeQuery|JdbcTemplate|CREATE.*(FUNCTION|TRIGGER|VIEW|INDEX)|CHECK' src/main scripts
rg --files scripts
```

La búsqueda nueva también encontrará los tests y documentación de esta etapa;
no son usos ejecutables de negocio. La salida inicial está preservada en
[referencias-originales.txt](referencias-originales.txt).

| Campo Java en `OrdenAtencion` | Columna SQL exacta | Función vigente |
|---|---|---|
| `fechaHoraIngreso` | `fecha_hora_ingreso` | Ingreso programado/efectivo; filtros e historial por ingreso; NOT NULL |
| `fechaHoraEntregaEstimada` | `fecha_hora_entrega_estimada` | Estimación AUTOMATICA/MANUAL/CONSERVAR; admite NULL histórico |
| `fechaHoraFinalizacion` | `fecha_hora_finalizacion` | Finalización real del servicio; estados cerrados, validación de entrega y actividad |
| `fechaHoraEntregaReal` | `fecha_hora_entrega_real` | Entrega efectiva al cliente después del pago y de la finalización |

Las cuatro son `LocalDateTime` / `timestamp without time zone`. Se conservan los
valores exactos en edición; no se reduce precisión a la presentación `HH:mm`.
También permanecen `pago.fecha_hora` y `comprobante.fecha_emision`, que son fechas
propias de Finanzas, además de las fechas de emisión serializadas en instantáneas.

## 3. Matriz de dependencias presentada antes de editar

| Referencia / archivo o elemento | Propósito actual / ¿en uso? | ¿Seguro retirarla? / cambio necesario | Compatibilidad |
|---|---|---|---|
| `model/entity/OrdenAtencion.java` y relaciones Cliente/Vehiculo/Empleado/DetalleOrden/Servicio/Pago/Comprobante | JPA mapea las cuatro fechas; no mapea la antigua | No retirar fechas vigentes; ningún cambio Java | No hay alias JPA ni columna antigua implícita |
| `model/service/AtencionService.java` | Guardar/editar estimación, estados nuevos, finalizar y entregar; bloqueo `findByIdParaEntrega` y Clock | Mantener métodos y transacciones | Edición solo REGISTRADA/EN_PROCESO; finalización, pago y entrega separados |
| `OrdenAtencionRepository`, `OrdenAtencionConsultaImpl`, `TrabajosAsignadosRepository`, `TrabajoAsignado`, `MisAtencionesService` y `AtencionPresentacion` | Consultas HQL, DTO/proyecciones y filtros por ingreso; estimación/finalización/entrega real | Sin uso de la antigua; mantener contratos | No se encontraron consultas nativas de Atención sobre la columna antigua |
| `AtencionFormController` y `views/formularios/atencion-form.fxml` | Edición y estimación, conservación de precisión y NULL | Mantener | `fechaEntrega`, `horaEntrega` y `cargarFechaHoraEntrega(...)` son nombres UI para **estimación**, no usos de la columna antigua |
| `AtencionController`, `MisAtencionesController`, `views/modulos/atencion.fxml`, `mis-atenciones.fxml` | Consulta, detalle/historia, finalizar y entregar | Mantener cuatro fechas y acciones | Detalle Atención presenta expresamente ingreso, estimada, finalización y entrega real |
| `ClienteConsultaService` y consultas relacionadas | Consulta de cliente/vehículo e historial por órdenes JPA | No usa columna antigua | No inferir obsolescencia solo desde UI |
| `PagoService`, `ComprobanteService`, `InstantaneaComprobante`, exportación Word | Pago completo FINALIZADA→PAGADA; fechas de pago/emisión e instantánea histórica | Sin cambios | Datos históricos de comprobante no dependen de la fecha antigua; regresión específica |
| `scripts/script-inicial-prueba.sql:86,103,643,711` | Declara antigua, CHECK `ck_orden_fechas`, dos listas INSERT; una semilla FINALIZADA le da valor no nulo | **No retirar de este antecedente en 7D.1**; dejar de recomendarlo para instalar | Es fuente del generador y evidencia de significado mezclado; no convertir su valor automáticamente a finalización o entrega |
| `db/v4.6/01_creacion_desde_cero.sql` | Instalación mantenida: ya tiene solo las cuatro fechas vigentes | Ya correcto para Atención; sin corrección de columnas | No fabricar un RED de una columna que no crea |
| `db/v4.6/00_diagnostico_previo.sql:23,32` | Dependencias y valor antiguo por `to_jsonb` | Mantener diagnóstico | Sirve con columna ausente |
| `db/v4.6/migraciones/00_preflight.sql:197` | Muestra valor antiguo | Mantener | Compatible con origen antiguo |
| `db/v4.6/migraciones/01_migracion_estructura.sql:201` | Añade fechas nuevas, conserva antigua y datos | Mantener | Ruta aditiva histórica, no retirada |
| `db/v4.6/migraciones/02_migracion_datos.sql:55` | Coteja `antigua_esperada` del mapa explícito contra fila original | **Sí sigue usándola como evidencia si existe**; conservar | Eliminarla antes del mapa puede perder evidencia o impedir el cotejo |
| `db/v4.6/comun/retirar_check_antiguo.sql` y su copia en `migraciones/03_funciones_triggers_indices.sql:264` | Solo retiran `ck_orden_fechas` reconocido; conservan columna/valores | Conservar migración; nueva retirada rechaza cualquier dependencia restante | Otro CHECK sobre antigua requiere revisión; no retirar de forma automática |
| `db/v4.6/validacion/generar_base.py:38,41,172` | Lee histórico, sustituye fecha y CHECK para generar DDL nuevo; genera migración aditiva | No retirar origen ni reglas sin desacoplar generador | No ejecutar generador: sobrescribe artefactos y contrato |
| `db/v4.6/validacion/ensamblar.py:79,107` | Genera diagnóstico y scripts compatibles | Conservar | Importa generador, con escritura de archivos como efecto |
| `db/v4.6/DISCREPANCIAS.md`, `migraciones/README.md`, `docs/tdd/estimacion-atencion/README.md` | Explican fecha mezclada y conservación histórica | Conservar evidencia y enlazar decisión nueva | No convertir decisiones históricas en evidencia de ejecución |
| Funciones `fn_validar_roles_orden`, `fn_validar_fecha_ingreso_orden`, `fn_recalcular_total_orden`, `fn_validar_comprobante` y sus triggers | Roles, ingreso, total y comprobante | Ninguna usa antigua; mantener todas | Tanto en histórico como V4.6, no se encontró dependencia textual de antigua en cuerpos |
| Índices, FK, CHECK nuevos, vistas y funciones versionados | Solo CHECK antiguo depende directamente de la candidata; índices de fechas usan ingreso | No eliminar objetos ajenos | No hay CREATE VIEW versionado dependiente; los objetos instalados son desconocidos |
| Nuevos SQL y `EsquemaFechaEntregaTest` | Diagnóstico y retirada condicionada; controles estáticos | Mantener para revisión | No representan uso de negocio ni validación PostgreSQL |

## 4. Decisión y límite de seguridad

**Obsoleta para la aplicación actual y ausente del instalador V4.6; no está
demostrado que sus datos sean prescindibles en ninguna base instalada.** Sigue
teniendo función de evidencia en la migración histórica. El script inicial
contiene incluso una semilla no nula; eso no prueba cuántas filas ni qué valores
existen en una base real.

La parte destructiva queda detenida hasta revisión manual de una copia aislada
autorizada. Si hay un solo valor no nulo, la propuesta preparada **rechaza la
retirada**, incluso si coincide con una fecha vigente. No vacía ni copia datos,
no ofrece un indicador para ignorar el rechazo. La alternativa segura es mantener
la columna y archivar/reconciliar cada valor con evidencia aprobada; cualquier
retirada posterior de valores no nulos necesita una propuesta específica nueva.

No basta `DROP ... RESTRICT`: PostgreSQL puede retirar automáticamente índices y
restricciones locales al quitar una columna. Por ello la propuesta rechaza
**cualquier** dependencia de columna en `pg_depend`, incluidas AUTO/INTERNAL,
antes de llegar al DROP. Tampoco basta `pg_depend`: ciertos cuerpos de funciones
SQL/PLpgSQL y SQL dinámico no quedan registrados. El preflight inventaría todas
las rutinas, vistas, reglas, triggers y políticas no internas relevantes;
la retirada añade detección textual, y exige revisión humana de concatenaciones,
rowtypes y consumidores externos. Véanse las referencias primarias
[ALTER TABLE](https://www.postgresql.org/docs/current/sql-altertable.html),
[dependencias](https://www.postgresql.org/docs/current/ddl-depend.html) y
[pg_depend](https://www.postgresql.org/docs/current/catalog-pg-depend.html).

## 5. Base nueva, existente y rollback de aplicación

**A. Base nueva:** `scripts/db/v4.6/01_creacion_desde_cero.sql` ya excluye la
antigua y conserva los tres CHECK temporales vigentes. No necesita 7D.1.
La coherencia temporal JPA/DDL se caracteriza sin conexión. Para **todo** el
modelo actual, V4.6 además necesita `db/7b3/01_instantanea_comprobante.sql`
cuando falte `comprobante.instantanea`, como ya documentaba 7B.3. No se agrega esa
columna a otros scripts en esta etapa. Seguir scripts/README.md (antecedente: `git show a3e1b60:scripts/README.md`).

El histórico tiene `instantanea` pero no las tres fechas nuevas ni la duración;
no es alternativa equivalente. Se corrige su recomendación en el README de
7B.3 y se preserva el SQL original, sus datos y los generadores dependientes.

**B. Base existente:** identificar versión real, completar la actualización
compatible y la revisión de mapas históricos antes de considerar retirar nada.
El paso V4.6/03 ya prepara la retirada del CHECK conocido; 7D.1 no vuelve a
ejecutarlo ni elimina CHECK automáticamente. Columna ausente: no hay migración
que aplicar; el script de retirada falla deliberadamente en vez de ocultar el
estado inesperado con `IF EXISTS`.

**C. Rollback de aplicación:** volver a un JAR anterior no recupera valores ni
estructura borrados. Un JAR previo que mapee la antigua puede dejar de arrancar.
Reintroducir una columna vacía tampoco reconstruye historia. Evaluar la versión
exacta que podría volver a desplegarse y el respaldo disponible.

## 6. SQL preparado y verificaciones previas/posteriores

- 00_preflight.sql (antecedente: `git show a3e1b60:scripts/db/7d1/00_preflight.sql`): exclusivamente
  lecturas en transacción REPEATABLE READ READ ONLY, timeout 60 s; identidad de
  conexión, estructura/tipos/defaults, herencia/RLS, conteo/rango/detalle de valores
  antiguos, dependencias transitivas y objetos SQL. El resultado
  `objetivo_configurado` debe ser true. Cualquier error o resultado inesperado
  obliga a detenerse; este archivo no aprueba la migración.
- 01_retirar_fecha_hora_entrega.sql (antecedente: `git show a3e1b60:scripts/db/7d1/01_retirar_fecha_hora_entrega.sql`):
  **NO EJECUTADO, REQUIERE APROBACIÓN MANUAL**. Base exacta y dos referencias de
  evidencia deben configurarse en copia privada. BEGIN/COMMIT, lock timeout 5 s,
  statement timeout 60 s, ACCESS EXCLUSIVE; verifica identidad estable de tabla,
  tabla ordinaria sin RLS/herencia/particiones, ausencia de event triggers activos,
  PK simple y tipos/nulabilidad de las fechas. Rechaza dependencias, rutinas con
  referencia textual y valores no nulos. Contiene un solo DROP COLUMN RESTRICT,
  sin CASCADE, sin UPDATE ni limpieza. Compara todas las demás columnas por
  posición/nombre/tipo/nulabilidad/identidad/generación y cantidad de órdenes antes
  y después; comprueba ausencia de antigua antes del COMMIT.

Antes del cambio el operador debe verificar también CHECK temporales vigentes,
coherencia de estados/fechas y comparación de filas, relaciones, pagos y
comprobantes en su copia aislada. Después, repetir preflight: columna ausente,
cuatro fechas presentes con iguales valores, conteo de órdenes y objetos vigentes
sin diferencias ajenas. Repetir verificadores compatibles V4.6 y comprobar
Hibernate validate y flujos reales en esa copia. No tomar un conteo como prueba
de igualdad íntegra de los datos; conservar un control externo de las filas.

## 7. TDD — RED y caracterización

Se añadió `EsquemaFechaEntregaTest` antes de crear los SQL. Tres caracterizaciones
pasaron sobre HEAD original: cuatro mapeos temporales exactos, DDL V4.6 con cuatro
fechas y tres CHECK, y ausencia del nombre antiguo en Java/FXML/SQL de `src/main`.
No hay RED del instalador vigente: **ya era correcto**.

Primera exploración `target/7d1-red.log`: 5 pruebas, 0 fallos, **2 errores
NoSuchFile** por los SQL todavía ausentes. Se mejoró el contrato con aserciones
de existencia explícitas; esta exploración no se confunde con un fallo funcional.
RED reproducible `target/7d1-red-contrato.log`: **5 pruebas, 2 fallos, 0 errores,
0 omitidas**, BUILD FAILURE:

```text
Falta el preflight de solo lectura ==> expected: <true> but was: <false>
Falta la propuesta de retirada protegida ==> expected: <true> but was: <false>
```

Este RED acredita la ausencia de los entregables de seguridad nuevos, no una
dependencia Java obsoleta ni un defecto de PostgreSQL. No se generó RED en una BD.

## 8. GREEN y refactor

Tras añadir solo los dos SQL, las cinco pruebas nuevas pasan. Los controles de
texto comprueban transacción de lectura, diagnósticos, guardas anteriores al único
DROP, bloqueo/timeouts, ausencia de otras mutaciones y comprobaciones posteriores.
Son **contratos estáticos de entrega**, no pruebas de semántica ni de ejecución SQL.

GREEN focalizado: **282 pruebas, 0 fallos, 0 errores, 1 omitida**, BUILD SUCCESS,
`target/7d1-green-focal.log` (44,889 s). Incluye guardado/edición de Atención,
precisión histórica, estimación, finalización, entrega, HQL sin proveedor de
conexiones, Finanzas y comprobantes/Word. La omitida es la comprobación JAR de
Atención, habilitada después al empaquetar.

Refactor/revisión: se añadió comprobación de identidad de tabla tras adquirir el
bloqueo y se aclararon las rutas documentales. No hubo refactor de producción ni
duplicación nueva de reglas de fechas Java. La regresión completa posterior
incluye nuevamente los cinco contratos.

## 9. Regresión y comandos reales

Entorno efectivo: **Temurin 21.0.12.1, Maven Wrapper 3.9.16**, Windows 11.
La primera invocación de Wrapper sin MAVEN_USER_HOME no devolvió versión y fue
interrumpida; se diagnosticó la ubicación de su caché y se usó la configuración
local ya documentada en 7C. No fue un fallo de compilación.

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:Path="$env:JAVA_HOME/bin;$env:Path"
$env:MAVEN_USER_HOME="$env:USERPROFILE/.m2"
$agente='-DargLine=-javaagent:C:/Users/Eduardo/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar'
./mvnw.cmd -v
./mvnw.cmd -o test '-Dtest=EsquemaFechaEntregaTest'
./mvnw.cmd -o test $agente '-Dtest=EsquemaFechaEntregaTest,Atencion*Test,Estimacion*Test,Entrega*Test,EntregarOrdenTest,FinalizarOrdenTest,MisAtencionesTest,TrabajoAsignadoConsultaTest,PagoServiceCaracterizacionTest,Comprobante*Test'
./mvnw.cmd -o compile package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests,EmpleadoMascarasJarIT,EmpleadosFiltrosJarIT,PagoJarIT,FinanzasJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

Compilación y empaquetado: BUILD SUCCESS (6,412 s), `target/7d1-package.log`.
JAR: `target/sistemaGatrix-0.0.1-SNAPSHOT.jar`.
Regresión final: **835 pruebas, 0 fallos, 0 errores, 0 omitidas**, BUILD SUCCESS
(2 min 36 s), `target/7d1-regresion.log`. Incluye cargas FXML/CSS desde JAR,
también la comprobación de Atención omitida en la focalizada. Resultados y
comandos quedan en [evidencia-tdd.txt](evidencia-tdd.txt).

La selección amplia incluye 7C.1/7C.2/7C.3/7C.4, servicios con mocks, proxies
transaccionales sintéticos, consultas HQL con metadatos y FXML/CSS/recursos JAR.
Excluye `SistemaGatrixApplicationTests.contextLoads()` y no selecciona los IT
PostgreSQL `ProductoStockPostgresIT`, `FinalizacionPostgresIT` y
`RegistroAtencionPostgresIT`. No había autorización DDL específica para esta
tarea. Ninguna ejecución afirma validar una base nueva mediante Hibernate.

## 10. Riesgos residuales y ensayos pendientes

No se conoce servidor, esquema instalado, conteo de valores, dependencias reales
ni respaldo actual. Los SQL nuevos se revisaron y comprobaron estáticamente;
**no se ejecutaron ni se verificó su resolución en PostgreSQL**. El parser
`pglast` de la evidencia V4.6 no está disponible en este entorno; no se añadieron
dependencias ni se atribuyó a esta etapa su validación histórica.

El futuro ensayo autorizado debe demostrar: rechazo de base/marcadores erróneos,
estructura distinta, columna ausente, RLS/herencia, valores no nulos, CHECK,
índice, vista, función textual, event trigger; timeout ante bloqueo concurrente;
rollback ante fallo y éxito solo con antigua NULL y sin dependencias. Comparar
filas/precisión/objetos antes y después, después probar JPA y flujos de Atención,
pago y comprobante. **No se ejecuta ese ensayo ahora**.

Los nombres de base no identifican por sí solos un servidor; el operador debe
cotejar también dirección/puerto/usuario mostrados por preflight. Concatenaciones
en SQL dinámico, clientes externos, tareas programadas, informes y JAR antiguos
pueden escapar de la detección textual. Mantener ventana sin escritores ni DDL
concurrente. Las guardas ayudan, pero no sustituyen la revisión y autorización.

## 11. Procedimiento manual de respaldo, aplicación y recuperación

1. Mantener la aplicación operativa sin eliminar la columna mientras se revisa.
   Identificar servidor/puerto/base/propietario, versión de origen y consumidores.
   Crear una copia aislada autorizada y trabajar primero allí.
2. Obtener respaldo completo consistente con `pg_dump -Fc` por el mecanismo
   privado del operador, sin poner contraseñas en comandos/logs/Git. Registrar
   fecha, servidor y huella del archivo fuera de Git. `pg_restore --list` solo
   lista su catálogo: **ensayar restauración completa** en otra base autorizada,
   comparar tablas/objetos/filas y verificar lectura de la historia.
3. En una copia privada de `00_preflight.sql`, sustituir base objetivo y ejecutar
   únicamente lecturas, con `psql -X -v ON_ERROR_STOP=1 -d BASE_AUTORIZADA -f RUTA`.
   Guardar resultados fuera de Git; pueden contener fechas e información de
   órdenes o código de rutinas. No continuar con identidad falsa o errores.
4. Revisar **cada** valor no nulo y su evidencia. Si existe alguno, detener la
   retirada: este script no autoriza borrarlo aunque otro destino esté poblado.
   Completar mapas históricos cuando corresponda, sin inferir fechas por estado.
   No borrar valores para hacer pasar el control.
5. Resolver dependencias mediante una propuesta separada revisada. Si persiste
   `ck_orden_fechas` o cualquier índice/default/vista dependiente, el script falla;
   no usar CASCADE ni borrar objetos para forzar su avance. No repetir migraciones
   V4.6 a ciegas sobre una base ya migrada.
6. Solo tras aprobar el ensayo, el respaldo restaurado y el diff del SQL concreto,
   obtener **autorización expresa** para la base final. Preparar ventana con
   aplicación cerrada, sin escritores ni DDL externo. Configurar en copia privada
   de `01_retirar_fecha_hora_entrega.sql` la base y referencias de evidencia de
   restauración/revisión. No rellenar marcadores de los archivos versionados.
7. El operador autorizado ejecutará el archivo completo con ON_ERROR_STOP.
   Ante error, ROLLBACK y detenerse; no ejecutar una selección parcial ni
   aumentar timeouts por ensayo en la base habitual. Verificar postcondiciones,
   controles externos de datos, Hibernate validate y aceptación en entorno aislado
   antes de reabrir el entorno final.
8. Antes del COMMIT un fallo revierte el archivo. Después del COMMIT, recuperar
   mediante el respaldo y procedimiento **ensayado y autorizado**, preferentemente
   restaurando primero en un entorno aparte y evaluando cambios posteriores.
   Restaurar en destino o reconstruir solo la columna requiere otra intervención
   aprobada; no se entrega un rollback destructivo automático. Incluso con NULL
   conocidos, recuperar esquema/compatibilidad de un JAR antiguo es una decisión
   explícita. Revertir código no recupera datos.

## 12. Inventario y preparación de 7D.2

El [inventario completo](inventario-scripts.md) clasifica los 38 archivos
originales y los tres nuevos de `scripts/`, sus referencias y las diferencias
entre esquemas. Propone `scripts/01_instalacion_desde_cero.sql` y
`scripts/02_verificacion_instalacion.sql`, conservando migraciones y demos por
separado. La consolidación, desacoplamiento de generadores y eventual archivo
de históricos se dejan para 7D.2; no se adelantan eliminaciones.

## 13. Archivos modificados y evidencias

- Nuevos: este README, `inventario-scripts.md`, `referencias-originales.txt`,
  `evidencia-tdd.txt`; `scripts/README.md`; los dos SQL `scripts/db/7d1/`;
  `src/test/java/com/gatrix/sistemaGatrix/model/service/EsquemaFechaEntregaTest.java`.
- Modificado: `docs/tdd/comprobantes-historico-7b3/README.md`, solo recomendación
  del script histórico; no se cambia la evidencia de sus pruebas anteriores.
- Logs íntegros locales en `target/7d1-*.log`; evidencia resumida versionada.
  Se respaldaron 84 capturas PNG versionadas con SHA-256 antes de la suite;
  se recuperan únicamente las salidas regeneradas por tests, cotejando hashes.

## 14. Estado Git y entrega

Rama `chore/esquema-fecha-entrega-7d1`, mismo HEAD inicial; cambios sin staging.
El estado final y `git diff --check` quedan registrados en `evidencia-tdd.txt`.
Sin commit ni push, sin archivos SQL históricos eliminados/modificados, sin
migraciones ejecutadas. **7D.1 queda preparada para revisión; la autorización de
aplicar el DROP no está concedida y no se solicita ni ejecuta en esta entrega.**
