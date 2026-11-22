# Almacén — filtros 5G.3

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## Alcance e inspección

Rama obligatoria `style/almacen-filtros-5g3`, HEAD inicial `1d65ed5a65621bbc22feaffcfaa49dabedb44ccd`, worktree inicial limpio en `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`. Se leyeron AGENTS.md, documentación MVC, controladores, FXML, CSS y StyleManager; se revisaron las regresiones y evidencias de 5A, 5D, 5F, Finanzas 5G.1 y Empleados 5G.2. Sin commit ni push.

El servicio carga productos al abrir, refrescar o ejecutar los callbacks existentes de guardado/movimiento. La UI combina dos FilteredList (búsqueda y criterios) y una SortedList enlazada al comparador de TableView, sin paginación. No se cambia esta estrategia ni se añade caché. Los indicadores y alertas siguen describiendo todo el catálogo cargado. Movimientos recientes conserva su consulta existente, de hasta cuatro filas.

La búsqueda recorta extremos y compara nombre/categoría en minúsculas con Locale.ROOT. Categoría y proveedor comparan sin distinguir mayúsculas; estado distingue Disponible, Stock bajo y Crítico según stock/mínimo. Stock y costo tienen límites inclusivos y abiertos opcionales. El costo se compara con BigDecimal, admite coma o punto y conserva la máscara de dos decimales. Se conserva la distinción entre proveedor sin registrar y uno cuyo nombre real sea «Sin proveedor».

## Matriz antes/después

| Antes | Problema | Después |
|---|---|---|
| Búsqueda, categoría y avanzados en bloques separados | Panel fragmentado y filtros difíciles de encontrar | Una tarjeta blanca con borde, radio 14 y espaciado uniforme |
| Mostrar/Ocultar filtros avanzados | Estado, proveedor y rangos ocultos al entrar | Todos los filtros visibles desde la apertura |
| A → Z / Z → A | Duplica la ordenación de cabecera y reemplaza criterios secundarios | Cabeceras de TableView conservadas; botón retirado |
| Mínimo/Máximo solo como prompt | Desaparecen al escribir | Etiquetas permanentes y prompts conservados |
| Errores vacíos reservan altura | Espacio sin contenido | Mensajes visible/managed solo cuando tienen texto |
| Anchuras superiores fijas | Vacío excesivo en ventana amplia | Búsqueda flexible; filas que se redistribuyen |

## Diseño definitivo y código

`almacen.fxml` incluye el panel completo y carga `finanzas.css` antes de `almacen.css`. Se reutilizan las clases existentes fin-filter-card, fin-field-label, fin-field, fin-clear-btn y fin-refresh-btn; no se modifica Finanzas ni su controlador. CSS local solo adapta los TextField del panel y conserva intactas las reglas de tabla/selección.

Fila principal: búsqueda de productos, categoría y acciones Limpiar/Refrescar, con etiquetas visibles y controles de 36 px. La búsqueda ocupa el espacio restante en anchos amplios; en estrechos comparte ancho con categoría y las acciones pasan a otra línea. La segunda zona usa FlowPane con grupos de estado, proveedor, stock y costo; distribuye cuatro, dos o una columna y mantiene juntos los pares Mínimo/Máximo. Los controles se alinean por la base de cada fila. No se usan posiciones absolutas.

El panel incluido contiene ahora búsqueda y botones. AlmacenController mantiene su listener de búsqueda y los casos de uso Limpiar/Refrescar; FiltrosAlmacenController expone el campo y registra callbacks de acciones una vez por apertura. No se duplican listeners de filtrado. Los listeners de ancho solo ajustan tamaños de presentación y pertenecen al panel prototype.

Retirado: nodo `avanzados`, expresiones visible/managed dependientes de su selección, campo ToggleButton, listener selectedProperty, resumenAvanzados, cálculo de avanzadosActivos, apertura forzada ante error y actualizarTituloAvanzados. También se retiran btnOrdenar y alternarOrden; no quedan consumidores en producción.

## Decisión sobre A → Z

El botón ordenaba la primera columna de sortOrder o Producto cuando no existía criterio. Elegía ASCENDING/DESCENDING según su propio estado y reemplazaba todo sortOrder por esa columna. No ofrecía ordenación independiente o global adicional. Las cabeceras ya son ordenables en ambas direcciones, admiten criterios múltiples y el comparador está enlazado a toda la SortedList filtrada.

La caracterización nueva carga 80 productos coincidentes y un producto excluido; activa búsqueda, categoría, estado, proveedor, stock y costo simultáneamente. Usa pulsación/liberación sobre el skin real TableColumnHeader, sin asignar el comparador manualmente. Verifica extremos de toda la lista en ambas direcciones, selección por identidad y empates en stock. En empates se conserva el orden relativo de la lista fuente cargada, sin introducir un orden de negocio por ID. Esto no garantiza idéntico orden entre consultas si el servicio entrega una fuente distinta. Los comparadores existentes de cada columna se conservan, incluida la representación textual del costo; esta etapa no cambia ese contrato.

## Contratos preservados

- Selectores y texto aplican automáticamente en memoria; no consultan servicios al escribir u ordenar.
- Limpiar vacía búsqueda, restablece selectores y rangos. Se comprueba una sola publicación agrupada de criterios del panel.
- Refrescar mantiene texto, rangos, categoría/proveedor visibles, selección por ID si sigue cumpliendo y ordenación. Cada refresco hace una llamada a listarProductos, contarMovimientos y consulta de movimientos recientes.
- Se conserva sin cambios la sustitución atómica de opciones y selección explícita corregida en 5D, incluso si la opción desaparece del catálogo.
- Rangos inválidos dejan el resultado vacío y bloquean Refrescar, como antes; los mensajes quedan visibles en el panel.
- seleccionarAviso sigue limpiando filtros si ocultan el producto solicitado y después selecciona y desplaza a su ID. La regresión ahora lo oculta mediante búsqueda, categoría, proveedor y rangos simultáneamente.
- Alta, edición, movimientos, historial, AlertManager, servicios, autorizaciones, entidades, repositorios, sesiones y SQL conservan su implementación.

