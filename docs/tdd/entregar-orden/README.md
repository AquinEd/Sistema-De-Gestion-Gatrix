# V4.4 — Entrega real del vehículo: evidencia TDD

Trabajo realizado el 24/10/2026, America/Lima (UTC-05:00), exclusivamente en feature/alertas-v4. La rama y el árbol limpio se comprobaron antes de editar. No se realizaron commits, cambios de rama, pull, merge, rebase, reset ni push.

## Objetivo y reglas

AtencionService.entregarOrden() recarga la orden por ID con una consulta PESSIMISTIC_WRITE, exige PAGADA, ausencia de entrega real previa, finalización registrada y pago completo confirmado de esa misma orden. El importe se compara numéricamente con el total persistido (BigDecimal.compareTo, sin exigir igual escala). La hora se obtiene una sola vez mediante Clock; debe ser mayor o igual que la finalización. Solo se modifican estado y fechaHoraEntregaReal, conservando ingreso, estimación, finalización y pago. La orden se guarda con saveAndFlush dentro de jakarta.transaction.Transactional.

Finanzas ya registra un pago único por orden, por el total completo y CONFIRMADO, al pasar de FINALIZADA a PAGADA. Se mantienen sus consultas y reglas de registro. Su consulta de existencia no permite verificar importe ni estado; por eso se añade PagoRepository.findByOrdenAtencion_IdOrden(), una consulta específica, en lugar de cargar todos los pagos o duplicar esas comprobaciones en Atención. PagoService.validarPagoCompleto() concentra la comprobación de pertenencia, confirmación e importe. El predicado de confirmación se comparte con los cálculos de ingresos existentes.

ClockConfig publica Clock.systemDefaultZone(), conservando la zona local que ya utiliza la aplicación. Solo la nueva entrega utiliza este reloj; no se modificó el reloj ni el comportamiento de V4.3. La prueba de cableado resuelve ambos servicios por constructor con un único Clock, sin arrancar la aplicación ni la base de datos.

## Secuencia real RED–GREEN–REFACTOR

Las dos clases de pruebas se escribieron antes de modificar producción.

| Evidencia | Fin Maven, Lima | Resultado real |
|---|---|---|
| 00-ausencia.log | 15:49:31 | Compilación fallida por contrato/configuración/consultas aún inexistentes; no es RED conductual |
| 01-red.log | 15:50:00 | 28 ejecuciones: 27 fallos de aserción en entrega, 1 prueba de cableado aprobada; 0 errores/omitidas; salida 1 |
| 02-green.log | 15:50:34 | 28 ejecuciones aprobadas; 0 fallos/errores/omitidas; salida 0 |
| 03-refactor.log | 15:51:01 | 42 ejecuciones aprobadas con regresión de utilidades; salida 0 |
| 04-verificacion-final.log | 15:51:45 | Compilación de JavaFX y las mismas 42 ejecuciones aprobadas; salida 0 |

RED conductual: después del fallo inicial se añadió únicamente el contrato vacío entregarOrden(), las firmas de repositorios y la infraestructura de Clock/inyección. Aún no existían reglas de entrega. Las 27 pruebas de negocio fallaron por ausencia de efectos, excepciones o persistencia esperados; la prueba de cableado pasó. No se presenta un fallo de compilación como prueba ejecutada.

GREEN: implementación mínima de las validaciones, transición y persistencia. REFACTOR: extracción de validarOrdenParaEntrega() y del predicado esPagoConfirmado(), compartido con Finanzas, sin cambiar las pruebas ni las reglas. La integración JavaFX se hizo después de verificar el servicio.

Comando RED/GREEN desde la raíz en PowerShell:

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=EntregarOrdenTest,ClockConfigTest' test
```

Comando REFACTOR/verificación final:

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=EntregarOrdenTest,ClockConfigTest,EntregaUrgenciaCalculatorTest,AlertMessagesTest' test
```

