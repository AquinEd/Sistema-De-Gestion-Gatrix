# 7F.1 — Regresión integral con Java 21 y PostgreSQL

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

19/11/2026, America/Lima. Preparada para revisión y aceptación técnica.
**918 casos únicos aprobados en la selección final**, cero fallos, errores u
omitidos. La aceptación manual del equipo de destino sigue pendiente.
No se afirma ausencia universal de defectos fuera de los recorridos ensayados.

## Entorno y auditoría inicial

- Directorio: `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`.
- Rama inicial y final: `test/regresion-integral-7f1`; no se creó otra rama.
- HEAD inicial y final: `fbb43f5fe4dd49933e15646e5d878abfaa08ef93`.
- Worktree principal limpio al comenzar; se revisaron los otros worktrees sin modificarlos.
- Se leyó `AGENTS.md`, POM, Maven Wrapper, README, perfiles, recursos de prueba,
  las cuatro IT PostgreSQL anteriores, las IT de JAR y los dos SQL de `scripts/`.
- Windows 11 amd64; Eclipse Adoptium JDK **21.0.12.1**; Wrapper 3.3.4,
  Maven **3.9.16**; Spring Boot **4.1.1**, Hibernate **7.4.5.Final**,
  JavaFX **21.0.6**, PostgreSQL **18.3**. Maven operó offline (`-o`).
- [resumen histórico: Herramientas efectivas](../cierre-academico-7f3/archivos-retirados.tsv).
- `application.properties` activa dev y `ddl-auto=validate`. No se leyó el
  contenido de la configuración local ni se utilizó su conexión. Las ejecuciones
  Spring con datasource fijaron perfil, URL, usuario y contraseña vacía del
  clúster efímero. No se copiaron credenciales reales a la evidencia.
- Surefire 3.5.6 ejecuta las convenciones `Test*`, `*Test`, `*Tests`, `*TestCase`;
  el POM no configura Failsafe ni una selección automática de `*IT`.
  Está excluido el motor JUnit Vintage. No hay pruebas `@Disabled` encontradas.

## Matriz y conteo sin solapamientos

La evidencia identifica **91 clases con pruebas**, más tres auxiliares sin casos:
`FxTestSupport`, `FalloInitializeController` y `CsvLectura` (94 fuentes de prueba).
El [inventario completo](evidencias/inventario-pruebas.tsv) detalla para cada
clase PostgreSQL, toolkit JavaFX, JAR, filesystem, contexto Spring y activación.
Los [resumen histórico: casos finales](../cierre-academico-7f3/archivos-retirados.tsv) y
[resúmenes por clase](evidencias/suites-finales.tsv) conservan nombres,
resultados y tiempos sin propiedades JVM ni filas de negocio.

| Categoría disjunta | Casos aprobados | Alcance |
|---|---:|---|
| Unitarias, mocks y contratos sin datasource ni toolkit gráfico | 391 | Servicios, reglas, seguridad, cálculos, HQL sin conexión, contratos SQL estáticos, CSV y Word/filesystem |
| JavaFX sin datasource, recursos del classpath de pruebas | 463 | Controles, FXML real, fábricas Spring parciales, navegación, ventanas, validación y tareas |
| Recursos/distribución desde JAR | 21 | 19 casos con JavaFX; dos inspecciones del artefacto sin toolkit |
| Integración PostgreSQL real | 42 | Nueve históricas, tres de 7E.1 y 30 de aceptación del esquema académico |
| Contexto completo Spring con PostgreSQL y validate | 1 | `SistemaGatrixApplicationTests.contextLoads` |
| **Total único final** | **918** | **0 fallos, 0 errores, 0 omitidos** |

Las categorías son exclusivas para sumar. JavaFX también interviene en los 19
casos de JAR y los tres de 7E.1: esos cruces no se vuelven a sumar. Las pruebas
de `FXCollections` sin toolkit están entre las unitarias. ClockConfig,
ComprobanteExportacion y FronteraGuardado usan infraestructura Spring parcial;
esto no equivale a arrancar JPA ni a persistir en PostgreSQL.

