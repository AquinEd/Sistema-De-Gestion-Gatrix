> ANTECEDENTE SUPERADO por los requisitos académicos de 7D.2. No seguir sus rutas
> ni comandos de instalación. Resultados originales conservados; consultar README.md
> actual. Los SQL versionados retirados se recuperan con git show a3e1b60:RUTA.

# 7D.2 — Instalador único y preparación de limpieza

## 1. Objetivo y arquitectura

Entrega del 18/11/2026, America/Lima, en
`C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`.
Rama obligatoria `chore/instalacion-unica-7d2`; HEAD inicial
`a3e1b60f12cca6afda961cd7d6af218a34326439`; worktree inicial limpio.
Se comprobaron ubicación, worktrees, rama, HEAD, estado y AGENTS.md antes de editar.
No existe otro AGENTS.md en el repositorio. No se creó otra rama.

El único instalador canónico actual es
[scripts/01_instalacion_desde_cero.sql](../../../scripts/01_instalacion_desde_cero.sql).
Es autónomo: estructura completa y catálogos en una transacción, sin includes,
generadores ni migraciones posteriores para completar el modelo actual.
Se mantiene fuera del directorio operativo el
verificador SQL (verificador de la propuesta anterior retirado; no es una ruta vigente), su
[contrato de columnas](contrato-columnas.csv) y la
[barrera estática local](verificar_estatico.py).

**Estado: preparado para revisión técnica y ensayo autorizado, no certificado como
instalable en PostgreSQL.** No se abrió una conexión, no se ejecutó SQL, DDL,
migración, servidor PostgreSQL, initdb ni contexto Spring dependiente de datasource.
No hay commit, push, staging, borrado ni traslado de históricos.

## 2. Auditoría de scripts y fuentes

Se leyeron AGENTS.md, documentación e inventario 7D.1, scripts/README.md,
README/MATRIZ_JPA/DISCREPANCIAS y plan V4.6, README de migraciones, documentación
7B.3 y antecedentes 7C.1–7C.4. Se revisaron el inventario completo, el esquema y
los bloques posteriores del histórico, DDL/catálogos V4.6, migración 7B.3 y ambos
SQL 7D.1. Se inspeccionaron las 12 entidades, clave embebida, enums, numeración de
ComprobanteService, generadores/ensamblador/verificador y pruebas existentes.

El [inventario de 42 archivos](inventario-scripts.md) asigna categoría, acción,
destino y condición a cada archivo. Las
[referencias entrantes](referencias-entrantes.txt) incluyen consumidores Java,
Python y documentación. No se movieron rutas; las referencias históricas siguen
apuntando al artefacto auditado en su etapa. Se actualizaron AGENTS, índice de
scripts, aviso operativo V4.6 y tabla de instalación 7B.3.

Los generadores V4.6 leen el histórico y escriben al importar; no se ejecutaron.
Su verificador asume el contrato previo y no maneja el byte[] de 7B.3. Se conserva
la evidencia antigua, sin atribuirle nuevas ejecuciones ni regenerar SQL masivamente.

## 3. Matriz JPA contra SQL

La [matriz de objetos](matriz-jpa-sql.md), entregada también en el chat antes de
editar, contiene dependencia, definición V4.6, delta posterior, definición
canónica y prueba por objeto. El CSV explicita los 79 campos con tipo PostgreSQL,
nulabilidad, modo identity, generación almacenada y expresión/default.

Tablas: `cliente`, `vehiculo`, `empleado`, `usuario`, `servicio`, `metodo_pago`,
`orden_atencion`, `detalle_orden`, `pago`, `comprobante`, `producto` y
`movimiento_inventario`. Hay **12 PK, 10 UNIQUE y 12 FK**: 34 claves en total,
24 CHECK y once índices explícitos aparte de los índices de PK/UNIQUE.

Se preservan `SMALLINT` de cantidad, precisión monetaria, longitudes varchar,
subtotal generado STORED y las identidades ALWAYS o BY DEFAULT originales.
Los CHECK preservan stock/mínimo/costo, cantidad positiva y enums de movimiento,
documentos/teléfono, cargos/usuario, duración/precio, estados/importes/numeración
y las tres relaciones temporales de Atención. La autorización del actor y las
transiciones de estado continúan en los servicios, no se inventan triggers nuevos.

