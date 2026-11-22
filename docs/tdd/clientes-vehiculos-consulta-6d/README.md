# Clientes y vehículos — etapa 6D de solo consulta

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Implementación del 15/11/2026 (America/Lima). Rama obligatoria:
`feature/clientes-vehiculos-consulta-6d`. Auditoría inicial: directorio correcto,
HEAD `1fa029bf7ab3215262232c55822f4b3486674968`, árbol limpio. No se creó otra
rama, no se ejecutaron migraciones, no se hizo commit ni push.

## Matriz de reutilización y cambios

| Componente | Reutilizado | Cambio 6D |
|---|---|---|
| Cliente / Vehículo | Campos, claves, restricciones y relación LAZY | Ninguno |
| ClienteRepository | Identidad por tipo y documento de 6A | Página de resúmenes y detalle proyectado |
| VehiculoRepository | Consultas 6B existentes, incluida `findByCliente_IdClienteOrderByPlaca` | Proyección por ID de cliente, orden placa/ID |
| AtencionService | Referencia de normalización y autorización 6A/6B | Ninguno; el módulo nuevo no expone sus escrituras |
| AccesoService / SesionManager | Actor actual, recarga de cuenta y empleado activos | `Modulo.CLIENTES_VEHICULOS` |
| ShellController / shell.fxml | Barra lateral, `showContent`, `nav-btn`, selección activa | Nueva opción y visibilidad por cargo |
| Navigator / AutorizacionUi | Protección de rutas, errores envueltos, cierre de sesión inválida | Ninguno |
| Empleados | Patrón tabla/detalle, tarjetas, selección, paginador y tipografía | Reutilización de `empleados.css`, sin rediseñarlo |
| Finanzas | Búsqueda con icono, etiquetas y botones secundarios 5G | Reutilización de `finanzas.css`, sin duplicar CSS |
| Infraestructura de pruebas | JavaFX real, fábrica Spring, mocks, metadatos Hibernate | Nuevas pruebas de servicio, permisos e interacción |

La auditoría incluyó entidades, repositorios, servicios 6A/6B/6C, sesión,
navegación, Empleados, Finanzas, Almacén, Atención, CSS, pruebas y scripts V4.6.
El diagrama MVC incorpora la dependencia de los repositorios hacia los records
de consulta de `model.service`.

## Autorización y privacidad

Véase [matriz de permisos](matriz-permisos.md). Cada operación pública de
`ClienteConsultaService` revalida `CLIENTES_VEHICULOS` antes de consultar
repositorios de negocio, incluso con ID nulo o inválido. La autoridad procede
del cargo persistido del actor, nunca de parámetros de JavaFX.

La ruta `/views/modulos/clientes-vehiculos.fxml` se protege mediante el mismo
`AccesoService.verificarAccesoModulo` usado por Shell y Navigator. Operario no
ve el botón y tampoco puede abrir directamente la ruta ni invocar el servicio.
La denegación limpia datos anteriores; `Navigator.tratarAutorizacion` conserva
el flujo central de aviso y cierre obligatorio ante sesión inválida.

## Contrato de consulta

`buscar(String texto, int pagina)` devuelve `Page<ClienteResumen>`:

- Índices de página desde cero; tamaño fijo 15. No se llama a `findAll()`.
- Búsqueda parcial por nombre/razón social **o** número documental.
- Nombre: extremos recortados, espacios de entrada consecutivos reducidos a
  uno y minúsculas con `Locale.ROOT`. No se eliminan tildes.
- Documento: solo se recortan extremos; se conservan ceros, signos y espacios
  interiores. La comparación parcial no distingue mayúsculas. La identidad
  exacta sensible a mayúsculas de CE en 6A continúa intacta.
- `%`, `_` y `!` se escapan con `!`. Los valores se pasan como parámetros JPQL.
- Orden fijo global: `lower(nombreRazon)`, después `idCliente`, ascendente.
  Las cabeceras no ofrecen ordenación local que contradiga las demás páginas.
- `Pageable` limita los resultados en JPA/PostgreSQL; el conteo usa el mismo
  predicado y no recupera entidades. La consulta no accede a asociaciones.
- Página negativa: cero. Si una página dejó de existir, se consulta la última
  válida con los mismos filtros. Sin coincidencias, la página válida es cero.
- Transacción de solo lectura `REPEATABLE_READ`: datos y conteo comparten
  instantánea. Spring Data puede omitir el conteo cuando deduce el total.

`detalle(Integer id)` devuelve una `Ficha` con `ClienteDetalle` y lista inmutable
de `VehiculoResumen`. Comprueba primero la existencia del cliente y consulta
solo sus vehículos, ordenados por placa e ID. Cliente inexistente produce
`NoSuchElementException`; ID inválido, `IllegalArgumentException`; autorización
y fallo técnico conservan sus tipos diferenciados. No se exponen entidades.

| DTO | Campos |
|---|---|
| ClienteResumen | id, nombreRazon, tipoDocumento, nroDocumento |
| ClienteDetalle | Los anteriores, telefono y correo |
| VehiculoResumen | id, placa, marca, modelo, color, tipoVehiculo |