La primera regresión sin datasource informó **863 casos: 854 ejecutados y nueve
omitidos por condiciones de JAR**. Los nueve métodos condicionados producen
15 invocaciones al habilitar sus parametrizaciones; con cuatro IT de recursos
y dos pruebas nuevas de distribución son 21 casos de JAR. La ejecución final
de 875 casos sin datasource incluye esos 21. No se suman 863 + 875 ni las
repeticiones focales, RED, GREEN o las primeras 27 pruebas PostgreSQL.

## PostgreSQL local, efímero y aislado

[Invoke-Regresion.ps1](Invoke-Regresion.ps1) reutiliza el patrón seguro de 7E.1:
binarios PostgreSQL locales, directorio **nuevo por invocación**
`target/7f1-pg-<UUID>/pg-<puerto>`, `initdb`, escucha exclusivamente en
`127.0.0.1`, sin conexión a servidores del equipo. Se comprueba que el puerto
está libre; si hay colisión o identidad incorrecta se aborta. No se sobrescribe,
borra ni reutiliza un clúster previo. `trust` solo sirve para este ensayo local
con datos sintéticos. No hay contraseñas de PostgreSQL que publicar.

Antes de crear bases, comentar, instalar SQL o insertar fixtures, el arnés coteja
**dirección, puerto, base, usuario y `data_directory` reales** contra los del
clúster recién creado. Solo entonces entrega el destino a las pruebas. La IT
nueva repite esa guarda antes de proporcionar el datasource a Hibernate y exige
el comentario `sistemaGatrix 7F.1 efimero`, directorio real bajo `target` y opt-in.
El arnés comprueba también JDK 21.

| Grupo | Puerto | Base / usuario | Preparación |
|---|---:|---|---|
| Académica y smoke JAR (invocaciones distintas) | 55491 | `gatrix_regresion_7f1` / `regresion_7f1` | SQL 01 completo; SQL 02 por JDBC en la aceptación |
| Stock histórico | 55471 | `stock_1b_it` / `inventario_it` | SQL 01 completo, filas propias del test |
| Finalización histórica | 55472 | `atencion_7a2_it` / `atencion_it` | SQL 01 completo y fixture sintético con los IDs exigidos por la IT |
| Registro/rollback histórico | 55473 | `registro_7a3_it` / `registro_it` | SQL 01 y SQL 02 completos |
| Medición 7E.1 | 55481 | `gatrix_consultas_7e1` / `consultas_7e1` | Esquema aleatorio generado por Hibernate, separado de `public` |

Identidades y apagados: [resumen histórico: académica](../cierre-academico-7f3/archivos-retirados.tsv),
[resumen histórico: históricas](../cierre-academico-7f3/archivos-retirados.tsv),
[resumen histórico: consultas](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: JAR](../cierre-academico-7f3/archivos-retirados.tsv).
Incluyen también los intentos, cada uno con directorio distinto. Todos los
clústeres creados se detuvieron (`pg_ctl ... stop`, código 0); los cinco puertos
quedaron sin listener al terminar. Se conservaron los directorios en `target`,
ignorados por Git. No se modificaron bases existentes ni `gatrix_pruebas`.

El arnés ejecuta `psql` automáticamente: **no requiere que el usuario lo use
manualmente**. En este equipo fue necesario ejecutar los procesos fuera del
sandbox; el intento restringido no se consideró resultado funcional.

Alternativa si otro equipo no permite arrancar el clúster: preparar una instancia
PostgreSQL local exclusiva y nueva; en pgAdmin comprobar Properties (host,
puerto y usuario) y consultar `inet_server_addr()`, `inet_server_port()`,
`current_database()`, `current_user` y `current_setting('data_directory')`.
Crear una base nueva y vacía dentro de esa instancia y ejecutar completos los
dos archivos con Query Tool, en orden, sin editar. No habilitar las IT
destructivas si no se demuestra que ese directorio pertenece al entorno
efímero. Si no se dispone de ese aislamiento, limitarse a la suite sin
datasource y dejar la aceptación PostgreSQL bloqueada en ese equipo.

## Instalación real y validación de los SQL académicos

SQL originales **sin modificaciones**, ejecutados completos. El arnés verifica
cero tablas en `public` antes de SQL 01. Hibernate usa **validate**, nunca
create/update, para comprobar este esquema.

`RegresionIntegralPostgresIT.instalacionCompletaYHibernateValidate` verificó:

- Doce tablas, 12 PK, 12 FK, 10 restricciones UNIQUE, 24 CHECK y 33 índices
  (incluidos los de PK/UNIQUE). Todas las restricciones validadas e índices válidos.
- Existencia real de cada constraint/índice nombrado en el instalador y ausencia
  de borrado en cascada en las FK de detalle. La unicidad normalizada de producto
  se ensayó con un duplicado de mayúsculas y espacios rechazado por PostgreSQL.
- Cuatro funciones y cuatro triggers de aplicación, excluyendo triggers internos.
- Las cuatro fechas de Atención y ausencia de `fecha_hora_entrega` antigua.
- `comprobante.instantanea` de tipo **BYTEA**.
- Cuatro servicios activos con duración positiva, cinco métodos de pago,
  administrador inicial activo y cero comprobantes antes de datos demo.
  La autenticación real del administrador también pasó.

SQL 02 se ejecutó sobre esa instalación limpia, antes de introducir operaciones
propias. Quedaron cinco órdenes (una por estado), cinco usuarios, cinco servicios,
cinco productos y dos pagos confirmados. Se contrastaron totales contra detalles,
importes y estados de pagos, fechas de finalización/entrega y saldo respaldado
por entradas de apertura. **No creó comprobantes**. También se instaló completo
en la base histórica de Registro, donde sus cuentas sirvieron de actores reales.

La repetición completa de SQL 01 fue rechazada con **42P07** tanto antes como
después del demo. La repetición de SQL 02 fue rechazada con **23505**. Se hizo
rollback de la transacción abortada y se compararon **todas las columnas de todas
las filas de las doce tablas** antes/después, solo en memoria, sin imprimirlas.
No cambiaron registros existentes. Esto no promete continuidad de secuencias:
PostgreSQL puede consumir identidades aunque una transacción se revierta.

[resumen histórico: Aceptación real](../cierre-academico-7f3/archivos-retirados.tsv) y
[resumen histórico: contexto completo validate](../cierre-academico-7f3/archivos-retirados.tsv).
La medición 7E.1 usa `create-drop` únicamente en su esquema sintético y **no** se
presenta como sustituto de esta validación del instalador.

## Integridad, transacciones y concurrencia

| Área | Evidencia real y alcance |
|---|---|
| Atención | Alta actual EN_PROCESO, futura REGISTRADA y estimación automática; rechazo de finalizar ingreso futuro; finalización, pago y entrega; cronología persistida; entrega repetida rechazada |
| Registro/edición | Tres IT 7A.3: división por cero en INSERT real de detalle (22012), rollback de cliente/vehículo/orden/detalle, recuperación del detalle borrado y reintento válido |
| Finalización | Dos solicitudes sobre selección antigua, reasignación durante espera y excepción tras flush; rechazo del rival, estado/fecha correctos y rollback/reintento |
| Almacén | Dos salidas de siete compitiendo por diez; stock final tres; edición de catálogo que espera un movimiento y conserva saldo vigente; fallo de INSERT de historial y rollback; apertura, SALIDA, ENTRADA y AJUSTE reales |
| Finanzas | Pendientes antes/después del pago completo; comparación decimal sin depender de escala; rollback de pago y estado tras flush, seguido de reintento |
| Comprobante/Word | Vista previa sin emisión; emisión con BYTEA, número derivado del pago; histórico inmutable ante cambio de cliente; DOCX real leído con POI y logo; destino inexistente falla después de commit, comprobante permanece y reimpresión no duplica |
| Competencia financiera | Dos transacciones intentan pagar la misma orden o emitir el mismo comprobante: una confirma y la otra es rechazada por unicidad; una sola fila y numeración estable al consultar de nuevo |
| Entrega | Dos backend PID distintos; el rival espera el bloqueo de la orden y rechaza una segunda entrega tras el commit del titular |
| Totales | Trigger con INSERT, UPDATE, traslado de detalle entre órdenes y DELETE; dos inserciones concurrentes conservan total y suma de subtotales en 32 |
| Restricciones SQL | 18 casos con rollback: FK, PK, UNIQUE, nombre normalizado, stock/costo/mínimo/duración/cantidad, fechas, FK sin cascada, roles, ingreso antiguo y comprobantes inválidos |

