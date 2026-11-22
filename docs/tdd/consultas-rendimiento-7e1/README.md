# 7E.1 — Consultas repetidas, N+1 y cargas excesivas

## Punto de partida y tabla anterior a producción

2026-11-18. Rama `perf/consultas-medidas-7e1`, HEAD inicial
`cabd17902ad58a4d9c4f89b93d363987b5e067c9`; worktree principal limpio.
Se leyó `AGENTS.md`. No se creó rama, commit ni push.

Esta tabla se registró tras ejecutar el instrumento contra producción ORIGINAL,
antes de editar repositorios, servicios o controlador. Valores `20 / 200`.
Los servicios incluyen autorización real (una consulta, dos entidades).

| Operación | Consulta actual | Ejecuciones SQL | Entidades cargadas | Problema observado y propuesta |
|---|---|---:|---:|---|
| Pendientes de pago | Todas las órdenes con grafo + `existsByOrdenAtencion_IdOrden` por FINALIZADA | 12 / 102 | 127 / 1207 | N consultas de existencia y detalles ajenos al resultado; filtrar con NOT EXISTS |
| Empleados | Todos los usuarios, cargas EAGER de empleado, listado de empleados | 12 / 102 | 30 / 300 | N+1; proyección de los campos de EmpleadoVista |
| Últimas tres atenciones | Todas las órdenes del empleado con cliente, límite Java | 2 / 2 | 42 / 402 | Límite tardío; Pageable de tres sin fetch de colección |
| Total ingresos | Listado de pagos con orden/cliente/método y suma Java | 2 / 2 | 18 / 153 | Entidades innecesarias; SUM escalar de CONFIRMADO |
| Abrir formulario Producto | Productos completos para categorías | 2 / 2 | 22 / 202 | Proyección escalar de categoría conservando el orden por nombre |
| Duplicado en formulario Producto | Productos completos y comparación Java | 2 / 2 | 22 / 202 | Proyección escalar de nombres con exclusión del ID; conservar normalización Java |
| Duplicado repositorio, alta / excluir ID | COUNT > 0 normalizado | 1 / 1 cada operación | 0 / 0 | Sin problema demostrado; conservar |
| Atención página, siguiente y filtros combinados | Agregados actual/anterior + IDs limitados + grafo de esos IDs | 5 / 5 cada operación | 66 / 66 | Carga acotada a diez órdenes; conservar |
| Productos para Almacén | Listado ordenado completo | 2 / 2 | 22 / 202 | La vista utiliza el listado; no cambiar filtros ni alcance sin otro caso medido |
| Pagos para Finanzas | Grafo orden/cliente/método | 2 / 2 | 18 / 153 | Sin N+1 en el listado medido; paginación local, riesgo de volumen |
| Notificaciones administrador | Permisos + dos proyecciones | 3 / 3 | 2 / 2 | Sin N+1; conservar |
| Cuatro agregados Dashboard | Cuatro autorizaciones + cuatro agregados | 8 / 8 | 8 / 8 | Solo entidades de autorización; conservar |

RED real: dos casos parametrizados fallaron en siete presupuestos cada uno,
sin errores de ejecución. Los resultados funcionales y casos de control pasaron.
Los primeros intentos de entorno (conexión y lectura inicial incorrecta del
marcador compartido) se diagnosticaron antes; no cuentan como RED.

## Metodología

Instrumento: `ConsultasRendimientoPostgresIT`, Spring real, repositorios Spring
Data reales, Hibernate real, PostgreSQL 18.3 local; JDK Temurin 21.0.12.1 y
Maven Wrapper 3.9.16. Único doble: las confirmaciones/alertas modales JavaFX.
El formulario se carga desde su FXML con fábrica Spring en el hilo JavaFX.
Los mocks de las pruebas unitarias no se presentan como mediciones SQL.

Cada volumen genera N productos, N empleados, N clientes, N vehículos,
N órdenes, tres servicios y 3N detalles. Hay N/2 usuarios, N/2 órdenes
FINALIZADAS y N/4 pagos (incluye PENDIENTE y CONFIRMADO). Quedan N/4 órdenes
finalizadas sin pago. Ingresos esperados: `floor(N/8)*30`.
Fechas de ingreso únicas para comparar orden de resultados sin empates.
Reloj de pruebas fijo en 2026-11-18 10:00 America/Lima.

