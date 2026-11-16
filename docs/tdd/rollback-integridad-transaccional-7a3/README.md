# 7A.3 · Rollback e integridad transaccional

Auditoría del 15/11/2026 en `test/rollback-transaccional-7a3`. HEAD inicial `5512eabf5a2cbfd798d936582b337c7aa273c6b2`, worktree limpio. La decisión del proyecto aplaza las ejecuciones PostgreSQL.

## Matriz de operaciones

| Operación | Entidades afectadas | Transacción | Fallo | Resultado esperado | Prueba existente | Cobertura pendiente |
|---|---|---|---|---|---|---|
| Alta de producto con apertura / movimiento | Producto, movimiento | Jakarta REQUIRED | Inserción del historial rechazada | Saldo e historial consistentes | ProductoServiceTest. ProductoStockPostgresIT fuerza AJUSTE a 7 con motivo de 251 caracteres, lee saldo original 10, cero movimientos y tras salida de 2 exige saldo 8 y una sola SALIDA de 2 | Ejecutar IT de 7A.1 |
| Finalización general / propia | Orden; lectura de actor y asignación | REQUIRED de escritura y bloqueo pesimista | Excepción tras guardar y vaciar estado y fecha | EN_PROCESO, fecha nula, reintento a FINALIZADA | FinalizarOrdenTest, MisAtencionesTest, FinalizacionPostgresIT | Ejecutar IT de 7A.2 |
| Alta con fichas nuevas | Cliente, vehículo, orden, detalle | REQUIRED del servicio | INSERT del detalle rechazado | Desaparecen las cuatro filas; nueva llamada completa y coherente | AtencionClientePersistenciaTest, EstimacionAtencionServiceTest | RegistroAtencionPostgresIT, alta y reintento |
| Alta con fichas previas | Cliente actualizado por documento, vehículo propio reutilizado, nueva orden y detalle | Igual | Mismo INSERT | Se restaura el cliente, siguen intactos vehículo y orden previa con su detalle | AtencionClientePersistenciaTest cubre variantes por documento y por ID | RegistroAtencionPostgresIT, alta sobre fichas previas |
| Edición | Cliente, cabecera bloqueada, detalles eliminados y nuevos | Igual | INSERT tras vaciar los borrados | Se recuperan cabecera y detalle originales, incluido total | AtencionEdicionTest, AtencionOperarioHistoricoTest | RegistroAtencionPostgresIT, reemplazo de detalle |
| Entrega | Orden y consulta de pago | REQUIRED, PESSIMISTIC_WRITE | Pago, estado o cronología inválidos | Rechazo antes de guardar; una entrega válida guarda y hace flush | EntregarOrdenTest | Sin nueva IT de entrega en esta etapa |

La evidencia histórica y las instrucciones de los otros perfiles siguen en [inventario 7A.1](../postgresql-concurrencia-inventario-7a1/README.md) y [finalización 7A.2](../atencion-concurrencia-finalizacion-7a2/README.md).

## Fronteras y orden de escritura

