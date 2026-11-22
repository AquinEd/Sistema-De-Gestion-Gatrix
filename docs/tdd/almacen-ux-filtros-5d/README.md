# Almacén — UX y filtros, etapa 5D

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

**Actualización del 13/11/2026:** tras la aceptación manual de 5D se corrigen el selector de categoría en blanco al refrescar y la presentación de filtros avanzados. El comportamiento vigente usa un ToggleButton secundario, con sección visible/managed ligada a su selección y textos Mínimo/Máximo. Causa raíz, RED–GREEN, regresiones y resultados en [correcciones de revisión](correcciones-revision/README.md). Los apartados siguientes conservan la evidencia de la entrega inicial, incluido su TitledPane anterior.

## Base y alcance

12/11/2026 (America/Lima). Directorio `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`, rama obligatoria `feature/almacen-ux-filtros`, HEAD inicial `6f1712c199b8791432a524890529379f8d70e78a`, worktree inicialmente limpio. Se revisaron AGENTS.md, documentación MVC, evidencias 4A/4B/5A/5C, controladores de Almacén/filtros/Producto/Movimiento, FXML/CSS, DialogManager, AlmacenAvisos/AlertManager, validación, servicios y repositorios.

Sin cambios en servicios, repositorios, entidades, SQL, permisos, sesiones, atajos ni dependencias. Sin acceso a PostgreSQL, migraciones, commit o push.

## Matriz antes/después

| Hallazgo y causa | Antes | Después | Archivos principales |
|---|---|---|---|
| Encabezado con FlowPane alineado a la izquierda | Acciones inmediatamente después del título | BorderPane con título a la izquierda y acciones a la derecha; pasan a una segunda fila al faltar ancho | `almacen.fxml`, `AlmacenController` |
| Altura de tabla calculada con una constante y listas laterales con espacio fijo | Distribución poco relacionada con los controles visibles | Se mide la cabecera y la altura de los demás controles; las listas cortas usan menos espacio | `AlmacenController`, `almacen.fxml` |
| Filtros en diálogo | No se consultaban sin abrir otra ventana | Categoría visible y sección plegable con estado, proveedor, stock y costo | `modulos/filtros-almacen.fxml`, `modulos/FiltrosAlmacenController` |
| Rangos con un error general al aplicar | Ventana modal y mensaje separado | Aplicación local inmediata; errores junto a cada pareja de campos; tabla vacía ante rango inválido y Refrescar no consulta | Controlador y FXML de filtros |
| Limpiar fuera del módulo y sin Refrescar explícito | Operación fragmentada | Ambos botones visibles; Limpiar usa los datos cargados y Refrescar conserva filtros/orden/selección válida | `AlmacenController`, `almacen.fxml` |
| Búsqueda con FilteredList y SortedList | Local, inmediata, sin paginación, sin debounce ni carga asíncrona | Se conserva ese contrato; cero consultas por pulsación, sin timers ni resultados diferidos | `AlmacenController` |
| Contador de categorías llamaba a `contarCategorias()` | Volvía a recuperar todo el catálogo | Calcula el mismo agregado a partir de los productos recién cargados | `AlmacenController` |
| SELECT de duplicados antes de confirmar | Cancelar también consultaba | Validación local → confirmación → SELECT de duplicados → servicio | `ProductoFormController` |
| Escritura y refresco en un mismo try/catch | Un refresco fallido decía que falló el guardado y dejaba abierto el formulario | Fallos de escritura conservan formulario; fallo posterior informa que se guardó y cierra para evitar reintento | `ProductoFormController` |

## Diseño y contratos

No se agregan filtros. Se conservan categoría, estado, proveedor, búsqueda por nombre/categoría y ambos rangos. Se conserva la distinción entre proveedor ausente y uno cuyo nombre literal es «Sin proveedor», mediante el marcador interno no representable en PostgreSQL.

Categoría permanece visible. Estado/proveedor/rangos están en un TitledPane inicialmente cerrado, con indicador «Activos» o «Revisa el rango». Un error abre la sección. Sus grupos se distribuyen en una a cuatro columnas según el ancho útil, descontando insets y separaciones; los controles de cada pareja crecen juntos. No hay sliders ni nuevos límites comerciales.

Stock: máscara numérica de diez posiciones ya existente y conversión a Integer con comprobación de desbordamiento/no negatividad. Costo: misma máscara previa de hasta diez enteros y dos decimales, acepta coma o punto; BigDecimal/compareTo, sin double ni redondeos para filtrar. Los límites corresponden al contrato previo y al esquema versionado `integer`/`numeric(12,2)`, no a una base instalada. Vacío no restringe; extremos inclusivos y unilaterales válidos; mínimo mayor que máximo bloquea el criterio. Un rango inválido vacía la tabla y muestra el motivo; no conserva filas que aparenten satisfacerlo.

