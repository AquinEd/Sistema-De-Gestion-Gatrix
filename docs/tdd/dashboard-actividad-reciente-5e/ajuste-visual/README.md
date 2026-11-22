# Ajuste visual final de Actividad reciente

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

13/11/2026, America/Lima. Misma rama `feature/dashboard-actividad-reciente`, HEAD `33d05e423ae74da1ca990632c910ddbae5f748b4`. Se conservan los cambios sin commit de la entrega funcional de 5E, aceptada manualmente por el usuario. No se crea otra rama ni se realiza commit/push.

## Referencia y causa del exceso de espacio

Se revisaron AGENTS.md, DashboardController, dashboard.fxml, modules.css/general.css, documentación y pruebas de 5E. La primera captura del usuario se usa como guía de composición: eventos paralelos, tipografía compacta e indicadores discretos. No se copian sus cifras ni sus eventos. La segunda captura muestra la implementación anterior: eventos apilados a ancho completo.

Antes de editar se explicó la causa: `listaActividad` era un VBox de una sola columna; cada tarjeta apilaba cinco controles (categoría, título, referencia, fecha y botón), con separaciones y padding de 14 px. El botón heredaba padding vertical de `secondary-btn`. El panel añadía separador, subtítulo en fila propia y mínimo de 180 px. El resultado rondaba 178 px por evento y dejaba mucho espacio horizontal sin utilizar.

## Presentación vigente

Se modifica exclusivamente el contenido de Actividad reciente:

- TilePane reparte los eventos, conservando su orden de izquierda a derecha y de arriba abajo. Usa separación horizontal de 12 px y vertical de 10 px.
- Un binding local calcula entre una y tres columnas a partir del ancho útil del TilePane y un ancho de diseño mínimo de 280 px por tarjeta. El ancho de tarjeta es el disponible dividido entre las columnas, descontando la separación. El redondeo hacia abajo evita perder una columna por el ajuste de JavaFX a píxeles. En anchos inferiores al mínimo se usa una sola columna adaptada al espacio.
- La altura se calcula a partir del contenido: aproximadamente 110 px por tarjeta con el CSS probado, sin fijar altura de tarjeta. Las pruebas exigen un máximo de 130 px incluso con referencias largas.
- Cabecera con icono y dos líneas pequeñas: categoría y descripción del hecho. Referencia en una línea; fecha completa `dd/MM/yyyy HH:mm` y botón comparten el pie.
- Atención azul, inventario verde y finanzas morado. Se reutiliza Ikonli/FontAwesome ya instalado; no hay dependencias ni imágenes nuevas para la aplicación.
- Referencias largas usan elipsis, conservan los identificadores al principio y ofrecen el texto completo mediante Tooltip y texto accesible. Los títulos también tienen Tooltip. El botón «Abrir [módulo] →» conserva handler, navegación y revalidación existentes; incluye cursor y foco visibles. El resto de la tarjeta es informativo.
- La cabecera del panel usa FlowPane para ajustar título y descripción secundaria sin añadir una fila cuando hay espacio. Se elimina el mínimo de 180 px y el separador anterior.

El binding observa solo propiedades del propio contenedor y vive con el controlador prototype. No añade tareas, polling, listeners a ventanas ni consultas al redimensionar. Se conserva la limpieza/recarga existente al abrir y actualizar, y el aislamiento entre aperturas.

No se alteran eventos, límite de ocho, fechas, orden, DTO, repositorios, consultas, servicios, autorización ni navegación. Se compararon hashes de todos los archivos de `model` antes/después. No se modifican indicadores, tarjetas principales, Shell, Login, Notificaciones ni mejoras 5A–5D. No se añade «Ver todas» ni selección contextual de registros.

## Archivos de este ajuste

| Archivo | Cambio |
|---|---|
| `src/main/java/com/gatrix/sistemaGatrix/controller/modulos/DashboardController.java` | Construcción compacta de tarjetas y binding de distribución |
| `src/main/resources/views/modulos/dashboard.fxml` | Solo sección Actividad reciente: encabezado y TilePane |
| `src/main/resources/css/modules.css` | Solo estilos específicos `activity-*` |
| `src/test/java/com/gatrix/sistemaGatrix/controller/DashboardActividadTest.java` | Selectores independientes de la estructura anterior, casos 0/1/3/8, resize, texto largo, categorías y Shell real |
| `docs/tdd/dashboard-actividad-reciente-5e/` | Enlace a esta evidencia, documentación, logs y capturas nuevas |

Los cambios de servicios/repositorios y demás fixtures que aparecen en `git status` pertenecen a la entrega funcional previa sin commit; este ajuste no los modifica.

## Verificación

Se usa JDK Temurin 21.0.12.1 con Maven Wrapper 3.9.16. Configuración del proceso: `JAVA_HOME=C:/Users/Eduardo/.jdks/temurin-21.0.12.1` y su `bin` al inicio de PATH. No se arranca Spring Boot ni se usa datasource.

