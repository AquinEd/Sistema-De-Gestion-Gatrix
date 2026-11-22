# Etapa 5G — Finanzas e icono de ventanas

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## 5G.1 — Contrato vigente de filtros (13/11/2026)

Esta sección **sustituye el contrato de acciones y fechas de la implementación inicial 5G** que se conserva más abajo como evidencia histórica. El usuario comunicó que las pruebas manuales iniciales pasaron, incluidos histórico, rango, icono, pagos, permisos y responsividad. 5G.1 corrige exclusivamente los filtros de Finanzas; no modifica los iconos ni los demás módulos.

Inspección: rama `style/finanzas-pulido-visual`, HEAD `d803e481e3dba85307f5ff9b4ac6c19ea231975e`. Se conservó el trabajo pendiente de 5G, autorizado expresamente para esta continuación. Se releyó AGENTS.md y se contrastaron controlador/FXML/CSS/pruebas con los filtros de Atención 5C y Almacén 5D. Sin rama nueva, commit ni push.

### Causas verificadas

1. Método y Estado carecían de listeners: solo se leían al filtrar, escribir o refrescar. Período ya tenía aplicación automática para las opciones estándar.
2. Filtrar era una acción genérica siempre habilitada. Filtrar, búsqueda y Refrescar obtenían las fechas directamente de los DatePicker; no distinguían borrador y rango efectivo. Esto permitía aplicar fechas nuevas sin confirmación o bloquear una recarga por un borrador inválido.
3. Los períodos estándar compartían los DatePicker con el rango personalizado. El código inspeccionado sí reemplazaba las fechas personalizadas por las del período estándar; **no se reprodujo que Hoy siguiera usando exactamente el rango anterior**. Se reprodujeron las fechas residuales visibles y la falta de separación de estado: al volver a personalizado se heredaban las fechas del período estándar. Se elimina ese acoplamiento en lugar de ocultar controles con valores activos.

### Estado efectivo y acciones

`FinanzasController` mantiene un registro inmutable `Filtro` con período, fechas efectivas, búsqueda, método y estado. La tabla y todos sus indicadores usan ese registro. Los DatePicker solo contienen el borrador personalizado. `filtrosAplicados` muestra el período y las fechas realmente aplicados; `mensajeFiltro` distingue fechas incompletas, invertidas, pendientes y rango aplicado.

| Control/acción | Contrato vigente |
|---|---|
| Período estándar | Aplica inmediatamente Hoy, lunes–domingo, mes calendario, mes anterior o Todas. Calcula sus límites con Clock sin almacenarlos en los DatePicker. |
| Rango personalizado | Al entrar presenta ambas fechas vacías y conserva el resultado efectivo anterior hasta aplicar. La etiqueta identifica ese período anterior. |
| Método / Estado | Aplicación automática combinada con los criterios efectivos. Una elección produce una actualización local; no lee repositorios. |
| Búsqueda | Debounce de 350 ms con PauseTransition. Una elección de ComboBox o Aplicar rango incorpora también el último texto y cancela el timer pendiente. No hay tareas asíncronas de consulta ni respuestas fuera de orden. |
| DatePicker | Solo actualiza validación y habilitación. Editar una o ambas fechas no cambia filas ni indicadores y no llama servicios. |
| Aplicar rango | Reutiliza el único botón Filtrar (`fx:id=btnFiltrar`), con handler `aplicarRango`. Está deshabilitado fuera de personalizado o si falta una fecha o el inicio supera el fin. Valida nuevamente en el handler y aplica una sola vez. |
| Salir de personalizado | Borra ambas fechas visibles, reemplaza completamente el criterio temporal efectivo por el nuevo período y deshabilita el botón. Descarta también borradores sin aplicar. Volver a personalizado no restaura fechas antiguas. |
| Refrescar | Una lectura de pagos y una de métodos, conservando el filtro efectivo; no toma fechas del borrador. Puede recargar el resultado anterior mientras hay un borrador incompleto o invertido. Si existe una búsqueda todavía en debounce, su timer aplicará el último texto al vencer, sin cambiar el rango efectivo. |
| Limpiar | Cancela debounce, vacía búsqueda y fechas, restablece Todas/todos los métodos/todos los estados y Esta semana del gráfico, y actualiza una vez. Vuelve a la primera página sin leer servicios. |
| Cabeceras / selección | Conserva las columnas y la ordenación existente. Al reemplazar filas reaplica la ordenación y conserva la selección por ID cuando ese pago permanece en la página visible. |