1. Las tres entradas públicas guardarOrden tienen Jakarta @Transactional. Al invocarlas por el proxy se abre o comparte una transacción REQUIRED. La delegación interna de sobrecargas evita una segunda intercepción y conserva la transacción exterior. ProductoService.guardarProducto y registrarMovimiento, AtencionService.finalizarOrden y entregarOrden usan la misma propagación. MisAtencionesService.finalizar sustituye el readOnly de clase con una transacción de escritura. Ambas finalizaciones llaman a finalizarBloqueada dentro de la transacción del llamador.
2. AccesoService.verificarAcceso llama internamente a cargoVigente, cuya anotación readOnly no se intercepta por esa vía. La consulta del actor participa en la transacción de escritura existente. En Atención, buscarCliente y consultarVehiculos tienen límites de lectura propios; consultar usa además REPEATABLE_READ. Ninguna de esas consultas abre una escritura independiente durante guardarOrden.
3. Antes de resolver el cliente, el servicio verifica permisos, campos, estado de edición bajo bloqueo, recepcionista, operario, servicios recargados por ID, precios, duplicados, duración y estimación. Con ID de cliente recuperado, recarga y contrasta tipo y número sin editar la ficha. Sin ese ID, busca por documento, asigna nombre y contacto y guarda el cliente existente o nuevo. La validación de titularidad del vehículo ocurre **después** de ese paso.
4. La búsqueda de vehículo considera la placa con y sin guion y usa bloqueo de lectura. Revalida el ID seleccionado y el dueño del vehículo existente. Si es nuevo, asigna el cliente y guarda la ficha. La orden referencia cliente, vehículo y ambos empleados. El servicio guarda la cabecera con saveAndFlush. Al editar primero elimina los detalles previos y llama a flush. Finalmente forma las claves (orden, servicio recargado), asigna cantidad 1 y precio vigente, llama a saveAllAndFlush y vincula la lista devuelta al modelo de la cabecera.
5. La sincronización del EntityManager puede adelantar SQL por IDENTITY, consultas o flush. Los flush sincronizan los cambios pendientes de todo el contexto, incluidos los del cliente. En inventario, guardar el producto antes del movimiento tampoco impone un orden físico universal de UPDATE e INSERT. El script V4.6 declara unicidad de documento y placa, FK de vehículo a cliente, FK de cabecera y dos FK con PK compuesta en detalle. El trigger del detalle recalcula el total en la misma transacción. La titularidad cliente–vehículo también se valida en el servicio. La instalación concreta de las restricciones queda por verificar en la base aislada.
6. En estos caminos no se encontró REQUIRES_NEW, rollbackFor/rollbackOn específico, publicación de eventos ni escritura externa. Una RuntimeException o Error que escapa marca rollback según las reglas por defecto. Una checked por sí sola carece de esa regla; ninguno de los caminos auditados declara una checked de negocio. Los errores de persistencia traducidos por Spring son unchecked. Un fallo después del flush y antes del commit permite revertir todo; una excepción posterior a un commit completado no lo revierte. No reutilizar el EntityManager, las entidades modificadas ni una transacción rollback-only al reintentar. Las identidades de secuencia pueden dejar huecos.

## PREPARADO PARA POSTGRESQL

RegistroAtencionPostgresIT reúne tres métodos. El servicio, autorización, repositorios, JPA y transacciones son reales. Solo se sustituye la sesión de escritorio. Los métodos JUnit llaman al proxy sin transacción exterior. Un StatementInspector de prueba modifica únicamente el primer parámetro numérico del INSERT de detalle durante el intento señalado, provocando división por cero en PostgreSQL. Antes de devolver ese SQL se consulta por JDBC la cabecera visible, el cliente con nombre cambiado y el vínculo del vehículo. Se registra el ID real y se exige que el detalle aún esté ausente. La prueba exige SQLSTATE 22012; un fallo de validación, conexión o fixture no satisface la aserción.

- **Alta nueva y reintento.** Tras salir por excepción se consultan las cuatro tablas en una transacción nueva. Se repite la llamada con los mismos identificadores naturales y nuevas instancias de entrada. Otra lectura exige los vínculos de cliente y vehículo, el servicio correcto, cantidad, precio y total confirmados.
- **Alta sobre fichas existentes.** Una operación válida crea las fichas y una orden testigo. El intento fallido por documento llegó a cambiar el nombre dentro de su transacción. Después se contrasta cada columna de las cuatro filas iniciales y se exige ausencia de orden y detalle por el ID fallido.
- **Edición.** Entre el flush del borrado y el INSERT se comprueba que ya no queda el detalle original. Tras el rollback se contrasta la misma orden, sus dos fichas y su detalle completos. Esta frontera es específica del reemplazo.

El caso heredado de finalización fuerza el flush y lee la escritura dentro de TransactionTemplate, lanza la excepción, consulta el resultado por JDBC fuera de aquella transacción y reintenta por el servicio. Se ajustó su fixture: usaba ingreso de hace dos días y el trigger V4.6 rechaza un INSERT con más de un minuto de antigüedad. El ingreso nulo hace que guardarOrden tome un único ahora del Clock y asigne EN_PROCESO. Hallazgo de inspección de fixture, pendiente de ejecución.

### Configuración de la ejecución futura