| Ejecución | Comando | Resultado |
|---|---|---|
| Caracterización antes de editar | `./mvnw.cmd test '-Dtest=DashboardActividadTest,ActividadRecienteServiceTest,NotificacionesVisibilidadTest,LecturasVisibilidadTest,NavegacionPermisosTest'` | 42/42 aprobadas |
| Focalizadas tras ajuste | Mismo comando anterior | 47/47 aprobadas |
| Regresión disponible | `./mvnw.cmd test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT'` | 447 contabilizadas: 446 aprobadas y una omitida por requerir JAR |
| Compilación | `./mvnw.cmd compile` | BUILD SUCCESS con Java 21 |
| Empaquetado | `./mvnw.cmd package '-DskipTests'` | BUILD SUCCESS |
| Focalizadas finales con JAR | `./mvnw.cmd test '-Dtest=ActividadRecienteServiceTest,DashboardActividadTest,NotificacionesVisibilidadTest,LecturasVisibilidadTest,NavegacionPermisosTest,SesionInvalidadaUiTest,ConsultasCompartidasHqlTest,AlmacenUxFiltrosTest' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'` | 81/81 aprobadas, sin omisiones |

Esta tarea visual usa caracterización y regresión: no se presenta un RED funcional. El primer intento de las nuevas comprobaciones de distribución encontró un fallo real de redondeo (dos columnas en lugar de tres); se corrigió y se repitió la ejecución. El diagnóstico se conserva separado, sin modificar la evidencia RED–GREEN histórica de 5E.

Las comprobaciones usan FXML/CSS y controladores reales con fábrica Spring y repositorios dobles. Comprueban distribución a tres anchos y vuelta al ancho inicial con los mismos nodos y ninguna consulta por resize, orden, ausencia de duplicados, referencias largas, botones sin superposición, colores/iconos distintos, estados vacío/error, permisos y sesión. Shell real se maximiza/restaura y se reabre Dashboard con una nueva instancia. Los datos sintéticos solo existen en los dobles de prueba; no se insertan registros ni se fabrican actividades en la aplicación.

## Capturas y límites

Las capturas de esta carpeta proceden del FXML/CSS real bajo pruebas, con datos sintéticos identificados como tales. Los originales de las ejecuciones y más capturas quedan en `target/dashboard-actividad-5e/ajuste-visual/`; se preservan los logs históricos previos de 5E.

| Evidencia | Captura |
|---|---|
| Comparación de Dashboard antes del ajuste | *(captura de evidencia retirada en 7F.3)* |
| Dashboard después, mismo ancho | *(captura de evidencia retirada en 7F.3)* |
| Tres categorías en paralelo | *(captura de evidencia retirada en 7F.3)* |
| Ocho referencias largas, tres columnas | *(captura de evidencia retirada en 7F.3)* |
| Ocho referencias largas, dos columnas | *(captura de evidencia retirada en 7F.3)* |
| Ocho referencias largas, una columna | *(captura de evidencia retirada en 7F.3)* |
| Cero, uno y tres eventos | *(capturas retiradas en 7F.3)*|
| Shell real con ocho eventos | *(capturas retiradas en 7F.3)*|

Se inspeccionan visualmente las capturas con tres categorías y los tamaños de una/dos/tres columnas, además del Dashboard completo y Shell. Las capturas de Shell esperan la transición de entrada de 320 ms mediante una PauseTransition de prueba, sin bloquear el hilo JavaFX. El primer intento de captura coincidía con el fade de entrada y se descartó como evidencia visual; no se cambia Animator ni Shell.

La sección compacta hace visibles más eventos y reduce el desplazamiento necesario. Con ocho eventos o una ventana de poca altura sigue existiendo desplazamiento vertical. No se promete que toda la actividad quepa sin scroll ni que aparezca completa al abrir cualquier tamaño: los indicadores y tarjetas superiores mantienen su diseño por restricción del alcance. El renderizado se inspecciona mediante snapshots JavaFX y pruebas de Shell; queda revisión manual en el equipo del usuario. No se prueban todos los factores de escala DPI, fuentes o monitores posibles.

Se excluyen las pruebas PostgreSQL `SistemaGatrixApplicationTests` y `ProductoStockPostgresIT`: no se dispone de una base aislada autorizada. Los dobles no acreditan ejecución SQL, rendimiento ni planes de PostgreSQL. Las reglas aprobadas y su prueba HQL siguen sin cambios.

## Estado final

La omisión de regresión se resuelve con el JAR en la ejecución final (sin omisiones). Los logs depurados de esta carpeta conservan resultados de las ejecuciones reales y sustituyen rutas personales; los originales se guardan en target. No se inventa una fase RED.

`git diff --check` pasa. Se conserva la rama y el HEAD inicial, sin staging, commit ni push. La regresión regeneró cuatro PNG históricos de Login/Splash; se recuperaron sus bytes de HEAD por lectura `git show` para preservar la evidencia anterior. No se usaron comandos Git destructivos. Las modificaciones previas de 5E permanecen intactas; los cambios adicionales de este ajuste son los enumerados arriba.