En 5G.1 el rango personalizado requiere **ambas fechas**, por petición explícita; los rangos abiertos de la primera 5G quedan sustituidos. Ambas fechas son inclusivas y se permite un solo día. No cambian `Pago.fechaHora`, estados financieros, sumas confirmadas ni el significado de ingresos de hoy, que continúa intersectando los filtros efectivos. El gráfico conserva su selector semanal independiente, pero Limpiar también lo restablece.

La arquitectura sigue siendo la existente: `PagoService.listarPagos()` no recibe criterios y devuelve la lista autorizada; la evaluación combinada se realiza en el controlador. Aplicar rango consulta esa lista local, igual que los ComboBox; Refrescar es la acción que vuelve a leer el servicio. No se añaden caché, entidades, consultas SQL, repositorios ni dependencias.

Un guard `actualizandoControles` evita aplicaciones encadenadas al reconstruir el catálogo de métodos y al limpiar. `WindowUtil.onDiscard`, ya existente, detiene el debounce al ocultar o desacoplar la vista. Las autorizaciones continúan en los servicios y la navegación existentes.

### Cambios y verificación de 5G.1

Producción modificada en esta continuación: `FinanzasController.java`, `finanzas.fxml` y `finanzas.css`. El FXML cambia el texto/acción del botón existente y añade la etiqueta de criterios efectivos; conserva la disposición adaptable de 5G. El CSS solo añade `.fin-filter-help` para mensajes informativos legibles; los errores siguen usando `.fin-filter-error`. No se toca el ciclo de vida de PagoFormController ni la configuración de iconos.

Pruebas: nuevo `FinanzasAccionesFiltrosTest`; `FinanzasFiltrosTest` adapta sus expectativas al contrato solicitado (DatePicker vacíos en períodos estándar, ambas fechas obligatorias y Refrescar independiente del borrador). Las capturas nuevas se escriben en `5g1/`, preservando las de 5G.

RED antes de modificar producción: tres casos, tres fallos y cero errores: Método no se aplicaba, botón habilitado fuera de personalizado y fechas no vaciadas al salir. GREEN: los mismos tres pasan. Refactor/ampliación: nueve casos específicos de 5G.1 más la regresión focalizada de Finanzas, selección, permisos y comprobantes, **79/79 aprobados**. Un primer intento del test usó lookup sobre un ScrollPane sin Scene y produjo dos errores de fixture; se corrigió para usar el namespace FXML antes de obtener el RED funcional. Al ampliar pruebas se corrigió otra expectativa del test: reemplazar una lista vacía por otra vacía no emite un evento de cambio; se comprueba la ausencia de duplicados usando un resultado no vacío. Ninguno de esos ajustes se presenta como defecto de producción.

Los nueve casos cubren aplicación automática de método/estado y todos los períodos; un rango pendiente que no altera combos/recarga; límites 00:00 y LocalTime.MAX; descarte y reentrada para los cinco períodos estándar; una actualización por acción y tres recargas sin listeners acumulados; debounce con cambios rápidos, cancelación al limpiar y descartar la vista; y registro de un pago mediante PagoForm con FXML real, autorización simulada y callback que recarga una sola vez conservando filtros. Las pruebas existentes cubren ordenación, indicadores, permisos y exportación Word. Son pruebas con mocks, **no persistencia PostgreSQL real**.

Entorno: Maven Wrapper 3.9.16 y Temurin 21.0.12.1. Comandos nuevos (con el mismo `$agente` definido en los comandos históricos):

```powershell
./mvnw.cmd -o test $agente '-Dtest=FinanzasAccionesFiltrosTest'
./mvnw.cmd -o compile test $agente '-Dtest=FinanzasAccionesFiltrosTest,FinanzasFiltrosTest,FinanzasFormRegressionTest,TablasSeleccionTest,Comprobante*Test,AutorizacionServiciosTest'
./mvnw.cmd -o compile test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests'
git diff --check
```

Evidencia nueva: `5g1/red.log`, `5g1/green.log`, `5g1/refactor-final.log`, `5g1/regresion.log`, capturas normal/amplia/maximizada y `5g1/verificacion-final.log`. Los logs históricos de 5G no se sobrescriben. La regresión excluye el contexto con datasource y no incluye ProductoStockPostgresIT; no hay base aislada autorizada.