Antes de cada operación se vacían Statistics y la captura SQL. Se mide
`prepareStatementCount` y `entityLoadCount`; StatementInspector registra cada
SQL y su multiplicidad sin parámetros ni credenciales. Se usan contextos de
persistencia transaccionales normales, sin transacción exterior en la prueba,
sin caché de segundo nivel ni de consultas. La paginación sobre fetch de
colecciones está configurada para fallar SOLO en esta prueba.

El informe contiene nanosegundos de operación completa (incluye Spring,
conexiones y, cuando corresponde, JavaFX). Son observaciones de una ejecución
por caso, con calentamiento distinto; **no prueban una mejora de latencia SQL**.
El instrumento final añade QueryStatistics por consulta HQL/Criteria: número
de ejecuciones y total/mínimo/máximo en milisegundos, incluyendo materialización
ORM. Una consulta de usuarios puede incluir sus cargas EAGER dentro de ese
tiempo; esas cargas sí se cuentan separadamente en StatementInspector.
No es tiempo exclusivo del servidor PostgreSQL; los ceros reflejan resolución
de milisegundos y no ausencia de trabajo. No se suman tiempos inclusivos para
deducir porcentajes de mejora.
No se mide número físico de filas JDBC ni buffers/EXPLAIN ANALYZE; se informa
el número real de entidades cargadas, no una estimación de filas transferidas.

## Seguridad y reproducción

Se creó un clúster NUEVO en `target/consultas-7e1-pg`, escuchando únicamente
127.0.0.1:55481, usuario `consultas_7e1`, base `gatrix_consultas_7e1`.
Nunca se leyó el contenido de la configuración local de desarrollo ni se usó
DB_URL. Antes de proporcionar el datasource a Hibernate, la prueba comprueba
base, usuario y comentario compartido `sistemaGatrix 7E.1 efimero` mediante
`shobj_description`. Crea un esquema de nombre aleatorio exclusivo de cada
contexto; `create-drop` y TRUNCATE afectan solo a las tablas sintéticas de ese
esquema. Estas opciones no se incorporan a configuración de producción.

Preparar desde PowerShell normal, con el puerto libre y una carpeta que NO
exista (abortar si existe; no borrar/reutilizar otro clúster):

```powershell
$pgBin7e1 = 'C:/Program Files/PostgreSQL/18/bin'
$pgData7e1 = Join-Path (Get-Location) 'target/consultas-7e1-pg'
if (Test-Path -LiteralPath $pgData7e1) { throw 'Usar un clúster nuevo; no sobrescribir' }
& "$pgBin7e1/initdb.exe" -D $pgData7e1 -U consultas_7e1 --auth=trust --encoding=UTF8 --locale=C
if ($LASTEXITCODE -ne 0) { throw 'Falló initdb' }
# pg_ctl inicia un proceso de fondo; lanzarlo con ventana oculta.
$pgLog7e1 = Join-Path (Get-Location) 'target/consultas-7e1-pg.log'
$inicio7e1 = Start-Process "$pgBin7e1/pg_ctl.exe" -WindowStyle Hidden -PassThru -ArgumentList @(
  '-D', ('"'+$pgData7e1+'"'), '-l', ('"'+$pgLog7e1+'"'),
  '-o', '"-h 127.0.0.1 -p 55481 -c max_connections=20 -c shared_buffers=32MB"', '-w', 'start')
if (-not $inicio7e1.WaitForExit(20000)) { throw 'pg_ctl no terminó en 20 segundos' }
if ($inicio7e1.ExitCode -ne 0) { throw 'Falló el inicio' }
& "$pgBin7e1/createdb.exe" -h 127.0.0.1 -p 55481 -U consultas_7e1 gatrix_consultas_7e1
if ($LASTEXITCODE -ne 0) { throw 'Falló la creación: no continuar' }
& "$pgBin7e1/psql.exe" -X -h 127.0.0.1 -p 55481 -U consultas_7e1 -d gatrix_consultas_7e1 -v ON_ERROR_STOP=1 -c "COMMENT ON DATABASE gatrix_consultas_7e1 IS 'sistemaGatrix 7E.1 efimero'"
```

