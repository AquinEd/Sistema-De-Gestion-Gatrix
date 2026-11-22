# 7E.2 — Trabajo bloqueante en JavaFX Application Thread

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## 1. Objetivo y alcance

Conservar la respuesta de la interfaz durante los recorridos cuyo bloqueo se
reprodujo con latencia controlada. No se pretende certificar que todas las
pantallas estén libres de I/O en FX, ni medir la velocidad de una base real.
Se auditaron también los recorridos restantes para distinguirlos de las
operaciones demostradas y evitar una conversión indiscriminada.

Inicio: rama `perf/javafx-hilo-interfaz-7e2`, HEAD
`528210058a518bcdc9cf594a7142e70e77466a32`, worktree principal y estado limpio.
Se leyeron `AGENTS.md`, el diagrama MVC y la documentación 7E.1. HEAD integra
el PR #38 y el commit `33f8c20` de optimización de consultas.

No se arrancó Spring Boot con el datasource dev, no se ejecutó SQL, no se
crearon ni modificaron bases, migraciones, índices o credenciales. No se añadió
caché. La reutilización de últimas atenciones de Empleados ya existía.

## 2. Auditoría del hilo FX

FXMLLoader y los eventos de controles se ejecutan en FX. Shell autoriza antes
de cargar el destino; Navigator controla cambios de sesión/vista y DialogManager
crea y configura los Stage en FX con fábrica Spring. JavaFxApplication inicia
Spring en `init` y cierra el contexto en `stop`. Las transacciones pertenecen
a los servicios, no a los controladores.

| Área / recorrido | Implementación inspeccionada antes del cambio | Clasificación |
|---|---|---|
| Atención: apertura, filtros, páginas y ordenación | `cargarPagina` llama a `AtencionService.consultar`; catálogos de servicios síncronos | Riesgo de I/O en FX, sin reproducción temporal en esta ejecución |
| Atención: búsqueda de texto | `Service<Vista>` con revisión de solicitud y filtro | Ya asíncrona; se conserva |
| Atención: búsqueda de cliente y vehículo | `Task` en hilos virtuales, invalidación de resultados y cierre | Ya asíncrona; se conserva |
| Atención: abrir formulario | Catálogos de servicios y operarios síncronos | Riesgo no medido |
| Atención: registrar, editar, finalizar y entregar | Servicios transaccionales invocados por los eventos; entrega con bloqueo de fila en servicio | Riesgo no medido; protecciones de negocio intactas |
| Almacén: carga y refresco | Productos + conteo + JDBC `LIMIT 4` en `actualizar` | Bloqueo reproducido |
| Almacén: filtros | FilteredList/SortedList sobre datos ya cargados | Cálculo local; sin nueva consulta |
| Producto: apertura, duplicado y guardado | Proyecciones 7E.1 y servicio transaccional síncronos | Bloqueo reproducido en apertura y guardado |
| Movimientos e historial | Carga de selector, registro y listado de historial síncronos | Riesgo no medido |
| Finanzas: carga/refresco | Listado con grafo de orden/cliente/método y catálogo de métodos | Bloqueo reproducido |
| Finanzas: filtros, gráficos y páginas | Procesamiento local de pagos | No se trasladó; falta medir volúmenes grandes |
| Pago: pendientes, métodos y registro | Consultas y servicio transaccional síncronos | Riesgo no medido |
| Boleta/factura: vista previa | Servicio autorizado que devuelve `DatosComprobante` | Bloqueo reproducido |
| Word | Revalidación, `Files.exists`, emisión, Apache POI y publicación de archivo en el evento | Bloqueo reproducido en la llamada a exportación |
| Cierre de caja | `totalIngresos` antes de configurar el diálogo | Riesgo no medido; conserva SUM de 7E.1 |
| Empleados: listado | `listarEmpleados` devuelve proyección DTO | Bloqueo reproducido |
| Empleados: ficha | Consulta encadenada de tres últimas atenciones al presentar/seleccionar | Se separa del callback del listado para no volver a introducir I/O en FX |
| Empleados: filtros | Cálculos locales, sin consultar al reconstruir tabla | Se conservan |
| Empleados: alta/edición/cuentas y cambio de estado | Servicios y BCrypt síncronos desde sus eventos | Riesgo no medido |
| Empleados: CSV | Serialización y `Files.writeString` en el evento | Riesgo no medido; sin cambios |
| Dashboard | Cuatro agregados y actividad reciente encadenados | Bloqueo reproducido |
| Notificaciones: abrir, refrescar, filtros y navegar | Revalidación y proyecciones síncronas | Riesgo no medido; no se suprimen comprobaciones |
| Indicador Shell, Clientes/Vehículos, Mis Atenciones | CompletableFuture; control de vigencia ya existente | Ya asíncronos; conservados |
| Navegación y logout | Comprobaciones vigentes de AccesoService desde FX | Riesgo no medido; se conserva la frontera de autorización |
| Login | JavaFX Service para autenticar | Ya asíncrono |