Las competencias observan **`pg_blocking_pids` con conexiones/PID distintos**,
no infieren un lock por el tiempo de dos tareas. Hay límites de espera y de
sentencia. Las lecturas de aceptación posteriores se hacen tras retornar el
proxy, o en transacciones nuevas. No se transportó EntityManager entre hilos.

En las IT históricas solo son dobles la autorización de Stock y la sesión de
Finalización/Registro; servicios, repositorios, PostgreSQL y transacciones son
reales. En la IT nueva también son reales autenticación, sesión y autorización;
la sesión se mantiene en un mismo actor durante las competencias.

Las reglas adicionales de edición/estimación MANUAL y CONSERVAR, límites,
stock/desbordamiento, datos inválidos, cuentas de empleados y escenarios de
commit incierto conservan su cobertura unitaria/JavaFX. No se atribuye a esos
mocks una prueba de rollback físico. Las desconexiones de red en commit y la
recuperación después de caída del proceso no se provocaron.

## Seguridad y permisos

Pasaron AccesoService, AutorizacionServicios, ClientesPermisos, AuthService,
NotificacionesVisibilidad, NavegacionPermisos y SesionInvalidadaUi, entre otras
clases del inventario. La aceptación PostgreSQL autentica los tres cargos,
comprueba agregados Dashboard compartidos, permite/deniega listados según cargo
y recarga la identidad después de desactivar una cuenta persistida: sesión
inválida y autenticación deshabilitada, sin eliminar controles para pasar casos.
La contraseña errónea se rechaza. Las pruebas previas conservan los casos de
empleado inactivo/eliminado, sesión ausente y autorización envuelta en UI.

## Consultas 7E.1, JavaFX 7E.2 y decisión 7E.3

Los tres casos de `ConsultasRendimientoPostgresIT` pasaron con PostgreSQL real,
incluidos volúmenes 20/200 y permisos/vacíos/exclusión. Se preservaron sus
aserciones y evidencia histórica. Las [32 mediciones históricas resumidas](evidencias/mediciones-resumen.tsv) conservan operación, volumen, consultas, entidades y nanosegundos. Los volcados repetidos de SQL se retiraron en 7F.3; no son mediciones nuevas.

| Operación | SQL N=20 / 200 | Entidades N=20 / 200 |
|---|---|---|
| Pendientes de pago | 2 / 2 | 37 / 307 |
| Empleados | 2 / 2 | 2 / 2 |
| Últimas tres atenciones | 2 / 2 | 8 / 8 |
| Total ingresos | 2 / 2 | 2 / 2 |
| Abrir Producto / duplicado del formulario | 2 / 2 cada operación | 2 / 2 |
| Atención página, siguiente, filtros | 5 / 5 cada operación | 66 / 66 |
| Notificaciones | 3 / 3 | 2 / 2 |
| Dashboard (cuatro agregados) | 8 / 8 | 8 / 8 |

No reapareció el N+1 de las operaciones optimizadas. Pendientes sigue cargando
los detalles necesarios del resultado; pagos/productos mantienen listas que
crecen con el volumen. Los tiempos son muestras de operación completa y
materialización, **no** un benchmark del servidor ni percentiles de red.

Pasaron `FxThreadAuditTest`, `FxWriteAuditTest`, `FxConcurrencyTest`,
`FxProductoConcurrencyTest` y `FxWordConcurrencyTest`: respuesta del hilo FX,
trabajadores/cola acotados, rechazo sin ejecutar I/O en FX, resultados obsoletos,
cierre de lecturas, guardado único, identidad del trabajador, cierre durante
tareas, protección de escrituras y publicación después de commit.
Las pruebas con gestor transaccional simulado se identifican como tales;
las transacciones PostgreSQL reales se detallan arriba.

**7E.3 se cierra sin implementar caché.** Las mediciones y resultados actuales
no demuestran beneficio suficiente que justifique sus costes de invalidación,
visibilidad de permisos y coherencia. No se añadió caché local, distribuida,
de consultas ni de segundo nivel. Una propuesta futura requerirá nueva medición.

## Compilación, JAR y arranque