El trust de este entorno solo sirve para datos sintéticos locales y mientras
se ejecutan las pruebas; detener el clúster al terminar. En esta sesión fue
necesario ejecutar servidor y cliente fuera del sandbox de red, que bloqueaba
la conexión del servidor iniciado dentro de él.

```powershell
$env:JAVA_HOME = 'C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:MAVEN_USER_HOME = 'C:/Users/Eduardo/.m2'
./mvnw.cmd -v
$env:GATRIX_CONSULTAS_IT = 'efimero'
./mvnw.cmd -o test '-Dtest=ConsultasRendimientoPostgresIT' '-Dgatrix.medicion.directorio=target/consultas-7e1/despues'
Remove-Item Env:GATRIX_CONSULTAS_IT
# Usar exclusivamente la ruta del clúster creado para esta prueba:
& "$pgBin7e1/pg_ctl.exe" -D $pgData7e1 -m fast -w stop
```

La clase termina en IT, se ejecuta explícitamente y además exige el opt-in de
entorno. Si falta PostgreSQL aislado, no habilitarla: quedan disponibles las
pruebas sin datasource. La base sintética usa DDL de los mapeos Hibernate;
esto no certifica la instalación completa ni los índices del esquema 7D.

## Auditoría de los recorridos

- **Atención:** `OrdenAtencionConsultaImpl` comparte predicados de período,
  texto escapado, estado, servicio e ID entre agregados e IDs paginados.
  `AtencionService.consultar` usa REPEATABLE_READ, limita IDs y después carga
  cliente/vehículo/empleados/detalles/servicio solo de esa página, reconstruyendo
  su orden. No se aplica Pageable sobre el grafo de colección. Se midieron
  página inicial, siguiente y texto+estado+servicio, con diez filas por página.
  `MisAtencionesService`/`TrabajosAsignadosRepository` ya usan DTO, filtro de
  actor y límite SQL TAMANO+1; sus pruebas HQL son semánticas, no medidas SQL
  de esta sesión. Los métodos legacy de indicadores que llaman listarOrdenes
  no tienen consumidores de producción encontrados; no se optimizaron.
- **Almacén:** Producto no tiene relaciones JPA. La vista principal consulta
  una lista ordenada y la reutiliza para búsqueda, filtros y métricas; no tiene
  paginación SQL. Cuenta movimientos separadamente y su panel reciente hace
  JOIN con LIMIT 4. El historial usa EntityGraph de producto para evitar carga
  por movimiento, pero no pagina el historial completo. El formulario efectuaba
  una carga del catálogo al abrir y otra tras confirmar para duplicados; guardar
  consulta además COUNT normalizado. Ahora las dos primeras son escalares.
  El callback `alGuardar.run()` sigue después del servicio y antes de cerrar;
  puede refrescar Almacén mientras el formulario permanece abierto. No se ha
  demostrado con interacción humana qué alerta originaba la percepción del
  pendiente histórico; no se cambió ese ciclo de vida.
  `contarCategorias` también carga productos, pero no se encontraron llamadas
  desde producción: la vista cuenta categorías sobre la lista ya obtenida.
  No se modificó ese método sin un caso activo medido.
- **Finanzas:** lista pagos con EntityGraph de orden/cliente/método; filtros,
  orden, gráficos, resumen y paginación son locales sobre esa lista. No hubo
  N+1 en el listado medido. El selector de pendientes era un N+1 explícito de
  existencia, además de recuperar órdenes y detalles descartados después.
  Cierre de caja llama `totalIngresos`, que ahora agrega en la base. La vista
  previa/emisión de comprobante accede a relaciones LAZY dentro de su
  transacción y consulta detalles; son operaciones sobre un comprobante, no
  un listado. No se midió ese flujo con PostgreSQL y no se optimizó. Las pruebas
  de exportación, publicación tras commit e instantánea histórica siguen en
  regresión sin datasource; no equivalen a aceptación PostgreSQL.
- **Empleados:** el listado original leía usuarios con relación EAGER a empleado
  y luego todos los empleados. Se demostró una selección repetida de empleado
  por usuario. El DTO evita hidratar usuarios (incluido su hash) y empleados
  del listado. La selección autorizada permanece independiente. La vista
  conserva filtros/paginación/CSV locales y su estado previo por selección;
  no se añadió caché. Últimas atenciones limita en SQL sobre un JOIN FETCH
  de cliente, relación to-one: no hace fetch de la colección detalles.