Una llamada potencialmente lenta no prueba una congelación en la instalación
del usuario. Los riesgos no medidos no se presentan como defectos reproducidos.

## 3. Operaciones medidas y matriz anterior a producción

La matriz se entregó en el chat **antes de modificar producción**. Los tests
añadidos entonces fueron `FxThreadAuditTest` y `FxWriteAuditTest`.

| Operación | Controlador | Trabajo ejecutado | ¿FX antes? | Duración / evidencia RED | Riesgo demostrado | Corrección propuesta entonces |
|---|---|---|---|---|---|---|
| Carga/refresco de productos | AlmacenController | Productos, conteo y movimientos recientes | Sí | 365,2 ms; latido no procesado | Bloquea apertura/refresco bajo latencia | Lectura en ejecutor administrado |
| Carga/refresco de pagos | FinanzasController | Pagos y métodos | Sí | 359,6 ms; sin latido | Bloquea apertura/refresco | Consulta en segundo plano |
| Carga/refresco de empleados | EmpleadosController | Listado DTO | Sí | 362,9 ms; sin latido | Bloquea apertura/refresco | Consulta en segundo plano |
| Indicadores Dashboard | DashboardController | Agregados y actividad | Sí | 354,6 ms; sin latido | Bloquea apertura | Consultas fuera de FX |
| Abrir Producto | ProductoFormController | Categorías del formulario | Sí | 363,8 ms; sin latido | Bloquea carga FXML | Carga asíncrona |
| Guardar Producto | ProductoFormController | Duplicado y guardado | Sí | 350,5 ms; sin latido | Bloquea durante escritura | Envío único, estado visible |
| Vista del comprobante | BoletaInternaController | Vista previa autorizada | Sí | 351,1 ms; sin latido | Bloquea configurar/consultar | Lectura con revisión |
| Guardar Word | BoletaInternaController | Servicio de emisión y exportación | Sí | 350,9 ms; sin latido | Bloquea durante exportación | Escritura sin cancelación automática |

## 4. Evidencia anterior a los cambios

- [resumen histórico: RED de lecturas](../cierre-academico-7f3/archivos-retirados.tsv): seis casos, seis fallos de
  respuesta, cero errores. Cada doble se invocó una sola vez y comenzó en FX.
- [resumen histórico: RED de escrituras/exportación](../cierre-academico-7f3/archivos-retirados.tsv): dos casos,
  dos fallos de respuesta, cero errores.
- La primera compilación del instrumento falló por intentar acceder a un
  fixture privado. Se corrigió el instrumento antes de medir; no es RED.
- Una ejecución dentro del sandbox se detuvo en JavaFX/Mockito. La ejecución
  reproducible utiliza el Wrapper fuera de esa restricción, con servicios
  simulados y **sin datasource**. Tampoco es un fallo funcional del producto.
- El primer uso del Wrapper sin fijar JDK/Maven local no respondió. Las
  ejecuciones verificadas fijan `JAVA_HOME` y `MAVEN_USER_HOME` como se muestra
  abajo. Se detuvieron únicamente los procesos propios de esos intentos.