Reservar una instancia exclusiva en `127.0.0.1:55473`, base `registro_7a3_it`, rol `registro_it`, esquema public V4.6 instalado previamente y datos exclusivamente sintéticos. Alinear zona horaria y relojes de JVM y servidor. Tener un usuario y empleado recepcionista activos asociados, un operario activo y un servicio activo con duración y precio positivos. Se seleccionan sus IDs en la base. El rol necesita leer esas filas, operar sobre cliente, vehículo, orden y detalle, usar secuencias y ejecutar los triggers. Ejecutar en solitario, sin overrides externos de configuración.

El perfil de prueba fija URL, usuario y secreto dedicado por entorno, ddl-auto=validate e inicialización SQL desactivada. Antes de escribir se cotejan metadata JDBC, current_database() y current_user. Cada caso comprueba disponibilidad del documento y ambas grafías de placa, crea su propia orden y limpia en orden de FK únicamente por IDs de su fixture. La selección de catálogos es de lectura. Se requiere infraestructura preparada por separado.

Con el secreto GATRIX_REGISTRO_IT_PASSWORD ya suministrado de forma segura, en un proceso dedicado:

```powershell
$env:GATRIX_REGISTRO_IT = 'aislado'
try {
    ./mvnw.cmd test '-Dtest=RegistroAtencionPostgresIT'
} finally {
    Remove-Item Env:GATRIX_REGISTRO_IT
}
```

## NO VALIDADO CON POSTGRESQL REAL

Los tres casos nuevos y las IT heredadas quedan pendientes. Falta observar el SQL de Hibernate, los triggers, las FK, la restauración tras el borrado y el reintento en el destino autorizado. Si el proveedor cambia la forma del INSERT, el inspector puede dejar de alcanzarlo y la prueba debe fallar. La auditoría no reprodujo un defecto transaccional de producción ni requirió alterar propagación, aislamiento o reglas de rollback.

## VALIDADO SIN DATASOURCE

Maven Wrapper 3.9.16, Eclipse Adoptium 21.0.12.1, Windows. AtencionClientePersistenciaTest se amplió con una caracterización que hace fallar saveAllAndFlush del detalle y exige que guardarOrden propague la misma excepción. Las unitarias existentes cubren titularidad, selección obsoleta, recarga del catálogo y empleado, denegación de acceso y ausencia de llamadas posteriores al rechazo. Las aserciones Mockito verifican el contrato de servicio. La atomicidad física queda pendiente de las IT.

```powershell
$env:JAVA_HOME="$HOME/.jdks/temurin-21.0.12.1"
$env:MAVEN_USER_HOME="$HOME/.m2"
$agente="-DargLine=-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
$foco='AtencionClientePersistenciaTest,AtencionEdicionTest,EstimacionAtencionServiceTest,FinalizarOrdenTest,MisAtencionesTest,ProductoServiceTest,AutorizacionServiciosTest,AccesoServiceTest'
./mvnw.cmd -v
./mvnw.cmd -o compile test-compile
./mvnw.cmd -o package $agente "-Dtest=$foco"
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
$env:GATRIX_REGISTRO_IT=$null
$env:GATRIX_ATENCION_IT=$null
$env:GATRIX_STOCK_IT=$null
./mvnw.cmd -o test $agente "-Dtest=$foco,RegistroAtencionPostgresIT,FinalizacionPostgresIT,ProductoStockPostgresIT"
git diff --check
```

| Verificación | Resultado real |
|---|---|
| Compilación de producción y pruebas | BUILD SUCCESS, 64 fuentes de prueba compiladas |
| Focal inicial y empaquetado | 93 aprobadas; JAR generado |
| Regresión sin datasource sobre esa compilación, con JAR para los casos de recursos | 586 aprobadas, cero omitidas, fallos y errores; incluyó JavaFX |
| Focal final con la nueva caracterización y la fixture de finalización corregida | 94 aprobadas, 9 omitidas por activación explícita (3 por cada IT), cero fallos y errores |
| Estado final | Cuatro archivos de la etapa; capturas históricas regeneradas por JavaFX restauradas. git diff --check sin incidencias |

Las selecciones se solapan. La caracterización de propagación se añadió después de la primera compilación y se ejecutó en la focal final. No se ejecutó contextLoads, se conectó una base ni se ejecutaron scripts de esquema. No hubo ciclo RED de producción.