Refrescar lee el catálogo una vez, cuenta movimientos y carga los cuatro movimientos recientes mediante el SQL existente. No vuelve a leer productos para contar categorías. Conserva texto, criterios, orden y selección por ID si sigue visible. Las opciones se reconstruyen sin consultas, ordenadas sin distinguir mayúsculas, conservando el valor seleccionado aunque deje de aparecer en el catálogo. Limpiar restablece texto, selectores y rangos; no altera la ordenación ni consulta BD.

No se incorpora debounce de 350 ms: el requisito era condicional a consultar por pulsación, y Almacén filtra en memoria. Tampoco se agrega caché, tareas asíncronas o paginación. Todos los cambios de filtros ocurren sincrónicamente en FX, por lo que no existen resultados antiguos en vuelo. Almacén y su controlador de sección son prototype por apertura; listeners pertenecen a los nodos de esa apertura. Se retira el runLater inicial de ajuste, ya cubierto por cambios del viewport y posición del contenido. No quedan temporizadores programados al salir.

## Responsividad y verificación visual

No se cambia Shell. Navigator establece el mínimo según pantalla, con referencia de 960 × 620; la sidebar existente mide 220 px. Se conserva el paso a una columna cuando el inventario y la lateral no caben. Las columnas secundarias se ocultan con los umbrales existentes y sus datos siguen en el detalle.

La altura de tabla usa el viewport, la posición real del contenido, el padding inferior y la altura preferida de los controles restantes. Se recalcula al cambiar el viewport o abrir/cerrar filtros. Las listas laterales mantienen límites de desplazamiento, pero no reservan la altura máxima si tienen poco contenido.

Caracterización con Scene, skins, CSS y FXMLLoader reales: anchos de módulo 680/1100/1720, cambios repetidos, filtro abierto/cerrado y área amplia 1720 × 1100 sin scroll exterior innecesario. Otra prueba usa Stage real con reserva de 220 px y barra de 90 px para representar el área de Shell: mínimo 960 × 620, normal 1080 × 780 y maximización/restauración repetidas por el gestor de ventanas. No es una ejecución del datasource real ni una certificación de todos los monitores/escalados físicos. La revisión manual de DPI 125/150 % queda pendiente.

Capturas regenerables: `target/almacen-ux-filtros-5d/`. Evidencia seleccionada en `visuals/`. Se revisó que acciones y campos no se recortaran, que los rangos aprovecharan el ancho y que la tabla conservara área útil. En una ventana estrecha, la página necesita desplazamiento vertical para mostrar los paneles apilados; no se fuerza a comprimir la tabla por debajo de 235 px.

## Flujo real del producto

1. Al abrir: SELECT de productos para las opciones de categoría, como antes; no escribe.
2. Guardar: `validateAll`, normalización/conversión local y confirmación de AlmacenAvisos → AlertManager. No hay consultas de guardado o refresco mientras está abierta.
3. Cancelar confirmación: vuelve al formulario sin SELECT de duplicados ni escritura ni callback.
4. Confirmar: SELECT de catálogo para la regla 4A que compara nombres colapsando espacios internos; conserva «Ya existe un producto con ese nombre». No se elimina esa regla porque difiere del LOWER/TRIM del repositorio.
5. `guardarProducto`: autorización vigente y SELECT de existencia normalizada en el servicio; conserva exclusión de ID al editar, bloqueo pesimista y `saveAndFlush`. Alta con stock positivo registra su movimiento de apertura dentro de la misma transacción. Edición conserva el stock bloqueado. Nada de esta lógica se modifica.
6. Tras retorno exitoso del servicio: callback de actualización una vez y cierre. Si falla el callback, se informa «El producto se guardó, pero no se pudo actualizar Almacén. Usa Refrescar para volver a cargarlo», y se cierra. Una excepción de escritura no llama al callback ni anuncia éxito. Los errores de autorización siguen delegándose a Navigator.

La comprobación UI no garantiza ausencia de inserciones concurrentes. La defensa del servicio sigue presente; el índice único equivalente está en el SQL V4.6, pero no se comprobó su instalación en ninguna base. No se introduce un aviso nuevo de éxito en el flujo normal, que antes cerraba el formulario.

## TDD y resultados

Entorno: Temurin 21.0.12.1, Maven Wrapper 3.9.16, JavaFX 21.0.6. Los comandos se ejecutaron con `JAVA_HOME=C:/Users/Eduardo/.jdks/temurin-21.0.12.1` y su `bin` al inicio del PATH del proceso.

| Ejecución | Resultado y evidencia |
|---|---|
| RED cancelación, ProductoFormController original de HEAD | 1 fallo funcional: `listarProductos()` ejecutado pese a cancelar; `red-guardado.log` |
| RED refresco, mismo controlador original | 1 fallo funcional: la escritura ocurrió y la ventana siguió abierta tras fallar el callback; `red-refresco.log` |
| GREEN `clean test -Dtest=AlmacenUxFiltrosTest,AlmacenFormValidationTest,ProductoServiceTest` | 36/36; `green.log` |
| REFACTOR tamaño mínimo/maximización/navegación | 20/20; `refactor.log` |
| Regresión disponible `test -Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT` | 424 contabilizadas: 423 aprobadas y 1 diferida hasta disponer del JAR; `regresion-final.log` |
| `package -DskipTests` | Correcto; compila código y pruebas con release 21 y genera JAR Boot; `package.log` |
| Focalizadas finales con `-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar` | 65/65, sin omisiones, incluida carga desde JAR; `focalizadas-final.log` |
| `compile` final | Correcto; `compile.log` |