Los dobles registran `Platform.isFxApplicationThread`, entrada, retorno,
duración y llamadas. La prueba mantiene el servicio pendiente mediante latches,
envía un evento por `Platform.runLater` y comprueba si se procesa antes de
liberar el servicio. La espera nominal es 350 ms. La versión final conserva esa
ventana también en GREEN, aunque el evento se atienda antes. No hay sleeps
de producción ni bloqueo deliberado de PostgreSQL. Los tiempos son una muestra
de ejecución, no percentiles de latencia de SQL ni un benchmark de POI.

Se repitieron los instrumentos compatibles con HEAD original en una copia
creada con `git archive` bajo `target/7e2-baseline`, sin crear rama ni worktree.
La [resumen histórico: repetición](../cierre-academico-7f3/archivos-retirados.tsv) dio ocho fallos esperados,
cero errores y las ocho llamadas en FX. Es una reproducción posterior sobre
**producción original**; no sustituye los dos RED anteriores a la edición.
Las variantes compatibles del instrumento final se conservan como
[lecturas](evidencias/instrumento-baseline-FxThreadAuditTest.java.txt) y
[escrituras](evidencias/instrumento-baseline-FxWriteAuditTest.java.txt).

```powershell
# En esta ejecución el destino todavía no existía; para reconstruir, usar uno nuevo.
git archive --format=zip --output=target/7e2-baseline.zip HEAD pom.xml .mvn src
Expand-Archive -LiteralPath target/7e2-baseline.zip -DestinationPath target/7e2-baseline
Copy-Item docs/tdd/javafx-hilo-interfaz-7e2/evidencias/instrumento-baseline-FxThreadAuditTest.java.txt target/7e2-baseline/src/test/java/com/gatrix/sistemaGatrix/controller/FxThreadAuditTest.java
Copy-Item docs/tdd/javafx-hilo-interfaz-7e2/evidencias/instrumento-baseline-FxWriteAuditTest.java.txt target/7e2-baseline/src/test/java/com/gatrix/sistemaGatrix/controller/FxWriteAuditTest.java
./mvnw.cmd -o -f target/7e2-baseline/pom.xml test '-Dtest=FxThreadAuditTest,FxWriteAuditTest' '-Dsurefire.forkedProcessTimeoutInSeconds=90'
```

## 5. Bloqueos demostrados

Se demostró el bloqueo del hilo FX en las ocho fronteras de llamada indicadas,
con los controladores y FXML reales. La inspección de servicios identifica el
I/O que hay detrás: repositorios JPA/JDBC, emisión transaccional y exportador
POI/archivos. No se ejecutó SQL ni se contó SQL real en esta etapa; las medidas
de consultas y entidades PostgreSQL de 7E.1 permanecen históricas e intactas.

## 6. Estrategia asíncrona

`FxExecutor` es un singleton Spring con cuatro trabajadores, cola de 32 y
rechazo explícito cuando se llena. No usa CallerRunsPolicy: una saturación
nunca ejecuta el servicio en FX. Los hilos inactivos expiran a los 30 segundos.

`FxRequest` es una ranura por recorrido del controlador y usa `javafx.concurrent.Task`.
Los controles y datos de entrada se leen en FX, el Callable utiliza servicios
Spring en el trabajador y los handlers de Task publican en FX. El ejecutor no
se crea por pulsación. No se añadió dependencia ni framework de concurrencia.

Una lectura nueva invalida la revisión anterior, retira una tarea encolada y
desengancha sus handlers. `cancel(false)` no interrumpe una consulta JDBC ya
iniciada ni se anuncia como rollback. La cola y los cuatro trabajadores acotan
el trabajo que todavía pueda estar retornando.

Los resultados de refresco se aplican con los filtros y selección vigentes al
presentar. La ficha de Empleados usa otra ranura y comprueba el ID seleccionado.
El aviso contextual de Almacén se conserva mientras carga; selecciona el
producto al retornar, o avisa si ya no cumple la condición del aviso.

Los botones de refresco de Finanzas y Empleados mantienen «Cargando…» aunque
el usuario cambie filtros locales. Producto muestra también la consulta de
categorías al editar un producto cuya categoría ya está seleccionada.

