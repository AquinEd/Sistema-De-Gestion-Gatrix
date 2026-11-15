# 7A.2 · Finalización concurrente de atenciones

Rama `test/atencion-concurrencia-finalizacion-7a2`, HEAD inicial `4d418d3967231e8c8c28d9846ab1baeacbe080ad`, worktree inicialmente limpio. Auditoría del 15 de noviembre de 2026. Cambios de caracterización y de integración, sin cambios en producción.

## Auditoría de bloqueos y autorización

| Actor vigente | Atención general | Mis atenciones |
|---|---|---|
| Administrador o recepcionista | Pueden finalizar una orden elegible | Acceso denegado |
| Operario | Acceso denegado | Solo su asignación actual y la selección que confirmó |
| Usuario ausente, eliminado o desactivado, o empleado inactivo | Sesión inválida | Sesión inválida. Una confirmación de otra sesión se rechaza antes de consultar la orden |

`AtencionService.finalizarOrden` abre una transacción de escritura, verifica ATENCION y usa solo el ID recibido para recargar la orden mediante `findByIdParaEntrega`. `MisAtencionesService.finalizar` sobrescribe la transacción de lectura de la clase, verifica la identidad confirmada y el cargo persistido, y usa `findPropiaParaFinalizar(id, actor)`. Ambas consultas declaran `PESSIMISTIC_WRITE` sobre la misma entidad. En la ruta del operario se vuelve a verificar el ID de empleado y se compara el record completo `TrabajoAsignado` con el detalle consultado dentro de la transacción.

`finalizarBloqueada` opera bajo la transacción del llamador. Rechaza FINALIZADA, PAGADA y ENTREGADA. Para REGISTRADA y EN_PROCESO exige que el reloj haya alcanzado el ingreso. Asigna FINALIZADA y la fecha de finalización del Clock, y guarda la orden. La entrega, los pagos, el total y los servicios siguen sus flujos independientes. La edición de asignación mediante `guardarOrden` también bloquea por ID y comprueba el estado antes de editar. La asignación es obligatoria; la revocación se representa reasignando a otro operario.

La lectura de usuario y empleado en `AccesoService` ocurre antes de esperar por la orden. No hay bloqueo explícito de identidad ni segunda consulta de permisos tras esa espera. La auditoría respalda el control al entrar en la operación. Una desactivación o cambio de cargo que se confirme durante la espera sigue siendo un riesgo pendiente. El bloqueo de orden tampoco cubre por sí solo cambios independientes en tablas relacionadas.

## Matriz de escenarios

| Escenario | Protección existente | Prueba existente o ampliada | Prueba pendiente | Riesgo |
|---|---|---|---|---|
| Orden elegible y segunda solicitud | Estado y reloj sobre fila recargada, una escritura | FinalizarOrdenTest para ambos estados y MisAtencionesTest para asignación propia | IT A/C, dos usuarios y selección obsoleta | Doble confirmación entre clientes |
| Estado terminal o ingreso futuro | Rechazo antes de modificar la entidad | FinalizarOrdenTest, EntregarOrdenTest | IT A/C para transición a FINALIZADA | Sobrescribir un cambio posterior a la selección |
| Asignación ajena, retirada o detalle distinto | Predicado por empleado, comprobación de propietario y comparación del detalle | MisAtencionesTest incluye resultado vacío sin consulta de detalle ni guardado | IT B con edición y commit concurrentes | Operario finaliza una orden reasignada |
| Permiso y sesión | Recarga de identidad y cargo. Comparación de sesión confirmada para operario | AutorizacionServiciosTest, AccesoServiceTest, MisAtencionesTest, SesionInvalidadaUiTest | Cambio de cargo durante la espera | Ventana entre autorización y escritura |
| Confirmar, cancelar o hacer doble clic | Atención usa finalizando e IDs confirmados. Mis atenciones usa procesando, deshabilita el botón y descarta respuestas de otra vista o sesión | AlertManagerFinalizacionTest, AtencionVistaTest, NavegacionPermisosTest | Competencia entre procesos en IT | La guarda JavaFX solo cubre su vista |
| Resultado y errores en UI | Atención distingue autorización, validación y fallo técnico. Mis atenciones invalida detalle en error y refresca si sigue abierta | AtencionVistaTest, NavegacionPermisosTest, SesionInvalidadaUiTest | Fallo real de BD presentado por JavaFX | Confundir un error con éxito o mostrar detalle antiguo |
| Fallo transaccional | Escritura de estado y fecha en una transacción | Mocks comprueban rechazo sin guardar ni pagar | IT D con fallo tras flush, lectura fresca y reintento | Persistencia parcial o reintento rechazado |

## VALIDADO CON MOCKS

Servicios reales y repositorios simulados verifican reglas y autorización. Las pruebas JavaFX ejercitan controladores, FXML y acciones de confirmación con servicios sustituidos. Las nuevas aserciones caracterizan comportamiento existente. No se observó un defecto de producción de finalización que justificara un ciclo RED–GREEN–REFACTOR.

## PREPARADO PARA POSTGRESQL

`FinalizacionPostgresIT` usa servicios Spring, repositorios JPA, JDBC y transacciones reales. Solo sustituye la sesión de escritorio para representar un usuario por hilo; la autorización sigue consultando las identidades persistidas. Cada caso crea una orden con un servicio de catálogo a través de Atención. La limpieza se limita a su ID generado.

