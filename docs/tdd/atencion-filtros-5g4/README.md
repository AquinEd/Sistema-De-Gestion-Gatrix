# Atención — pulido de filtros 5G.4

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## Alcance e inspección

Fecha local: 14/11/2026. Directorio `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`, rama obligatoria `style/atencion-filtros-5g4`, HEAD inicial `a67162db43a7e4a28a97bec122b23066b9390e47`. Árbol inicial limpio. No se crea rama ni se hace commit/push.

Se leyeron AGENTS.md, la documentación MVC, AtencionController, AtencionPresentacion, FXML/CSS de los cuatro módulos, StyleManager, Navigator, Shell y NotificacionesController. Se inspeccionaron las pruebas reales de 5A (TablasSeleccionTest), 5C (AtencionVistaTest, AtencionPresentacionTest y AtencionRepositorioTest), navegación 5F y las evidencias de 5G.1–5G.3. El pendiente de rango personalizado descrito en AGENTS.md es histórico: la implementación actual ya lo soporta y se conserva.

Los filtros reales son texto, período, estado **y servicio**. Se conserva Servicio porque ya tiene contrato de filtrado, catálogo activo/histórico y restauración de selección por ID; quitarlo reduciría funcionalidad. La búsqueda mantiene cliente, documento, placa y teléfono, debounce de 350 ms y ejecución asíncrona. No se añaden filtros de otros módulos ni Mes anterior.

## Matriz antes/después

| Elemento actual | Inconsistencia | Cambio aplicado | Riesgo y cobertura |
|---|---|---|---|
| Búsqueda fija, sin etiqueta ni icono | Menor claridad y espacio desaprovechado | Buscar órdenes, lupa compartida y ancho restante flexible | Bajo; debounce y llamadas caracterizadas |
| Período, Estado y Servicio sin labels | Información dependiente de la opción elegida | Etiquetas encima, asociaciones labelFor y controles de 36 px | Bajo; FXML real y asociación a cada control |
| FlowPane mezcla controles y rango | El rango depende de un binding de ancho al panel | VBox exterior, fila adaptable y sección de rango independiente | Medio; Shell mínima, normal, maximizada y restaurada |
| Fechas y Aplicar rango centrados | Bases desalineadas con etiquetas | Alineación inferior, labels comunes e icono de filtro | Bajo; geometría y mensajes aplicado/editado/inválido |
| Refrescar solo como icono | Acción menos explícita que en los otros módulos | Texto Refrescar y estilo secundario compartido | Bajo; una consulta y recarga de catálogo conservando filtros |
| Sin Limpiar | Reinicio manual de varios filtros | Limpiar agrupado, vuelve a Hoy y primera página; conserva cabeceras | Medio; cancela debounce y consulta una sola vez |
| Botón independiente por ingreso | Duplicación y borrado de otros criterios de orden | Retirados nodo, handler, icono y CSS exclusivo | Medio; cabecera real, conjunto completo, páginas y selección |

## Distribución y estilos

Se carga `finanzas.css` antes de `atencion.css`, mediante recursos relativos de classpath. Atención usa directamente las clases existentes `fin-filter-card`, `fin-field-label`, `fin-search`, `fin-field`, `fin-filter-btn`, `fin-clear-btn`, `fin-refresh-btn` y `fin-filter-help`. No se modifica CSS compartido ni ningún otro módulo.

La fila principal usa FlowPane con alineación inferior. En anchos amplios caben búsqueda, período, estado, servicio y acciones; la búsqueda consume el espacio restante. En anchos menores comparte la primera fila con Período, y los otros grupos fluyen debajo. Un listener de ancho modifica solamente el ancho preferido de la búsqueda. No consulta servicios ni añade listeners de filtrado. Los botones Limpiar/Refrescar permanecen agrupados. Sin coordenadas absolutas, regiones vacías de separación ni ampliación del mínimo de Shell.

El rango personalizado ocupa una sección propia, visible/managed solo en ese modo. Fecha inicial y Fecha final mantienen ancho y base comunes con Aplicar rango. El mensaje conserva la reserva vertical de 32 px debajo de los controles. Se conserva el mnemonic de Aplicar rango. Los labels usan expresiones FXML para resolver también los controles declarados después de la etiqueta.

Shell conserva mínimo 960×620 (limitado por el área visual disponible), barra lateral de 220 px y cabecera reservada de 90 px en el arnés. En ese mínimo el módulo requiere el scroll vertical existente para llegar a tabla/detalle, especialmente con el rango abierto y las tarjetas en dos filas. La tabla conserva su mínimo de 352 px; no se promete que esté entera simultáneamente en pantalla a 620 px de alto.

## Decisión sobre ordenación