## 7. Ciclo de vida

`WindowUtil.onDiscard` cierra las lecturas de módulos al desacoplar la Scene u
ocultar la ventana. Producto y Boleta las cierran en WINDOW_HIDDEN. Cerrar una
lectura elimina sus callbacks y no publica sobre la vista abandonada.

La escritura no se sustituye, cancela ni invalida mediante `close`/`discard`.
Los botones y las solicitudes de cierre del formulario se protegen mientras
existe una escritura. Navigator impide salida/logout voluntarios mientras hay
escrituras pendientes de confirmación. Una ocultación forzada no cancela el
servicio: la confirmación se comunica en la ventana principal y no se repite.
Login espera esa confirmación antes de permitir otra identidad: una invalidación
forzada no permite que el resto de una operación pendiente actúe con otro usuario.

JavaFxApplication detiene el ejecutor **antes** de cerrar el contexto Spring.
`close` es idempotente, rechaza trabajo nuevo y espera a que los trabajadores
terminen; no usa shutdownNow contra transacciones confirmables. Un I/O que no
retorne puede prolongar ese cierre: falta validar tiempos de conexión/socket
en el despliegue autorizado. No se alteró configuración local para resolverlo.

## 8. Seguridad de guardados y transacciones

- Producto toma una copia escalar de sus campos en FX. Producto no tiene
  asociaciones JPA. Duplicados y guardado se ejecutan en el trabajador; el
  servicio vuelve a autorizar y conserva su bloqueo de fila y reglas de stock.
- Se exige ausencia de transacción exterior antes del envío y en el trabajador.
  La transacción del proxy se abre y termina en el hilo que llama al servicio.
  Nunca se transporta EntityManager/Session entre hilos.
- Finanzas solo presenta las relaciones ya incluidas en el EntityGraph 7E.1
  de pagos (orden, cliente y método). Empleados usa DTO, Dashboard escalares y
  Comprobante records de datos preparados dentro del servicio.
- Las comprobaciones de permisos siguen dentro de los servicios. El ejecutor
  captura además la identidad al enviar y rechaza una escritura que todavía
  no empezó si la sesión cambió. Una lectura de una sesión anterior no presenta
  datos ni invalida la sesión nueva con un error atrasado.
- Durante guardado se bloquean reentradas y edición de los campos enviados.
  Una validación rechazada conserva los campos y permite corregirlos.
- Al retornar satisfactoriamente el proxy, `registrado` y
  `DescarteFormulario.marcarGuardado` se fijan antes del callback de refresco.
  Un fallo posterior informa que se guardó y no habilita otra escritura.
- Un resultado incierto muestra `GuardadoFormulario.resultadoNoConfirmado` y
  bloquea el reenvío en ese formulario. No hay reintentos automáticos.
- Word conserva `ComprobanteExportacionService`: emisión confirmada antes de
  publicar el DOCX. IOException comunica que el comprobante permanece registrado.
  Un error de presentación posterior al éxito no se etiqueta como fallo de commit.
  Un commit incierto bloquea otra exportación hasta verificar el comprobante.
- Alertas y autorización se procesan en FX; los fallos técnicos muestran textos
  propios, sin SQL ni stack traces en la interfaz.

## 9. RED–GREEN–REFACTOR

RED: los dos instrumentos fallaron sobre producción original, antes de editarla.
GREEN: las mismas ocho condiciones de respuesta pasan con el servicio todavía
pendiente y ejecutándose fuera de FX.

REFACTOR: revisión de ciclo de vida, acotación del ejecutor, identidad de sesión,
resultados obsoletos y rechazo por saturación; nuevas pruebas controladas de
esas garantías. Las pruebas UI previas esperan el resultado mediante bombeo
de eventos real, sin cambiar sus reglas de negocio. Se actualizaron dos
expectativas por contratos necesarios de la asincronía: la vista de carga de
un comprobante legado se cierra después de consultar; un commit incierto ya
no permite otro intento en ese mismo formulario.