La prueba diferida de JAR se ejecuta explícitamente después de empaquetar con `-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar`; comprueba recursos empaquetados y carga el FXML padre y su include mediante una URL jar y fábrica Spring, con Scene/CSS reales.

La última revisión de opciones de categoría/proveedor, que conserva orden y filtros desaparecidos del catálogo, se valida además en la ejecución focalizada final posterior a la regresión y al empaquetado. Su comando y resultado están en `focalizadas-final.log`.

Selección focalizada final: `AlmacenUxFiltrosTest,AlmacenFormValidationTest,ProductoServiceTest,TablasSeleccionTest,NavegacionPermisosTest,FinanzasFormRegressionTest`. Los logs depurados conservan comando, resultados y causas significativas; se omiten trazas repetidas. Los originales de esta ejecución se guardan localmente bajo target, fuera de Git.

Las pruebas cubren combinación de texto/categoría, estado/proveedor, rangos abiertos/invertidos/desbordados/decimales, máscaras, limpiar, refrescar, cero llamadas al escribir, orden/selección/historial, aislamiento de aperturas, guardado único, cancelación, duplicados, fallos de servicio/refresco y autorización/navegación. Las pruebas existentes de Movimiento y Producto mantienen las reglas de inventario y validación 4A/4B. Las pruebas de diseño son caracterización/regresión visual, no se presentan como RED funcional.

Diagnósticos separados de RED: el primer intento aislado agotó el tiempo en JavaFX/Mockito (`entorno-sandbox.log`); se repitió fuera del aislamiento. Una compilación intermedia dejó una referencia a Stage al transformar el controlador y se corrigió. Otra ejecución utilizó clases/recursos obsoletos de target al restaurar el controlador tras RED (`green-inicial.log`); `clean test` corrigió ese artefacto. La primera regresión detectó que una fixture Spring explícita no registraba el nuevo controlador incluido (`regresion.log`); se actualizó. Al ejecutarla aislada apareció además su limpieza con `Navigator.init(null)` (`refactor-layout.log`); se restauró el estado nulo mediante reflexión solo en la fixture. No se modificó Navigator.

Exclusiones: `SistemaGatrixApplicationTests.contextLoads()` requiere datasource y no se ejecutó. `ProductoStockPostgresIT` exige entorno aislado autorizado y `GATRIX_STOCK_IT=aislado`; no se ejecutó. Las pruebas HQL existentes usan metadatos sin conexión; no son PostgreSQL real.

Algunas regresiones previas regeneran imágenes dentro de sus directorios históricos. Sus imágenes modificadas se conservaron en target y se restauraron desde HEAD; las evidencias históricas quedan intactas.

## Archivos y revisión

- Producción: `AlmacenController`, `ProductoFormController`, `almacen.fxml`, `almacen.css`.
- Se traslada y adapta `controller/dialogos/FiltrosAlmacenController.java` a `controller/modulos/FiltrosAlmacenController.java`.
- Se sustituye `views/dialogos/filtros-almacen.fxml` por la sección `views/modulos/filtros-almacen.fxml`. El padre la incluye con una ruta relativa; desaparece su apertura modal. La regresión comprueba ausencia del recurso antiguo y de su llamada en Almacén; se actualiza la prueba que enumeraba la ruta anterior.
- Pruebas: nuevo `AlmacenUxFiltrosTest`; ampliación de `AlmacenFormValidationTest`; adaptación de fábricas/rutas en `TablasSeleccionTest`, `NavegacionPermisosTest`, `FinanzasFormRegressionTest`.
- Evidencias nuevas solo bajo esta carpeta y capturas regenerables en target.

Pendientes/riesgos: la carga inicial y Refrescar siguen siendo síncronos y recuperan el catálogo completo; una base grande puede bloquear FX. No se amplía a consultas paginadas/asíncronas ni caché en esta etapa. Se conserva la consulta SQL reciente que ya residía en AlmacenController. No se prueba persistencia ni concurrencia reales. Las ediciones simultáneas de campos de catálogo pueden sobrescribirse como antes; el bloqueo de stock no se modifica.

`git diff --check` final correcto. Cambios sin stage, commit ni push, preparados para revisión manual. HEAD `6f1712c199b8791432a524890529379f8d70e78a` y rama `feature/almacen-ux-filtros` conservados. Ocho archivos existentes modificados, dos rutas anteriores retiradas y tres archivos nuevos de código/recursos/pruebas, además de esta evidencia. No quedan cambios en imágenes históricas ni en otros módulos de producción.
