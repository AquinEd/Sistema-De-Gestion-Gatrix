# Atención — filtros de período, etapa 5C

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

La revisión actual incorpora [ajustes de cabeceras, debounce y mensaje de rango](ajustes-cabeceras-busqueda/README.md), posteriores a la aceptación manual inicial. Ese anexo describe el comportamiento vigente y la auditoría de paginación; este documento conserva las evidencias de la primera entrega.

## Base e inspección

12/11/2026, `feature/atencion-filtros-periodo`, HEAD inicial `b7696ae9e0dd52b40e595e75b2d0f76205e27491`, worktree inicialmente limpio. Se leyeron AGENTS.md, documentación MVC y evidencias de 5A/5B. Sin commit, push, migraciones ni uso de datasource.

Antes, `AtencionController.actualizar()` obtenía `listarOrdenes()` → `findAllConDetalle()`: historial completo con colecciones. `AtencionPresentacion` aplicaba texto/estado/servicio, período, indicadores, orden por ingreso e ID y páginas de cinco filas en memoria. El refresco conservaba filtros y ajustaba la página; la selección solo sobrevivía si seguía en la página visible. No había botón Limpiar filtros.

| Período | Antes | Después |
|---|---|---|
| Hoy | Día completo de ingreso | Igual |
| Semana | Lunes incluido a lunes siguiente excluido | Igual |
| Mes | Primero del mes incluido a primero siguiente excluido | Igual |
| Todas | Ausente | Sin predicado temporal, conserva los demás filtros |
| Rango personalizado | Ausente | Ambas fechas incluidas, aplicación explícita |

Campo: `OrdenAtencion.fechaHoraIngreso`, columna no nula `fecha_hora_ingreso` (`timestamp without time zone` en SQL V4.6), contrato Java `LocalDateTime`. Se inspeccionaron el esquema versionado y su matriz JPA; no se verificó una base instalada. No se filtra por entrega estimada, finalización ni entrega real. Se usa `Clock` inyectado para los períodos calendario; se conserva `ClockConfig.systemDefaultZone()`, sin introducir conversiones de zona sobre timestamps locales.

## Implementación y contratos

- `AtencionPresentacion`: opciones nuevas, fechas del filtro, validación e intervalos. El rango es `[fechaInicial.atStartOfDay(), fechaFinal.plusDays(1).atStartOfDay())`. Acepta fechas iguales; rechaza ausencias, orden invertido y el extremo técnico `LocalDate.MAX`, cuyo día posterior no es representable. Sin límite histórico comercial.
- `AtencionController`: distingue período elegido y período aplicado. Elegir Rango solo abre los DatePicker dentro de la barra existente; editar fechas no consulta. Aplicar confirma ambas fechas, valida y consulta una vez, reiniciando página. Un error de fechas muestra mensaje y advertencia mediante AlertManager, sin reemplazar datos. El título identifica siempre el período aplicado. Mientras hay un borrador, búsqueda, estado, servicio, orden, página y refresco operan sobre ese último período válido. Al salir del modo personalizado se elimina su restricción efectiva; las fechas permanecen visibles al volver y requieren nueva aplicación.
- `AtencionService.consultar`: verifica autorización antes de repositorios, valida el rango, obtiene agregados, corrige página, consulta IDs y carga detalles solo de esos IDs. Una transacción de lectura `REPEATABLE_READ` mantiene conteos/IDs/detalles sobre la misma instantánea dentro de cada llamada. `listarOrdenes()` se conserva para sus otros consumidores, pero el controlador Atención deja de utilizarlo, incluso después de entregar una orden.
- `OrdenAtencionConsulta` / `OrdenAtencionConsultaImpl`: fragmento Spring Data con un único constructor de predicados para agregados e IDs. Parámetros tipados presentes solo cuando corresponden; búsqueda literal sin distinguir mayúsculas por nombre, documento, teléfono o placa. `%`, `_` y `!` se escapan. Servicio usa EXISTS, sin multiplicar órdenes por detalles. `OrdenAtencionRepository` agrega carga por IDs y servicios históricos distintos: no carga entidades Orden para construir el selector de servicios.
- FXML/CSS: DatePicker con etiquetas y texto accesible, botón Aplicar con mnemónico; bloque oculto y no gestionado fuera del modo personalizado. Se mantienen rutas, imágenes, estilos de selección y placeholder vacío. La barra se acomoda a ventana normal/maximizada.

Fecha AND estado AND servicio AND (nombre OR documento OR teléfono OR placa). Ningún cambio de período borra los otros filtros. El catálogo de servicios conserva activos y los históricos usados en órdenes, incluso fuera del período, igual que antes.

Los cuatro indicadores cuentan el conjunto filtrado completo, **antes de paginar**: órdenes, clientes distintos, EN_PROCESO y finalizadas (FINALIZADA/PAGADA/ENTREGADA). Hoy/Semana/Mes mantienen la comparación con el período calendario completo anterior, con los mismos filtros y estados actuales. Todas/Rango no inventan una comparación: muestran «Sin comparación», explicado en nota y tooltip.