La apertura de un módulo puede terminar antes que sus datos: un error técnico
de carga se comunica en el módulo abierto. Una revocación durante la carga
regresa a Login al procesar el resultado, conservando la denegación previa a
cargar FXML cuando la identidad ya era inválida. Las expectativas de esos
tiempos se adaptaron sin eliminar las comprobaciones de sesión, permisos o errores.

La revisión encontró una regresión del primer refactor: fallar el panel de
movimientos recientes descartaba productos recién consultados. Se añadió una
**caracterización** de la tolerancia previa: dio un fallo real en esa versión
intermedia ([resumen histórico: evidencia](../cierre-academico-7f3/archivos-retirados.tsv)) y pasó al devolver
el resultado parcial del panel sin perder el catálogo. No es un noveno bloqueo
en producción original. La comprobación focal final pasó 40 casos sin fallos,
errores ni omitidos ([resumen histórico: salida](../cierre-academico-7f3/archivos-retirados.tsv)).

`FxConcurrencyTest` comprueba hasta cuatro trabajadores simultáneos, 36 tareas
aceptadas (cuatro activas y 32 en cola), rechazo de la siguiente sin ejecutarla
en FX, ausencia de nueva admisión después del cierre, resultados obsoletos,
cierre de lecturas, escrituras únicas y permisos de los tres cargos en el trabajador.
`FxProductoConcurrencyTest` usa también un proxy transaccional real con gestor
de pruebas y repositorios simulados: transacción activa en el trabajador y
ausente en FX. `FxWordConcurrencyTest` comprueba éxito y fallo visual posterior
sin una segunda exportación. No utilizan PostgreSQL.

## 10. Comparación antes/después

| Operación | Espera RED (ms) | Espera GREEN final (ms) | Servicio en FX antes → después | Evento durante espera antes → después |
|---|---:|---:|---|---|
| Almacén | 365,2 | 356,0 | Sí → No | No → Sí |
| Finanzas | 359,6 | 355,2 | Sí → No | No → Sí |
| Empleados | 362,9 | 362,7 | Sí → No | No → Sí |
| Dashboard | 354,6 | 363,8 | Sí → No | No → Sí |
| Categorías Producto | 363,8 | 353,3 | Sí → No | No → Sí |
| Guardar Producto | 350,5 | 363,3 | Sí → No | No → Sí |
| Vista comprobante | 351,1 | 363,7 | Sí → No | No → Sí |
| Exportar Word | 350,9 | 356,2 | Sí → No | No → Sí |

En RED no se procesó el evento durante ninguna de las ocho esperas y los ocho
servicios empezaron en FX. En GREEN se procesa durante todas las esperas y los
ocho servicios empiezan fuera de FX. La latencia simulada se mantiene próxima
a 350 ms: se libera el hilo gráfico, no se afirma acelerar la consulta o el
documento. Los conteos y tiempos finales se conservan en las evidencias de
verificación de esta carpeta.

## 11. Regresión completa

JDK 21.0.12.1 y Maven 3.9.16. Todos los comandos usan el Wrapper y dependencias
locales (`-o`); las pruebas JavaFX se ejecutan fuera de la restricción que
detenía Mockito/FX. Configuración de la shell usada:

```powershell
$env:JAVA_HOME = 'C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:MAVEN_USER_HOME = 'C:/Users/Eduardo/.m2'
```

| Comprobación | Comando / selección | Resultado real |
|---|---|---|
| Herramientas | `./mvnw.cmd -v` | Java 21.0.12.1, Maven 3.9.16 |
| RED inicial | `./mvnw.cmd -o test '-Dtest=FxThreadAuditTest'` y selección `FxWriteAuditTest` | 6 + 2 fallos de respuesta; cero errores |
| Caracterización del panel | `./mvnw.cmd -o test '-Dtest=AlmacenUxFiltrosTest#falloDeMovimientosRecientesNoDescartaProductosActualizados'` | Un fallo en refactor intermedio; después pasa |
| Refactor focal | Selección `AlmacenUxFiltrosTest#falloDeMovimientosRecientesNoDescartaProductosActualizados,Fx*Test,FinanzasFiltrosTest,EmpleadosFiltrosTest` | 40 casos; cero fallos, errores y omitidos |
| Regresión definitiva | `./mvnw.cmd -o test '-Dtest=*Test,!SistemaGatrixApplicationTests' '-Dsurefire.forkedProcessTimeoutInSeconds=240'` | **863 casos, cero fallos/errores, nueve omitidos por JAR** |
| Compilar | `./mvnw.cmd -o compile` | BUILD SUCCESS |
| Empaquetar | `./mvnw.cmd -o package '-DskipTests'` | BUILD SUCCESS |
| Recursos del JAR | Selección completa abajo | **19 casos, cero fallos/errores/omitidos** |
| Repetición de RED original | `./mvnw.cmd -o -f target/7e2-baseline/pom.xml test '-Dtest=FxThreadAuditTest,FxWriteAuditTest'` | Ocho fallos esperados; cero errores |
| Diff | `git diff --check` | Sin errores |

