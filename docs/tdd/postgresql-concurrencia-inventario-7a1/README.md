# Etapa 7A.1 · Concurrencia y rollback de inventario

## Auditoría y escenarios

| Caso | Evidencia anterior | Comprobación de esta etapa |
|---|---|---|
| Reglas de stock | ProductoServiceTest con Mockito cubre apertura, entrada con desbordamiento, salida válida e insuficiente, ajuste, cantidades y edición obsoleta. | Regresión focalizada sin datasource. |
| Salida y edición | La IT de 1B observa la espera de la edición y verifica saldo 6 y una salida de 4. | Se conserva y comparte la observación de bloqueos. |
| Dos salidas de 7 sobre 10 | Faltaba una carrera entre movimientos. | Dos commits serían un fallo. Se exige un commit, un rechazo por stock, saldo 3 y una sola SALIDA de 7 con el motivo del ganador. |
| Error al guardar historial | Un AJUSTE a 7 con motivo de 251 caracteres infringe el VARCHAR(250) del esquema V4.6. La IT comprueba saldo original 10 e historial vacío. | En una nueva transacción sobre ese producto se retiran 2 y se exige saldo 8 con una única SALIDA de 2. |

ProductoService.guardarProducto y registrarMovimiento usan Jakarta @Transactional con propagación REQUIRED. Ambos recargan el producto existente por ID con ProductoRepository.findByIdParaMovimiento y PESSIMISTIC_WRITE. La edición actualiza los campos de catálogo. El movimiento toma el stock de la fila bloqueada, valida la cantidad, modifica el saldo y guarda el historial mediante MovimientoInventarioRepository en la misma transacción. El fallo de inserción prueba el estado tras el rollback; el orden físico del UPDATE y el INSERT depende del flush de Hibernate.

## Cómo se observa la carrera

La fixture inserta directamente un saldo de 10 sin historial de apertura. El método JUnit queda fuera de transacción. Cada trabajador abre una transacción con TransactionTemplate y ambos intercambian su pg_backend_pid() antes de llamar al servicio. Se exigen PID distintos. La transacción que termina primero la llamada al servicio retiene la fila hasta que pg_blocking_pids identifica su propio PID como bloqueador del rival. Los sondeos duran como máximo cinco segundos. Cada sentencia de los trabajadores tiene un límite de quince segundos. Tras el commit, la otra llamada debe fallar con el mensaje específico de stock insuficiente y salir de la transacción por excepción. El resultado de cada trabajador se recoge después del commit o rollback.

Se comprueba SHOW transaction_isolation en ambos trabajadores. El escenario caracteriza READ COMMITTED, sin forzar el aislamiento del servicio ni el del servidor. Si el entorno usa otro nivel, revisar su configuración. Tras terminar ambos trabajadores, las consultas JDBC leen stock e historial persistidos por ID. Cada caso genera un nombre con UUID y conserva el ID asignado por PostgreSQL. AfterEach elimina en una transacción primero los movimientos y después el producto de ese ID, incluso tras fallos de aserción.

## Ejecución manual autorizada

1. Usar JDK 21 y una instancia dedicada con datos exclusivamente sintéticos. El destino de stock-it es `jdbc:postgresql://127.0.0.1:55471/stock_1b_it`, base `stock_1b_it`, rol `inventario_it`. Confirmar la autorización y el destino antes de activar la IT.
2. Tener preparadas las tablas producto y movimiento_inventario con sus columnas mapeadas, identidades, FK y motivo VARCHAR(250). El rol necesita leer y escribir las fixtures, usar sus secuencias y consultar pg_blocking_pids. Se requieren al menos dos conexiones simultáneas. Hibernate e inicialización SQL están desactivados para creación de esquema.
3. Proveer GATRIX_STOCK_IT_PASSWORD por el entorno seguro de la sesión y establecer GATRIX_STOCK_IT=aislado. Ejecutar el comando siguiente. La IT contrasta URL JDBC, current_database() y current_user antes de insertar. Solo AccesoService está sustituido por un mock.

```powershell
./mvnw.cmd test '-Dtest=ProductoStockPostgresIT'
```

Revisar el informe de Surefire para los tres métodos, incluidos los omitidos. La evidencia PostgreSQL de los dos casos previos corresponde a [la ejecución histórica de 1B](../stock-catalogo-v4.7/REFACTOR/resultados.md).

## Evidencia de esta ejecución · 15/11/2026

Rama `test/postgres-concurrencia-inventario-7a1`, HEAD `90d0f34b4729ee2d5bbdb3d78f33bc8c5bfe3db5`. El worktree estaba limpio al inicio.

```powershell
$env:JAVA_HOME="$HOME/.jdks/temurin-21.0.12.1"
$env:MAVEN_USER_HOME="$HOME/.m2"
./mvnw.cmd -v
./mvnw.cmd -o compile
$agente="-DargLine=-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -o test $agente '-Dtest=ProductoServiceTest,AlmacenFormValidationTest,AlmacenUxFiltrosTest'
& "$env:JAVA_HOME/bin/jar.exe" cf target/7a1-recursos.jar -C target/classes views -C target/classes css -C target/classes images
./mvnw.cmd -o test $agente '-Dgatrix.resourceJar=target/7a1-recursos.jar' '-Dtest=AlmacenUxFiltrosTest#fxmlIncluidoYCssCarganDesdeJarConFabricaSpring'
git diff --check
```

| Verificación | Resultado observado |
|---|---|
| Wrapper y compilación | Maven 3.9.16, Temurin 21.0.12.1, BUILD SUCCESS. La fase testCompile compiló también la IT modificada. |
| ProductoServiceTest | 16 aprobadas con mocks. |
| AlmacenFormValidationTest | 16 aprobadas con JavaFX. |
| AlmacenUxFiltrosTest | 14 aprobadas y una omitida por faltar gatrix.resourceJar en el primer comando. La ejecución focalizada con el JAR de recursos aprobó el caso restante. |
| git diff --check | Salida 0. |
| ProductoStockPostgresIT | Sin ejecución en 7A.1. Faltaban GATRIX_STOCK_IT y GATRIX_STOCK_IT_PASSWORD en la sesión. |

Quedan pendientes el aislamiento efectivo, la observación de los PID y su bloqueo, el desenlace de ambas transacciones, el saldo e historial persistidos y la recuperación posterior al rollback en el entorno autorizado. La caracterización PostgreSQL queda sin calificación RED o GREEN.