## Validación

Caracterización visual y regresión, sin RED funcional artificial: no se detectó un defecto funcional que exigiera RED–GREEN–REFACTOR. Se actualizaron las expectativas obsoletas de mostrar/ocultar y botón de ordenación. Las evidencias históricas de etapas previas se conservan.

JavaFX 21.0.6 real, FXML/CSS reales y AnnotationConfigApplicationContext con fábrica Spring y ProductoService/JdbcTemplate simulados. La prueba visual usa ventanas nativas con reservas de Shell de 220 px lateral y 90 px superior: 960×620, normal 1080×780, maximización y restauraciones repetidas. También redimensiona el módulo a 680, 1100 y 1720 px; comprueba anchuras, alturas, etiquetas, filtros accesibles, acciones sin recorte, tabla de al menos 235 px y aprovechamiento de altura amplia. Las capturas contienen datos sintéticos. No se arranca Spring Boot con datasource.

Comandos (PowerShell):

```powershell
$env:JAVA_HOME = "$env:USERPROFILE/.jdks/temurin-21.0.12.1"
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
$agente = "-DargLine=-javaagent:$env:USERPROFILE/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -v
./mvnw.cmd -o compile test $agente '-Dtest=AlmacenUxFiltrosTest,AlmacenFormValidationTest,TablasSeleccionTest,FinanzasFormRegressionTest,NotificacionesVisibilidadTest,NavegacionPermisosTest,SesionInvalidadaUiTest,ProductoServiceTest,AutorizacionServiciosTest,LecturasVisibilidadTest'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests'
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=AlmacenUxFiltrosTest' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

No se ejecutan contextLoads ni ProductoStockPostgresIT: no hay base de prueba aislada autorizada. No se ejecutan scripts ni migraciones. El intento inicial de mvnw -v sin JAVA_HOME quedó sin salida y se canceló; la configuración explícita de Temurin 21.0.12.1 resolvió el entorno (Maven Wrapper 3.9.16). El alias python.exe de Windows no estaba disponible; se usó Node para las ediciones, sin añadir dependencias.

## Riesgos y revisión manual

Pendiente la revisión del usuario en su arranque habitual y otros escalados de Windows. Las ventanas de prueba usan servicios simulados y reservas de Shell, no una sesión productiva con PostgreSQL. En el mínimo de ventana se utiliza el scroll vertical existente para llegar al resto del módulo; no se comprime la tabla por debajo de su mínimo. Los campos anchos distribuyen el espacio en cuatro grupos al maximizar. La carga/refresco síncronos y los pendientes conocidos de AGENTS.md quedan fuera del alcance.

Archivos modificados: AlmacenController.java, FiltrosAlmacenController.java, almacen.fxml, filtros-almacen.fxml, almacen.css y AlmacenUxFiltrosTest.java. Evidencia nueva exclusivamente en esta carpeta; sin cambios en dependencias ni en otros módulos.

## Resultados reales

| Verificación | Resultado | Evidencia |
|---|---|---|
| JDK/Maven efectivos | Temurin 21.0.12.1 / Wrapper 3.9.16 | Comando -v ejecutado |
| Compilación y focalizadas iniciales | 130 casos, 129 aprobados, 1 omitido, 0 fallos/errores | [resumen histórico: focalizadas.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| Compilación y regresión sobre producción definitiva | 482 casos, 481 aprobados, 1 omitido, 0 fallos/errores | [resumen histórico: regresion.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| Empaquetado sin repetir pruebas | BUILD SUCCESS | [resumen histórico: package.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| Almacén con arnés definitivo y carga desde JAR habilitada | 15/15 aprobados, sin omisiones | [resumen histórico: jar-final.log](../cierre-academico-7f3/archivos-retirados.tsv) |
| Ventana mínima, normal, maximizada y restauraciones | Capturas revisadas; controles sin recortes y alineados | Enlaces inferiores |
| diff --check y estado Git | Sin incidencias; misma rama/HEAD, índice vacío | [resumen histórico: verificacion-final.log](../cierre-academico-7f3/archivos-retirados.tsv) |

La omisión de la regresión corresponde únicamente a fxmlIncluidoYCssCarganDesdeJarConFabricaSpring, cuya condición gatrix.resourceJar se habilitó después: pasó en la ejecución final de 15 casos. La regresión general usa el código de producción definitivo; después se reforzó únicamente el arnés de Almacén con eventos del skin real de cabecera, alineación explícita y navegación con múltiples filtros, y se ejecutaron sus 15 casos completos sobre ese arnés.

Los logs publicados son extractos depurados; originales en target/almacen-5g3-*.log. Se preservaron cuatro imágenes históricas regeneradas por CierreVentanasTest mediante las copias previas a la regresión, sin tocar el índice Git; las nuevas versiones de esas imágenes quedan en target/almacen-5g3-historicos-regenerados. La evidencia nueva de esta etapa está en esta carpeta.

Capturas: *(capturas retiradas en 7F.3)*. En el mínimo de 960×620 se conserva legibilidad y se necesita desplazamiento vertical para llegar a la tabla.

Estado final comprobado para revisión: seis archivos existentes modificados y esta carpeta nueva, sin cambios en el índice, sin commit ni push, rama style/almacen-filtros-5g3 y HEAD 1d65ed5a65621bbc22feaffcfaa49dabedb44ccd conservados.