Las salidas completas se preservan en [resumen histórico: regresión](../cierre-academico-7f3/archivos-retirados.tsv),
[resumen histórico: compilación](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: paquete](../cierre-academico-7f3/archivos-retirados.tsv),
[resumen histórico: JAR](../cierre-academico-7f3/archivos-retirados.tsv) y [verificación](evidencias/verificacion.txt).

Las primeras iteraciones detectaron errores del soporte de pruebas (salida
repetida de un bucle de eventos y un ejecutor simulado que no ejecutaba nada),
stubbing concurrente de Mockito y expectativas de resultados inmediatos.
Se corrigieron los fixtures para usar trabajadores reales y esperar en FX
bombeando eventos. Una ejecución que devolvió BUILD SUCCESS pero imprimió
excepciones no capturadas del soporte **no se consideró GREEN**. La regresión
definitiva no contiene esas excepciones. También se corrigió la alerta de
Almacén para usar el AlertManager inyectado al publicar el error asíncrono.

Los nueve métodos antes omitidos por JAR y las IT de recursos se habilitaron
con el artefacto recién empaquetado:

```powershell
./mvnw.cmd -o test '-Dtest=AlmacenFormValidationTest#formulariosEmpaquetadosAbrenYCierranSinCambios,AlmacenUxFiltrosTest#fxmlIncluidoYCssCarganDesdeJarConFabricaSpring,AtencionVistaTest#recursosEmpaquetadosConFabricaSpring,BusquedaClienteFormTest#formularioYCssCarganDesdeJarConSpring,ClientesVehiculosTest#recursosCarganDesdeJar,GuardadoFormularioTest#formulariosYCssAbrenDesdeJarConFabricaSpring,LimitesEdicionFormularioTest#limitesDeEdicionTambienFuncionanConFxmlDelJar,NavegacionPermisosTest#misAtencionesCargaRecursosRelativosDesdeJar,ProductoFlujoLimitesTest#artefactoEmpaquetadoCoincideConCodigoProbadoYBloqueaExceso,FinanzasJarIT,PagoJarIT,EmpleadosFiltrosJarIT,EmpleadoMascarasJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dsurefire.forkedProcessTimeoutInSeconds=120'
```

No se ejecutan `SistemaGatrixApplicationTests.contextLoads` ni IT PostgreSQL.
Las pruebas sin datasource incluyen Atención/fechas/entrega, producto y
movimientos, pago/comprobante/Word, empleados/autenticación, roles, descarte,
7C, navegación, HQL/contratos de 7E.1 y contrato estático de instalación 7D.
No equivalen a aceptación real PostgreSQL ni sustituyen las mediciones SQL 7E.1.

## 12. Checklist manual pendiente

Usar una instalación académica **autorizada**, sin bloquear una base habitual.

- [ ] Abrir Dashboard, Almacén, Finanzas y Empleados con cada cargo permitido.
- [ ] Con latencia de red del entorno de prueba, mover/redimensionar la ventana
      durante la carga y comprobar los indicadores de carga.
