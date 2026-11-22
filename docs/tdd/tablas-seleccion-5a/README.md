# Etapa 5A — selección de tablas

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## Punto de partida y auditoría (antes de implementar)

Directorio: `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`. Rama `style/tablas-seleccion`, HEAD `a68f9942f14fa06e89cdf09079aefe2895c8a62c`. Worktree limpio. Se leyó AGENTS.md.

| Tabla | Selección antes | Hover antes | Al perder foco | Cursor antes | Acción real | Diagnóstico / propuesta |
|---|---|---|---|---|---|---|
| Atención | #eaf3ff, reglas duplicadas en modules y atencion | #f0f6ff; seleccionada #dcecff | Fondo explícito | HAND en filas llenas | Selección actualiza ficha y botones; sin apertura por doble clic | Diferencia visual y cursor que sugiere apertura; compartir patrón y cursor normal |
| Productos | #b8e3ff | Sin regla propia | Regla :inactive sin pseudoclase JavaFX que represente el foco; fondo seleccionado explícito | Normal | Ficha y habilitación de botones editar/historial | Diferencia visual; eliminar regla ineficaz y compartir patrón |
| Historial | Variables de selección inline; fila blanca global | Tema Modena | Depende de Modena y cascada | Normal | Seleccionar; cabeceras ordenables; sin activación | Investigar fondo blanco que oculta selección; corregir con pseudoclase explícita |
| Pagos | #e7f0ff | #f7faff | Fondo explícito | Normal | Seleccionar pago para botón de comprobante | Diferencia visual; compartir patrón |
| Empleados | #e9f4ff y borde #75b7ff | Sin regla propia | Fondo explícito | Normal; HAND en botones internos | Selección muestra ficha; botones editar, ver y menú | Diferencia visual; compartir patrón conservando etiquetas y botones |

No hay rowFactory ni manejadores de clic/doble clic de fila en estas cinco tablas. Las cellFactory producen texto, etiquetas, iconos de stock y botones; Historial colorea el tipo con `setTextFill`. No hay refresco provocado por clic en Historial: solo `configure` carga datos. Todas mantienen selección SINGLE predeterminada. Atención deshabilita ordenación de cabeceras y ordena antes de paginar mediante su botón; se preserva ese contrato.

Patrón propuesto: clase optativa `gatrix-selection-table` para las cinco tablas; hover tenue #f0f6ff solo en filas llenas habilitadas no seleccionadas, selección #dcecff independiente del foco y del mouse, texto #12223a, celdas transparentes. Cursor normal para seleccionar; HAND solo en botones con acciones existentes. Sin listeners nuevos ni cambios a servicios, filtros, seguridad, paginación o modelos de selección. Las etiquetas semánticas conservan sus propios colores.

## Resultado y matriz después

| Tabla | Selección después | Hover después | Sin foco | Cursor / acciones después |
|---|---|---|---|---|
| Atención | #dcecff, texto oscuro, etiquetas de estado y urgencia conservadas | #f0f6ff | Selección visible | Normal; ficha y botones existentes |
| Productos | #dcecff; iconos de stock conservados | #f0f6ff | Selección visible | Normal; ficha, editar e historial existentes |
| Historial | #dcecff explícito; texto #12223a, tipo identificable por flecha y nombre | #f0f6ff | Selección visible | Normal; selección y ordenación existentes |
| Pagos | #dcecff; etiquetas de estado conservadas | #f0f6ff | Selección visible | Normal; comprobante desde botón existente |
| Empleados | #dcecff; leyendas #42536a para contraste | #f0f6ff | Selección visible | Normal en fila; HAND en botones de acciones |

La selección tiene prioridad sobre hover. Filas vacías o deshabilitadas no reciben hover ni HAND. No se añadieron eventos, rowFactory ni listeners. Se conservan geometría, estilos de cabeceras, filtros, paginación, permisos y selección SINGLE. Excepción de texto justificada: las leyendas grises de empleados requieren más contraste sobre el fondo azul; no se recolorean globalmente los Label ni las insignias semánticas. En Historial el texto del tipo se oscurece durante selección; al deseleccionar recupera su color de movimiento.

