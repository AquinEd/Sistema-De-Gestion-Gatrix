# Correcciones posteriores a revisión manual de 5D

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

13/11/2026, America/Lima. Se trabaja sobre `feature/almacen-ux-filtros`, HEAD `6f1712c199b8791432a524890529379f8d70e78a`. Los cambios pendientes de la entrega anterior estaban presentes y se conservaron. Se leyeron AGENTS.md, documentación MVC, controladores y recursos reales, pruebas y evidencia de 5D. No se creó otra rama ni se modificaron servicios, entidades, repositorios, SQL, autorización o transacciones.

## Categoría en blanco: causa raíz y corrección

El controlador reconstruía cada selector con `items.setAll(opcionTodos)`, seguido de `items.addAll(opciones)` y `setValue(valorAnterior)`. En el primer paso retiraba temporalmente la categoría seleccionada. ComboBox conservaba su `value`, pero la selección quedaba vacía; asignar el mismo String a `value` no restauraba efectivamente el SelectionModel ni su representación.

La prueba con skin real, tras un pulso JavaFX posterior a Refrescar, observó simultáneamente:

- `value = "Químicos"`, por eso el criterio aplicado continuaba filtrando.
- `selectedItem = null` y `selectedIndex = -1`.
- Texto de la celda de presentación `null` (selector visualmente vacío).

Las categorías son String; no existe una entidad de categoría ni un problema de equals/hashCode. Categoría no tiene StringConverter, cellFactory ni buttonCell propios. El converter de proveedor únicamente traduce su marcador de ausencia y se conserva.

La corrección arma primero la lista completa y la sustituye con un único `setAll`, que incluye el elemento elegido. Después usa `getSelectionModel().select(valorAnterior)`, manteniendo coherentes opciones, selección, value y presentación. `actualizarSelector` aplica el mismo arreglo al proveedor. El indicador `ajustando` existente suprime la aplicación de criterios durante esta restauración; no se agregan listeners de refresco, consultas, runLater ni texto artificial en buttonCell.

Si una categoría seleccionada deja de estar en los productos nuevos, se conserva explícitamente como opción seleccionada **visible**, al igual que proveedor. La tabla queda vacía si ningún producto coincide. El usuario puede cambiarla o pulsar Limpiar; esto restablece «Todas las categorías»/«Todos los proveedores». No se mantiene una restricción invisible ni se cambia silenciosamente el filtro.

## Presentación

| Antes | Ahora |
|---|---|
| Cabecera estándar de TitledPane con apariencia ajena a los botones | ToggleButton con `secondary-btn` compartido |
| Indicador de apertura en la cabecera anterior | Texto `▸ Mostrar filtros avanzados` / `▾ Ocultar filtros avanzados`, más estado «Activos» o «Revisa el rango» |
| Tipografía heredada de 11 px, controles compartidos de 15 px | Etiquetas de 13 px y campos de 13 px, altura de 38 px y espaciado uniforme, solo dentro de `.almacen-filtros` |
| Desde/Hasta | Mínimo/Máximo en costo y stock |
| Contenido dependiente del skin de TitledPane | FlowPane existente con `visible` y `managed` ligados a la selección del botón; cerrado no ocupa espacio |

Se reutilizan `secondary-btn` y `error-text` de general.css. Los colores de etiquetas y los bordes/fondos de campos proceden del estilo compartido; las reglas locales homogeneizan tamaño, padding y presentación del panel. El padding de la celda de presentación del ComboBox se elimina localmente para que el texto quepa en la altura uniforme. No se cambia general.css, forms.css, modules.css ni otro módulo.

No se modifican máscaras, límites, validaciones, comparaciones BigDecimal, predicados ni lógica de filtros. Mostrar/ocultar solo cambia presentación; conserva todos los valores y no consulta servicios. Los rangos inválidos siguen abriendo la sección y mostrando su mensaje. No se cambian atajos.

## Pruebas y evidencia