- [ ] Cambiar de módulo durante una consulta; no deben reaparecer vistas ni alertas atrasadas.
- [ ] Cambiar filtros rápidamente mientras se refresca y comprobar resultados actuales.
- [ ] Seleccionar empleados rápidamente y verificar que la ficha corresponde al último.
- [ ] Abrir Producto y cerrarlo durante carga de categorías.
- [ ] Guardar producto una sola vez; comprobar botones/campos deshabilitados y cierre protegido.
- [ ] Provocar una validación rechazada: conservar datos y recuperar controles.
- [ ] Tras guardar, comprobar stock vigente e historial y refresco de Almacén.
- [ ] Abrir boleta/factura, cambiar tipo rápidamente y confirmar la última vista.
- [ ] Cancelar confirmación/selector sin emitir; confirmar reemplazo del archivo existente.
- [ ] Exportar Word mientras se mueve la ventana; revisar archivo y comprobante persistido.
- [ ] Probar destino inaccesible/archivo abierto; distinguir registro de comprobante y publicación.
- [ ] Cerrar formularios durante consultas; durante escrituras debe esperarse confirmación.
- [ ] Intentar logout/salida con una escritura activa y terminarla antes de salir.
- [ ] Invalidar sesión o cambiar permisos en entorno aislado; un único aviso y tratamiento vigente.
- [ ] Verificar ausencia de trabajadores pendientes al terminar la aplicación.

Los fallos de commit incierto, cierre forzado y carreras se cubren con dobles
controlados. No se provocan desconexiones transaccionales en una base real
sin autorización específica. Este checklist no se presenta como ejecutado.

## 13. Riesgos residuales

Los recorridos clasificados como no medidos siguen pendientes de reproducción:
Atención (excepto búsquedas ya asíncronas), registro de movimientos/pagos,
formularios/cuentas de empleados, CSV, cierre de caja, historial y consultas
de autorización/notificaciones en navegación. No se afirma que toda la
aplicación carezca de I/O en FX. Tampoco se midió el coste local de tablas,
gráficos o filtros con volúmenes grandes.

La carga asíncrona muestra primero la vista con su estado de consulta. Un
comprobante legado puede mostrar brevemente esa vista antes del aviso y cierre.
Una navegación contextual a Almacén puede abrir la vista de carga y advertir
después si el producto dejó de cumplir el aviso. No se suprimen autorizaciones.

Cancelar una lectura no garantiza interrupción de JDBC; el ejecutor limita
concurrencia pero no sustituye timeouts del driver. No hay reintento de
escrituras ni garantía nueva de idempotencia en PostgreSQL entre formularios.
Se conservan las garantías 7C; esta etapa no modifica bloqueos/transacciones
de dominio ni corrige las ediciones concurrentes de campos de catálogo.

## 14. Archivos modificados

Producción: `JavaFxApplication`, `FxExecutor`, `FxRequest`, `Navigator`,
`AlmacenController`, `FinanzasController`, `DashboardController`,
`EmpleadosController`, `ProductoFormController`, `BoletaInternaController`
y los identificadores de botones de `producto-form.fxml`.

Pruebas: instrumentos `FxThreadAuditTest`, `FxWriteAuditTest`,
`FxConcurrencyTest`, `FxProductoConcurrencyTest`, `FxWordConcurrencyTest`,
soporte `FxTestSupport`, y adaptación de factorías/
esperas de pruebas UI existentes. El listado exacto final y los comandos
quedan en la evidencia de verificación. No se cambiaron repositorios,
consultas, entidades, servicios de dominio, instaladores, CSS ni el POM.
`LoginController` incorpora la espera de confirmación antes de otra sesión.
El arnés `ConsultasRendimientoPostgresIT` importa el nuevo ejecutor y espera
la carga/validación del formulario antes de cerrar la muestra. Conserva todos
sus presupuestos y comprobaciones SQL 7E.1; no se ejecutó ni se reemplazaron
sus evidencias históricas.

## 15. Estado Git

Misma rama y HEAD inicial. Cambios sin staging para revisión; no se hizo commit
ni push. Los PNG históricos regenerados por regresión se restauran únicamente
desde HEAD, pues estaban limpios al inicio; los resultados nuevos se guardan
separadamente. La aceptación manual y PostgreSQL real permanecen pendientes.
