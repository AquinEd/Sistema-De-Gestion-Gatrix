# Dashboard — Actividad reciente, etapa 5E

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

**Ajuste visual final:** la presentación vigente usa tarjetas compactas en una, dos o tres columnas. Consulta [diseño, caracterización, regresión y capturas](ajuste-visual/README.md). El contenido siguiente conserva la evidencia de la entrega funcional inicial.

13/11/2026, America/Lima. Rama `feature/dashboard-actividad-reciente`, HEAD inicial `33d05e423ae74da1ca990632c910ddbae5f748b4`. Directorio y worktree verificados; árbol inicialmente limpio. Se leyeron AGENTS.md y documentación MVC, controlador/FXML/CSS, Shell/Navigator, autorización/sesión, servicios, entidades, repositorios y pruebas de visibilidad/navegación/sesión.

## Matriz de fuentes

Esta matriz se presentó antes de implementar.

| Evento | Evidencia temporal persistida | Significado verificable | Cargo | Datos visibles | Acción |
|---|---|---|---|---|---|
| ENTRADA / SALIDA / AJUSTE | `movimiento_inventario.fecha_hora`, `tipo` | Movimiento registrado; incluye entrada de apertura si existe | Administrador, operario | Tipo, ID movimiento, ID y nombre actual del producto, fecha | Abrir Almacén |
| Pago confirmado | `pago.fecha_hora`, `estado_pago=CONFIRMADO` | Pago registrado y actualmente confirmado | Administrador, recepcionista | ID pago, ID orden, fecha | Abrir Finanzas |
| Servicio finalizado | `orden_atencion.fecha_hora_finalizacion` no nula | Finalización real persistida, aunque la orden ya esté pagada o entregada | Administrador, recepcionista | ID orden, fecha | Abrir Atención |
| Orden entregada | `orden_atencion.fecha_hora_entrega_real` no nula | Entrega real persistida | Administrador, recepcionista | ID orden, fecha | Abrir Atención |
| Orden creada/registrada | Descartada: `fecha_hora_ingreso` puede programarse | No acredita fecha de creación ni instante del registro | Ninguno | — | — |
| Producto creado | Descartado: Producto carece de fecha propia | El estado actual no acredita un alta histórica | Ninguno | — | — |
| Entrega estimada, ingreso futuro | Descartados: fechas de planificación | No son acciones realizadas | Ninguno | — | — |
| Pago pendiente/anulado | Descartados por estado | No acreditan ingreso confirmado | Ninguno | — | — |

No se proyectan clientes, empleados, matrículas, importes, motivos ni números de operación. El nombre del producto es su referencia **actual**, no una reconstrucción histórica. La fecha del pago no se presenta como una fecha independiente de cambio de estado: el modelo no tiene tal campo. No es un sistema de auditoría.

## Consulta, seguridad y modelo

`ActividadDato` es una proyección escalar compartida de repositorio: ID, fecha y, según fuente, referencia/producto/tipo. Las órdenes solo proyectan ID y fecha; los pagos ID, fecha e ID de orden. `ActividadRecienteService.Actividad` es un record inmutable con tipo, ID, fecha y referencia de presentación. No se exponen entidades JPA a las tarjetas.

Las cuatro consultas nuevas llevan transacciones read-only en repositorio. El coordinador `consultar()` no engloba las dos validaciones de permisos en un mismo contexto JPA: así la revalidación final, al invocarse desde el controlador, no reutiliza las entidades de autorización del primer contexto. `AccesoService.modulosPermitidos()` recarga el cargo vigente a través de `cargoVigente()`. Se consulta exclusivamente cada fuente permitida; DASHBOARD no autoriza los detalles. Cada SELECT utiliza `PageRequest.of(0,8)`, devuelve List sin consulta de count y ordena en repositorio. Son como máximo cuatro consultas de actividad (32 candidatos); operario una (8), recepcionista tres (24). No hay `findAll`, detalle completo, N+1, caché, dependencias nuevas ni tablas nuevas.

Se excluyen fechas futuras en repositorio mediante `fecha <= ahora`, con Clock inyectado. La comparación también excluye nulos. El servicio vuelve a excluir fechas futuras/nulas al combinar. Se toman los ocho eventos más recientes: fecha descendente, nombre de tipo ascendente, ID descendente. El orden local de cada fuente es compatible con ese desempate; el ID distingue movimientos/pagos/órdenes dentro del tipo. Una misma orden puede aportar dos hechos distintos. No hay ventana temporal inferior artificial.