| Verificación 5G.1 | Resultado |
|---|---|
| RED de los tres defectos | 3 fallos observables, cero errores de entorno/compilación |
| GREEN inicial | 3/3 aprobados |
| Compilación Java 21 y focalizada ampliada | 79/79 aprobados |
| Compilación y regresión disponible | 471 casos: 470 aprobados y 1 omitido; cero fallos y errores |
| FXML/CSS reales | Normal, amplia y maximizada, sin recortes horizontales y tabla de al menos 320 px de alto |
| Empaquetado actualizado y recursos desde JAR | BUILD SUCCESS; FinanzasJarIT 1/1 aprobado |

El omitido es el test condicional de Almacén que requiere `gatrix.resourceJar`, igual que en 5G. Se preservan las capturas históricas regeneradas por la suite. Para la comprobación adicional del JAR actualizado se usan los comandos `package -DskipTests` y `FinanzasJarIT` indicados en la sección histórica; sus resultados nuevos se guardan en `5g1/package.log` y `5g1/jar.log`.

Riesgos pendientes: el volumen y tiempo de lectura de históricos reales siguen sin medirse; el servicio conserva la lectura síncrona existente. El fallback a Todos si desaparece un método del catálogo se conserva. La selección solo puede conservarse si el pago sigue en la página visible. La deuda singleton de PagoForm permanece fuera del alcance. Se requiere revisión manual de la nueva interacción antes del commit/PR.

## Evidencia histórica de la primera implementación 5G

Revisión del 13/11/2026. Rama `style/finanzas-pulido-visual`, HEAD inicial `d803e481e3dba85307f5ff9b4ac6c19ea231975e`. Árbol inicialmente limpio. Sin commit ni push. Se leyeron AGENTS.md y la documentación MVC.

## Inspección y matriz

| Componente | Estado inicial | Inconsistencia verificada | Cambio | Archivo | Riesgo |
|---|---|---|---|---|---|
| Fechas de Finanzas | Dos DatePicker opcionales; filtrado local inclusivo por `Pago.fechaHora` | Refrescar consultaba pagos y métodos antes de rechazar un rango invertido | Validar antes de consultar; conservar mensaje junto a filtros | `FinanzasController.java` | Bajo; prueba RED/GREEN |
| Períodos | No existía selector | Había que elegir fechas para consultas habituales | Hoy, Semana, Mes, Mes anterior, Todas y Rango personalizado, usando Clock inyectado | `FinanzasController.java`, `finanzas.fxml` | Medio; límites calendario y combinación probados |
| Búsqueda | No había TextField; “Buscar” era el label de Filtrar | Rótulo ambiguo | Búsqueda local de cliente, orden y operación, con icono existente | Mismos archivos | Bajo; no realiza consultas |
| Método y estado | Dos ComboBox aplicados con Filtrar | “Tipo de pago” nombraba un método | Conservar opciones, rotular “Método de pago” | `finanzas.fxml` | Bajo |
| Acciones | Filtrar, Limpiar filtros y carácter ⟳ | Refrescar sin texto ni icono gráfico compartido | Botones agrupados, iconos existentes, alturas y foco coherentes | `finanzas.fxml`, `finanzas.css` | Bajo |
| Cabecera y filtros | Cabecera HBox rígida; filtros FlowPane | Acciones podían competir con el título; salto aislado de Refrescar | Cabecera FlowPane; fechas y acciones agrupadas | `finanzas.fxml` | Bajo; CSS/FXML reales |
| Tabla | Paginación de siete filas y selección 5A | Necesidad de preservar orden de cabecera al sustituir filas | Reaplicar `tabla.sort()` sin sustituir columnas ni estilos de selección | `FinanzasController.java` | Bajo; regresión de tabla |
| Indicadores | Trabajan sobre `pagosFiltrados`; ingresos solo CONFIRMADO | El alcance podía confundirse al introducir períodos | Conservar cálculos y aclarar alcance en la vista | Controlador/FXML/pruebas | Medio; caracterización explícita |
| Ventanas | Sin asignación a `Stage.getIcons()` | Logo de negocio no usado por las ventanas | Configuración común de iconos desde classpath | `WindowUtil`, `Navigator`, `DialogManager`, `AlertManager`, fallback `AlmacenAvisos` | Bajo; pruebas JavaFX |
| PagoForm | Singleton, Stage/callback y nodos mutables, listeners por initialize | Riesgo de dos aperturas simultáneas; validación general compartida | Deuda documentada, sin modificar scope ni flujo | Solo este README | Sin cambio |