**Causa del Historial:** `StyleManager.applyForms` incorpora `modules.css`. La regla de autor `.table-row-cell { -fx-background-color: white; }` prevalece sobre el fondo seleccionado del tema Modena. Declarar `-fx-selection-bar` inline en TableView no evita esa sustitución. El modelo de selección conserva el objeto: lo que desaparece es su identificación visual. Se solucionó declarando el fondo para `:filled:selected`, independiente de foco y hover. La cellFactory colorea texto, no el fondo; no había actualización de datos ni borrado de selección al hacer clic.

## Archivos

- CSS: `modules.css` contiene el patrón optativo compartido; `atencion.css`, `almacen.css`, `finanzas.css` y `empleados.css` eliminan variantes duplicadas. `empleados.css` mejora únicamente el contraste de leyendas seleccionadas.
- FXML: `views/modulos/{atencion,almacen,finanzas,empleados}.fxml` y `views/dialogos/historial-producto.fxml` incorporan `gatrix-selection-table`. Se retiran variables inline de selección redundantes en productos e historial.
- Pruebas: `src/test/java/com/gatrix/sistemaGatrix/controller/TablasSeleccionTest.java`.
- Controladores y código de producción Java: **sin modificaciones**. No cambian rutas de recursos ni se incorporan hojas de estilo nuevas.

## TDD y verificación real — 11/11/2026

Temurin 21.0.12.1, Maven Wrapper 3.9.16, JavaFX 21.0.6. JavaFX real en Windows con Stage, Scene, layout y CSS; controladores reales obtenidos mediante fábrica Spring (`GenericApplicationContext` sin autoconfiguración ni datasource), servicios simulados y datos sintéticos.