El botón retirado alternaba el booleano de orden por ingreso y vaciaba `sortOrder`. No ejecutaba una acción de negocio distinta. La columna Ingreso ya admite ambas direcciones; también Cliente, Vehículo y Estado. Servicios y Entrega siguen sin permitir ordenación, conforme al contrato anterior.

`filtroActual()` conserva los criterios múltiples de cabecera. La política de TableView consulta el servicio con esos criterios; el repositorio genera el orden antes del offset/límite, con ID como desempate estable en la dirección del primer criterio. No se ordenan únicamente las cinco filas visibles. El orden inicial sin cabecera sigue siendo ingreso descendente. La API del servicio conserva su booleano de orden predeterminado, ahora constante en esta UI. No se cambia SQL, repositorio ni algoritmo de presentación.

Las regresiones existentes verifican los cinco períodos con búsqueda/estado, las cuatro cabeceras, extremos globales y segunda página. Tres pruebas que invocaban el botón antiguo se adaptan para pulsar/liberar la cabecera real del skin. La prueba específica de icono/rotación se sustituye por ingreso ascendente/descendente, página siguiente y conservación de selección/orden tras Refrescar. AtencionRepositorioTest caracteriza el orden y desempate sin conectarse a PostgreSQL; no equivale a una integración contra una base real.

## Contratos preservados

- Hoy, Semana, Mes, Todas y Rango personalizado; filtros combinables y búsqueda con debounce sin listeners duplicados.
- Las fechas editadas no consultan. Aplicar confirma ambas fechas, con extremos inclusivos. Una entrada incompleta, inválida o invertida conserva resultados válidos. Salir de personalizado usa el período elegido sin restricción personalizada efectiva.
- Refrescar conserva búsqueda, período aplicado, rango confirmado, estado, servicio por ID, cabeceras y selección si sigue visible; recarga órdenes y opciones de servicios con las llamadas originales.
- Limpiar es una acción nueva autorizada: cancela búsqueda pendiente, borra texto, fechas e ID contextual, vuelve a Hoy y Todos los estados/servicios y consulta la primera página una vez. No recarga catálogo ni borra sortOrder.
- Indicadores, paginación, detalle, registro, edición, finalización y entrega conservan sus implementaciones. No se modifican handlers de teclado Enter/Escape, permisos ni tratamiento de sesiones.
- Notificaciones sigue revalidando y pasando el ID mediante Navigator/Shell. Atención puede salir de los filtros iniciales, consultar por ID y seleccionar la orden concreta, incluso fuera de la página/período inicial. El texto contextual sigue siendo Orden #ID.
- Las capturas usan datos sintéticos y servicios simulados con fábrica Spring. No se inicia Spring Boot con datasource.

## Comparación final de los cuatro módulos

| Aspecto | Resultado |
|---|---|
| Tarjeta, borde, radio y padding interno | Mismas clases fin-filter-card; radio 14 y padding 9/11/10/11 |
| Labels y campos | Clases comunes: labels de 11 px, campos/acciones de 36 px, separación label-campo de 4 px |
| Búsqueda | Atención, Finanzas y Empleados comparten lupa y fin-search. Almacén conserva TextField sin lupa; pendiente menor, sin modificación en esta etapa |
| Acciones | Limpiar y Refrescar comparten estilo/nomenclatura. Almacén conserva botones sin iconos; diferencia menor documentada |
| Hover/foco | Se reutilizan reglas existentes; se comprueba cambio de fondo al hover y borde azul al foco de Refrescar |
| Períodos/rangos | Atención filtra ingreso y oculta fechas fuera del modo personalizado. Finanzas filtra pagos y conserva fechas deshabilitadas; diferencias funcionales justificadas |
| Responsividad | FlowPane en Atención, Finanzas y Almacén; Empleados conserva HBox con búsqueda flexible y menos controles |
| Margen exterior | Atención conserva 20 px; Finanzas 19/20/22 y Empleados 18/19/25. Variaciones menores previas fuera del alcance |
| Posición en la página | Atención y Finanzas muestran filtros antes de indicadores; Empleados después. No se rediseña el módulo |

No se aplica una refactorización global de CSS para eliminar el prefijo fin de las clases compartidas. La sesión productiva, diferentes fuentes de Windows y otros escalados deben revisarse manualmente en el equipo habitual del usuario.

## Ejecución y evidencias