Invoke-Phase.ps1 conserva stdout/stderr completos directamente en el archivo local, añade fecha/comando/código de salida y muestra únicamente un resumen. Los logs se generaron mediante ejecuciones reales de Maven fuera del sandbox para acceder a Java y dependencias. No se inició Spring Boot ni se imprimieron configuraciones de conexión. Se revisaron los logs buscando datos de conexión/contraseñas; no contienen cadenas JDBC ni credenciales.

## Cobertura y naturaleza de las pruebas

### Unitarias: EntregarOrdenTest (27 ejecuciones)

Se instancian AtencionService y PagoService reales; los repositorios y dependencias externas son mocks Mockito. Se fija Clock en 2026-10-24T13:00 America/Lima. Estas pruebas no utilizan un gestor de transacciones.

| Escenario | Resultado esperado |
|---|---|
| PAGADA, pago confirmado completo con escala distinta | ENTREGADA, hora exacta del Clock, persistencia de la entidad recargada y preservación de fechas/pago |
| Objeto de UI desactualizado | Prevalece la entidad recargada |
| Entrega igual a finalización | Permitida |
| Estimación ausente | Permitida y permanece nula |
| Entrega un nanosegundo anterior a finalización | Rechazada sin mutación ni guardado |
| Finalización ausente | Rechazada |
| Entrada nula, sin ID o inexistente | Rechazada |
| REGISTRADA, EN_PROCESO, FINALIZADA, ENTREGADA o estado nulo | Rechazados |
| Fecha real previa aunque figure PAGADA | Rechazada sin sobrescritura |
| Segunda llamada tras entregar | Rechazada, conservando la primera fecha |
| Pago ausente, PENDIENTE, ANULADO o estado nulo | Rechazado |
| Importe inferior, superior o nulo; total nulo | Rechazado |
| Pago asociado a otra orden, sin asociación o con asociación sin ID | Rechazado |
| Fallo simulado de saveAndFlush | Se propaga la excepción; no demuestra rollback |

Los rechazos verifican preservación de estado/fechas y ausencia de guardados. Un mock no restaura entidades mutadas ni ejecuta SQL.

### Cableado Spring aislado: ClockConfigTest (1 ejecución)

Usa AnnotationConfigApplicationContext con configuración de Clock, servicios reales y repositorios simulados. Comprueba resolución por constructor y zona del reloj. No comprueba proxies transaccionales, descubrimiento JPA de consultas ni PostgreSQL. No se presenta como prueba de integración de persistencia.

### Regresión existente (14 ejecuciones)

EntregaUrgenciaCalculatorTest: 11 escenarios. AlertMessagesTest: 3 pruebas. Se ejecutaron sin modificar sus fuentes. No se ejecutó SistemaGatrixApplicationTests.contextLoads(), que requiere el entorno de la aplicación y PostgreSQL.

### Integración real PostgreSQL: NO EJECUTADA

No se identificó un entorno PostgreSQL aislado para pruebas ni herramientas docker/psql disponibles en PATH. No se utilizaron la base de desarrollo ni credenciales locales. No se añadieron pruebas de integración ficticias o anotadas como aprobadas sin ejecutarlas.

Pendientes, separadas expresamente de los tests con mocks:

1. Persistencia real: usar una base PostgreSQL de pruebas con el esquema vigente, invocar el bean Spring transaccional y comprobar desde una transacción nueva la entrega y la preservación del pago y las otras fechas.
2. Rollback real: dentro de una transacción externa que incluya la llamada, forzar un fallo después del flush; desde otra transacción comprobar que permanecen PAGADA y entrega real nula. Verificar también propagación de un fallo real de persistencia y rollback del proxy Spring.
3. Concurrencia real: dos transacciones/conexiones independientes sobre la misma orden PAGADA. Mantener el primer bloqueo con barreras/latches y tiempo máximo acotado; comprobar que la segunda espera, que tras el primer commit rechaza la entrega duplicada y que solo una fecha queda registrada. No basta lanzar dos mocks ni comprobar la anotación @Lock.
4. Ejecutar la consulta derivada de pagos y la consulta bloqueante contra PostgreSQL para comprobar su descubrimiento, SQL generado y aislamiento efectivo.