| Paso | Resultado | Evidencia |
|---|---|---|
| RED, antes de cambios de producción | 1 prueba, 1 fallo: la fila está seleccionada pero su Background coincide con el normal | [resumen histórico: red.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| GREEN mínimo, solo Historial + regla :selected | 1 prueba, 0 fallos/errores | [resumen histórico: green-minimo.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| REFACTOR, cinco tablas y cobertura ampliada | 7 casos, 0 fallos/errores/omitidos | [resumen histórico: refactor.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| Regresión disponible sin BD | 338 pruebas, 0 fallos/errores/omitidas | [resumen histórico: regresion.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| Compilar con JDK 21 | BUILD SUCCESS | [resumen histórico: compile.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| `git diff --check` | Código 0 | Comprobación final en esta sesión |

Durante la ampliación se corrigieron una colisión de especificidad del hover de Atención, un error de captura genérica en el fixture de ordenación y las coordenadas Scene del PickResult sintético. Esos ajustes del fixture no se presentan como RED del defecto original. Tras la regresión se reforzaron las aserciones de propietario del foco y se repitieron los 7 casos focalizados con éxito; no hubo cambios posteriores de producción.

Cobertura de los 12 puntos solicitados:

| Comprobación | Evidencia automatizada |
|---|---|
| Selección, hover distinto, prioridad y persistencia sin foco | Fondos calculados del skin real en las cinco tablas; propietario del foco pasa a botón externo |
| Historial | RED original; selección y fondo tras clic, doble clic, pérdida de foco, ordenar y refresh |
| Texto legible | Color oscuro y fondos transparentes de TableCell seleccionadas; leyendas de empleados; capturas |
| Cursor | DEFAULT en filas llenas, vacías y deshabilitadas; HAND en botones de empleados |
| Filas vacías | Sin color hover; al vaciar datos, índice -1 y selectedItem null |
| Teclado | KEY_PRESSED/KEY_RELEASED de flecha abajo al skin, selección de segunda fila |
| Ordenación | Conserva el objeto seleccionado donde las cabeceras permiten ordenar; se respeta ordenación centralizada de Atención |
| Refresco / retirada de registros | actualizar de los cuatro módulos; selección visible o nula según contrato; al vaciar fuentes no quedan referencias; refresh del Historial |
| Acciones únicas | Botón Ver de empleados produce una transición; Editar solicita un solo diálogo; clic/doble clic en Historial no consultan servicios |
| FXML / JavaFX | Cinco FXML con controladores reales y fábrica Spring; sin errores de carga ni CSS en la suite focalizada; regresión adicional de navegación y formularios |

La suite general registra fallos técnicos simulados de pruebas de navegación. También registra un NPE capturado en Notificaciones durante `FinanzasFormRegressionTest.vistasIntegradasCarganConSusControladoresReales`, cuyo mock genérico devuelve null en `consultar()`. Es un límite del fixture existente fuera del alcance 5A, no un fallo de estas tablas; no se ocultó del log ni se modificó Notificaciones. Persisten las advertencias conocidas de JavaFX en classpath/unnamed module y CDS con javaagent; no hay errores de pruebas ni de parseo CSS en los nuevos casos.

Comandos ejecutados desde la raíz (JAVA_HOME solo para el proceso):

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
./mvnw.cmd -v
$agente="-javaagent:$env:USERPROFILE/.m2/repository/net/bytebuddy/byte-buddy-agent/1.18.11/byte-buddy-agent-1.18.11.jar"
# Se ejecutó antes del cambio, después del mínimo y después del patrón compartido.
./mvnw.cmd -B '-Dstyle.color=never' test '-Dtest=TablasSeleccionTest' "-DargLine=$agente"
New-Item -ItemType Directory -Force target/test-temp | Out-Null
$argumentos="-Djava.io.tmpdir=$((Get-Location).Path.Replace('\','/'))/target/test-temp $agente"
./mvnw.cmd -B '-Dstyle.color=never' test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' "-DargLine=$argumentos"
./mvnw.cmd -B '-Dstyle.color=never' compile
git diff --check
```

No se ejecutaron contexto Spring Boot con datasource, integración PostgreSQL, scripts SQL ni migraciones. La regresión incluye cargas FXML reales y pruebas unitarias con mocks; no equivale a una integración con PostgreSQL. Se preservaron byte por byte las capturas históricas que regenera AtencionVistaTest, copiándolas antes de ejecutar y reponiéndolas después; las evidencias 5A están separadas.

## Inspección visual y límites

Se inspeccionaron capturas PNG de escenas JavaFX reales con datos sintéticos: *(capturas retiradas en 7F.3)*. Se observa selección azul uniforme, resto blanco, textos y elementos semánticos visibles. Las pruebas generan capturas nuevas en `target/tablas-seleccion-5a/`; las históricas de docs se retiraron en 7F.3.

No se arrancó la aplicación con datos persistidos. La pseudoclase hover se activa sobre nodos reales de forma determinista, y los clics y flechas se envían como eventos JavaFX al skin; esto no prueba desplazamiento físico continuo ni ausencia de parpadeos durante scroll con un ratón real. No se cambian animaciones ni se añaden listeners que pudieran provocar repintados repetidos. Estas pruebas y capturas no sustituyen la revisión manual interactiva del usuario, incluyendo Tab, flechas, clic, doble clic, scroll, cabeceras y refresco con la configuración local autorizada. No se verificaron otros temas, escalas de pantalla ni tamaños distintos de los fixtures existentes.

No quedan tablas pendientes para otro PR. Riesgo acotado: futuras reglas de fondo con mayor especificidad podrían volver a ocultar el patrón; los tests con CSS real cubren las cinco vistas. Se mantiene el contrato de refresco existente: Atención, Productos y Empleados restauran selección visible; Finanzas puede limpiarla al reconstruir su página. No se fuerza selección de registros retirados.

## Git final

Rama `style/tablas-seleccion`, mismo HEAD inicial. Cambios: cinco CSS y cinco FXML; se añaden la suite focalizada y este directorio de evidencias. Sin cambios a controladores, servicios, seguridad, entidades, repositorios o configuración. Sin commit, push ni staging; cambios preparados para revisión manual.