Referencias inspeccionadas: filtros de Atención 5C (períodos, Clock y debounce para consultas asíncronas), Almacén 5D (filtrado textual local), sus FXML/CSS, CSS general/modules y recursos de iconos. También JavaFxApplication, Navigator, WindowUtil, DialogManager, AlertManager, PagoService, Pago, PagoFormController y las pruebas existentes de selección, comprobantes, permisos, Login y cierre.

## Contrato de filtros y fechas

Se conservan método de pago, estado, rango personalizado, Filtrar, Limpiar, Refrescar y el selector independiente Esta semana/Semana anterior del gráfico. No existía filtro de comprobante en esta vista y no se añade una consulta de comprobantes.

El selector nuevo usa la fecha de registro del **pago**, sin sustituirla por ingreso, finalización o entrega de la orden:

| Período | Desde | Hasta, inclusive |
|---|---|---|
| Hoy | Fecha actual según Clock | Mismo día |
| Semana | Lunes de la semana actual | Domingo de esa semana |
| Mes | Primer día del mes actual | Último día del mes actual |
| Mes anterior | Primer día del mes anterior | Último día del mes anterior |
| Todas (histórico) | Sin límite | Sin límite |
| Rango personalizado | Fecha opcional seleccionada | Fecha opcional seleccionada |

“Todas” es el estado inicial, preservando la consulta histórica inicial de Finanzas. Cambiar a un período predefinido actualiza las fechas visibles y aplica los criterios actuales. Cambiar a personalizado habilita los mismos DatePicker y conserva sus valores; se ajustan con calendario y se pulsa Filtrar. Se deshabilita la edición textual del DatePicker para evitar una fecha escrita pendiente de conversión. Se permite un único día o un rango abierto por cualquiera de los extremos. La comparación con `toLocalDate()` incluye el último nanosegundo de la fecha final. Un rango invertido mantiene el resultado anterior, presenta el aviso y bloquea cualquier lectura de pagos o métodos al refrescar.

Método y estado conservan su aplicación mediante Filtrar; Refrescar y los cambios de período también aplican los valores visibles. La búsqueda local aplica inmediatamente todos los criterios visibles válidos. Busca subcadenas, sin distinguir mayúsculas, en nombre/razón social, “Orden #ID” y número de operación. No añade búsqueda de clientes o vehículos en formularios ni modifica la etapa 6.

Refrescar conserva texto, período, fechas, método y estado si el método sigue disponible. Realiza una lectura de pagos y una de métodos. Se eliminó la lectura duplicada de métodos durante initialize. Limpiar vuelve a Todas, vacía texto y fechas, selecciona todos los métodos y estados y vuelve a la primera página sin consultar servicios. Conserva el orden de cabeceras y la semana del gráfico, como controles independientes. No hay caché añadida: se conserva la lista ya existente del controlador. No se necesita debounce de consultas porque escribir no invoca servicios, no programa tareas ni produce respuestas fuera de orden.

PENDIENTE y ANULADO siguen siendo estados de registros de pago, visibles y filtrables; no representan órdenes sin pago. Solamente CONFIRMADO contribuye a ingresos y ticket promedio. No se alteraron servicios, transacciones, entidades, repositorios, SQL ni permisos.

## Contrato de indicadores preservado

Todos usan los pagos filtrados, tal como antes de 5G. “Ingresos de hoy” intersecta hoy con esos filtros y suma exclusivamente confirmados: al consultar el mes anterior puede mostrar cero. No se convirtió en un agregado global. “Pagos registrados” cuenta todos los estados filtrados. Ticket promedio, ingresos filtrados y resumen de ingresos usan solo confirmados. Gráfico y variación semanal siguen intersectando la selección semanal con los filtros generales; un período que no intersecte esa semana produce cero. Últimos movimientos conserva los últimos tres pagos filtrados y sus símbolos de estado. No se cambiaron comprobantes, exportación ni cierre de caja.

## CSS y disposición

