# Ajustes posteriores a revisión manual de 5C

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Continuación del 12/11/2026 en `feature/atencion-filtros-periodo`, HEAD `b7696ae9e0dd52b40e595e75b2d0f76205e27491`. Los cambios iniciales de 5C estaban sin confirmar y fueron autorizados para continuar. Se conservaron las funcionalidades aceptadas manualmente, la rama y las evidencias anteriores. Sin commit, push, datasource ni migraciones.

## Diagnóstico y correcciones

| Observación | Causa comprobada | Corrección |
|---|---|---|
| Cabeceras sin efecto | `AtencionController.initialize()` deshabilitaba todas con `setSortable(false)`; la consulta solo ordenaba por ingreso/ID | Habilitar Cliente, Vehículo, Ingreso y Estado. `sortPolicy` traduce cabeceras a una lista inmutable de criterios permitidos y consulta el conjunto antes de paginar |
| Consulta por carácter | Listener de texto llamaba directamente a `aplicarFiltros(true)` | `PauseTransition` de 350 ms; la búsqueda dinámica usa `Service<Vista>` / `Task` JavaFX con instantánea del filtro y control de versión |
| Mensaje que cambia de posición | Label, fechas y botón compartían un FlowPane que redistribuía según el ancho del texto | VBox con una fila de controles y el mensaje en su propia fila inferior; altura de mensaje constante para aplicado, editado e inválido |

La ordenación se permite mediante `CampoOrden`, nunca mediante nombres de propiedades enviados libremente desde la interfaz. Cliente usa nombre sin distinguir mayúsculas; Vehículo, marca y luego placa; Ingreso usa el timestamp completo; Estado sigue REGISTRADA → EN_PROCESO → FINALIZADA → PAGADA → ENTREGADA. Cada criterio admite ambas direcciones. La lista permite ordenar por varias cabeceras; termina siempre en `idOrden`, con la dirección del primer criterio, para desempatar de forma única.

Servicios permanece sin ordenar porque muestra una colección de servicios por orden. Entrega permanece sin ordenar porque muestra una urgencia calculada con estado/reloj, no una fecha directamente comparable. No se sustituye su significado por una propiedad distinta. El botón de orden existente se conserva: restablece orden por ingreso y retira los criterios de cabeceras. No se añade otro botón.

Cambiar el orden reinicia la página y conserva período aplicado, búsqueda, estado y servicio. Refrescar mantiene las cabeceras. Los indicadores no dependen del orden ni de la página. La selección se restaura por ID solo si continúa en la página visible. El `sortPolicy` no llama al ordenamiento local predeterminado de TableView; un guard evita reconsultar mientras se reemplazan filas, incluso al retirar datos por una denegación.

## Debounce, respuestas y ciclo de vida

- Una ráfaga de texto no vacío ejecuta **una llamada lógica** a `AtencionService.consultar` después de 350 ms sin cambios. No se introduce una espera bloqueante. Se reutiliza el mecanismo JavaFX PauseTransition que ya emplea la validación, sin acoplar la búsqueda a una sesión de formulario.
- Vaciar el campo aplica inmediatamente. No existe un botón Limpiar filtros previo ni se añade uno. Refrescar y los cambios explícitos de estado, servicio, período, cabecera o página consumen el texto actual y cancelan el trabajo pendiente, sin una búsqueda retardada adicional.
- La búsqueda dinámica consulta fuera del hilo FX mediante Service, igual que el patrón existente de Login. Captura un Filtro inmutable y la dirección; no lee controles desde el worker. Los resultados y errores se presentan en FX. Se conservan la verificación de permisos del servicio y la delegación de errores de sesión/autorización a Navigator.
- Cada cambio invalida la versión anterior y cancela su Service. Antes de presentar se comprueban identidad del Service, versión, filtro, dirección y estado de la vista. Cancelar no garantiza que JDBC interrumpa una consulta ya enviada: sí impide aplicar su respuesta o error después de quedar obsoleta.
- Desacoplar la escena u ocultar la ventana retira el listener de búsqueda, detiene la pausa y cancela el Service. Volver a mostrar la misma vista registra el listener una sola vez. `cerrar()` es idempotente, libera además callbacks y el reloj existente.

Una llamada lógica no equivale a un único SQL: hay un agregado actual, otro anterior solo en Hoy/Semana/Mes, consulta de IDs y carga de detalles si hay resultados, además de autorización. La búsqueda dinámica no recarga el selector de servicios. Refrescar sí conserva su recarga anterior.

Las consultas explícitas de filtros, páginas y refresco conservan el flujo síncrono anterior; una base lenta todavía puede bloquear esas acciones. El nuevo debounce y su búsqueda dinámica no bloquean FX. Convertir todas las operaciones del módulo en asíncronas exigiría revisar también callbacks de guardado y errores posteriores a finalización/entrega; no se mezcla esa ampliación con estas correcciones.

## Auditoría real de paginación y rendimiento