Antes de devolver los datos se vuelven a consultar los módulos permitidos; un cambio o sesión invalidada produce una excepción y descarta la lista. Cada actualización vacía las tarjetas previas antes de leer. Antes de navegar se vacían las tarjetas y se revalida el permiso en el servicio; Navigator/Shell vuelve a autorizar antes de cargar el FXML. Las excepciones de autorización se delegan primero a `Navigator.tratarAutorizacion`, preservando el cierre obligatorio de sesión. Los accesos rápidos existentes también limpian actividad y recargan si se rechaza la navegación.

No se vigila una revocación remota mediante polling. Se revalida al abrir, actualizar y actuar; la protección de escena existente sigue vigente. No se promete detección instantánea mientras la pantalla permanece inactiva.

## Vista y ciclo de vida

Se conserva la estructura del Dashboard y su ScrollPane. Cada tarjeta vertical muestra una categoría textual, descripción del hecho, referencia, `dd/MM/yyyy HH:mm` y un botón «Abrir Atención/Almacén/Finanzas». El cuerpo no tiene handler ni cursor de enlace. Las referencias largas se ajustan al ancho. La navegación solo abre el módulo, sin selección contextual (reservada a 5F).

Vacío: «No hay actividad reciente visible para tu cargo». Error técnico de actividad: mensaje inline de carga fallida con reintento al reabrir; no se simula un resultado vacío exitoso ni se borran indicadores ya consultados. Una denegación tiene mensaje y tratamiento separados.

DashboardController pasa a prototype para aislar controles y tarjetas por apertura, como Shell. Cada FXMLLoader inicializa una instancia y recarga la actividad. No se añaden listeners, tareas, callbacks, timers, hilos ni polling. Por ello no existe un resultado asíncrono pendiente que pueda repoblar una vista o sesión descartada. La carga permanece síncrona, como los agregados: es una decisión evaluada para mantener este cambio acotado, **no una afirmación de latencia medida**. El límite restringe filas transferidas, no el trabajo interno del servidor; las tablas pueden requerir ordenar/escanear. Medir latencia en PostgreSQL aislado y valorar una tarea cancelable si resulta perceptible queda pendiente. No se midieron planes SQL ni índices en una base concreta.

Los cuatro agregados conservan implementación, consultas y permiso DASHBOARD para todos los cargos:

| Indicador | Contrato preservado | Texto secundario neutral |
|---|---|---|
| Servicios hoy | COUNT de órdenes con ingreso hoy; puede incluir ingreso programado | Órdenes con ingreso hoy |
| Productos bajos | COUNT stock <= mínimo | Stock menor o igual al mínimo |
| Ingresos del día | SUM pagos CONFIRMADOS de hoy | Pagos confirmados hoy |
| Órdenes programadas | COUNT REGISTRADAS con ingreso hoy | Registradas con ingreso hoy |

Se eliminan «Sin registros» y «+0%» porque no tienen cálculo que los respalde. No se cambia el reloj ni la semántica previa de ningún indicador.

## Evidencia y comandos

Entorno de proceso: `JAVA_HOME=C:/Users/Eduardo/.jdks/temurin-21.0.12.1`, su `bin` al principio de PATH, Maven Wrapper 3.9.16. El Java predeterminado era 25; las ejecuciones del proyecto se realizan con Java 21. El sandbox dejó sin salida las primeras comprobaciones; se verificó el Wrapper y se ejecutaron pruebas fuera del sandbox con autorización automática. No se arrancó Spring Boot ni se accedió a datasource.