JDK efectivo Temurin 21.0.12.1, Maven Wrapper 3.9.16, JavaFX 21.0.6 y POM Spring Boot 4.1.1. Los comandos usan caché local con `-o` y agente Mockito explícito:

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:MAVEN_USER_HOME='C:/Users/Eduardo/.m2'
$agente='-DargLine=-javaagent:C:/Users/Eduardo/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar'
./mvnw.cmd -v
./mvnw.cmd -o compile test $agente '-Dtest=AtencionVistaTest,AtencionPresentacionTest,TablasSeleccionTest,NotificacionesVisibilidadTest,NavegacionPermisosTest,SesionInvalidadaUiTest'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests'
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=AtencionVistaTest' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
# Ejecución focalizada final real, incluyendo la comprobación de recursos del JAR:
./mvnw.cmd -o test $agente '-Dtest=AtencionVistaTest,AtencionPresentacionTest,AtencionRepositorioTest,AtencionConsultaTest,TablasSeleccionTest,NotificacionesVisibilidadTest,NavegacionPermisosTest,SesionInvalidadaUiTest' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

El primer `mvnw -v` sin entorno explícito quedó sin salida y fue cancelado. El primer intento de caracterización sin javaagent se bloqueó en el autoattach de Mockito (pipe denegado) y fue cancelado: no constituye un RED funcional. Con javaagent se ejecutaron las pruebas. La primera pasada del cambio detectó tres referencias del arnés al botón eliminado y asociaciones de etiqueta adelantadas aún sin resolver; se corrigieron arnés y expresiones FXML. Después pasaron los 41 casos de Atención. No se detectó un defecto funcional previo que requiriera ciclo RED–GREEN–REFACTOR; se usa caracterización y regresión visual.

Los PNG que antes generaba AtencionVistaTest dentro de la evidencia histórica 5C se escriben ahora en `target/atencion-filtros-5g4`. Se preservan las evidencias históricas de otras pruebas mediante copia previa; los resultados nuevos seleccionados y logs depurados se publican aquí. Originales de ejecución en `target/atencion-5g4-*.log`.

No se ejecutan `SistemaGatrixApplicationTests.contextLoads()` ni `ProductoStockPostgresIT`: no existe autorización para una base de pruebas aislada en esta sesión. No se ejecutan scripts ni migraciones. Las IT de JAR requieren ejecución explícita y no forman parte de la suite predeterminada.

Archivos de implementación: AtencionController.java, views/modulos/atencion.fxml y css/atencion.css. Pruebas: AtencionVistaTest.java. Evidencia: esta carpeta. Sin cambios en entidades, servicios, repositorios, permisos, configuración local ni dependencias.

## Resultados finales

| Comprobación | Resultado real |
|---|---|
| Compilación con Java 21 | OK: 98 fuentes de producción, compilación de pruebas y release 21 |
| Regresión general disponible | 484 casos, 0 fallos, 0 errores, 1 omitido; BUILD SUCCESS |
| Motivo del omitido | Prueba opcional de recursos JAR de Almacén, activada solo con su propiedad específica |
| Focalizadas finales | 139 casos, 0 fallos/errores/omitidos; BUILD SUCCESS |
| Atención dentro de las focalizadas | 42 casos, incluidos FXML/CSS/imágenes desde JAR y fábrica Spring |
| Empaquetado | BUILD SUCCESS, JAR ejecutable generado sin ejecutar pruebas de persistencia |
| Geometría nativa y escala | Mínimo 960×620, anchos 1080/1280, maximización y restauración; escala de salida observada 1.0×1.0 (100 %) |
| Hover y foco | Fondo cambia con hover; Refrescar obtiene foco y borde azul compartido |
| Redimensionado | Ninguna llamada adicional a AtencionService/ServicioService |
| Git | Rama/HEAD iniciales conservados, índice vacío, sin commit/push; diff --check correcto |

La regresión general utilizó el código de producción definitivo. Después solo se amplió el arnés con carga opcional del JAR, registro de escala y comprobaciones explícitas de hover/foco/restauración; todo se volvió a ejecutar en las 139 focalizadas finales. Los errores técnicos simulados de los tests de autorización/navegación aparecen en los logs originales como parte de casos que pasan; los extractos publicados conservan conteos/resultados y omiten esos stacktraces previstos. No hubo errores CSS en la ejecución final.

Logs depurados: [resumen histórico: focalizadas](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: regresión](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: package](../cierre-academico-7f3/archivos-retirados.tsv) y [resumen histórico: Git final](../cierre-academico-7f3/archivos-retirados.tsv).

Capturas revisadas: *(capturas retiradas en 7F.3)*. La captura mínima corresponde al viewport del módulo después de reservar barra lateral y cabecera, no a una imagen completa de Shell.

Limitaciones para revisión manual: no se ha iniciado la sesión productiva ni usado PostgreSQL; no se cambia el escalado global de Windows y quedan pendientes 125/150 % u otras pantallas. Verificar en el arranque habitual el panel, el calendario desplegado y los atajos de teclado. La navegación contextual, autorización y acciones se verifican mediante las regresiones con servicios simulados. Las deudas funcionales previas de AGENTS.md permanecen fuera del alcance.