Compilación y empaquetado Spring Boot aprobados. Artefacto:
`target/sistemaGatrix-0.0.1-SNAPSHOT.jar`, **71 822 353 bytes**;
SHA-256 `1F7590865B561DBC9B35CB71383DE0E744E777CCB94E2B4F25FD89B3010E9900`.

Las pruebas del JAR comparan bytes de **227 clases, 22 FXML, 10 CSS y 81 imágenes**
contra los recursos compilados, verifican manifest de Boot, ausencia de rutas
personales en FXML/CSS y exclusión de configuración privada. Los otros 19 casos
cargan recursos desde `jar:...!/BOOT-INF/classes/`, con CSS/imágenes y fábricas
Spring. La búsqueda en fuentes/recursos de producción no encontró rutas de
usuario/equipo absolutas. Las rutas locales de este informe son evidencia del
entorno y no dependencias de la distribución.

`java -jar` se ejecutó contra otra base nueva instalada con SQL 01 y validate.
Se observó Login y su confirmación de salida mediante control de escritorio;
al confirmar terminó con código **0**, cerrando JPA y Hikari.
[resumen histórico: Arranque](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: resultado](../cierre-academico-7f3/archivos-retirados.tsv).
El warning de JavaFX por clases en unnamed module queda registrado en
[resumen histórico: stderr](../cierre-academico-7f3/archivos-retirados.tsv); no impidió el recorrido.
**Se generó y ejecutó un JAR; no un instalador Windows ni una imagen con JRE.**

La inspección visual histórica cubrió Finanzas, Login y confirmación de salida. Todas sus capturas se retiraron en 7F.3 por decisión del propietario; no se sustituyen por nuevas capturas.

## Defecto demostrado y RED–GREEN–REFACTOR

**D-7F1-01, corregido:** el empaquetado incluía `application-dev.properties`
ignorado por Git, exponiendo configuración privada del equipo compilador en la
distribución y pudiendo imponer su conexión al receptor. Se comprobó la entrada
del ZIP sin leer ni imprimir su contenido. Es un riesgo de distribución que
debía corregirse antes de 7F.2.

1. Se empaquetó el POM original y se ejecutó la nueva prueba de exclusión:
   **un caso, un fallo, cero errores** ([resumen histórico: RED](../cierre-academico-7f3/archivos-retirados.tsv)).
2. Corrección mínima en `maven-jar-plugin`: excluir únicamente
   `application-dev.properties`. El recurso local permanece disponible para
   `spring-boot:run`; el JAR recibe conexión por entorno/configuración externa.
3. Dos casos de distribución aprobados ([resumen histórico: GREEN](../cierre-academico-7f3/archivos-retirados.tsv)).
4. Verificación posterior del mismo comportamiento dentro de los 875 casos
   finales y arranque real del artefacto corregido. No hubo refactor de dominio.

No se modificaron SQL, entidades, repositorios, servicios de negocio,
controladores de producción ni reglas de permisos/transacciones.

Dos defectos de **fixtures históricos**, corregidos sin llamarlos RED de producto:

- `FinalizacionPostgresIT` enviaba teléfono nulo, rechazado antes de persistir.
  Se proporcionó un teléfono sintético válido; no se relajó la validación.
- `ProductoStockPostgresIT` esperaba un fallo SQL con motivo de 251 caracteres;
  la validación 7C.4 lo rechaza antes del repositorio. Ahora usa motivo válido
  e inspector de prueba por ThreadLocal que provoca división por cero en el
  INSERT real de movimiento. Exige SQLSTATE **22012**, saldo/historial intactos
  y un movimiento posterior correcto. El inspector no afecta producción ni
  los otros dos casos de concurrencia.

[resumen histórico: Primer resultado histórico: 9 casos, un fallo y tres errores](../cierre-academico-7f3/archivos-retirados.tsv).
Después de corregir los fixtures: nueve aprobados, ninguno omitido.

## Intentos, exclusiones y pendientes de ejecución

- Primer intento restringido: detenido al inicio de Mockito; sin resultado
  completo. El intento de `jstack` sobre aquel proceso tampoco respondió.
  Solo se finalizaron sus procesos identificados; la ejecución fuera del
  sandbox pasó ([resumen histórico: intento](../cierre-academico-7f3/archivos-retirados.tsv)).