Cambios locales a Finanzas: cabecera y filtros con disposición fluida, campos de fecha y botones agrupados, etiquetas asociadas a sus controles, método correctamente nombrado, iconos oficiales ya disponibles, texto explícito de Refrescar, alturas de 36 px, texto de campos de 12 px, foco azul, hover y opacidad deshabilitada. El aviso puede envolver texto. Se conserva el ScrollPane y el diseño adaptable existente de tabla/gráfico. No cambia el mínimo global de Shell ni se usan posiciones absolutas o estilos inline nuevos.

Las capturas históricas, retiradas en 7F.3, usaban datos sintéticos, FXML/CSS reales y fábrica Spring. La prueba espera el cambio de tamaño nativo antes de capturar, comprueba límites horizontales de cada control y altura útil de tabla. En anchura reducida los paneles se apilan y la página se desplaza verticalmente; en anchura amplia se mantienen las dos columnas. Las capturas no equivalen a una ejecución conectada a datos reales ni a una sesión iniciada desde IntelliJ.

## Icono de ventanas frente a launcher

Recurso reutilizado sin modificar: `src/main/resources/images/negocio/logo.jpeg`, logo oficial cuadrado inspeccionado visualmente. No se generan derivados ni se modifica su uso en Login, Dashboard o Word. `WindowUtil.configureApplicationIcon(Stage)` lo carga por `/images/negocio/logo.jpeg` en tamaños 16, 32, 48, 64, 128 y 256, preservando proporción y suavizado. Es idempotente si el Stage ya tiene iconos.

Navigator.init lo configura antes de cargar Login. JavaFxApplication ya llama a ese punto para el Stage principal. Login, Splash y Shell cambian Scene conservando ese Stage y sus iconos. DialogManager configura los Stage secundarios; AlertManager y el fallback de AlmacenAvisos configuran las alertas. No hay rutas locales absolutas en la implementación ni dependencias nuevas.

`Stage.getIcons()` proporciona imágenes a la ventana y al sistema operativo. Su visualización en la barra de tareas depende del launcher y la agrupación de Windows. **La barra de tareas queda pendiente de comprobación visual manual**: el helper Windows disponible solo expone capturas acotadas de ventanas y no devolvió la barra de tareas como destino. No se afirma haberla observado.

El POM genera un JAR Spring Boot, sin configuración de jpackage, instalador ni ejecutable nativo. Esta etapa **no configura el icono de un .exe ni de un acceso directo**. Ese icono deberá configurarse en el futuro empaquetado nativo. No se ejecutó la aplicación contra un datasource local.

## Caracterización, TDD y regresión

Entorno efectivo: Windows 11, Maven Wrapper 3.9.16 y Eclipse Temurin 21.0.12.1. Se fijó JAVA_HOME y PATH solo en los procesos de verificación. El primer intento sin JAVA_HOME no produjo salida y se canceló; no cuenta como fallo funcional. Mockito usa su agente ya instalado. No se descarga software ni se añaden dependencias.

RED observable antes de modificar producción: `FinanzasFiltrosTest.refrescarRangoInvertidoNoConsultaServicios` falló por interacciones con listarPagos/listarMetodosPago. GREEN inicial: 1/1. Primera focalizada: 17/17. Refactor y ampliación: 32/32, incluyendo 26 casos de cierre y tres ciclos Login–Splash–Shell que comprueban la identidad de la lista de iconos en cada cambio de Scene. La prueba visual inicial se corrigió para esperar los eventos de tamaño de Windows; no se presenta ese ajuste del test como RED funcional.

`FinanzasFiltrosTest` cubre períodos, histórico de 2020, rango abierto y de un día con extremos 00:00 y LocalTime.MAX, búsqueda/método/estado combinados, cero consultas al escribir, conservación de filtros al refrescar, limpieza, sumas confirmadas, cabeceras, selección 5A y disposición. `VentanasIconoTest` comprueba seis tamaños, carga sin errores, idempotencia y ventanas secundaria/alerta. `FinanzasJarIT` se ejecuta por separado después de package; carga el FXML, CSS e imágenes desde las entradas reales del JAR usando fábrica Spring con mocks.

Comandos reproducibles desde la raíz:

```powershell
$env:JAVA_HOME = "$env:USERPROFILE/.jdks/temurin-21.0.12.1"
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
$agente = "-DargLine=-javaagent:$env:USERPROFILE/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -v
./mvnw.cmd -o test $agente '-Dtest=FinanzasFiltrosTest'
./mvnw.cmd -o test $agente '-Dtest=FinanzasFiltrosTest,VentanasIconoTest,FinanzasFormRegressionTest,TablasSeleccionTest'
./mvnw.cmd -o compile test $agente '-Dtest=FinanzasFiltrosTest,VentanasIconoTest,CierreVentanasTest'
./mvnw.cmd -o compile test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests'
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=FinanzasJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
./mvnw.cmd -o test $agente '-Dtest=FinanzasJarIT,CierreVentanasTest#tresCiclosCompletosNoAcumulanNavegacionesNiAutenticaciones' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

La regresión excluye `SistemaGatrixApplicationTests.contextLoads`; el patrón no incluye `ProductoStockPostgresIT`. No hay PostgreSQL aislado autorizado: estas ejecuciones no acreditan persistencia real. Los tests de autorización, comprobantes, exportación y cierre existentes aportan la regresión de esos contratos. Se conservan las evidencias históricas; las capturas que las pruebas existentes regeneran se devuelven a su contenido inicial después de las ejecuciones. Los logs de esta carpeta son extractos depurados de comandos/resultados reales.

## Deudas y revisión manual

- Comprobar visualmente icono de barra de tareas en el arranque habitual desde IntelliJ y con el launcher que vaya a distribuirse; también escalado de pantalla de otros equipos. Stage y recursos empaquetados sí tienen pruebas.
- PagoFormController mantiene su scope singleton y sus campos Stage, callback y controles FXML. Una segunda apertura puede compartir estado; su resolución requiere trabajo separado de ciclo de vida y pruebas de aperturas simultáneas.
- PagoForm sigue mostrando validaciones de servicio y errores técnicos en una etiqueta general. La validación próxima a campos y su accesibilidad requieren una tarea separada; no se eliminan mensajes de negocio/persistencia.
- Finanzas sigue cargando todos los pagos mediante su contrato actual y filtra en memoria. El tamaño de históricos reales y tiempo de consulta no se midieron; paginación en repositorio y consultas asíncronas quedan fuera de este pulido.
- No se cambia el significado global de ingresos de hoy ni se independizan indicadores del período filtrado. Un cambio de ese contrato necesita una decisión explícita.

## Archivos y estado final

Producción: `controller/modulos/FinanzasController.java`, `views/modulos/finanzas.fxml`, `css/finanzas.css`; configuración de iconos en `util/WindowUtil.java`, `util/navigation/Navigator.java`, `util/dialog/DialogManager.java`, `util/alert/AlertManager.java` y `controller/AlmacenAvisos.java`.

Pruebas: nuevos `FinanzasFiltrosTest`, `VentanasIconoTest` y `FinanzasJarIT`; fábrica genérica de `FinanzasFormRegressionTest` adaptada a Clock real; aserciones de iconos añadidas al ciclo existente de `CierreVentanasTest`. Documentación, logs y capturas únicamente en esta carpeta 5G. Sin cambios de POM, SQL ni recursos gráficos originales.

| Verificación | Resultado real | Evidencia |
|---|---|---|
| RED sobre implementación original | 1 caso, 1 fallo por consultas con rango invertido | `red.log` |
| GREEN inicial | 1/1 aprobado | `green-inicial.log` |
| Primera focalizada | 17/17 aprobados | `focalizadas.log` |
| Compilación + refactor/ciclos de ventanas | 32/32 aprobados | `refactor.log` |
| Compilación Java 21 + regresión disponible | 462 casos, 461 aprobados y 1 omitido; cero fallos/errores | `regresion.log` |
| Package sin repetir pruebas | BUILD SUCCESS, JAR Spring Boot generado | `package.log` |
| Recursos reales del JAR con fábrica Spring | 1/1 aprobado | `jar.log` |
| Aserciones finales de imágenes y propagación del listener de iconos a JUnit | 2/2 aprobados; tres ciclos completos y recursos JAR | `final-focalizada.log` |
| Diff y estado final | `git diff --check` sin incidencias; rama y HEAD conservados; cambios sin commit | `verificacion-final.log` |

El caso omitido de la regresión es `AlmacenUxFiltrosTest.fxmlIncluidoYCssCarganDesdeJarConFabricaSpring`: requiere la propiedad `gatrix.resourceJar`, no indicada en esa ejecución. No es una prueba de Finanzas fallida. La comprobación de Finanzas desde JAR se ejecutó explícitamente después del empaquetado y pasó.