- **Compartidas y navegación:** Dashboard tiene cuatro agregados permitidos
  para los tres roles. Notificaciones revalida permisos y usa proyecciones.
  Shell/Navigator/DialogManager autorizan aperturas; las consultas adicionales
  de seguridad no se eliminaron ni se reutilizan entre operaciones. Un refresco
  puede actualizar también el indicador de avisos. Las pruebas de navegación
  verifican estos controles con mocks; el presupuesto de esta medición es por
  llamada de servicio/formulario, no por toda una sesión interactiva de Shell.

Las relaciones de OrdenAtencion, DetalleOrden, Pago, Vehiculo,
MovimientoInventario y Comprobante son LAZY; Usuario.empleado ya era EAGER.
No se cambió ningún mapeo ni se añadió EAGER. Riesgos latentes: acceder fuera
de transacción a una relación no incluida en el grafo; grafo de órdenes con
muchos detalles en una página; listas locales de pagos/productos/empleados e
historial de inventario que crecen con el total. No se introdujo una carga
global de entidades para resolver N+1.

## Cambios y SQL

Fragmentos abreviados para lectura (los SELECT completos y su multiplicidad
están en [resumen histórico de mediciones](evidencias/mediciones-resumen.tsv) y
[resumen histórico de mediciones](evidencias/mediciones-resumen.tsv)). No representan EXPLAIN ni planes.

```sql
-- Pendientes ANTES: grafo de todas las órdenes, luego N veces:
SELECT DISTINCT ... FROM orden_atencion o JOIN cliente ...
  LEFT JOIN detalle_orden ... ORDER BY o.fecha_hora_ingreso DESC;
SELECT p.id_pago FROM pago p WHERE p.id_orden=? FETCH FIRST ? ROWS ONLY;
-- DESPUÉS: mismo grafo, solo para las órdenes que cumplen ambos predicados:
SELECT DISTINCT ... FROM orden_atencion o JOIN cliente ...
  LEFT JOIN detalle_orden ...
WHERE o.estado='FINALIZADA'
  AND NOT EXISTS(SELECT p.id_pago FROM pago p WHERE p.id_orden=o.id_orden)
ORDER BY o.fecha_hora_ingreso DESC;

-- Empleados ANTES: usuarios + N cargas de empleado + listado completo:
SELECT ... FROM usuario;
SELECT ... FROM empleado WHERE id_empleado=?;
SELECT ... FROM empleado ORDER BY apellidos,nombres;
-- DESPUÉS: columnas del DTO; incluye empleados sin usuario:
SELECT e.id_empleado,e.dni,e.nombres,e.apellidos,e.cargo,e.activo,
       u.nombre_usuario,COALESCE(u.activo,false),u.ultimo_acceso
FROM empleado e LEFT JOIN usuario u ON u.id_empleado=e.id_empleado
ORDER BY e.apellidos,e.nombres;

-- Últimas atenciones: mismo JOIN FETCH cliente y orden;
-- ANTES no había límite SQL; DESPUÉS termina con:
FETCH FIRST ? ROWS ONLY; -- Pageable de tamaño 3, sin COUNT adicional

-- Total ingresos ANTES: todas las columnas de pagos/orden/cliente/método;
-- DESPUÉS:
SELECT COALESCE(SUM(p.monto),0) FROM pago p WHERE p.estado_pago=?;

-- Abrir Producto ANTES: siete columnas de producto, ordenadas por nombre;
-- DESPUÉS:
SELECT p.categoria FROM producto p ORDER BY p.nombre ASC;
-- Duplicado formulario DESPUÉS:
SELECT p.nombre FROM producto p WHERE ? IS NULL OR p.id_producto<>?;
-- La comparación strip().replaceAll("\s+", " ").toLowerCase(Locale.ROOT)
-- se conserva en Java. ANTES seleccionaba las siete columnas de producto.

-- Duplicado de guardado: SIN CAMBIOS, alta y variante de edición:
SELECT COUNT(p.id_producto)>0 FROM producto p
WHERE LOWER(TRIM(p.nombre))=LOWER(TRIM(?));
-- La variante de edición añade AND p.id_producto<>?.
```