| Fase | Comando (tras configurar Java 21) | Resultado |
|---|---|---|
| Caracterización, implementación original | `./mvnw.cmd test '-Dtest=LecturasVisibilidadTest,NotificacionesVisibilidadTest#dashboardConservaAgregadosDelOperarioYNoExponeDatosTrasRevocacion'` | 6/6 aprobadas; `caracterizacion.log` |
| RED, implementación original | `./mvnw.cmd test '-Dtest=NotificacionesVisibilidadTest#dashboardTieneContenedorRealDeActividadYVacioPorVisibilidad'` | 1 fallo funcional: falta `listaActividad`; `red.log` |
| GREEN ampliado | `./mvnw.cmd test '-Dtest=ActividadRecienteServiceTest,DashboardActividadTest,NotificacionesVisibilidadTest,LecturasVisibilidadTest,NavegacionPermisosTest,SesionInvalidadaUiTest,ConsultasCompartidasHqlTest'` | 63/63 aprobadas; `green.log` |
| Regresión disponible | `./mvnw.cmd test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT'` | 441 contabilizadas: 440 aprobadas y 1 omitida por requerir el JAR; `regresion.log` |
| Compilar | `./mvnw.cmd compile` | BUILD SUCCESS, Java 21; `compile.log` |
| Empaquetar | `./mvnw.cmd package '-DskipTests'` | BUILD SUCCESS; `package.log` |
| REFACTOR/final con JAR | `./mvnw.cmd test '-Dtest=ActividadRecienteServiceTest,DashboardActividadTest,NotificacionesVisibilidadTest,LecturasVisibilidadTest,NavegacionPermisosTest,SesionInvalidadaUiTest,ConsultasCompartidasHqlTest,AlmacenUxFiltrosTest' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'` | 76/76 aprobadas, sin omisiones; `refactor.log` |

Los intentos intermedios no se etiquetan RED: hubo un error de compilación por acceder como método a un campo del enum (corregido), stubbing anidado de Mockito (sustituido por proyecciones simples) y restauración de Stage previo nulo en un fixture existente (ahora independiente del orden de clases). Diagnóstico de fixtures en `diagnostico-fixtures.log`. No son fallos funcionales de la implementación original.

Las pruebas nuevas cubren fuentes por cargo sin consultas prohibidas, orden estable, límite, vacío, fechas futuras/nulas, revocación antes y durante lectura, permisos de navegación, tarjetas reales, actualización sin acumulación y errores separados de los agregados. FXML y servicios reales usan fábrica Spring con repositorios dobles. La prueba HQL compila diez consultas agregadas/de actividad con metadatos reales y proveedor sin conexión: **no ejecuta SQL**. La selección de pagos CONFIRMADOS se comprueba por parámetro del servicio y predicado HQL; no constituye una prueba SQL contra filas reales pendientes/anuladas.

Las capturas de prueba utilizan exclusivamente datos sintéticos en dobles, sin insertar registros. No hay datos ficticios en la aplicación. Las capturas se generan en `target/dashboard-actividad-5e/`. El fixture prueba dos anchos y Shell real maximizada/restaurada, además de reapertura con estado nuevo.

Se inspeccionaron visualmente las capturas a 860 y 1380 px. Hay desplazamiento vertical para acceder al final de la tarjeta; no se fuerza a comprimir el contenido. La regresión regeneró tres PNG históricos de Splash; se restituyeron sus bytes de HEAD mediante lectura `git show` para preservar la evidencia anterior. No se ejecutaron reset, clean, restore ni checkout.

Los logs versionables son extractos depurados de las ejecuciones reales: conservan resultados, fallos, compilación y fases Maven, eliminando ruido y sustituyendo rutas personales. Los originales de esta ejecución quedan en `target/dashboard-actividad-5e/logs-originales/`, fuera de Git. `entorno.log` acredita Java 21 efectivo. La prueba omitida de la regresión se ejecutó y aprobó con JAR en la comprobación final. El REFACTOR añadió el aislamiento por apertura en Shell real y limpió imports; no cambió las reglas de negocio.

## Estado final para revisión

`git diff --check` sin errores. Rama y HEAD conservados. Los cambios de producción se limitan a Dashboard, sus estilos, proyección/consultas y servicio de actividad. Los fixtures existentes se adaptan a la dependencia nueva; el fixture de sesión permite restaurar un Stage anterior ausente. Cambios sin staging, commit ni push. Las fuentes y la documentación quedan disponibles para revisión manual.

## Exclusiones y alcance futuro

Se excluyen `SistemaGatrixApplicationTests` (carga Spring Boot/datasource) y `ProductoStockPostgresIT` (requiere base aislada y `GATRIX_STOCK_IT=aislado`). No se usa la base dev, no se ejecutan migraciones ni se comprueba instalación de índices. Sin cambios de reglas de negocio, filtros, permisos, SQL o dependencias.

5F: navegación contextual/selección de registros y tarjetas interactivas de Notificaciones quedan fuera. No se altera Login, Shell ni Perfil en producción. No se realiza commit ni push.