Funciones y triggers incluidos:

| Función | Trigger | Evento |
|---|---|---|
| fn_validar_roles_orden | trg_orden_valida | BEFORE INSERT OR UPDATE, ROW, orden_atencion |
| fn_validar_fecha_ingreso_orden | trg_orden_validar_ingreso | BEFORE INSERT, ROW, orden_atencion |
| fn_recalcular_total_orden | trg_detalle_total | AFTER INSERT OR UPDATE OR DELETE, ROW, detalle_orden |
| fn_validar_comprobante | trg_comprobante_valida | BEFORE INSERT OR UPDATE, ROW, comprobante |

No hay trigger de stock adicional: ProductoService escribe saldo e historial en
su transacción. Los roles históricos solo se revalidan si cambia la asignación.
Se conserva la política de ingreso con margen de un minuto solo en INSERT.

## 4. Diferencias histórico / V4.6 / 7B.3 / etapas posteriores

El histórico **no equivale** al instalador V4.6: tiene fecha_hora_entrega y
ck_orden_fechas, sin duración ni las tres fechas posteriores, teléfono nullable,
movimientos inicialmente con otra capitalización, triggers anteriores y datos
mezclados. Sí recibió instantanea en 7B.3. No se copia como base del instalador.

V4.6 ya tiene las cuatro fechas, duración y reglas actuales de su etapa, pero
solo 78 columnas: no incluye instantanea. El canónico conserva sus columnas,
CHECK, índices, funciones y eventos; añade **dentro de CREATE TABLE comprobante**
`instantanea BYTEA`, nullable y sin default. No añade ALTER al final ni reconstruye
historia. Se mantienen unicidad por pago y por `(tipo,serie,numero)`; el servicio
usa series internas BI01/FI01 y número derivado del ID de pago. No es emisión SUNAT.

7C.1–7C.4 cambian validaciones/ciclo de vida de UI y servicios, sin exigir nuevas
columnas. 7D.1 prepara la retirada opcional y condicionada de la antigua en bases
existentes; el instalador nuevo nunca la crea ni ejecuta aquella retirada.

Las cuatro fechas son TIMESTAMP sin zona, sin truncamiento de precisión:

- fecha_hora_ingreso: obligatorio, default CURRENT_TIMESTAMP.
- fecha_hora_entrega_estimada: nullable; no anterior al ingreso.
- fecha_hora_finalizacion: nullable; no anterior al ingreso.
- fecha_hora_entrega_real: nullable; requiere finalización y no puede precederla.

## 5. Contrato del instalador y de las actualizaciones

El archivo comienza con BEGIN y termina con un único COMMIT; configura zona
America/Lima, search_path pg_catalog/public, lock_timeout=10s y
statement_timeout=120s. Tablas en orden de FK, índices/CHECK, funciones, triggers
y finalmente catálogos. No usa DROP, TRUNCATE, OR REPLACE, IF NOT EXISTS ni
sobrescritura de objetos. ON DELETE CASCADE solo conserva la relación vigente
del detalle con su orden en el esquema nuevo; no es una orden de limpieza.

La guarda falla por defecto. En una **copia privada**, editar solamente estos
inicializadores, dejando intactas las comparaciones con los marcadores:

| Variable | Valor que debe aportar el operador |
|---|---|
| base_objetivo | Nombre exacto de base nueva autorizada |
| servidor_objetivo | IP exacta que devuelve host(inet_server_addr()), no solo DNS del cliente |
| puerto_objetivo | Puerto exacto observado por PostgreSQL; 0 rechaza |
| usuario_objetivo | current_user autorizado, con permisos de creación en public |
| autorizacion | Referencia externa de aprobación para instalación nueva, mínimo 12 caracteres |

El marcador no concede autorización. Se exige base no plantilla, public ya
existente y vacío de objetos, sin esquemas de usuario adicionales, extensiones
distintas de plpgsql ni event triggers activos. Se revisan pg_class, pg_proc,
pg_type y dependencias del namespace, no solo tablas con filas. No se modifica
la ACL de public ni se crea un esquema faltante. Reservar ejecución exclusiva,
sin escritores/DDL concurrentes: la comprobación de vacío no sustituye esa ventana.