La página usa una consulta de datos y, cuando corresponde, un conteo. La ficha
usa dos proyecciones sin recorrer LAZY; no hay una consulta por cliente o por
vehículo. Esto está verificado por el contrato y la estructura de consulta,
**no** mediante un perfil de SQL contra una base real.

## Vista, selección y ciclo de vida

`ClientesVehiculosController` es prototype, inyectado por constructor y cargado
desde FXML con la fábrica Spring. El FXML usa exclusivamente controles de
consulta: búsqueda, Limpiar, Refrescar y navegación de páginas. No hay acciones
de registro, edición, eliminación, asociación ni exportación.

La tabla y el detalle se colocan en paralelo cuando el contenido dispone de al
menos 1050 px útiles; con menos ancho, el detalle pasa debajo. `ScrollPane`
permite consultar todos los vehículos. Las tarjetas conservan su altura
preferida para evitar un bloque blanco alto junto a muchos vehículos.

- Seleccionar conserva el ID persistente y limpia inmediatamente el detalle
  anterior. Datos opcionales ausentes muestran «Sin información».
- Sin vehículos: «Este cliente no tiene vehículos registrados».
- Sin selección o resultados: ficha vacía sin datos anteriores.
- Cliente desaparecido durante la selección: se limpia el listado y se invita
  a refrescar, sin presentar un fallo técnico como si fuera un cliente vacío.
- Limpiar vacía la búsqueda, detiene el debounce y consulta una sola vez la
  página inicial; conserva selección solo si permanece en esa página.
- Refrescar conserva texto, orden fijo y página válida. Reselecciona por ID
  dentro del resultado y recupera ficha y vehículos actualizados.
- Cambiar búsqueda invalida datos y respuestas anteriores inmediatamente y
  consulta la primera página tras 350 ms sin nuevas teclas.
- Consultas en `CompletableFuture`, presentación en JavaFX Application Thread.
  Cada respuesta comprueba revisión, escena, identidad de sesión y versión de
  Navigator. Una búsqueda, selección o sesión antigua no reemplaza la actual.
- Al desacoplar u ocultar la vista se detiene el debounce, se invalidan las
  respuestas y se limpian los datos. Los listeners de escena/ventana externos
  se retiran al desacoplar; los locales pertenecen al controlador prototype.
  Una consulta JDBC ya iniciada puede terminar, pero su resultado se descarta.
- No hay polling, caché ni ejecutores propios persistentes.

## TDD y cobertura

Los resultados y comandos reales se resumen en [resumen histórico: evidencias.log](../cierre-academico-7f3/archivos-retirados.tsv).
Las pruebas de autorización de ruta fallaron sobre el código original. Para el
servicio inexistente se introdujo primero el contrato mínimo con operaciones
pendientes: sus fallos no se presentan como una regresión del servicio previo.
El RED adicional de ciclo de vida detectó dos consultas iniciales en lugar de
una; el cambio mínimo distingue la primera apertura de una reapertura.
Los cambios visuales se verificaron mediante caracterización, FXML y capturas.

| Requisitos | Cobertura |
|---|---|
| 1–10, servicio y privacidad | `ClienteConsultaServiceTest`, `ClientesPermisosTest`: cargos reales, cuenta ausente/eliminada/desactivada, repositorios sin tocar ante rechazo, existencia, ID correcto, DTO inmutables y ausencia de escrituras |
| 11–20, búsqueda y páginas | `ClienteConsultaServiceTest`, `ConsultasCompartidasHqlTest`: patrones, normalización/escape, PageRequest, conteo/última página, DTO, semántica JPQL y límites JPA; `ClientesVehiculosTest` verifica filtro, página y refresco en UI |
| 21–32, JavaFX | `ClientesVehiculosTest`, `NavegacionPermisosTest`: fábrica Spring, menú/ruta por cargo, selección, 0/3/35 vehículos, respuestas tardías, debounce, limpiar/refrescar, desacoplar/reabrir, estilos, ausencia de escritura y tamaños repetidos |
| 33–38, regresión | Suite disponible sin datasource: búsquedas 6A/6B, persistencia de Atención con mocks, 6C, autorización, Shell, Login/logout y sesión inválida |

Las pruebas JavaFX usan controles, ventanas y FXML reales con datos sintéticos y
servicios simulados. El contexto Spring de esas pruebas es reducido, sin
datasource. La validación Hibernate compila JPQL con los mapeos reales y un
proveedor sin conexión; no ejecuta SQL.

## Verificación final

