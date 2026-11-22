# Empleados — filtros 5G.2

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## Alcance e inspección

Trabajo sobre `style/empleados-filtros-5g2`, HEAD inicial `104464eaf3d7da654e17fe13398398ee908e05b9`, worktree principal `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`. Estado inicial limpio. Se leyeron AGENTS.md y `docs/arquitectura/mvc/README.md` y se contrastaron FXML, CSS, controladores, StyleManager, servicios y pruebas con Finanzas 5G.1. Sin commit ni push.

`EmpleadoGestionService.listarEmpleados()` verifica administrador y obtiene empleados y usuarios mediante los repositorios existentes. El controlador conserva esa lista, filtra por stream en memoria y pagina de ocho en ocho. La búsqueda concatena nombre completo, DNI, código EMP y usuario; mantiene trim del texto y minúsculas con Locale.ROOT, sin normalizar acentos. El estado combina Todos, Activos, Inactivos, Con usuario y Sin usuario. Los dos últimos son opciones reales del contrato existente.

`actualizar()` ya servía para abrir la vista y para los callbacks de guardar/cambiar estado. No había otra acción visible de refresco. Los cuatro indicadores superiores cuentan todos los empleados cargados; el contador del listado y su rango cuentan los filtrados. Se mantiene esta distinción.

Se conservan Exportar, Registrar empleado, edición, Ver detalles, menú activar/desactivar, paginación y el panel del seleccionado: todas tienen función real. No se añaden controles de fechas ni de otros dominios.

## Matriz antes/después

| Antes | Después |
|---|---|
| Tarjeta blanca con radio 10 y estilos propios de campos | Tarjeta del patrón 5G.1, borde suave, radio 14, espaciado uniforme |
| Limpiar centrado respecto al grupo con etiqueta | Acciones alineadas a la base de los controles |
| Búsqueda sin icono | Icono search-gray existente y campo flexible con etiqueta visible |
| Alturas sin contrato uniforme | Búsqueda compuesta, ComboBox y botones de 36 px |
| CSS local distinto al filtro de Finanzas | Reutilización directa de sus selectores específicos mediante finanzas.css, sin modificar ese módulo |
| Recarga solo al abrir/guardar/cambiar estado | Un botón Refrescar utiliza el servicio existente |
| Limpiar encadena notificaciones y reconstrucciones | Restablecimiento agrupado y una sola reconstrucción |
| Al desaparecer la selección, el refresco elegía otro empleado | Limpieza de selección, ficha y acción de editar |
| setItems borra el criterio de cabecera | Restauración del criterio al reconstruir la página |
| Tabla y ficha siempre comparten dos columnas, incluso sin ancho para la tabla | Ficha debajo cuando el contenedor tiene menos de 900 px; a la derecha en vistas amplias |

Se usa HBox con BOTTOM_LEFT y crecimiento para la búsqueda; estado y acciones conservan anchuras legibles. GridPane redistribuye tabla y ficha mediante sus filas y columnas, sin coordenadas absolutas. El listener de ancho se instala una sola vez sobre la propia vista prototype; no consulta servicios ni altera filtros o selección. La tarjeta reutiliza la hoja existente sin acoplar controladores ni copiar el FXML de Finanzas. Se eliminan tres reglas CSS locales que dejan de utilizarse. No se modifican estilos globales, iconos de ventana ni recursos gráficos.

## Comportamiento y límites