* **A/C**. Administrador y recepcionista intentan finalizar la misma selección inicial. El primero mantiene la transacción abierta hasta observar al segundo esperando. Se exige commit del titular, rechazo de estado del rival y lectura posterior con fecha de finalización, sin entrega ni pago y con un solo detalle.
* **B**. Un administrador edita la asignación por el servicio normal. El operario parte del detalle que leyó antes del cambio y espera el bloqueo. Se exige denegación y se comprueba la nueva asignación con estado EN_PROCESO y fecha de finalización nula.
* **D**. Se inyecta una excepción detrás del servicio, dentro de la misma transacción, después de forzar el flush y comprobar la escritura. Tras el rollback se exige el estado original y se reintenta en otra transacción.

En A/C y B se exige READ COMMITTED, dos PID distintos y confirmación mediante `pg_blocking_pids` antes de liberar al titular. Los límites de espera y de sentencia hacen fallar el caso si la competencia no se observa. Las comprobaciones posteriores se hacen por JDBC fuera de la transacción original.

## NO VALIDADO CON POSTGRESQL REAL

La ejecución de escritura se pospuso expresamente. No se arrancó la aplicación, ejecutaron migraciones ni probaron credenciales. Los casos A–D están preparados; su primer resultado real, el SQL efectivo de Hibernate, la espera y el rollback quedan pendientes.

### Ejecución futura en una base aislada ya autorizada

1. Reservar una instancia exclusiva en `127.0.0.1:55472`, base `atencion_7a2_it`, rol dedicado `atencion_it`, esquema de la aplicación ya preparado y validable por Hibernate. Requiere acceso a las tablas y secuencias usadas por Atención, Finanzas y autorización, dos conexiones simultáneas y visibilidad de sus PID. Habilitar READ COMMITTED. El test no instala el esquema.
2. Proveer exclusivamente registros sintéticos. Usuarios y empleados activos con los mismos IDs: 1 administrador, 2 recepcionista, 3 operario. Empleado 4 operario activo. Cliente 1 con DNI sintético 12345678 y vehículo 1 propio con placa TST-001 única. Servicio 1 activo con precio y duración positivos. La secuencia de órdenes debe admitir nuevas filas.
3. Con JDK 21 y el secreto dedicado `GATRIX_ATENCION_IT_PASSWORD` ya suministrado en el entorno del proceso, ejecutar el bloque siguiente. El perfil de prueba fija el destino y el rol, desactiva inicialización SQL y valida el esquema. El test coteja URL, base y usuario antes de la primera escritura. Usar un proceso exclusivo sin sustituciones externas del datasource.
4. Conservar el informe Surefire de esa ejecución por separado. Si falta un requisito, mantener la prueba desactivada.

```powershell
$env:GATRIX_ATENCION_IT = 'aislado'
try {
    ./mvnw.cmd test '-Dtest=FinalizacionPostgresIT'
} finally {
    Remove-Item Env:GATRIX_ATENCION_IT
}
```

## Registro de ejecución sin datasource

Wrapper 3.9.16, Eclipse Adoptium 21.0.12.1, Windows. El primer intento dentro del sandbox quedó sin salida; se verificó el JDK explícito con el wrapper y se usó Maven offline.

| Comando o selección | Resultado observado |
|---|---|
| `./mvnw.cmd -v` | Maven 3.9.16, Java 21.0.12.1 |
| `./mvnw.cmd -o compile test '-Dtest=*Atencion*Test,FinalizarOrdenTest,EntregarOrdenTest,*Autorizacion*Test,AccesoServiceTest,AlertManagerFinalizacionTest,NavegacionPermisosTest,*Sesion*Test'` | 270 casos, 268 aprobados, 2 condicionados al JAR; 0 fallos y 0 errores |
| `./mvnw.cmd -o test '-Dtest=*Test,!SistemaGatrixApplicationTests'` | 586 casos, 581 aprobados, 5 condicionados al JAR; 0 fallos y 0 errores |
| `./mvnw.cmd -o package '-DskipTests'` | Compilación de las 63 fuentes de prueba incluida la IT final; JAR generado |
| Cinco pruebas de recursos con el JAR anterior | 5 aprobadas, 0 omitidas, 0 errores |
| `git diff --check` | Sin errores de espacios |

Repetición de las cinco comprobaciones condicionadas:

```powershell
./mvnw.cmd -o test '-Dtest=AtencionVistaTest#recursosEmpaquetadosConFabricaSpring,NavegacionPermisosTest#misAtencionesCargaRecursosRelativosDesdeJar,AlmacenUxFiltrosTest#fxmlIncluidoYCssCarganDesdeJarConFabricaSpring,ClientesVehiculosTest#recursosCarganDesdeJar,BusquedaClienteFormTest#formularioYCssCarganDesdeJarConSpring' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
```

Las selecciones se solapan. Los 586 casos de la regresión sin datasource quedaron cubiertos entre las dos ejecuciones correspondientes. Se excluyeron el contexto con datasource y las IT PostgreSQL de inventario y finalización. Se conservaron las capturas históricas que la regresión JavaFX regenera durante la ejecución.