- El nuevo guard de JDBC comparaba inicialmente `inet::text` con una IP sin
  máscara. Falló antes de proporcionar datasource a Hibernate; se corrigió a
  `host(inet_server_addr())`. Fue un error de arnés, no un RED funcional
  ([resumen histórico: diagnóstico](../cierre-academico-7f3/archivos-retirados.tsv)).
- El inventario inicial del JAR suponía más de diez CSS; hay exactamente diez.
  Se corrigió esa expectativa arbitraria. La prueba de exclusión privada ya
  pasaba; el fallo de inventario no es otro defecto de producto
  ([resumen histórico: intento](../cierre-academico-7f3/archivos-retirados.tsv)).
- Dos primeros ensayos de cierre del JAR agotaron la espera del arnés mientras
  seguía abierta la confirmación. Se terminaron solo esos procesos y sus
  clústeres. La repetición con confirmación por UI cerró normalmente; no se
  consideraron aprobados los intentos agotados.
- Se inspeccionó una espera durante la suite JavaFX; el volcado mostró el
  bombeo de eventos de `FxTestSupport`, la suite progresó y acabó sin errores.
- La suite sin datasource excluye deliberadamente `SistemaGatrixApplicationTests`
  y las IT, pero todos se ejecutaron por separado con destino comprobado.
  **La selección final no tiene pruebas omitidas ni IT PostgreSQL bloqueadas.**
- Los escenarios manuales siguientes no se ejecutaron, no cuentan como aprobados
  y no quedan convertidos en aceptación por la existencia de mocks.

## Comandos reproducibles y tiempos