La proyección de nombres **sigue recuperando N cadenas** (N-1 al excluir ID),
y la de categorías N cadenas, no categorías distintas. Esto conserva `strip`
Unicode, compresión de espacios ASCII y lower de Locale.ROOT, así como la
primera variante de categoría que incorpora TreeSet según el orden del
catálogo. Trasladar esas reglas a regexp/collation PostgreSQL requeriría otra
prueba de equivalencia. No se afirma que esa búsqueda sea O(1), que reduzca
el número de viajes ni que se haya eliminado la doble comprobación de UI y
servicio. Se reducen columnas y entidades hidratadas.

No se cambió COUNT > 0 por EXISTS: ya produce un escalar en un solo viaje,
sin entidades; la definición 7D incluye un índice único normalizado, pero no
se comprobó su instalación en bases existentes ni se midieron planes allí.
No hay evidencia para agregar índices. No se ejecutaron los SQL de instalación
o actualización sobre ninguna base existente.

## Antes/después y TDD

| Operación | SQL antes → después (N=20; N=200) | Entidades antes → después (N=20; N=200) |
|---|---|---|
| Pendientes de pago | 12→2; 102→2 | 127→37; 1207→307 |
| Empleados | 12→2; 102→2 | 30→2; 300→2 |
| Tres últimas atenciones | 2→2; 2→2 | 42→8; 402→8 |
| Total de ingresos | 2→2; 2→2 | 18→2; 153→2 |
| Abrir Producto | 2→2; 2→2 | 22→2; 202→2 |
| Duplicado formulario | 2→2; 2→2 | 22→2; 202→2 |

1. **RED:** `./mvnw.cmd -o test '-Dtest=ConsultasRendimientoPostgresIT'
   '-Dgatrix.medicion.directorio=target/consultas-7e1/antes'` sobre producción
   original. Dos casos, dos fallos de presupuestos, cero errores. Evidencia:
   [red-resumen.txt](evidencias/red-resumen.txt).
2. **GREEN:** mismo comando con directorio `despues`, mismos datos/volúmenes
   y presupuestos: dos casos, cero fallos/errores. No se relajaron los
   presupuestos. Se ajustó el doble del test de formulario al nuevo método
   selectivo, conservando sus expectativas de mensajes/stock/exclusión.
3. **REFACTOR:** la configuración del instrumento se restringió al perfil de pruebas, se silenció
   show-sql (la captura del inspector permanece) y se ampliaron comprobaciones
   funcionales: orden de empleados, cuenta ausente/inactiva, vacíos, exclusión
   propia, permisos vigentes y sesión desactivada. Resultado final abajo.

Para reproducir RED sin alterar el worktree de revisión, utilizar una copia
independiente de HEAD inicial y copiar
[instrumento-baseline.java.txt](evidencias/instrumento-baseline.java.txt) a la
ruta de test de mismo nombre sin `.txt`. Es el instrumento compatible con los
métodos originales, con las comprobaciones funcionales adicionales y logging
silencioso; no incluye el caso nuevo que llama a APIs añadidas. Los SQL y
conteos históricos de `antes.txt` no se regeneraron con producción corregida.

Se comprobó además la reproducción en una copia creada con `git archive` de
HEAD inicial en `target/consultas-7e1-baseline`, sin crear worktree ni rama.
Se compiló allí el instrumento baseline y se ejecutó:

```powershell
./mvnw.cmd -o -f target/consultas-7e1-baseline/pom.xml test '-Dtest=ConsultasRendimientoPostgresIT' '-Dgatrix.medicion.directorio=C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix/target/consultas-7e1/baseline-temporal'
```

Esa repetición posterior a los cambios usa código de producción ORIGINAL:
repitió exactamente los conteos de consultas/entidades y los dos fallos de
presupuestos. Añade tiempos QueryStatistics, conservados aparte en
[resumen histórico de mediciones](evidencias/mediciones-resumen.tsv); no sustituye la primera
medición ni se presenta como realizada antes de editar. El código corregido
volvió a pasar tres casos; [resumen histórico de mediciones](evidencias/mediciones-resumen.tsv) contiene tiempos y
conteos finales, incluidos los dos rechazos por rol (una consulta de autorización
y cero consultas de negocio). No se realizaron afirmaciones de rapidez basadas
en esos tiempos puntuales.