| Instalación nueva | Actualización de una base existente |
|---|---|
| Únicamente canónico; public vacío | Diagnóstico y ruta compatible con el origen |
| 79 columnas, sin antigua | V4.6 aditiva conserva antigua y exige mapas con evidencia |
| Instantánea definida al crear | 7B.3 solo si falta, sin relleno histórico |
| Catálogos iniciales en la transacción | No reemplazar precios, duraciones ni catálogos administrados |
| Verificador 7D.2 estricto | Verificador V4.6 + controles 7B.3 y revisión específica; puede haber columnas/CHECK históricos compatibles adicionales |
| Repetición debe rechazarse | No reejecutar migraciones ya aplicadas |

No ejecutar el verificador estricto de instalación nueva como supuesto reparador
de una base migrada: detectaría las diferencias históricas conservadas. 7D.1
requiere respaldo restaurado, revisión de consumidores, columna totalmente NULL,
ausencia de dependencias y autorización separada; puede quedar sin aplicar.

## 6. Catálogos esenciales y ausencia de datos demo

Se integran las nueve filas del archivo V4.6 de catálogos:

| Servicio inicial | Precio base | Duración en minutos |
|---|---:|---:|
| Lavado basico | 20.00 | 30 |
| Lavado completo | 35.00 | 60 |
| Limpieza interior | 30.00 | 45 |
| Encerado | 25.00 | 40 |

Métodos: EFECTIVO, TARJETA, YAPE, PLIN, TRANSFERENCIA. El servicio y método se
identifican por nombre y PK generada, sin presuponer IDs. Son catálogo operativo
inicial heredado, no personas ni transacciones de demostración. El software
necesita servicios seleccionables para registrar órdenes y métodos para pagar;
estos nombres/precios son el punto de partida V4.6, no reglas universales de negocio.

Quedan vacías las otras diez tablas. No hay clientes, vehículos, empleados,
usuarios, órdenes, detalles, pagos, comprobantes, productos ni movimientos por
defecto. No hay contraseñas, hashes fijos ni instantáneas inventadas. Las demos
históricas no se ejecutan; su revisión corresponde a después de la etapa 7.
El alta inicial autorizada de un administrador es un procedimiento operativo
separado, pendiente para el ensayo; no se incorpora como dato ficticio del esquema.

## 7. RED–GREEN–REFACTOR

[InstalacionUnicaTest.java](../../../src/test/java/com/gatrix/sistemaGatrix/model/service/InstalacionUnicaTest.java)
es barrera estática y caracterización, sin datasource. Los logs íntegros nuevos
están en target/7d2-*.log; [evidencia-tdd.txt](evidencia-tdd.txt) resume comandos y
resultados reales. No se modifican resultados pasados.

- **RED** antes de crear SQL: 6 pruebas, 5 fallos, 0 errores/omisiones. Fallan
  aserciones explícitas de ausencia del canónico y verificador. La caracterización
  histórico/V4.6/7B.3 pasa. No se atribuye a V4.6 un defecto temporal inexistente.
- Primer GREEN detectó una diferencia CR final en la representación de columna
  del test: 11 pruebas, 1 fallo, 0 errores. Se corrigió el lector estático con strip;
  no se cambió SQL para hacer pasar esa diferencia de fin de línea.
- **GREEN** corregido: 11 pruebas de InstalacionUnicaTest y EsquemaFechaEntregaTest,
  cero fallos, errores u omisiones. Refleja las anotaciones reales de 12 entidades,
  79 campos, tipos y nulabilidad; compara DDL V4.6 salvo el delta bytea, funciones,
  eventos, restricciones e índices; orden, guardas y catálogos.
- **REFACTOR**: contrato CSV y barrera léxica separados de la instalación;
  verificador con expectativas explícitas, fuentes históricas intactas. Reejecución
  focal final: **13 pruebas**, cero fallos, errores u omisiones. Incluye contraste
  adicional de las 12 FK, diez unicidades y PK simple/compuesta contra JPA real,
  además de metadatos/HQL sin proveedor de conexiones. Auditoría local al cierre,
  resultados en evidencia-tdd.txt.