Desde la raíz, con JDK 21 y Maven local; no ejecutar la suite por defecto contra
una conexión dev accidental. Los directorios de cada clúster deben ser nuevos.

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:MAVEN_USER_HOME=Join-Path $env:USERPROFILE '.m2'
./mvnw.cmd -v
./mvnw.cmd -o compile
./mvnw.cmd -o test '-Dtest=*Test,!SistemaGatrixApplicationTests' '-Dsurefire.forkedProcessTimeoutInSeconds=240'
# RED (solo con POM original y configuración local presente):
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test '-Dtest=DistribucionAcademicaJarIT#distribucionNoIncluyeConfiguracionLocalDeDesarrollo' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
# Con la corrección, GREEN y regresión afectada:
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test '-Dtest=DistribucionAcademicaJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
./docs/tdd/regresion-integral-7f1/Invoke-Regresion.ps1 -Grupo historicas
./docs/tdd/regresion-integral-7f1/Invoke-Regresion.ps1 -Grupo consultas
./docs/tdd/regresion-integral-7f1/Invoke-Regresion.ps1 -Grupo academica
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test '-Dtest=*Test,!SistemaGatrixApplicationTests,*JarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dsurefire.forkedProcessTimeoutInSeconds=240'
./docs/tdd/regresion-integral-7f1/Invoke-Regresion.ps1 -Grupo jar
# El grupo jar espera el cierre y confirmación por UI, con límite de tres minutos.
./docs/tdd/regresion-integral-7f1/Export-Evidencia.ps1
git diff --check
```

`-PgBin` y `-Jdk` permiten indicar las instalaciones del equipo. Las selecciones,
overrides de datasource y variables opt-in de cada IT están en el arnés; se
retiran al terminar. Los XML crudos se guardan bajo `target/7f1-reports` y se
resumen a TSV con `Export-Evidencia.ps1`. Las 32 mediciones de consultas se
copiaron desde `target/7f1-mediciones` a la evidencia nueva. No se alteró la
evidencia histórica 7E.1/7E.2.

El arnés admite exclusivamente las ramas `test/regresion-integral-7f1` y `main`
(coincidencia exacta), para poder reutilizarlo después del merge. Estar en una
de esas ramas no sustituye ninguna comprobación de aislamiento PostgreSQL.

| Ejecución final | Resultado | Tiempo Maven |
|---|---|---:|
| [resumen histórico: compile](../cierre-academico-7f3/archivos-retirados.tsv) | BUILD SUCCESS | 1,602 s |
| [resumen histórico: package](../cierre-academico-7f3/archivos-retirados.tsv) | BUILD SUCCESS | 2,822 s |
| [resumen histórico: Regresión sin datasource inicial](../cierre-academico-7f3/archivos-retirados.tsv) | 854 ejecutadas, nueve omitidas | 2 min 26 s |
| [resumen histórico: IT históricas](../cierre-academico-7f3/archivos-retirados.tsv) | 9/9 | 21,049 s |
| [resumen histórico: 7E.1 real](../cierre-academico-7f3/archivos-retirados.tsv) | 3/3 | 11,911 s |
| [resumen histórico: Instalación/negocio PostgreSQL](../cierre-academico-7f3/archivos-retirados.tsv) | 30/30 | 19,686 s |
| [resumen histórico: Contexto validate](../cierre-academico-7f3/archivos-retirados.tsv) | 1/1 | 7,424 s |
| [resumen histórico: Integral sin datasource con JAR](../cierre-academico-7f3/archivos-retirados.tsv) | 875/875, cero omitidas | 2 min 28 s |
| [resumen histórico: JAR real](../cierre-academico-7f3/archivos-retirados.tsv) | Ventana Login y cierre confirmado, exit 0 | Spring arrancó en 4,783 s |

Los logs contienen errores/advertencias **inducidos y esperados** por pruebas de
rechazo, autorización, filesystem y rollback. No se confundieron con errores
JUnit; la revisión no encontró excepciones de hilo no capturadas en la regresión
final. El aviso de autoattach de Mockito queda registrado como diagnóstico del
entorno, no como un defecto de negocio.

## Riesgos y aceptación manual pendiente

- **7F.2:** revisar presentación segura de errores, mensajes y logging. La
  configuración fuente mantiene show-sql y niveles de diagnóstico; las pruebas
  PostgreSQL los desactivaron por override. No se hizo ese rediseño aquí.
- **7F.3:** distribución e instalación en otro Windows, permisos del filesystem,
  arquitectura/JDK, configuración externa y experiencia de primer arranque.
  No hay instalador Windows ni JRE empaquetado certificado.
- Ediciones concurrentes de campos de catálogo pueden sobrescribirse entre
  formularios; el stock sí conserva su bloqueo. Se preserva la deuda conocida.
- No hay medición representativa de red, timeouts de socket/conexión, caída
  durante commit ni recuperación de resultado incierto. Cancelar lecturas no
  prueba interrupción JDBC; cierre del ejecutor puede esperar I/O pendiente.
- Listas completas de pagos/productos y filtros locales tienen riesgo de
  volumen; no se resolvió con caché. Atención mantiene períodos existentes,
  sin añadir consulta histórica/rango personalizado.
- La validación gráfica con dobles no sustituye una sesión humana completa con
  cada rol y datos PostgreSQL. El flujo tributario electrónico SUNAT sigue fuera.

Checklist para aceptación humana en entorno aislado autorizado:

- [ ] Repetir instalación completa con Query Tool de pgAdmin en una base nueva,
      comprobar objetos y aceptar los rechazos de repetición.
- [ ] Recorrer Dashboard, Atención, Almacén, Finanzas y Empleados con cada cargo;
      verificar accesos visibles y denegaciones con permiso/cuenta modificados.
- [ ] Registrar, editar, estimar manualmente, finalizar, pagar y entregar una
      atención; revisar las cuatro fechas y los totales persistidos.
- [ ] Operar catálogo y movimientos desde dos ventanas y comprobar stock/historial.
- [ ] Emitir boleta y factura desde UI, revisar Word en el procesador del equipo,
      reimprimir tras cambiar datos maestros y probar destino inaccesible/abierto.
- [ ] Cambiar filtros/selecciones rápidamente y navegar durante cargas; comprobar
      que no reaparezcan vistas/resultados antiguos.
- [ ] Mover/redimensionar ventanas durante consultas y Word con latencia real;
      guardar una vez, cancelar, y probar logout/cierre con escritura activa.
- [ ] Revisar apariencia con escalado/pantallas del destino y ausencia de procesos
      trabajadores después de la salida normal.
- [ ] Verificar distribución con conexión externa en otro equipo sin repositorio;
      aceptar por separado cualquier instalador futuro en 7F.3.

## Corrección puntual de la guarda y revisión de privacidad

Revisión posterior del 19/11/2026, sin cambiar rama ni HEAD del worktree:

- `Invoke-Regresion.ps1` ahora permite `test/regresion-integral-7f1` y `main`.
  Rechaza otras ramas, variantes de nombre y HEAD separado.
- [Comprobar-Ramas.ps1](Comprobar-Ramas.ps1) extrae y ejecuta la guarda real
  mediante el AST de PowerShell, sustituyendo solo la salida de
  `git branch --show-current`. Con la guarda anterior, `main` falla:
  [resumen histórico: RED: seis casos, un fallo](../cierre-academico-7f3/archivos-retirados.tsv).
  Con la corrección pasan los seis:
  [resumen histórico: GREEN](../cierre-academico-7f3/archivos-retirados.tsv).
- La verificación de ambos nombres de rama es una prueba aislada de la guarda,
  no una ejecución nueva de toda la regresión desde `main`. No se hizo checkout,
  merge ni modificación de referencias Git. No se ejecutaron Java, Maven,
  PostgreSQL ni DDL en esta revisión; los 918 casos anteriores no se vuelven a
  contar ni se presentan como repetidos.
- Se comparó el script anterior y el corregido, retirando únicamente el nodo
  de la guarda: **todo el resto es idéntico carácter por carácter**.
  Se conservan directorio UUID nuevo, puerto libre, loopback, identidad real
  (servidor/puerto/base/usuario/directorio), creación de base nueva, comprobación
  de base vacía, marcadores, cargas SQL y apagado exclusivo de clústeres propios.
  [resumen histórico: Comprobación de aislamiento](../cierre-academico-7f3/archivos-retirados.tsv).
- Se revisaron los logs, TXT y TSV publicables de `evidencias/`: no se
  encontraron credenciales asignadas, hashes de contraseña, tokens, claves
  privadas, correos ni destinos PostgreSQL ajenos a los efímeros. Se detectaron
  rutas del perfil local (113 líneas) y el usuario de arranque (diez líneas).
  Se anonimizaron en **19 archivos** mediante `<USUARIO_LOCAL>`, conservando
  resultados, tiempos, identidad técnica del clúster y hashes del artefacto.
  Las rutas anonimizadas son evidencia descriptiva, no comandos ejecutables.
- Se inspeccionaron visualmente las dos capturas: Login tiene usuario y
  contraseña vacíos; Finanzas solo contiene el fixture sintético de
  `FinanzasFiltrosTest` (nombres e importes inventados). También se comprobaron
  los chunks PNG para detectar metadatos adicionales. Las imágenes se conservan
  intactas. [resumen histórico: Revisión de privacidad](../cierre-academico-7f3/archivos-retirados.tsv).
- No se modificaron pruebas de negocio ni se eliminaron evidencias. La limpieza
  definitiva y selección de evidencias innecesarias queda para **7F.3**.
  Los XML y artefactos crudos de `target` siguen fuera de Git y del conjunto
  publicable aquí revisado.

Para repetir la verificación de rama sin conectar a ninguna base:

```powershell
./docs/tdd/regresion-integral-7f1/Comprobar-Ramas.ps1
git diff --check
```

## Archivos modificados y estado Git

- `pom.xml`: exclusión de configuración local en el JAR (único cambio productivo).
- `README.md` y `AGENTS.md`: conexión de distribución y referencia a la aceptación 7F.1.
- `ProductoStockPostgresIT.java` y `FinalizacionPostgresIT.java`: fixtures corregidos.
- Nuevas `RegresionIntegralPostgresIT.java` y `DistribucionAcademicaJarIT.java`.
- Esta carpeta: informe, scripts de reproducción/exportación/comprobación y evidencias
  históricas (hoy resumidas en TSV e inventario 7F.3). Los XML crudos y clústeres son
  locales bajo `target` y no forman parte de Git.

Misma rama y HEAD. Cambios sin staging para revisión; **sin commit ni push**.
SQL originales intactos. `git diff --check` sin errores. No se modificaron los
otros worktrees. [Verificación final](evidencias/verificacion.txt).

## Salidas de reproducción después de 7F.3

Invoke-Regresion.ps1 y Export-Evidencia.ps1 escriben en `target/7f1-evidencias`, ignorado por Git. La única modificación del arnés es ese destino; su guarda de ramas y todas las protecciones PostgreSQL se conservan. Revisar y resumir resultados antes de incorporarlos a documentación.