1. `AtencionService.consultar` valida acceso e intervalo y pide `OrdenAtencionConsultaImpl.contarFiltro` con los mismos predicados usados para los IDs. Búsqueda, estado, servicio y fecha se aplican en JPQL, ejecutado por Hibernate en PostgreSQL; **no se recupera el historial completo para recortarlo en Java**.
2. El total viene de `count(o)`, sin multiplicar filas de detalles gracias a EXISTS. Clientes usa `count(distinct c.idCliente)` y los estados usan sumas condicionales. Páginas = `max(1, ceil(total / tamaño))`; tamaño actual 5. El índice se ajusta al rango existente.
3. `idsPagina` construye ORDER BY con la lista permitida y el ID; luego usa `setFirstResult` y `setMaxResults`. `findPaginaConDetalle` recupera solo esos IDs. Java restaura el orden de esa pequeña lista porque un IN no conserva el orden de entrada. No hay paginación sobre un fetch de colecciones.
4. Agregados, IDs y detalles comparten una transacción de lectura REPEATABLE_READ. No se conserva esa instantánea entre clics: cambios concurrentes pueden desplazar offsets, y por tanto repetir/omitir posiciones entre llamadas. Sin cambios concurrentes, el ID único evita saltos por empates. Si se necesitara recorrido inmutable, habría que diseñar cursor/snapshot y revisar los números de página, fuera de este ajuste.

Se recomienda conservar esta paginación. Debounce reduce peticiones redundantes durante la escritura y paginación limita las entidades/detalles transferidos. Una caché añadiría invalidación por cambios de órdenes, estados, filtros y permisos; no resuelve por sí sola el costo de una búsqueda nueva ni la coherencia del conteo. Antes de considerarla hay que medir frecuencia/repetición de consultas, latencia, volumen, páginas profundas y planes de búsqueda/agregados en una base aislada representativa. No se crean cachés ni índices/migraciones en este trabajo.

## Pruebas y evidencias

Todos los comandos usan el Wrapper 3.9.16 y Temurin JDK 21.0.12.1 (`JAVA_HOME=C:/Users/Eduardo/.jdks/temurin-21.0.12.1`, bin añadido al PATH del proceso). JavaFX/FXML/CSS reales con servicios o repositorios simulados. La validación HQL usa metadatos reales sin conexiones; no equivale a integración PostgreSQL.

| Fase | Log | Resultado |
|---|---|---|
| Caracterización de 5C aprobada | `caracterizacion.log` | 100 pasan antes de cambiar producción |
| RED de los tres defectos | `red.log` | 3 fallos de aserción: cabecera deshabilitada, tres consultas inmediatas y mensaje al lado de las fechas |
| GREEN inicial | `green-inicial.log` | 72 pasan |
| GREEN ampliado | `green-ampliado.log` | 109 pasan |
| REFACTOR | `refactor.log` | 111 pasan tras unificar errores y proteger reemplazo de filas, con denegación bajo cabecera activa y sesión inválida en worker |
| Compilación Java 21 | `compile.log` | BUILD SUCCESS |
| Regresión disponible | `regresion.log` | 413 pasan; 0 fallos, 0 errores, 0 omitidas dentro de la selección |

La selección ampliada es `AtencionVistaTest,AtencionPresentacionTest,AtencionConsultaTest,AtencionRepositorioTest,AutorizacionServiciosTest,LecturasVisibilidadTest,TablasSeleccionTest,ConsultasCompartidasHqlTest`. RED selecciona los tres métodos `cabecerasOrdenanConjuntoCompletoSinPerderFiltros`, `escrituraRapidaConsultaUnaVezAlTerminar` y `mensajeRangoPermaneceDebajoDeFechasAplicadasYEditadas`. Los logs incluyen los comandos exactos.

Cobertura: cuatro cabeceras en ambos sentidos y los cinco períodos; búsqueda/estado, refresco, indicadores y selección; orden global antes de página y desempates; variantes HQL de todos los campos/direcciones; una sola búsqueda por ráfaga; vaciar/refrescar/filtros sin búsqueda adicional; respuesta retenida que ignora interrupción descartada; FX disponible mientras corre el worker; salida/reapertura sin consultas tardías; mensaje debajo de ambas fechas con Y estable al aplicar, editar y validar, normal y maximizada.

Se revisaron históricamente las variantes aplicado, editado e inválido en ambos tamaños; sus capturas se retiraron en 7F.3. Los logs preservan resultados reales y se depuran de trazas repetitivas. Las evidencias iniciales de 5C y las históricas de 5A/5B se conservan.

Se excluyen `SistemaGatrixApplicationTests` y `ProductoStockPostgresIT`: no hay base PostgreSQL aislada autorizada. No se verifican SQL ejecutado, collation real, planes, tiempos ni aislamiento concurrente contra una base instalada. Revisión manual pendiente: pulsar las cabeceras reales (incluido multicolumna), escribir/limpiar/refrescar, abandonar la vista durante una búsqueda y comprobar teclado/layout con la escala de pantalla del usuario.

## Archivos de esta revisión

Producción: `AtencionPresentacion.java` (criterios permitidos e inmutables), `AtencionController.java` (sortPolicy, debounce, Service y descarte), `OrdenAtencionConsultaImpl.java` (ORDER BY global), `views/modulos/atencion.fxml` (mensaje inferior estable). Sin cambios nuevos en servicios de negocio, entidades, SQL, permisos, dependencias o CSS.

Pruebas: `AtencionVistaTest.java`, `AtencionPresentacionTest.java`, `AtencionRepositorioTest.java`, `ConsultasCompartidasHqlTest.java`. Se actualizan esta evidencia y el enlace del README principal de 5C. Los demás cambios sin confirmar ya pertenecían a la entrega inicial de 5C y se conservan.

Estado final: misma rama y HEAD; cambios de 5C sin confirmar. `git diff --check` correcto. Se restauraron exactamente las cuatro capturas históricas de 5B que sus pruebas regeneran. No hubo commit ni push. El último cambio posterior a las pruebas solo depura logs y normaliza finales de línea, sin cambios funcionales.