No se presenta la búsqueda textual ni la reflexión como equivalencia PostgreSQL.
Los mocks tampoco demuestran restricciones, concurrencia ni durabilidad reales.

## 8. Verificador de solo lectura y límites de herramientas

02_verificacion_instalacion.sql (verificador de la propuesta anterior retirado; no es una ruta vigente) usa
REPEATABLE READ READ ONLY, guardas de identidad y excepciones; no instala tablas,
funciones, tipos, índices ni extensiones, no ejecuta DML ni SQL dinámico. Los
cuerpos esperados de funciones son **literales**, no CREATE FUNCTION. Debe
ejecutarse completo con ON_ERROR_STOP; cualquier error invalida la aceptación.

Comprueba exactamente 12 tablas/79 columnas, tipos y nulabilidad, identities y
secuencias asociadas, defaults/subtotal STORED, las cuatro fechas y ausencia de
antigua, bytea nullable sin default, 34 claves con columnas/relaciones/acciones FK,
24 CHECK validados, once índices explícitos, disponibilidad de índices de clave,
cuatro cuerpos y atributos de funciones, cuatro triggers activos con función y
eventos correctos, ausencia de RLS/herencia y catálogos. Emite definiciones y
conteos de tablas operativas para inspección (cero al instalar).

El contrato es explícito y no lee el instalador ni lo usa para repararse. CSV y
VALUES se cotejan por la barrera local; JPA se contrasta desde Java por reflexión.
Las expresiones de CHECK/default se comparan normalizando casts del deparser,
espacios y paréntesis. **Esto no es una prueba general de equivalencia lógica**;
revisar también la salida completa, especialmente agrupación, casts, collation y
opclasses. Funciones se comparan estrictamente por cuerpo normalizando CRLF.
Cambios del deparser de otra versión pueden requerir revisión explícita, no omitir
aserciones para forzar un OK. El verificador usa metadatos de PostgreSQL 15+;
el ensayo objetivo se prepara para PostgreSQL 18, cuya CLI local es 18.3.

Herramientas disponibles: Java 21.0.12.1 Temurin, Maven Wrapper 3.9.16, Python
3 del runtime local y psql 18.3. psql solo se invocó con --version: **no analiza
SQL sin servidor**. No están instalados pglast, sqlparse ni pytest en ese runtime;
no existe target/sql-audit-tools de la evidencia antigua. No se instalaron paquetes.

verificar_estatico.py no tiene dependencias: revisa cierre de literales/bloques,
comentarios/paréntesis, sentencias, conteos, 79 columnas, CSV/VALUES, ausencia de
antigua y escrituras del verificador (incluye DO, sin interpretar literales de
cuerpos esperados). Tres mutaciones DDL/DML/dinámicas se rechazan. Resultado:
64 sentencias de instalación y 23 de verificación. **No analiza toda la gramática
SQL/PLpgSQL ni resuelve objetos. La sintaxis completa y el comportamiento quedan
pendientes de PostgreSQL real.** No se usa la validación histórica pglast como
evidencia de esta versión.