Se compararon automáticamente las cabeceras de los 30 informes originales
contra su repetición baseline y las de los 30 informes GREEN contra los finales:
60 pares coinciden exactamente en operación, volumen, consultas y entidades.

## Riesgos y aceptación pendiente

- No se afirma mejora real de tiempo, plan de acceso, CPU o red: faltan series
  con calentamiento, repeticiones, distribución y planes sobre tamaños mayores.
  Se verificaron viajes SQL y entidades en condiciones equivalentes.
- La consulta de pendientes sigue devolviendo todos los pendientes con su
  detalle requerido por el contrato previo; su volumen puede crecer. No se
  convirtió el selector a otra paginación en esta subfase.
- Faltan mediciones SQL de historial largo, comprobantes, Mis Atenciones y
  navegación completa por rol. Las pruebas disponibles de esas áreas siguen
  siendo regresión funcional o semántica HQL, según el caso.
- Los empates de nombres/apellidos o fechas conservan los ORDER BY existentes,
  sin inventar un nuevo desempate. Los datos medidos usan claves de orden únicas.
- No se probó concurrencia ni se reemplazaron las IT de stock/entrega/emisión.
  No se tocaron bloqueos, escrituras, cálculos, autorización, transacciones de
  dominio, FXML, CSS, entidades, instaladores ni configuración persistente.
- Comprobación manual pendiente: abrir módulos con cada rol en una instalación
  académica autorizada; comparar filtros/CSV/páginas/selector de pago y reproducir
  la alerta percibida de Almacén. No se arrancó la aplicación con su datasource
  dev. Los ejercicios JavaFX automatizados no se etiquetan como prueba humana.

## Verificación final y comandos reales

Todos usan el Wrapper y JDK 21 indicado. `-o` aprovecha las dependencias locales.
Los resúmenes por clase, conteos y salidas están en
[verificacion.txt](evidencias/verificacion.txt).

| Verificación | Comando / selección | Resultado |
|---|---|---|
| Herramientas | `./mvnw.cmd -v` | Java 21.0.12.1, Maven 3.9.16 |
| Focalizadas sin BD | `./mvnw.cmd -o test '-Dtest=ProductoServiceTest,PagoServiceCaracterizacionTest,EmpleadoDniTest,EmpleadoClaveTest,AlmacenFormValidationTest,GuardadoFormularioTest,AutorizacionServiciosTest,ConsultasCompartidasHqlTest'` | 142 casos, 0 fallos/errores, 2 omitidos por JAR |
| Regresión sin datasource | `./mvnw.cmd -o test '-Dtest=*Test,!SistemaGatrixApplicationTests'` | 836 casos, 0 fallos/errores, 9 omitidos por JAR |
| SQL real final | `./mvnw.cmd -o test '-Dtest=ConsultasRendimientoPostgresIT' '-Dgatrix.medicion.directorio=target/consultas-7e1/final'` con opt-in | 3 casos, 0 fallos/errores/omitidos |
| Compilar | `./mvnw.cmd -o compile` | BUILD SUCCESS |
| Empaquetar | `./mvnw.cmd -o package '-DskipTests'` | BUILD SUCCESS |
| Recursos del JAR | Selección exacta abajo, propiedades `gatrix.testJar` y `gatrix.resourceJar` | 19 casos, 0 fallos/errores/omitidos |
| Diff | `git diff --check` | Sin errores |

La regresión incluye las pruebas disponibles de HQL/consultas, permisos,
estimación/finalización/entrega, stock, comprobantes, guardado/ciclo de vida 7C y
contratos estáticos de instalación 7D. No se ejecutó `contextLoads`, ni las IT
históricas que requieren otros entornos PostgreSQL autorizados.

Después de empaquetar se habilitaron los nueve métodos omitidos por JAR y las
cuatro clases IT específicas de recursos:

```powershell
./mvnw.cmd -o test '-Dtest=AlmacenFormValidationTest#formulariosEmpaquetadosAbrenYCierranSinCambios,AlmacenUxFiltrosTest#fxmlIncluidoYCssCarganDesdeJarConFabricaSpring,AtencionVistaTest#recursosEmpaquetadosConFabricaSpring,BusquedaClienteFormTest#formularioYCssCarganDesdeJarConSpring,ClientesVehiculosTest#recursosCarganDesdeJar,GuardadoFormularioTest#formulariosYCssAbrenDesdeJarConFabricaSpring,LimitesEdicionFormularioTest#limitesDeEdicionTambienFuncionanConFxmlDelJar,NavegacionPermisosTest#misAtencionesCargaRecursosRelativosDesdeJar,ProductoFlujoLimitesTest#artefactoEmpaquetadoCoincideConCodigoProbadoYBloqueaExceso,FinanzasJarIT,PagoJarIT,EmpleadosFiltrosJarIT,EmpleadoMascarasJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
```

Se cargaron recursos `jar:...!/BOOT-INF/classes/` y FXML con fábrica Spring,
aplicando CSS y verificando imágenes. Estas pruebas usan servicios simulados,
sin datasource. No se movieron rutas ni recursos.

La primera ejecución focalizada dentro del sandbox quedó bloqueada en el
entorno JavaFX/Mockito; se cerró su árbol de procesos propio y se repitió fuera,
con los 142 casos anteriores. No se presenta como un fallo RED del producto.
Una prueba temporal de configuración del instrumento incorporó por error la
aplicación completa y colisionó con passwordEncoder: se corrigió restringiendo
la configuración explícita al perfil de pruebas, sin habilitar sobrescritura
de beans ni alterar producción. Las ejecuciones finales de SQL pasaron.

La suite de regresión regeneró siete PNG históricos de Finanzas y Login.
Se restauraron únicamente esos archivos, que estaban limpios al inicio; no se
incorporaron nuevos resultados sobre evidencias históricas. El clúster sintético
quedó detenido al finalizar y sus archivos permanecen ignorados bajo `target`.

## Archivos y estado Git

Rutas relativas al repositorio:

| Archivo | Cambio |
|---|---|
| `src/main/java/com/gatrix/sistemaGatrix/controller/formularios/ProductoFormController.java` | Consume categorías y comprobación selectiva de nombres |
| `src/main/java/com/gatrix/sistemaGatrix/model/repository/ProductoRepository.java` | Proyecciones escalares, COUNT y bloqueo conservados |
| `src/main/java/com/gatrix/sistemaGatrix/model/repository/EmpleadoRepository.java` | Proyección EmpleadoVista |
| `src/main/java/com/gatrix/sistemaGatrix/model/repository/OrdenAtencionRepository.java` | Pendientes con NOT EXISTS y límite de últimas atenciones |
| `src/main/java/com/gatrix/sistemaGatrix/model/repository/PagoRepository.java` | Suma por estado |
| `src/main/java/com/gatrix/sistemaGatrix/model/service/ProductoService.java` | Lecturas de formulario autorizadas y normalización previa conservada |
| `src/main/java/com/gatrix/sistemaGatrix/model/service/EmpleadoGestionService.java` | Usa proyección y PageRequest de tres |
| `src/main/java/com/gatrix/sistemaGatrix/model/service/PagoService.java` | Delega selección de pendientes y suma a SQL |
| `src/test/java/com/gatrix/sistemaGatrix/controller/AlmacenFormValidationTest.java` | Adapta el doble al contrato selectivo, conserva expectativas funcionales |
| `src/test/java/com/gatrix/sistemaGatrix/model/service/ConsultasRendimientoPostgresIT.java` | Fixture protegido, instrumentación y regresión SQL/JavaFX real |
| `docs/tdd/consultas-rendimiento-7e1/README.md` | Auditoría, metodología, resultados y límites |
| `docs/tdd/consultas-rendimiento-7e1/evidencias/` | `mediciones-resumen.tsv`, `red-resumen.txt`, `instrumento-baseline.java.txt`, `verificacion.txt` (volcados SQL retirados en 7F.3) |

Estado final: misma rama `perf/consultas-medidas-7e1` y HEAD inicial; ocho
archivos de producción y un test previo modificados, una IT y esta carpeta
documental nuevos, sin staging. Sin commit, push ni cambios de bases existentes.
No se añadió caché, índice, dependencia, entidad, instalador ni configuración
persistente. 7E.1 queda preparada para revisión con las limitaciones señaladas.