La implementación solicita bloqueo pesimista y transacción, pero no se afirma que su comportamiento en PostgreSQL esté verificado. No se cambió el esquema ni ddl-auto.

## Archivos de producción y pruebas

- src/main/java/com/gatrix/sistemaGatrix/model/service/AtencionService.java
- src/main/java/com/gatrix/sistemaGatrix/model/service/PagoService.java
- src/main/java/com/gatrix/sistemaGatrix/model/repository/OrdenAtencionRepository.java
- src/main/java/com/gatrix/sistemaGatrix/model/repository/PagoRepository.java
- src/main/java/com/gatrix/sistemaGatrix/config/ClockConfig.java (nuevo)
- src/main/java/com/gatrix/sistemaGatrix/controller/AtencionController.java
- src/main/resources/views/modulos/atencion.fxml
- src/test/java/com/gatrix/sistemaGatrix/model/service/EntregarOrdenTest.java (nuevo)
- src/test/java/com/gatrix/sistemaGatrix/config/ClockConfigTest.java (nuevo)
- docs/tdd/entregar-orden/: evidencia y script de ejecución.

AGENTS.md, SQL, entidades, calculador y CSS de V4.3 permanecen sin cambios. No se implementó estimación automática.

## Evidencia conservada y reproducción

01-red/, 02-green/ y 03-refactor/ conservan snapshots completos de los dos servicios, repositorios, configuración y tests como .java.txt. 04-javafx/ conserva el controlador y el FXML finales. Las fuentes JUnit permanentes permanecen en src/test/java, siguiendo los paquetes.

01-a-02.diff y 02-a-03.diff son diferencias reales generadas con git diff --no-index entre snapshots. 04-javafx.diff muestra la integración respecto del HEAD inicial. El retorno 1 de git diff --no-index significa que existen diferencias, no un fallo de prueba. baseline.txt registra el HEAD y la rama de referencia.

Para reproducir, usar una copia aislada de ese HEAD, colocar las fuentes de cada snapshot en sus paquetes y ejecutar el comando de la fase. Hacerlo en orden RED, GREEN, REFACTOR, sin sobrescribir estos logs históricos. Los archivos de pruebas son idénticos en las tres fases. SHA256SUMS.txt registra hashes de logs, snapshots y diffs; detecta cambios posteriores pero no es un sello de tiempo externo.

## Integración JavaFX y comprobaciones manuales pendientes

El botón Entregar utiliza los estilos existentes, se habilita solo con selección PAGADA sin entrega previa y pide confirmación mediante AlertManager. El servicio revalida el estado persistido aunque la pantalla esté desactualizada. Tras el éxito se recarga y reemplaza únicamente la orden afectada en la lista y se reselecciona. No se modifica FilteredList, reloj de urgencia, selección por listeners ni scrollbar; no se utiliza tabla.refresh(). Si falla la recarga posterior al commit, se informa que la entrega sí quedó registrada, se deshabilita la acción y se indica volver a abrir Atención.

Pendiente de comprobar manualmente con datos de prueba:

1. Flujo FINALIZADA → pagar en Finanzas → PAGADA → confirmar Entregar → ENTREGADA; reiniciar la vista y comprobar persistencia de fecha real.(X)
2. Cancelar la confirmación y comprobar que no cambia la orden. (X)
3. Botón deshabilitado sin selección y en estados no permitidos; rechazo desde el servicio si otra sesión entrega primero. (X)
4. Textos/alertas de pago inconsistente o finalización ausente; no permitir entrega ni sobrescribir fechas.(X)
5. Estimación/finalización intactas y etiqueta V4.3 Entregada; comprobar refresco temporal restante al navegar. (X)
6. Selección, filtro, desplazamiento y ancho de columnas antes/después de entregar, incluidos formatos de ventana pequeños y errores de recarga. (X)

Estas verificaciones de UI y de PostgreSQL no se ejecutaron en esta tarea y permanecen pendientes.