Páginas de cinco registros, orden por `fechaHoraIngreso` e `idOrden` en la misma dirección. Filtros/orden reinician en página 1; refrescar conserva y acota la página. Vacío: página 1 de 1, rango 0 a 0. Se conserva selección por ID solo dentro de la página visible; si sale, se limpian ficha y acciones. Errores de autorización de consultas UI se delegan a Navigator y retiran los datos anteriores; fallos técnicos muestran error diferenciado. Se conservan las reglas de entrega y finalización.

## Evidencia TDD y verificaciones

Maven Wrapper 3.9.16, Eclipse Temurin 21.0.12.1 (`JAVA_HOME=C:/Users/Eduardo/.jdks/temurin-21.0.12.1`, bin añadido al PATH del proceso). JavaFX real y FXMLLoader con fábrica de un contexto Spring sin Boot/datasource; servicios simulados.

| Fase / log | Selección de `./mvnw.cmd test '-Dtest=…'` | Resultado |
|---|---|---|
| Caracterización | `AtencionPresentacionTest,AtencionVistaTest,TablasSeleccionTest` | 58 pasan sobre implementación original |
| RED | `AtencionVistaTest#todasConservaBusquedaEstadoYReiniciaPagina+rangoSoloSeAplicaExplicitamenteYRechazaFechasInvalidas` | 2 rechazos observables: opción ausente y DatePicker inexistente |
| Intento inicial / green-minimo | Selección de caracterización, con casos nuevos | 60 casos: 5 fallos y 1 error al adaptar aserciones/mocks al nuevo contrato; no se presenta como GREEN |
| GREEN | `AtencionVistaTest,AtencionPresentacionTest,AtencionConsultaTest,TablasSeleccionTest,ConsultasCompartidasHqlTest` | 69 pasan |
| REFACTOR | Anterior más `AtencionRepositorioTest` | 76 pasan; consultas UI protegidas, reaperturas y capturas |
| Focalizadas finales | Anterior más `AutorizacionServiciosTest,LecturasVisibilidadTest` | 100 pasan tras integrar el rango en la barra original y explicitar el borrador |
| Regresión inicial | `*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT` | 402 casos, 2 errores: mocks de la prueba de autorización aún usaban la consulta anterior; corregidos con reloj fijo y nuevo contrato, conservando las aserciones |
| Regresión final | Misma selección | 402/402 pasan, 0 fallos, 0 errores, 0 omitidas dentro de la selección |
| Geometría final | Misma selección focalizada de 100 casos | 100/100 pasan después de fijar minWidth=0 en los dos FlowPane; prueba adicional exige que la barra completa quepa dentro del viewport |

`./mvnw.cmd compile`: BUILD SUCCESS en `compile.log` y `compile-final.log`, con Java 21. `git diff --check`: correcto. Rama final y HEAD sin cambios; archivos de producción, pruebas y evidencias quedan sin confirmar. Sin commit ni push.

La cobertura ampliada incluye límites exactos con nanosegundos, cambio de año/mes, un día, ausencia/inversión de fechas, búsqueda literal, filtros combinados, indicadores, página vacía/final, corrección de índice, orden estable, selección, refresco, permiso revocado y tres reaperturas sin consultas acumuladas. `LecturasVisibilidadTest` también comprueba la denegación real a OPERARIO en las nuevas lecturas.

`ConsultasCompartidasHqlTest` construye metadatos Hibernate reales y compila/bindea las variantes de consultas de los cinco períodos, con/sin filtros; también valida las dos consultas nuevas declaradas en el repositorio. `AtencionRepositorioTest` verifica offset/límite de IDs mediante EntityManager simulado. **Esto no equivale a ejecutar SQL ni integrar con PostgreSQL.**

El último ajuste afecta únicamente a minWidth en el FXML y a su aserción geométrica; se repitieron las 100 focalizadas tras la regresión completa, sin cambios adicionales en Java de producción. Las capturas sintéticas de esa ejecución se retiraron en 7F.3; se mantienen intactas las evidencias históricas de etapas anteriores. Los logs se depuran a comandos, resultados y diagnósticos relevantes.

## Límites y revisión manual

No se ejecutan `SistemaGatrixApplicationTests.contextLoads()` ni `ProductoStockPostgresIT`: falta PostgreSQL de pruebas aislado y autorizado. Tampoco se ejecutan scripts ni se afirma una validación de esquema/índices de una base concreta.

La memoria de órdenes queda acotada a una página y sus detalles. Los conteos exactos, clientes distintos y búsqueda por subcadena todavía pueden recorrer muchas filas en PostgreSQL; quedan pendientes medir tiempos y planes con un historial representativo autorizado. Las lecturas siguen siendo síncronas en el hilo FX, como el flujo previo; una base lenta puede bloquear temporalmente la interfaz. Se conserva el contrato de totales/índices `int` (más de 2.147.483.647 coincidencias provoca un error controlado de consulta). La instantánea no se conserva entre clics de páginas: inserciones concurrentes pueden desplazar posiciones entre llamadas, como es habitual con offset; cada llamada es coherente internamente y la ordenación desempata por ID.

Revisión manual con datos autorizados: historial real y búsqueda combinada, ingreso al final del día, rango escrito con teclado, navegación Tab/Alt+A, calendario, resultados vacíos, cambio de filtros en página final y refresco con cambios concurrentes. Revisar escala de pantalla y Shell real normal/maximizada; probar revocación de cuenta y permiso durante consultas. No se modificaron entidades, SQL, dependencias ni reglas de negocio.