Temurin 21.0.12.1, Maven Wrapper 3.9.16 y JavaFX 21.0.6. Variables solo del proceso:

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:PATH="$env:JAVA_HOME/bin;$env:PATH"
./mvnw.cmd -v
```

FXML/CSS y Scene/Stage reales, con controladores obtenidos de fábrica Spring y servicios simulados; sin datasource. La aserción de presentación toma la ListCell hija directa del ComboBox, no una celda de su popup. Se esperan pulsos JavaFX entre selección, refresco y comprobación.

| Fase | Comando / resultado |
|---|---|
| RED válido | `test -Dtest=AlmacenUxFiltrosTest#refrescarConservaCategoriaEnSeleccionYEnCeldaVisible`: un test falla después de Refrescar por texto vacío, selectedItem nulo e índice -1; [resumen histórico: red-categoria.log](../../cierre-academico-7f3/archivos-retirados.tsv) |
| GREEN mínimo | Mismo comando: 1/1 pasa sobre la sustitución completa de opciones y selección explícita; [resumen histórico: green-categoria.log](../../cierre-academico-7f3/archivos-retirados.tsv) |
| Regresión focalizada de estilos y filtros | `test -Dtest=AlmacenUxFiltrosTest,AlmacenFormValidationTest,ProductoServiceTest,TablasSeleccionTest`: 50 aprobadas y una prueba JAR diferida hasta empaquetar; [resumen histórico: focalizadas.log](../../cierre-academico-7f3/archivos-retirados.tsv) |
| Regresión disponible | `test -Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT`: 428 contabilizadas, 427 aprobadas y una prueba JAR diferida; [resumen histórico: regresion.log](../../cierre-academico-7f3/archivos-retirados.tsv) |
| Compilación Java 21 | `compile`: correcto; [resumen histórico: compile.log](../../cierre-academico-7f3/archivos-retirados.tsv) |
| Empaquetado | `package -DskipTests`: correcto; [resumen histórico: package.log](../../cierre-academico-7f3/archivos-retirados.tsv) |
| REFACTOR y focalizadas finales, con JAR | Misma selección focalizada con `-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar`: 51/51 aprobadas, sin omisiones; [resumen histórico: refactor-final.log](../../cierre-academico-7f3/archivos-retirados.tsv) |

Los primeros intentos de comprobación usaban `lookup(".list-cell")`, que encontraba una celda del popup y fallaban antes de refrescar. Se descartan como RED funcional y se conservan únicamente como diagnósticos. La reproducción válida comprueba primero que «Químicos» ya se muestra, pulsa Refrescar y falla en la comprobación posterior.

La regresión añadida cubre tres refrescos consecutivos con un único `listarProductos` y `contarMovimientos` por acción; categoría visible/interna/aplicada, cambio posterior de categoría, Limpiar, proveedor, texto y rangos activos; y categoría/proveedor ausentes en el catálogo nuevo con selección todavía visible. Las pruebas de diseño comprueban fuentes, colores, alturas, clases compartidas, Mínimo/Máximo, indicador, valores conservados, ausencia de llamadas al plegar y ausencia de espacio residual.

Se mantienen las pruebas de mínimo de Shell, ventana normal, maximización/restauración real, ordenación, selección e historial. En el Stage maximizado se abre también la sección de filtros. Capturas nuevas separadas en `visuals/`, generadas desde `target/almacen-ux-filtros-5d/`; no se sustituyen las evidencias de la entrega anterior.

Se excluyen `SistemaGatrixApplicationTests` (contexto Boot con datasource) y `ProductoStockPostgresIT` (requiere PostgreSQL aislado autorizado). No se ejecutan migraciones ni consultas contra una base real.

Los logs publicados están depurados: preservan comando, resultados y causas significativas, sin trazas repetidas. Sus originales se conservan en `target/correcciones-5d-logs-originales/`, fuera de Git. La revisión visual final confirmó textos de ComboBox sin recorte, el panel abierto/cerrado y la maximización con filtros abiertos.

## Archivos de esta corrección

- `src/main/java/com/gatrix/sistemaGatrix/controller/modulos/FiltrosAlmacenController.java`: actualización coherente de selectores y texto del botón de apertura.
- `src/main/resources/views/modulos/filtros-almacen.fxml`: botón secundario, visibilidad/managed, clases y etiquetas/rangos.
- `src/main/resources/css/almacen.css`: estilos locales de filtros, sin modificar estilos globales.
- `src/test/java/com/gatrix/sistemaGatrix/controller/AlmacenUxFiltrosTest.java`: reproducción y regresiones con selección/celda reales, estilos y ventanas.
- README principal de 5D y este anexo/logs/capturas.

Los demás cambios pendientes de 5D se conservan. Las pruebas de 5B regeneraron cuatro imágenes históricas: se guardaron los resultados nuevos en target y se restauraron los originales de HEAD, que coincidían con el estado inicial de esta corrección. Sin commit ni push. La carga inicial y Refrescar siguen siendo síncronos, como en la entrega aceptada; no se amplía su alcance.

Estado final: rama y HEAD iniciales conservados; sin cambios en el índice de Git. Worktree con los cambios de 5D y estas correcciones, listo para revisión manual. `git diff --check` correcto; [resumen histórico: git-final.log](../../cierre-academico-7f3/archivos-retirados.tsv). No quedan modificaciones en evidencias históricas de otros módulos.