- Búsqueda y estado siguen siendo dinámicos y combinados, sin consultas por carácter o cambio de estado del filtro.
- Limpiar vuelve a búsqueda vacía y Todos, conserva la lista original y actualiza listado, rango y contador una vez.
- Refrescar llama una vez a listarEmpleados, conserva los valores efectivos y no reconstruye los elementos del ComboBox. Invalida únicamente la caché de atenciones que ya existía.
- La selección se recupera por ID usando los datos nuevos, incluida su página. Solo la ficha activa consulta atenciones una vez por refresco. Si el ID desaparece o deja de cumplir el filtro, la ficha se limpia. La selección inicial del primer empleado se mantiene cuando no había selección previa.
- El nuevo botón delega autorización primero a Navigator.tratarAutorizacion; si se deniega, limpia datos visibles y no emite un segundo aviso. Un fallo técnico muestra un error diferenciado.
- La ordenación continúa siendo la de TableView sobre la página visible; no se introduce ordenación global entre páginas ni consultas nuevas.
- Servicios, repositorios, entidades, formularios, CSV, validaciones, contraseñas, permisos y SQL permanecen sin cambios. La deuda de fórmulas CSV queda fuera del alcance.

## Evidencia RED–GREEN y caracterización

Las pruebas usan JavaFX real, FXML/CSS reales, FXMLLoader con fábrica de un GenericApplicationContext Spring y servicios simulados. No arrancan la aplicación ni la autoconfiguración de datasource.

RED sobre producción original: dos casos fallaron por reconstrucciones repetidas de Limpiar y por selección sustituta tras eliminar el empleado (`red.log`). GREEN inicial: ambos aprobados (`green.log`). Se reprodujo aparte la pérdida de ordenación sobre controlador y FXML de HEAD, restaurando después los archivos de trabajo: un caso falló porque el sortOrder quedó vacío (`red-ordenacion.log`).

La ampliación de pruebas corrigió dos supuestos del arnés: ChangeListener no contabiliza reemplazos de listas iguales y el borde de la búsqueda pertenece al HBox compuesto. Esos ajustes no se presentan como defectos del producto. También se corrigió la expectativa inicial del orden lexicográfico de «Sin usuario».

La prueba visual reserva los 220 px de la barra lateral de Shell y 90 px de cabecera, con Stage sin decoraciones. Recorre 960×620 (mínimo de Navigator), 1080×900, 1280×900, maximización nativa y restauraciones repetidas. Verifica alturas, alineación, ausencia de superposición, ancho de las columnas completas de la tabla, posición de tabla y ficha, colores e imágenes. La primera inspección de capturas detectó columnas ocultas en el reparto original al mínimo y motivó el apilado responsivo. Las capturas contienen datos sintéticos; revisar manualmente escalado y tipografías de otros equipos. Los textos secundarios de las tarjetas de indicadores conservan la elipsis original cuando falta ancho; no se cambian sus datos ni la tipografía.

## Reproducción

| Contrato verificado | Cobertura |
|---|---|
| Nombre, DNI, código y usuario; trim y minúsculas; sin llamadas de servicio al escribir | EmpleadosFiltrosTest.caracterizacionBusquedaPorNombreDniCodigoYUsuarioEnMemoria |
| Cinco estados, aplicación automática, combinación y contador | caracterizacionEstadosRealesYBusquedaCombinadaAutomatica |
| Limpiar ambos controles y reconstruir una sola vez | limpiarReconstruyeUnaSolaVezSinConsultar |
| Refrescos repetidos conservan búsqueda, estado visible y selección con datos nuevos | refrescarConservaFiltrosSeleccionPorIdYUnaReconstruccion |
| Selección por ID en segunda página, filtro que la excluye y ficha vacía | refrescoMantieneSeleccionEnOtraPaginaYLaLimpiaSiDejaDeCumplirFiltro |
| Eliminación del empleado seleccionado | refrescoDeEmpleadoEliminadoLimpiaSeleccionYDetalle |
| Criterio de cabecera después de actualizar | ordenacionPorCabeceraSeConservaTrasRefresco |
| Denegación sin aviso duplicado ni datos anteriores visibles | refrescoDenegadoLimpiaDatosYDelegaAutorizacionSinAvisoDuplicado |
| Hover, foco, teclado, selección y acción única de los botones | TablasSeleccionTest existente |
| Mínimo, normal, maximizado y restauración; etiquetas, altura, iconos y columnas | EmpleadosFiltrosVisualTest |
| Recursos empaquetados y fábrica Spring | EmpleadosFiltrosJarIT |
| Permisos y claves de empleados | AutorizacionServiciosTest, LecturasVisibilidadTest y EmpleadoClaveTest existentes |