| Verificación | Resultado real |
|---|---|
| JDK / Maven efectivos | Temurin 21.0.12.1 / Maven Wrapper 3.9.16 |
| `./mvnw.cmd -o compile` | BUILD SUCCESS |
| `./mvnw.cmd -o package '-DskipTests'` | BUILD SUCCESS |
| Focalizadas tras corregir ciclo de apertura | 44 pruebas, 0 fallos, 0 errores; 2 JAR condicionales omitidas en esa ejecución |
| Regresión final con propiedades de artefacto | **586 pruebas, 0 fallos, 0 errores, 0 omitidas** entre las incluidas |
| QA final JavaFX con JAR y capturas | 7 pruebas, 0 fallos, 0 errores, 0 omitidas |
| Recursos empaquetados | FXML, clases y CSS presentes; FXML y CSS coinciden con fuente; carga real desde JAR aprobada |
| `git diff --check` | Sin errores |

La primera ejecución amplia incluyó dos `JarIT` sin la propiedad obligatoria
`gatrix.testJar`; ambos errores fueron diagnosticados y la suite completa se
repitió tras empaquetar, con `gatrix.testJar` y `gatrix.resourceJar`. No se
modificaron esas pruebas para omitirlas. Las cuatro imágenes históricas que
regenera `CierreVentanasTest` se devolvieron a sus bytes originales de HEAD.

## Índices y límites ambientales

Los scripts V4.6 declaran PK de Cliente, unicidad `(tipo_documento,nro_documento)`
y `ix_vehiculo_cliente`. No declaran índices que resuelvan eficientemente
`lower(nombre_razon) LIKE '%texto%'` o el número parcial independiente del tipo.
La página limita transferencia y memoria, pero búsqueda, conteo y ordenación
pueden recorrer/ordenar muchos registros. No se afirma que esos índices estén
instalados en una base concreta. No hay migraciones nuevas.

No se conectó PostgreSQL: falta una base aislada expresamente autorizada. Se
excluyen `SistemaGatrixApplicationTests.contextLoads` y `ProductoStockPostgresIT`.
Quedan pendientes la ejecución SQL real de estas proyecciones, conteos,
límites/offset y planes de consulta sobre esa base; también la prueba manual con
el contexto completo y datos autorizados. Ninguna exclusión se cuenta como GREEN.

Capturas sintéticas: *(capturas retiradas en 7F.3)*
*(capturas retiradas en 7F.3)*.

## Archivos y alcance reservado

Producción: `AccesoService`, `ShellController`, ambos repositorios,
`ClienteConsultaService`, los tres records, `ClientesVehiculosController`,
`shell.fxml` y `clientes-vehiculos.fxml`. No se modifican entidades, servicios
6A/6B/6C ni hojas CSS. Documentación: este directorio y el diagrama/README MVC.
Pruebas: tres clases nuevas (`ClientesPermisosTest`, `ClienteConsultaServiceTest`,
`ClientesVehiculosTest`) y ampliaciones de navegación y semántica HQL.

CRUD, transferencia de titularidad, asociaciones, historial de órdenes, pagos,
importación y exportación quedan fuera del módulo. El futuro CRUD debe definir
sus propias operaciones y permisos, sin convertir estos DTO en entidades
editables. La optimización con índices requiere medir planes en una base
autorizada y una decisión separada sobre migraciones.

Estado Git de entrega: misma rama y HEAD que al inicio, cambios de 6D sin
preparar en el índice; sin commit ni push. Las evidencias previas se conservan.

### Inventario exacto de archivos de entrega

- `docs/arquitectura/mvc/diagrama-paquetes-mvc.puml`
- `docs/arquitectura/mvc/README.md`
- `docs/tdd/clientes-vehiculos-consulta-6d/matriz-permisos.md`
- `docs/tdd/clientes-vehiculos-consulta-6d/README.md`
- `src/main/java/com/gatrix/sistemaGatrix/controller/global/ShellController.java`
- `src/main/java/com/gatrix/sistemaGatrix/controller/modulos/ClientesVehiculosController.java`
- `src/main/java/com/gatrix/sistemaGatrix/model/repository/ClienteRepository.java`
- `src/main/java/com/gatrix/sistemaGatrix/model/repository/VehiculoRepository.java`
- `src/main/java/com/gatrix/sistemaGatrix/model/service/ClienteConsultaService.java`
- `src/main/java/com/gatrix/sistemaGatrix/model/service/ClienteDetalle.java`
- `src/main/java/com/gatrix/sistemaGatrix/model/service/ClienteResumen.java`
- `src/main/java/com/gatrix/sistemaGatrix/model/service/VehiculoResumen.java`
- `src/main/java/com/gatrix/sistemaGatrix/security/AccesoService.java`
- `src/main/resources/views/global/shell.fxml`
- `src/main/resources/views/modulos/clientes-vehiculos.fxml`
- `src/test/java/com/gatrix/sistemaGatrix/controller/ClientesVehiculosTest.java`
- `src/test/java/com/gatrix/sistemaGatrix/controller/NavegacionPermisosTest.java`
- `src/test/java/com/gatrix/sistemaGatrix/model/service/ClienteConsultaServiceTest.java`
- `src/test/java/com/gatrix/sistemaGatrix/model/service/ConsultasCompartidasHqlTest.java`
- `src/test/java/com/gatrix/sistemaGatrix/security/ClientesPermisosTest.java`