Referencias primarias consultadas para revisar los mecanismos: PostgreSQL
define las operaciones rechazadas por una transacción de
[solo lectura](https://www.postgresql.org/docs/18/sql-set-transaction.html).
Los catálogos documentan la función/eventos/habilitación del
[trigger](https://www.postgresql.org/docs/18/catalog-pg-trigger.html) y los atributos
de unicidad, validez y disponibilidad de los
[índices](https://www.postgresql.org/docs/18/catalog-pg-index.html).
La consulta de documentación tampoco acredita ejecución del paquete.
La expectativa del CHECK de longitud usa comparaciones >= y <= para reflejar la
expansión de BETWEEN, cuya equivalencia documenta PostgreSQL en
[comparaciones](https://www.postgresql.org/docs/18/functions-comparison.html).

## 9. Regresión automatizada sin datasource

Entorno efectivo verificado con ./mvnw.cmd -v y JAVA_HOME de Temurin 21.
No se leyeron credenciales ni configuración local privada. Maven offline con
dependencias ya disponibles; Mockito como agente explícito del fork Surefire.

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:MAVEN_USER_HOME='C:/Users/Eduardo/.m2'
./mvnw.cmd -v
./mvnw.cmd -o test '-Dtest=InstalacionUnicaTest'
./mvnw.cmd -o test '-Dtest=InstalacionUnicaTest,EsquemaFechaEntregaTest'
./mvnw.cmd -o compile package '-DskipTests'
./mvnw.cmd -o test '-Dtest=*Test,!SistemaGatrixApplicationTests,EmpleadoMascarasJarIT,EmpleadosFiltrosJarIT,FinanzasJarIT,PagoJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-DargLine=-javaagent:C:/Users/Eduardo/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar'
git diff --check
```

Compilación y empaquetado satisfactorios. Primera regresión: 841 pruebas aprobadas.
Tras ampliar el contraste de claves JPA se repitió la suite completa: **842 pruebas,
cero fallos, errores u omisiones**, 2:32 min. Incluye entidades/HQL sin conexión, Atención,
fechas/estimación/finalización/entrega, stock/movimientos con mocks, autorización,
pagos, Word/comprobantes/7B.3, 7C.1–7C.4, 7D.1, validaciones y FXML real con
fábricas Spring. Propiedades de JAR activan las comprobaciones de recursos;
las cuatro clases JarIT indicadas se ejecutan explícitamente. Conteos focalizados
se solapan y no se suman a la regresión.

Se excluyeron SistemaGatrixApplicationTests y las IT PostgreSQL
(ProductoStockPostgresIT, RegistroAtencionPostgresIT, FinalizacionPostgresIT).
No se usa la base habitual ni se arranca Spring Boot completo durante esta entrega.
Antes de la suite se respaldaron 84 PNG versionados con SHA-256. Se repusieron
solo siete salidas regeneradas por tests y se comprobaron los 84 hashes. Ninguna
captura ni evidencia histórica queda modificada.

## 10. Aceptación manual exacta — PREPARADA, NO EJECUTADA

Todos los comandos de esta sección son instrucciones futuras para el operador,
**no autorización ni evidencia de ejecución**. Crear bases, aprovisionar cuentas,
escribir datos y ensayar fallos requieren autorización específica del entorno.
No usar la base habitual, restaurar sobre ella ni aplicar scripts de actualización.
Guardar copias personalizadas, credenciales y resultados privados fuera de Git.

### 10.1 Crear e identificar el destino desechable

Obtener autorización que identifique servidor, puerto, base nueva, propietario,
versión y alcance (instalación, cuentas y operaciones sintéticas de aceptación).
Elegir nombre nuevo, por ejemplo gatrix_7d2_pruebas, y ventana sin otros escritores.
El operador crea la base mediante su procedimiento aprobado. Ejemplo equivalente:

```powershell
$pgBin='C:/Program Files/PostgreSQL/18/bin'
$hostPrueba='SERVIDOR_AUTORIZADO'
$puertoPrueba=0 # sustituir por puerto aprobado
$basePrueba='gatrix_7d2_pruebas'
$operadorPrueba='USUARIO_AUTORIZADO'
& "$pgBin/createdb.exe" --host=$hostPrueba --port=$puertoPrueba --username=$operadorPrueba --owner=$operadorPrueba --template=template0 --encoding=UTF8 --maintenance-db=postgres $basePrueba
if ($LASTEXITCODE -ne 0) { throw 'Creación rechazada; detenerse, no reutilizar otra base' }
& "$pgBin/psql.exe" -X -v ON_ERROR_STOP=1 --host=$hostPrueba --port=$puertoPrueba --username=$operadorPrueba --dbname=$basePrueba --command="SELECT current_database(),host(inet_server_addr()),inet_server_port(),current_user,version(); SELECT nspname FROM pg_namespace ORDER BY 1; SELECT c.relname,c.relkind FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='public'; SELECT proname FROM pg_proc WHERE pronamespace='public'::regnamespace; SELECT typname FROM pg_type WHERE typnamespace='public'::regnamespace;"
if ($LASTEXITCODE -ne 0) { throw 'Identidad no verificada' }
```

La autenticación debe usar el mecanismo privado aprobado (prompt/servicio/archivo
protegido), nunca contraseña en comandos/logs. Cotejar la salida con autorización:
no basta el nombre de base. Confirmar public vacío, ausencia de objetos adicionales
y que el propietario puede crear allí. No ejecutar CREATE SCHEMA/DROP para adaptar
un entorno desconocido; revisar. Preparar copias privadas de ambos SQL, ajustar
solo inicializadores de identidad y autorización, revisar su diff y guardar huellas.

### 10.2 Ejecutar instalación completa y comprobar metadatos

```powershell
$instaladorRevisado='RUTA_PRIVADA/01_instalacion_desde_cero.sql'
$verificadorRevisado='RUTA_PRIVADA/02_verificacion_instalacion.sql'
& "$pgBin/psql.exe" -X -v ON_ERROR_STOP=1 --host=$hostPrueba --port=$puertoPrueba --username=$operadorPrueba --dbname=$basePrueba --file=$instaladorRevisado
if ($LASTEXITCODE -ne 0) { throw 'Instalación fallida: no continuar' }
& "$pgBin/psql.exe" -X -v ON_ERROR_STOP=1 --host=$hostPrueba --port=$puertoPrueba --username=$operadorPrueba --dbname=$basePrueba --file=$verificadorRevisado
if ($LASTEXITCODE -ne 0) { throw 'Verificación fallida: no abrir la aplicación' }
```

Ejecutar archivos completos, sin seleccionar fragmentos ni añadir --single-transaction.
Exigir COMMIT sin errores, 12 tablas/79 columnas, cuatro fechas y ninguna antigua,
instantanea bytea nullable sin default, nueve filas de catálogo y las otras diez
tablas vacías. Comparar definiciones emitidas con el contrato, no solo el último
mensaje. Si Query Tool mantiene una transacción abortada, hacer ROLLBACK y detenerse.

### 10.3 Bootstrap autorizado y Hibernate validate

La instalación no tiene usuario inicial ni flujo público para crearlo. Antes de
login, el responsable debe aprobar y preparar **fuera del instalador** un empleado
ADMINISTRADOR activo y su usuario activo, con DNI/nombre de usuario válidos y hash
BCrypt recién generado por el codificador de la aplicación. No tomar IDs fijos,
hashes históricos ni contraseñas demo. Registrar autorización sin datos personales.
Plantilla de la operación a revisar en la copia privada del ensayo (no ejecutar aquí):

```sql
BEGIN;
WITH alta AS (
 INSERT INTO public.empleado(dni,nombres,apellidos,cargo,activo)
 VALUES (:'admin_dni',:'admin_nombres',:'admin_apellidos','ADMINISTRADOR',true)
 RETURNING id_empleado
)
INSERT INTO public.usuario(id_empleado,nombre_usuario,clave_hash,activo,fecha_creacion)
SELECT id_empleado,:'admin_usuario',:'admin_hash_bcrypt',true,CURRENT_TIMESTAMP FROM alta;
COMMIT;
```

Los parámetros se aportan por mecanismo privado, sin hashes ni claves en el historial
de terminal/logs. La plantilla no es semilla ni segundo instalador de esquema.
Si no está autorizado este bootstrap, **detener la aceptación de login** y registrar
el bloqueo; no introducir una cuenta por defecto.

Abrir una terminal aislada con las variables privadas DB_URL, DB_USERNAME y
DB_PASSWORD dirigidas al destino confirmado. Usar perfil `7d2-aislado` para no
cargar application-dev.properties habitual. Forzar explícitamente el perfil y
modo validate; no usar create/update/create-drop. Con el JAR de este HEAD:

```powershell
# DB_URL/DB_USERNAME/DB_PASSWORD ya proporcionadas de forma privada al proceso.
& "$env:JAVA_HOME/bin/java.exe" -jar target/sistemaGatrix-0.0.1-SNAPSHOT.jar --spring.profiles.active=7d2-aislado --spring.jpa.hibernate.ddl-auto=validate
```

Cotejar el destino antes del arranque por el mecanismo local de configuración;
capturar solo diagnóstico sin credenciales. Exigir inicio sin error de validación.
Hibernate validate no verifica todos los CHECK/índices/triggers: conservar ambas
evidencias. Si se ensaya contextLoads explícitamente, debe llevar las mismas
variables y perfil aislado autorizado; no forma parte de la regresión ya ejecutada.

### 10.4 Login, módulos y operaciones básicas

1. Login del administrador inicial. Debe acceder a Dashboard, Atención, Almacén,
   Finanzas y Empleados con tablas operativas inicialmente vacías. Logout y nuevo login.
2. Mediante Empleados, en el ensayo autorizado crear cuentas de recepción y operario
   con datos de prueba controlados; no importar perfiles demo históricos. Verificar
   recepción: Dashboard/Atención/Finanzas; operario: Dashboard/Almacén. Denegaciones
   conservan sesión; identidad invalidada vuelve a login. Notificaciones respeta cargo.
3. En Atención registrar cliente/vehículo de aceptación, recepcionista/operario activos
   y catálogo seleccionado. Ingreso futuro → REGISTRADA; ingreso actual → EN_PROCESO.
   Probar estimación AUTOMATICA (duraciones persistidas), MANUAL y CONSERVAR al editar,
   precisión no editada y NULL de estimación permitido. Anotar ID real, sin asumir 1.
4. Finalizar orden del ensayo: registra fecha de finalización, FINALIZADA. Pago completo
   confirmado por total persistido → PAGADA. Entregar → ENTREGADA con entrega real >=
   finalización. Rechazar entrega sin pago/finalización y segundo intento. Estimada no
   reemplaza finalización ni entrega. Revisar cuatro fechas mediante consulta privada.
5. En Almacén alta con saldo positivo → ENTRADA de apertura. ENTRADA suma, SALIDA sin
   exceder saldo, AJUSTE fija saldo positivo. Editar catálogo conservando stock vigente.
   Comprobar historial, rechazo de negativos y duplicados por mayúsculas/espacios externos.
6. Finanzas rechaza segundo pago por orden. Emitir comprobante sintético de la orden
   pagada, comprobar fila confirmada y `octet_length(instantanea)>0` desde otra conexión.
   Reexportar misma fila/numeración tras cambios controlados de fichas, comparar Word e
   instantánea original. FACTURA requiere RUC de once dígitos; no usar documentos reales
   para datos sintéticos. No reconstruir instantáneas NULL de legados.

Consulta de aceptación sobre el destino ya identificado (solo lectura):

```sql
BEGIN READ ONLY;
SELECT id_orden,estado,fecha_hora_ingreso,fecha_hora_entrega_estimada,
       fecha_hora_finalizacion,fecha_hora_entrega_real,total
FROM public.orden_atencion ORDER BY id_orden;
SELECT id_comprobante,id_pago,tipo,serie,numero,fecha_emision,monto_total,
       instantanea IS NOT NULL AS tiene_instantanea,octet_length(instantanea) AS bytes
FROM public.comprobante ORDER BY id_comprobante;
SELECT column_name,data_type,is_nullable,column_default
FROM information_schema.columns WHERE table_schema='public'
 AND ((table_name='orden_atencion' AND column_name LIKE 'fecha_hora_%')
   OR (table_name='comprobante' AND column_name='instantanea')) ORDER BY 1;
COMMIT;
```

La consulta de fechas debe devolver las cuatro actuales y nunca la antigua. La
emisión nueva debe persistir instantánea; el schema permite NULL para compatibilidad.

### 10.5 Rechazo de repetición, fallos y cierre del ensayo

Detener aplicación y otros escritores. Conservar respaldo lógico del entorno del
ensayo y sus huellas/conteos antes del segundo intento. Reejecutar **el instalador
completo**, con las mismas guardas revisadas. Esperar código psql no cero y excepción
de public no vacío. No continuar como si hubiera éxito. Abrir conexión nueva,
repetir verificador y comparar filas, instantáneas, fechas, objetos y numeración
con el control anterior: todo debe permanecer igual. El verificador sigue admitiendo
datos operativos del smoke test; sus conteos ya no serán cero.

En otra base desechable autorizada, ensayar identidades/marcadores incorrectos,
public con objeto aislado (incluido tipo/rutina), event trigger y fallo intermedio
del archivo en copia privada para demostrar rollback total. No rebajar guardas ni
alterar el canónico versionado. Para comparar ruta existente, usar otra copia de
origen histórico reconocido, V4.6/mapas/7B.3 y su verificación correspondiente;
conservar fechas/columnas/datos legados, sin forzar identidad con instalación nueva.

Registrar versión real de PostgreSQL, JAR/HEAD, huellas SQL, identidad autorizada,
códigos de salida, resultados, metadatos y flujos, sin secretos/datos personales.
Completar también el plan V4.6 (antecedente: `git show a3e1b60:scripts/db/v4.6/validacion/PLAN_ACEPTACION.md`)
en lo aplicable: concurrencia/locks, total de detalles, roles históricos, overflow,
errores de commit/publicación Word. La eliminación de bases de ensayo queda a
cargo de un procedimiento autorizado separado; no se entrega DROP DATABASE.

## 11. Plan y estado de limpieza

Hay **42 archivos físicos en scripts**, tres con definiciones completas de esquema
y **una sola ruta canónica vigente**. Los otros dos completos son antecedentes,
no equivalentes ni acreditados para retirada. Migraciones de V4.6, 7B.3 y propuesta
condicionada 7D.1 siguen disponibles con sus controles. Los fragmentos de comun no
son ejecutables por separado. No se retira V4.5 sin confirmar sustitución de su
procedimiento de actualización por mapas revisados.

El [inventario](inventario-scripts.md) lista cada pendiente de archivo/traslado o
retirada. La limpieza completa exige aceptación PostgreSQL de instalación y
actualización, desacoplar/archivar generadores con entradas verificadas, probar
regeneración en copia y actualizar consumidores. **No se borra el histórico mientras
generar_base.py y ensamblar.py dependan de él.** Las migraciones se trasladarán con
documentación/fuentes, nunca se borrarán porque exista un instalador nuevo.

## 12. Riesgos y bloqueos pendientes

- Falta ejecución real autorizada: sintaxis completa, resolución, defaults deparser,
  triggers, permisos, locks, rollback, JPA validate y flujos no están certificados.
- No hay parser PostgreSQL local de desarrollo disponible; la barrera léxica no lo
  sustituye. No se instalan dependencias sin autorización.
- Falta autorización concreta y bootstrap privado para el ensayo de login; no se
  incluye administrador ficticio ni se toma la base habitual.
- Las guardas requieren copia revisada y ventana exclusiva; no verifican la antigüedad
  cronológica de la base ni equivalen a un control externo de autorización.
- No se modifican reglas de negocio de V4.6 ni se garantiza que una base real ya las
  tenga. Índice de producto y demás objetos deben comprobarse en ese destino.
- Generadores acoplados e históricos completos permanecen. La limpieza física no está
  terminada y requiere las condiciones del inventario; no se fuerza su eliminación.

## 13. Archivos modificados y nuevos

Modificados: AGENTS.md; scripts/README.md; scripts/db/v4.6/README.md;
docs/tdd/comprobantes-historico-7b3/README.md (solo fila operativa nueva).

Nuevos: scripts/01_instalacion_desde_cero.sql; InstalacionUnicaTest.java en
src/test/java/com/gatrix/sistemaGatrix/model/service/; este directorio con README,
matriz-jpa-sql.md, inventario-scripts.md, contrato-columnas.csv,
02_verificacion_instalacion.sql, verificar_estatico.py, referencias-entrantes.txt
y evidencia-tdd.txt. Logs completos y respaldos PNG locales en target/7d2-*.

No cambian entidades/servicios/controladores de producción, configuración privada,
FXML/CSS/imágenes, SQL históricos, migraciones, generadores ni evidencias pasadas.

## 14. Estado Git

Misma rama y HEAD iniciales; cuatro archivos versionados modificados y diez nuevos
(ocho en esta carpeta, más instalador y test), sin staging. git diff --check se
registra al cierre en evidencia-tdd.txt. No se hizo commit, push, reset ni clean.
7D.2 queda preparada para revisión técnica y ensayo aislado; no se ejecutaron
migraciones y no se declara completada la aceptación real de PostgreSQL.