Windows, Maven Wrapper 3.9.16 y Temurin 21.0.12.1. El intento inicial sin JAVA_HOME no produjo salida y se canceló; no es RED del producto. No se descargaron dependencias.

```powershell
$env:JAVA_HOME = "$env:USERPROFILE/.jdks/temurin-21.0.12.1"
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
$agente = "-DargLine=-javaagent:$env:USERPROFILE/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -v
./mvnw.cmd -o test $agente '-Dtest=EmpleadosFiltrosTest'
./mvnw.cmd -o compile test $agente '-Dtest=EmpleadosFiltrosTest,EmpleadosFiltrosVisualTest,TablasSeleccionTest,EmpleadoClaveTest,LecturasVisibilidadTest,AutorizacionServiciosTest'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests'
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=EmpleadosFiltrosJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

La regresión excluye SistemaGatrixApplicationTests y no selecciona ProductoStockPostgresIT. No se dispone de una base PostgreSQL de pruebas aislada autorizada; no se ejecutan persistencia real, scripts ni migraciones. Los logs versionados son extractos depurados, sin credenciales ni datos reales. Las capturas históricas que otras pruebas regeneren se preservan con su contenido original.

## Archivos preparados para revisión

Producción: `controller/modulos/EmpleadosController.java`, `views/modulos/empleados.fxml` y `css/empleados.css`. Pruebas nuevas: EmpleadosFiltrosTest, EmpleadosFiltrosVisualTest y EmpleadosFiltrosJarIT. Evidencias nuevas solo en esta carpeta. No hay nuevas dependencias.

| Verificación real | Resultado | Evidencia |
|---|---|---|
| RED inicial sobre producción original | 2 casos, 2 fallos funcionales, 0 errores | red.log |
| GREEN inicial | 2/2 aprobados | green.log |
| RED ordenación sobre controlador y FXML de HEAD | 1 caso, 1 fallo, 0 errores | red-ordenacion.log |
| Compilación Java 21 y focalizadas | 45/45 aprobados | focalizadas.log |
| Compilación y regresión tras ajustar la distribución mínima | 16/16 aprobados | responsivo.log |
| Regresión final sobre todos los cambios | 480 casos: 479 aprobados, 1 omitido, 0 fallos y 0 errores | regresion.log |
| Package sin repetir pruebas | BUILD SUCCESS | package.log |
| Recursos reales desde el JAR con fábrica Spring | 1/1 aprobado | jar.log |
| Estado final y diff | Rama y HEAD conservados; git diff --check sin incidencias | verificacion-final.log |

La única omisión de la regresión es `AlmacenUxFiltrosTest.fxmlIncluidoYCssCarganDesdeJarConFabricaSpring`, que requiere `gatrix.resourceJar`. La prueba específica de Empleados desde el JAR se ejecutó explícitamente y pasó. PostgreSQL y contextLoads se excluyeron por los límites indicados arriba, no por fallos del producto.

Capturas revisadas: *(capturas retiradas en 7F.3)*. En vistas estrechas se usa el desplazamiento vertical existente para llegar a la ficha situada debajo de la tabla. Pendiente únicamente revisión manual en el arranque habitual y con otros escalados de pantalla; las pruebas visuales usan un marco con las reservas de espacio de Shell y servicios simulados.

Estado Git final: tres archivos de producción modificados, tres pruebas nuevas y esta carpeta de evidencia sin añadir al índice. HEAD sigue en `104464eaf3d7da654e17fe13398398ee908e05b9`; sin commit ni push. Para preservar las cuatro capturas históricas regeneradas por CierreVentanasTest se recuperaron sus bytes de HEAD sin modificar el índice Git, que es de solo lectura en este entorno.
