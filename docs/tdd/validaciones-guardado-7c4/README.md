> NOTA HISTÓRICA 7D.2: las rutas antiguas de scripts citadas aquí se retiraron del árbol actual.

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.
> Se recuperan con `git show a3e1b60:RUTA`. Este informe conserva resultados de su etapa;
> sus comandos ya no son instrucciones de instalación vigentes. Consultar el README principal
> para los dos SQL académicos actuales. No existe actualización automatizada de bases antiguas.

# 7C.4 — Validaciones y errores posteriores al guardado

## 1. Auditoría inicial

17 de noviembre de 2026, `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`.
Rama obligatoria `fix/validaciones-guardado-7c4`, HEAD inicial
`630d9f9c855a5ebd09fdf527de0a844002bf2a11`, worktree inicialmente limpio.
Se comprobaron ubicación, `git worktree list`, rama, HEAD y `git status --short`.
No se creó otra rama, ni se hizo commit/push.

Se leyeron AGENTS.md y los README de 4A, 4B, 4D, 7C.1, 7C.2 y 7C.3.
Se inspeccionaron los cinco formularios, los módulos Almacén, Atención, Empleados
y Finanzas, ProductoService, AtencionService y sus sobrecargas, EmpleadoService,
EmpleadoGestionService, PagoService, repositorios, mapeos y pruebas existentes.
También ValidationUtils, FormValidationSession, AlertManager, AlmacenAvisos,
DialogManager, DescarteFormulario, AccesoService y los límites SQL V4.6.

Los límites siguientes describen `scripts/db/v4.6/01_creacion_desde_cero.sql`
y sus fragmentos compartidos de restricciones, NOT NULL y funciones/triggers.
No acreditan instalación en ninguna base. No se usó datasource, PostgreSQL real,
configuración local de credenciales ni scripts/migraciones.

Las matrices iniciales se presentaron en la conversación **antes de editar producción**.
Las siguientes conservan el estado previo y explican las decisiones finales.

## 2. Matriz A — Validaciones

| Campo | JavaFX previo | Servicio previo | SQL versionado | Diferencia detectada | Riesgo real | Cambio final |
|---|---|---|---|---|---|---|
| Producto.nombre | Obligatorio, strip, ≤120 | Obligatorio, trim, sin máximo | VARCHAR(120) NOT NULL | Llamada directa omite máximo | Error de persistencia en vez de rechazo de campo | Máximo 120 en servicio |
| Producto.categoria | Selección no blanca, ≤60 | Obligatorio, trim, ≤60 | VARCHAR(60) NOT NULL | Limpieza previa distinta, sin nueva brecha de escritura | Protegido por servicio | Caracterización, sin nueva normalización |
| Producto.proveedor | Opcional, strip, ≤120 | Opcional, trim, ≤120 | VARCHAR(120), nullable | Sin brecha de tamaño persistido | Protegido | Sin cambio |
| Producto.costo | No negativo, hasta 10 enteros/2 decimales | Solo no negativo | NUMERIC(12,2), NOT NULL, CHECK ≥0 | Falta representabilidad exacta | Desborde o redondeo silencioso de entrada directa | Representación exacta, sin alterar valor |
| Producto.stock/minimo | int ≥0, stock inicial solo alta | int ≥0; edición bloquea y conserva saldo | INTEGER NOT NULL, CHECK ≥0 | No demostrada | Reglas presentes | Conservadas |
| Movimiento.motivo | Opcional, ≤250 antes de strip | Opcional, sin máximo antes de trim | VARCHAR(250) | Máximo solo UI | Stock ya modificado en memoria antes de rechazo SQL | Máximo del texto persistible antes de bloquear/escribir |
| Movimiento.tipo/producto/cantidad | Selecciones y entero positivo | ID existente, bloqueo pesimista, tipo, cantidad >0, saldo y desbordamiento | FK, enum por CHECK, INTEGER >0 | No demostrada | Protegido | Conservado |
| Atención.cliente/marca | Obligatorio; marca contiene letra, sin máximos locales | Máximos 150/50 | VARCHAR(150)/VARCHAR(50) NOT NULL | UI avisa solo por servicio | Error tardío evitable | Límites locales; servicio existente conservado |
| Atención.documento | DNI/RUC por máscara; CE ≤15 por máscara | Formato por tipo; CE no tenía máximo | VARCHAR(15) NOT NULL, CHECK por tipo, UNIQUE | Servicio directo admite CE >15 | Error de persistencia | Máximo 15 en servicio |
| Atención.telefono | Formato 9 dígitos con 9 inicial | Validaba formato solo si no vacío | VARCHAR(15) NOT NULL; CHECK ^9[0-9]{8}$ | Servicio admite null/vacío | NULL en escritura de cliente nuevo | Exigir regla existente también en servicio |
| Atención.correo | Opcional, formato como advertencia | Sin máximo | VARCHAR(100), nullable | Tamaño sin proteger | Error SQL | Máximo 100 local/servicio; advertencia de formato conservada |
| Atención.modelo | Opcional | Sin máximo | VARCHAR(50), nullable | Tamaño sin proteger | Error SQL | Máximo 50 local/servicio |
| Atención.color/tipoVehiculo | Opcionales; color con advertencia de letras | Sin máximos | VARCHAR(30), nullable | Tamaño sin proteger | Error SQL | Máximo 30 local/servicio, sin endurecer formato |
| Atención.observaciones | Opcional, sin máximo | ≤250 tras trim | VARCHAR(250), nullable | UI incompleta | Error tardío | Máximo local 250 |
| Atención.total | Calculado del catálogo | Suma de precios recargados ≥0; exige total >0 | NUMERIC(10,2), CHECK ≥0; detalle precio NUMERIC(10,2), cantidad SMALLINT >0 | Suma de varios precios válidos puede exceder 8 enteros | Orden rechazada por desborde después de preparar datos | Validar total antes de escribir cliente, vehículo, orden o detalles |
| Atención.fechas | Formato y estimación ≥ ingreso; Clock; conservación en edición | Clock, estimación/estados, precisión histórica | TIMESTAMP, CHECK estimación/finalización/entrega; INSERT rechaza ingreso anterior a CURRENT_TIMESTAMP−1 minuto | Alta directa no anticipaba el trigger | Rechazo SQL tardío | Mismo margen con Clock solo en alta; edición histórica conservada |
| Empleado.nombres/apellidos/DNI/cargo | Obligatorios; 80; DNI ASCII 8 y máscara 7C.1 | Obligatorios; 80; DNI 8; cargo y unicidad | 80/80/8, NOT NULL, UNIQUE DNI, CHECK cargo/DNI | No demostrada | Protegido | Reglas y máscara intactas |
| Empleado.cuenta/usuario/clave | Cuenta opcional; usuario 4–30; clave nueva ≥8 no blanca; vacía conserva existente | Reglas mínimas, encode después de save de empleado, unicidad, restricciones propias de actor | Usuario VARCHAR(30), hash VARCHAR(255), NOT NULL y UNIQUE; encoder BCrypt configurado admite 72 bytes UTF-8 para claves nuevas | UI no anticipaba límite real del encoder; rechazo tardío en inglés | Se llegaba a save antes del rechazo esperado; transacción debía revertir | Validación compartida de 72 bytes antes de escribir y en UI; sin truncar, sin alterar hash ni clave vacía |
| Pago.referencia/método/importe | Delegación al servicio; importe de lectura | Referencia opcional ≤30, recarga método/orden, FINALIZADA, total positivo, ausencia de pago; total recargado | Referencia VARCHAR(30), monto NUMERIC(10,2)>0, FK, UNIQUE orden | No brecha real demostrada de límite: total ya viene de fila NUMERIC(10,2) | Mock con total imposible no prueba defecto del servicio | PagoService intacto; caracterizaciones existentes conservadas |

No se truncan cadenas. Se conservan trim/strip y máscaras existentes. La comprobación
decimal usa un valor derivado para determinar representabilidad y guarda el
BigDecimal original: acepta `1.2300`, `1E+9` o el máximo exacto de Producto;
rechaza `1.001` y `10000000000.00`. No usa setScale para redondear datos.

## 3. Matriz B — Servicios y callbacks

| Formulario | Método de servicio | Frontera efectiva | Acción posterior al éxito | Captura previa | Falso fallo | Reintento duplicado previo | Cobertura previa |
|---|---|---|---|---|---|---|---|
| Producto | guardarProducto | Jakarta Transactional REQUIRED mediante proxy Spring | alGuardar → Almacen.actualizar; cerrar | Refresco ya separado, finally cerrar | Ya comunicaba guardado | Reentrada durante callback/aviso sin guardia | ProductoServiceTest, AlmacenFormValidationTest, descarte |
| Movimiento | registrarMovimiento | Jakarta Transactional REQUIRED; stock/historial en una transacción | alGuardar → Almacen.actualizar; cerrar | Callback en el mismo try de escritura | Sí | Nueva ENTRADA/SALIDA/AJUSTE desde formulario aún abierto | Servicio stock y FXML Almacén |
| Atención | guardarOrden, sobrecargas públicas | Jakarta Transactional REQUIRED; entrada externa interceptada, delegaciones internas comparten transacción | onSaved → Atencion.actualizar; cerrar | Callback dentro de captura de guardado | Sí | Alta puede repetirse; edición puede repetirse | Estimación, clientes, vehículo, estados, FXML, descarte |
| Empleado | EmpleadoGestionService.guardarEmpleado | Spring Transactional REQUIRED; empleado/cuenta juntos | despuesGuardar → Empleados.actualizar; cerrar | Callback dentro de captura de guardado | Sí | Nuevo intento, aunque DNI único puede rechazar duplicado | DNI, clave, máscara, descarte y formularios |
| Pago | registrarPago | Spring Transactional REQUIRED; pago/estado de orden juntos | registrado=true, cerrar/liberar, done → Finanzas.actualizar | Callback fuera de captura, excepción escapaba | No falso fallo local; faltaba aviso controlado | Ya bloqueado por 7C.3 | PagoCicloVidaTest, PagoServiceCaracterizacionTest, Finanzas |

Los callbacks reales inspeccionados son de lectura/presentación. No se agregó
persistencia a ninguno. No hay transacción declarada en controladores ni en el
camino de apertura JavaFX. Los servicios son beans inyectados; no se construyen
directamente en producción. Las instancias directas de pruebas unitarias no
pretenden demostrar commit.

## 4. Defectos reproducidos y caracterizaciones

- Excesos de nombre/costo de Producto y motivo de Movimiento no rechazados por servicio.
- CE largo, teléfono vacío, opcionales largos, ingreso anterior al margen SQL y
  suma fuera de columna admitidos por Atención antes de escribir.
- Refresco fallido presentado como rechazo de guardado en Movimiento, Atención y Empleado.
- Excepción sin tratar del callback de Pago; la protección contra duplicación de 7C.3 ya funcionaba.
- Reentrada durante callback ejecutaba dos escrituras en Producto, Movimiento, Atención y Empleado.
- Una transacción exterior permitía llegar al callback sin commit confirmado.
- Mensaje técnico no orientaba a verificar el registro ante commit incierto.
- Siete campos largos de Atención llegaban al servicio en vez de bloquearse localmente.
- Opcionales programáticamente nulos en Atención fallaban al ejecutar getText().trim()
  antes del servicio. Se reutiliza DescarteFormulario.texto para representar el campo vacío.

Caracterizaciones: límites ya presentes de nombres/marca/observaciones de Atención,
motivo nulo/250, representación exacta y límites válidos, conservación de datos y
ausencia de callback ante rechazo, separación de Producto y bloqueo previo de Pago.
- BCrypt rechazaba claves nuevas de más de 72 bytes UTF-8 después de invocar save
  de empleado. La UI las aceptaba; se anticipa el límite real del encoder. No se
  afirma que aquel save se hubiera confirmado: el servicio era transaccional.
- Producto y Movimiento no delegaban autorización envuelta en IllegalArgumentException
  antes de mostrar una advertencia de datos. Atención, Empleado y Pago sí lo hacían.

No se atribuye a PagoService un defecto de precisión reproducible con filas válidas.

## 5. Evidencia RED

Producción permanecía idéntica a HEAD al ejecutar la primera selección:

```text
LimitesGuardadoServiceTest + GuardadoFormularioTest originales:
Tests run: 51, Failures: 35, Errors: 0, Skipped: 0
Movimiento/Atención/Empleado: el Stage seguía visible tras refresco fallido.
Pago: escapaba IllegalArgumentException del callback.
Reentrada: expected 1 escritura, actual 2 (cuatro formularios).
Servicio: Expected IllegalArgumentException, but nothing was thrown.
```

Dos de esos fallos eran defensas de Pago frente a un total imposible introducido
por el mock del repositorio. Se descartaron al revisar el contrato de lectura SQL:
**no se contabilizan como defectos reales ni se conservó el cambio de PagoService**.
Las dos pruebas de catálogo de Atención fuera de contrato ejercitan defensivamente
la validación del total; la prueba de suma usa dos precios individualmente válidos.

Segundo RED, con el bloque local de longitudes de Atención todavía sin modificar:
`GuardadoFormularioTest#atencionRechazaLongitudLocalAntesDeInvocarServicio`:
**7 pruebas, 7 fallos, 0 errores**, escritura simulada invocada una vez en cada caso.

La ampliación focalizada registró **206 pruebas, 1 fallo, 0 errores, 1 omitida**:
el caso de opcionales nulos no llegaba al servicio por NullPointerException.
El bloque que producía ese fallo era preexistente. Se corrigió y se repitió.

RED de contraseña: **13 pruebas, 4 fallos, 0 errores, 0 omitidas** en
`target/red-clave-7c4.log`. Las dos pruebas JavaFX invocaban el servicio con 73
bytes ASCII o 74 bytes multibyte; las dos del servicio detectaban save de empleado
antes del rechazo del encoder real. Las nueve restantes caracterizaban los contratos
válidos, incluidos 72 bytes ASCII/UTF-8 sin truncamiento.
Fuente comprobada: `SecurityConfig.passwordEncoder()` y código local de
`spring-security-crypto-7.1.1-sources.jar`, método BCrypt.hashpw: getBytes(UTF_8),
rechazo si longitud >72 para nuevas claves. No se dedujo el límite desde VARCHAR(255).

RED de autorización envuelta: **5 pruebas, 2 fallos, 0 errores, 0 omitidas**,
`target/red-autorizacion-7c4.log`: faltaba invocar Navigator.tratarAutorizacion en
Producto/Movimiento; los otros tres fueron caracterización.

Logs íntegros locales: `target/red-7c4.log`, `target/red-ui-7c4.log`,
`target/focal-7c4.log`. Resúmenes depurados versionados en `ejecuciones.log`.
Los números de las distintas ejecuciones se superponen; no se suman como cobertura única.

## 6. Correcciones implementadas

ProductoService, AtencionService y EmpleadoGestionService incorporan los límites demostrados antes de las
escrituras. Stock, bloqueos, reglas de estado, actor, histórico de operario y fechas
de edición conservan sus contratos. No se modifica ninguna anotación transaccional.

Los formularios tienen guardia de reentrada y estado terminal después del éxito.
Producto conserva su separación previa. Movimiento, Atención y Empleado separan el
try de servicio del try de callback. Pago conserva cierre/liberación previos al
refresco y captura su fallo con aviso asociado a la ventana propietaria.

Las utilidades pequeñas tienen responsabilidades concretas:

- `LimitesDatos`: longitud tras la limpieza ya existente y representabilidad decimal
  sin alterar el valor; también capacidad del BCrypt configurado en bytes UTF-8.
  Compartida por los servicios afectados y las comprobaciones locales.
- `GuardadoFormulario`: exige ausencia de transacción exterior y centraliza el texto
  prudente para resultado no confirmado en los cinco formularios. No ejecuta callbacks,
  no crea transacciones y no es una arquitectura de resultados/eventos.
- `DescarteFormulario.marcarGuardado`: marca el registro ya existente antes del aviso,
  para que Cancelar o cierre externo durante el diálogo modal no pregunten por descarte.
  No añade listeners; WINDOW_HIDDEN retira el registro como antes.

## 7. Evidencia GREEN y refactor

GREEN inicial: **51/51**, cero fallos/errores/omitidas.
Focalizada corregida: **206 pruebas, cero fallos/errores, 1 omitida** (JAR aún sin propiedad).
Incluye servicios, FXML real, 7C.1/7C.2/7C.3 y confirmaciones 4D.
Refactor previo a contraseña: **237/237**, incluyendo JAR y correcciones de fixtures.
GREEN de contraseña: **13/13**, cero fallos/errores/omitidas.
Focalizada final: **250/250**, cero fallos/errores/omitidas, después del refactor
de estado cerrado y delegación de autorización envuelta.

Una primera compilación intermedia falló por omitir @Slf4j en cuatro controladores;
se corrigió y se repitió. No se contabiliza como RED del producto.
El primer Wrapper sin variables de entorno quedó sin salida y se canceló;
con JAVA_HOME/MAVEN_USER_HOME explícitos verificó Temurin 21.0.12.1 y Maven 3.9.16.
Python del alias WindowsApps no se pudo ejecutar; las ediciones se realizaron con
apply_patch y lectura/escritura .NET. No se instalaron herramientas ni dependencias.

| Verificación final | Resultado real |
|---|---|
| Focalizadas finales, servicios/UI/proxies/7C/4D | 250/250, cero fallos, errores u omitidas |
| Compilación y empaquetado Java 21 | BUILD SUCCESS; tests ejecutados por separado |
| Regresión final sin datasource y con propiedades JAR | 807/807, cero fallos, errores u omitidas |
| Carga de los cinco formularios/CSS desde JAR | Incluida en las 807; también IT de Pago, Finanzas y Empleados |
| git diff --check | Sin incidencias |
| Capturas históricas | Cuatro salidas regeneradas restauradas; 164 hashes verificados |

Logs locales finales: `target/focal-final-7c4.log`, `target/package-final-7c4.log`,
`target/regresion-final-7c4.log`. El JAR final es
`target/sistemaGatrix-0.0.1-SNAPSHOT.jar`. No se arrancó el ejecutable con datasource.

## 8. Error posterior al éxito

Solo el retorno satisfactorio de la llamada al bean transaccional, sin transacción
exterior, habilita el estado registrado. Se marca ANTES de callback o aviso modal.
El callback se ejecuta una vez. Si falla, el mensaje afirma que los datos se guardaron
y que la vista no pudo actualizarse, e indica usar Refrescar. Después cierra directamente.
Pago conserva el orden de 7C.3: primero cierra/libera y luego refresca, usando el owner
para el aviso. No se añade una confirmación final nueva a Pago.

Una acción tardía o reentrante de Guardar no repite la escritura. Los controles de
cierre/navegación no quedan deshabilitados. Antes del éxito, un rechazo del servicio
conserva ventana y textos, no llama al callback y permite corregir/reintentar.
Las sesiones de validación siguen cerrándose en WINDOW_HIDDEN; los callbacks retenidos
se liberan al cerrar y Atención mantiene su limpieza de tareas y atajos.

Los errores de autorización del servicio o callback se delegan a
Navigator.tratarAutorizacion. No se presenta además un error de escritura o aviso de
refresco si autorización ya los trató. Se conservan las pruebas reales de sesión/permisos.

## 9. Commit incierto y proxies

`GuardadoFormulario.exigirSinTransaccion` rechaza una entrada desde una transacción
exterior ANTES de escribir; los REQUIRED de servicio permanecen iguales. No se confunde
save/saveAndFlush con commit. FronteraGuardadoTest construye un contexto Spring con
@EnableTransactionManagement, bean ProductoService real y gestor transaccional sintético:
comprueba proxy, actividad durante save, commit anterior al retorno, propagación de
excepción de commit y atributos REQUIRED de todas las entradas públicas inspeccionadas.

Ante fallo técnico sin retorno confirmado, la UI dice «No se pudo confirmar… Verifica
el registro en el módulo antes de repetir la operación». No afirma ni éxito ni rollback.
Conserva los datos, no llama al callback y no reintenta automáticamente. El usuario debe
cerrar, consultar el módulo y verificar antes de un nuevo intento manual. No se implementa
idempotencia ni reconciliación remota del resultado incierto en esta etapa.

El gestor sintético prueba semántica de proxy y orden de llamadas; **no prueba durabilidad,
rollback, bloqueos ni respuesta a pérdida de conexión de PostgreSQL real**.

## 10. Pruebas focalizadas y comandos

Todas las ejecuciones usan Java 21, Wrapper y caché local offline:

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:Path="$env:JAVA_HOME/bin;$env:Path"
$env:MAVEN_USER_HOME="$env:USERPROFILE/.m2"
$agente='-DargLine=-javaagent:C:/Users/Eduardo/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar'
./mvnw.cmd -v
./mvnw.cmd -o test $agente '-Dtest=LimitesGuardadoServiceTest,GuardadoFormularioTest'
./mvnw.cmd -o test $agente '-Dtest=GuardadoFormularioTest#atencionRechazaLongitudLocalAntesDeInvocarServicio'
./mvnw.cmd -o test $agente '-Dtest=EmpleadoClaveTest,GuardadoFormularioTest#empleadoBloqueaClaveSobreLimiteRealDelEncoder+empleadoAdmiteClaveEnLimiteDelEncoder'
./mvnw.cmd -o test $agente '-Dtest=GuardadoFormularioTest#autorizacionEnvueltaEnErrorDeServicioSeDelegaPrimero'
./mvnw.cmd -o test $agente '-Dtest=LimitesGuardadoServiceTest,FronteraGuardadoTest,GuardadoFormularioTest,ProductoServiceTest,EstimacionAtencionServiceTest,PagoServiceCaracterizacionTest,EmpleadoDniTest,EmpleadoClaveTest,AlmacenFormValidationTest,EmpleadoMascarasTest,DescarteEmpleadoTest,EstimacionAtencionFormTest,PagoCicloVidaTest,AlertManagerFinalizacionTest'
./mvnw.cmd -o compile package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests,EmpleadoMascarasJarIT,EmpleadosFiltrosJarIT,PagoJarIT,FinanzasJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

GuardadoFormularioTest carga FXML real mediante fábrica Spring con servicios simulados.
Prueba valores límite, opcionales nulos/vacíos, callback IllegalArgumentException y
RuntimeException, una escritura, segundo intento, reentrada, cierre externo durante
aviso sin descarte, error de servicio con conservación/corrección, commit incierto,
transacción exterior, autorización delegada y carga de los cinco formularios desde JAR.
Las pruebas existentes aportan aperturas consecutivas, timers, listeners, máscaras y atajos.

## 11. Regresión

La selección amplia excluye el contexto que requiere datasource y no selecciona IT de
PostgreSQL. Incluye stock/movimientos, Atención, Empleados, Pago, comprobantes Word y
publicación posterior al commit de 7B.2, histórico 7B.3, permisos/sesión, filtros,
selección, navegación, 4D y 7C.1–7C.3. Las propiedades JAR habilitan las cargas de recursos.
Los controladores se ejecutan desde classpath de pruebas; no es un arranque del JAR con BD.

Primera regresión amplia intermedia: **796 pruebas, 3 fallos, 7 errores, 0 omitidas**.
Se diagnosticaron tres fixtures de Atención: teléfono nulo/vacío para escribir cliente,
y mezcla de Clock UTC con LocalDateTime.now local. AtencionClientePersistenciaTest
usa ahora Clock fijo de Lima también al preparar ingreso; AtencionEdicionTest y
AtencionOperarioHistoricoTest aportan teléfono sintético válido. También se corrige
el teléfono del caso de placa cambiada para que llegue a la validación que pretende
ejercitar. No se suprime ni debilita ninguna aserción de identidad, ficha, operario,
autorización o fallo de detalles. Las pruebas temporales específicas siguen comprobando
que la edición conserva las fechas históricas y su precisión.

Se respaldaron las **164 imágenes PNG versionadas** antes de la regresión amplia,
con SHA-256 en `target/snapshots-previos-7c4/manifest.json`. Se restauran únicamente
salidas generadas por las pruebas que difieran de ese respaldo inicialmente limpio.
No se sobrescriben cambios ajenos ni se altera evidencia histórica.

## 12. Límites y riesgos residuales

- No se acredita estado de una BD concreta ni instalación de índices/triggers.
- La regla temporal anticipa el margen existente con Clock de aplicación. Diferencias
  de reloj o latencia respecto de CURRENT_TIMESTAMP siguen pudiendo producir rechazo SQL;
  no se modifica el ingreso para compensarlo ni se alteran fechas históricas.
- Un resultado de commit incierto exige verificación manual; no hay reintento automático.
- La unicidad de pago por orden sigue dependiendo de las reglas e índice existentes;
  la guardia UI no sustituye restricciones ni resuelve concurrencia entre ventanas/clientes.
- Un refresco puede haber actualizado parcialmente una vista antes de fallar; se comunica
  la necesidad de refrescar. No se restaura un snapshot visual ni se vuelve a escribir.
- Se conservan las diferencias preexistentes de trim/strip y normalización de duplicados
  de Producto. Se conservan reglas de nombres y formatos opcionales; el máximo de clave
  anticipa exclusivamente el encoder configurado.
- Los 72 bytes reflejan BCrypt actual; sustituir el encoder exige revisar esa comprobación.
- No se resuelven sobrescritura de catálogo entre formularios obsoletos, consulta percibida
  durante alerta, ni filtros históricos de Atención.
- Los logs nuevos indican operación y tipo de excepción, sin mensaje arbitrario, SQL,
  documentos, contraseña, hash o valores de campos. Los rechazos esperados no se registran
  como errores críticos. No se añade dependencia ni se cambia el sistema de logging.

## 13. Comprobaciones manuales pendientes

En una ejecución interactiva autorizada, revisar alta/edición habitual, corrección tras
error, Cancelar/solicitud de cierre, escala/foco, percepción del aviso de guardado con
refresco fallido, Refrescar posterior y consulta antes de repetir un resultado incierto.
Verificar carga de históricos, permisos caducados y aperturas consecutivas. No se afirma
haber ejecutado estas comprobaciones humanas ni escrito datos reales. Las ventanas
JUnit pertenecen a automatización JavaFX con fixtures sintéticos.

## 14. Archivos y estado Git

Producción: cinco controladores de formularios; ProductoService, AtencionService y EmpleadoGestionService;
DescarteFormulario; nuevas utilidades GuardadoFormulario y LimitesDatos.
Pruebas: nuevas GuardadoFormularioTest, LimitesGuardadoServiceTest y FronteraGuardadoTest;
AlmacenFormValidationTest y PagoCicloVidaTest ajustan únicamente el mensaje técnico esperado;
EmpleadoClaveTest incorpora el encoder real; tres fixtures de Atención se adaptan al
contrato SQL y Clock que ahora se valida explícitamente.
Documentación: este README y ejecuciones.log.

Listado de archivos de código (rutas relativas a la raíz):

```text
src/main/java/com/gatrix/sistemaGatrix/controller/formularios/AtencionFormController.java
src/main/java/com/gatrix/sistemaGatrix/controller/formularios/EmpleadoFormController.java
src/main/java/com/gatrix/sistemaGatrix/controller/formularios/MovimientoInventarioController.java
src/main/java/com/gatrix/sistemaGatrix/controller/formularios/PagoFormController.java
src/main/java/com/gatrix/sistemaGatrix/controller/formularios/ProductoFormController.java
src/main/java/com/gatrix/sistemaGatrix/model/service/AtencionService.java
src/main/java/com/gatrix/sistemaGatrix/model/service/EmpleadoGestionService.java
src/main/java/com/gatrix/sistemaGatrix/model/service/ProductoService.java
src/main/java/com/gatrix/sistemaGatrix/util/dialog/DescarteFormulario.java
src/main/java/com/gatrix/sistemaGatrix/util/dialog/GuardadoFormulario.java (nuevo)
src/main/java/com/gatrix/sistemaGatrix/util/validation/LimitesDatos.java (nuevo)
src/test/java/com/gatrix/sistemaGatrix/controller/AlmacenFormValidationTest.java
src/test/java/com/gatrix/sistemaGatrix/controller/GuardadoFormularioTest.java (nuevo)
src/test/java/com/gatrix/sistemaGatrix/controller/PagoCicloVidaTest.java
src/test/java/com/gatrix/sistemaGatrix/model/service/AtencionClientePersistenciaTest.java
src/test/java/com/gatrix/sistemaGatrix/model/service/AtencionEdicionTest.java
src/test/java/com/gatrix/sistemaGatrix/model/service/AtencionOperarioHistoricoTest.java
src/test/java/com/gatrix/sistemaGatrix/model/service/EmpleadoClaveTest.java
src/test/java/com/gatrix/sistemaGatrix/model/service/FronteraGuardadoTest.java (nuevo)
src/test/java/com/gatrix/sistemaGatrix/model/service/LimitesGuardadoServiceTest.java (nuevo)
```

PagoService queda idéntico a HEAD. Entidades, repositorios,
SQL/migraciones, FXML/CSS, arquitectura Spring, plantillas Word y CSV no cambian.
Estado final: misma rama `fix/validaciones-guardado-7c4`, mismo HEAD
`630d9f9c855a5ebd09fdf527de0a844002bf2a11`. **15 archivos versionados modificados
y 7 archivos nuevos**, todos sin staging; índice vacío. Las cuatro capturas regeneradas
quedaron idénticas al respaldo inicial por SHA-256. Sin commit, push, otra rama,
PostgreSQL real ni ejecución de scripts. Preparado para revisión manual.

## Correcciones posteriores a aceptación manual

### Auditoría y resultados manuales originales — 18/11/2026

Esta continuación conserva íntegramente las evidencias anteriores de 250 y 807 pruebas.
Son resultados del cierre automatizado del 17/11, no una aceptación manual de los cambios
que siguen. La revisión manual informó:

- Producto permitía introducir más de 120 caracteres y se observó un registro aparentemente
  exitoso de ese nombre. El arranque fue desde el IDE; el texto no tenía espacios extremos
  y contenía más de doce repeticiones de `asdjkadjka`.
- Modelo admitía más de 50 caracteres y Tipo de vehículo más de 30 durante la edición.
- Color respetaba el límite de 30 al validar el guardado; se pidió conservarlo.
- Los tres botones del encabezado de Finanzas quedaban demasiado próximos al título.

Se volvió a comprobar ruta, rama, HEAD, estado Git y AGENTS.md. La rama sigue siendo
`fix/validaciones-guardado-7c4`, HEAD `630d9f9c855a5ebd09fdf527de0a844002bf2a11`.
Al comenzar había **16 archivos versionados modificados y 7 nuevos**: además de la entrega
anterior, Finanzas.fxml ya tenía cambios locales (formato Scene Builder y otros atributos).
Se respaldaron esos archivos antes de editar y se conserva todo lo ajeno al encabezado.
No se cambió la configuración del IDE ni se abrió una base de datos.

| Campo/sección | Causa comprobada en código previo a esta continuación | Corrección localizada |
|---|---|---|
| Producto.nombre | TextField sin filtro de longitud; validateAll y guardarProducto ya rechazaban el nombre normalizado excesivo | Filtro para editar/pegar y pruebas con FXML, controlador, servicio y proxy reales |
| Vehículo.modelo | TextField sin filtro; máximo 50 ya validado al guardar y en servicio | TextFormatter de máximo 50 con precarga histórica explícita |
| Vehículo.tipoVehiculo | TextField, no ComboBox; sin filtro, máximo 30 ya validado al guardar y en servicio | Mismo patrón para 30 |
| Vehículo.color | Sin TextFormatter; máximo 30 en validación de guardado y servicio, advertencia de contenido opcional | Sin cambio de producción; caracterización 30/31 |
| Finanzas | FlowPane plano con hgap=12: el espacio entre título y acciones no crecía al ensanchar | HBox con Region flexible y grupo de acciones alineado a la derecha |

### Investigación del guardado de Producto

**Se demuestra la falta de límite durante la edición. No se ha podido reproducir el
guardado de un nombre normalizado de más de 120 en el código auditado.** No se atribuye
el incidente a un artefacto antiguo, una rama diferente o a PostgreSQL sin evidencia.

La búsqueda de consumidores encontró una sola entrada de catálogo:
AlmacenController.nuevo/editar → DialogManager → producto-form.fxml →
ProductoFormController.guardar → ProductoService.guardarProducto. No hay sobrecarga
alternativa para guardar catálogo. El otro save de ProductoService corresponde al stock
de un movimiento; no copia ni cambia el nombre del catálogo.

El formulario usa `nombre.getText().strip()` tanto al validar como al preparar el dato.
El servicio comprueba nombre obligatorio, aplica su trim existente y llama a
LimitesDatos.longitud(nombre, 120, ...) antes de duplicados, bloqueo y saveAndFlush.
La entidad y el SQL V4.6 declaran VARCHAR(120) NOT NULL. El conteo Java existente es
String.length; para el texto ASCII de la aceptación no hay diferencia con conteo de
caracteres, trim, strip ni longitud SQL. Doce repeticiones del bloque son 120 y trece,
130. La confirmación del usuario de más de doce repeticiones se conserva; no se descarta
su observación por una suposición sobre cómo contó.

Antes de recompilar se contrastaron las tres clases relevantes del JAR disponible con
target/classes. Sus SHA-256 coincidían:

```text
ProductoService:        15DA4BC19AB517AC968D05445956D7A9BF66890C71D1593D587792B755F0792F
ProductoFormController: 35EE00F2714C7CB310E4605817D75DCAD33C86D55C963ECAEDDD6CA2B70BA558
LimitesDatos:           6B585700F68A2DF177F079C7E942B1C3FEDEAE40E4F702F096D0C02D4A33C285
```

El JAR tenía fecha 17/11 18:26:38 y ProductoService.class 17/11 18:35:03, pero los
bytes coincidían. javap sobre la clase extraída del JAR confirmó la llamada a longitud
con constante 120 anterior a saveAndFlush. La configuración local del IDE identifica
el módulo sistemaGatrix y la clase principal SistemaGatrixApplication de este proyecto.
No había JVM de la aplicación activa al consultar jps, por lo que no se puede reconstruir
el classloader que atendió aquella aceptación. CIM no estaba disponible; no se solicitó
escalación ni se inspeccionaron argumentos potencialmente sensibles de otros procesos.

ProductoFlujoLimitesTest utiliza el **botón real del FXML, controlador y servicio reales,
con proxy Spring real**. Solo repositorios, autorización y gestor transaccional son
sintéticos. Ya en la versión previa al nuevo filtro pasaban sus seis caracterizaciones:
alta/edición con 120 se guardan una vez; 121 y 130 sin espacios no invocan el repositorio;
las llamadas directas al servicio también los rechazan. Se omite intencionalmente el
TextFormatter en los casos de rechazo para probar las defensas de guardar por separado.
Un texto visible de 122 con dos espacios extremos produce 120 después de la limpieza
existente; esto se caracteriza sin presentarlo como dato persistido excesivo.

El artefacto final tiene además pruebas que comparan sus bytes de ProductoService,
ProductoFormController, ValidationUtils y LimitesDatos con las clases ejecutadas, y
repiten el flujo con el FXML del JAR. Esto evita declarar comprobado el JAR basándose
solo en un FXMLLoader que en realidad usa controladores distintos del classpath de pruebas.
No demuestra durabilidad de PostgreSQL ni la longitud de la fila observada manualmente.

La discrepancia del guardado anterior queda **pendiente de contraste en la nueva aceptación**;
no hay una base de prueba autorizada disponible en esta tarea para medir aquella fila.

### Filtros, históricos y conservación de Color

ValidationUtils.applyLengthLimit instala un TextFormatter por control. El filtro revisa
el texto resultante completo, sin trim ni normalización. Devuelve null para rechazar la
operación excedente; no recorta ni conserva solo una parte de lo pegado. Mantiene espacios
legítimos, selección y cursor al rechazar, y permite reemplazos válidos y borrado.
Se usa exclusivamente en Nombre de Producto, Modelo y Tipo de vehículo.

Una bandera de precarga explícita permite mostrar históricos incompatibles literalmente.
Producto la limita con try/finally a cargar el nombre. Atención reutiliza cargandoFormulario
al configurar y lo restaura con try/finally al recibir una ficha de vehículo recuperada.
No se filtran ni alteran los otros atributos. Un histórico excesivo puede borrarse parcialmente
y sustituirse por un valor válido; sigue bloqueado Guardar mientras conserve el exceso.
No se agregan listeners ni se reinstala el formatter en configure.

Color conserva su regla opcional, advertencia de formato y máximo al guardar, sin filtro
nuevo. Las dos caracterizaciones comprueban 30 admitido y 31 rechazado al guardar.
ProductoService y AtencionService quedan idénticos a la versión inicial de esta continuación:
sus límites directos ya funcionaban. No se cambian entidades ni SQL.

Dos pruebas antiguas de Producto y la prueba de longitud local de Atención inyectan ahora
el dato inválido omitiendo explícitamente el formatter: siguen exigiendo rechazo por
validateAll/guardar, no rebajan aserciones para acomodar el filtro nuevo. Los históricos y
las pruebas nuevas ejercitan además el filtro auténtico y su precarga controlada.

### Encabezado de Finanzas

Se compararon FXML/CSS de Finanzas, Atención, Almacén y Empleados. Los tres últimos separan
sectores mediante crecimiento horizontal o lados del BorderPane. Finanzas tenía un
FlowPane con el título y tres botones consecutivos. La caracterización visual midió
12 px entre título y primera acción en todos los anchos, sin fabricar un RED visual.

El cambio incremental del FXML reemplaza únicamente ese encabezado por HBox con Region
HBox.hgrow=ALWAYS y mínimo de separación, seguido de un HBox para las tres acciones.
No hay coordenadas absolutas ni ancho fijo de ventana. Los textos, IDs, imágenes, estilos,
onAction y permisos se conservan. CSS y controladores de Finanzas no cambian; tampoco los
otros módulos. Se preserva el resto de las modificaciones locales previas de finanzas.fxml.

| Ancho real de Scene | Antes (px) | Después (px) |
|---|---:|---:|
| 804 (ventana solicitada 820) | 12 | 101 |
| 884 (ventana solicitada 900) | 12 | 181 |
| 1350 (ventana solicitada 1366) | 12 | 647 |
| 1584 (ventana solicitada 1600) | 12 | 881 |
| 1920, maximizada en el entorno disponible | 12 | 1217 |

FinanzasEncabezadoTest comprueba no solapamiento ni desbordamiento, alineación derecha,
separación mínima, tamaño legible, foco de botones habilitados y manejadores existentes.
Los tests funcionales de Finanzas verifican sus acciones por separado. Se inspeccionaron
visualmente las capturas automáticas estrecha y maximizada. Capturas antes y después,
regenerables y fuera de Git: target/aceptacion-7c4-base/layout/ y target/aceptacion-7c4/.

### Evidencia RED–GREEN–REFACTOR y regresión

| Ejecución | Resultado real |
|---|---|
| Primera selección nueva, sin editar producción | 43 pruebas, 9 fallos de edición, 1 error de fixture (nombre incorrecto de método privado), 0 omitidas |
| RED confirmado, fixture corregido y producción todavía sin modificar | 43 pruebas, 9 fallos, 0 errores, 0 omitidas |
| GREEN de los mismos casos | 43/43, cero fallos/errores/omitidas |
| Focalizada ampliada de 7C.4, formularios, 7C.1–7C.3 y Finanzas | 289 pruebas, 0 fallos, 0 errores, 2 omitidas por propiedades JAR todavía ausentes |
| Compilación y empaquetado Java 21 | BUILD SUCCESS |
| Regresión final sin datasource, con recursos y verificaciones del JAR | 830/830, cero fallos, errores u omitidas |
| git diff --check y espacios finales en archivos nuevos | Sin incidencias |

Los nueve fallos RED corresponden a tres campos por escritura, pegado y ampliación de
histórico inválido. Las caracterizaciones de guardado de Producto, servicios y Color
pasaban ya antes. El error de reflexión del fixture se corrigió antes de modificar
producción y no se atribuye al producto. No se reescriben los RED anteriores del 17/11.

Comandos adicionales (mismo JAVA_HOME, MAVEN_USER_HOME y agente Mockito de la sección 10):

```powershell
./mvnw.cmd -o test $agente '-Dtest=LimitesEdicionFormularioTest,ProductoFlujoLimitesTest,FinanzasEncabezadoTest,LimitesGuardadoServiceTest'
./mvnw.cmd -o test $agente '-Dtest=LimitesEdicionFormularioTest,ProductoFlujoLimitesTest,FinanzasEncabezadoTest,LimitesGuardadoServiceTest,FronteraGuardadoTest,GuardadoFormularioTest,AtencionClientePersistenciaTest,AtencionEdicionTest,AtencionOperarioHistoricoTest,ProductoServiceTest,EstimacionAtencionServiceTest,PagoServiceCaracterizacionTest,EmpleadoDniTest,EmpleadoClaveTest,AlmacenFormValidationTest,EmpleadoMascarasTest,DescarteEmpleadoTest,EstimacionAtencionFormTest,PagoCicloVidaTest,AlertManagerFinalizacionTest,FinanzasAccionesFiltrosTest,FinanzasFormRegressionTest,BusquedaVehiculoFormTest'
./mvnw.cmd -o compile package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests,EmpleadoMascarasJarIT,EmpleadosFiltrosJarIT,PagoJarIT,FinanzasJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

Logs locales de esta continuación llevan prefijo target/aceptacion- y no sobrescriben los
resultados anteriores. El resumen se añade a ejecuciones.log. La regresión final incluye
los 807 casos anteriores y 23 adicionales, incluidos cuatro casos nuevos condicionados al
JAR que se ejecutaron explícitamente. No se ejecutaron tests de PostgreSQL ni contextLoads.

### Repetición manual y límites de la investigación

1. Detener la ejecución anterior del IDE. Confirmar proyecto/rama y clase principal,
   reconstruir desde el Wrapper Java 21 y lanzar un proceso nuevo; no asumir que un proceso
   previamente abierto recarga cambios de servicio o utilidades.
2. Para contrastar la versión desde el depurador, comprobar la ubicación de código de
   ProductoService.class y poner un breakpoint en guardarProducto. Con una cadena sintética
   de 13 repeticiones, comprobar length=130 y que no se alcanza saveAndFlush. El JAR nuevo
   también permite repetir la aceptación con un artefacto inequívoco.
3. Repetir edición/pegado de 120/121, 50/51 y 30/31, sustitución de selección y borrado;
   precargar históricos sin truncar y comprobar que los otros campos permanecen intactos.
4. En una **base aislada y autorizada**, si vuelve a observarse un registro excesivo,
   medir char_length(nombre) y la longitud después de btrim de la fila sintética, y consultar
   information_schema.columns para el tipo/máximo realmente instalado. Conservar la evidencia
   del proceso y flujo antes de atribuirlo a esquema o artefacto. No ejecutar migraciones.
5. Revisar Finanzas con teclado/escala habituales, normal/maximizada y los tres botones.
   El entorno automatizado disponible cubre hasta 1920 px; no acredita todas las escalas,
   monitores, lectores de pantalla ni el portapapeles físico. paste() se probó con fuente simulada.

No se consultó ni modificó la base habitual. No se afirma haber medido el dato persistido
de la aceptación anterior ni haber determinado qué proceso lo atendió. La causa demostrada
de la edición excesiva es la ausencia de filtros; el rechazo del guardado actual se demuestra
hasta la frontera de repositorio con servicios reales. La discrepancia histórica no se da
por cerrada sin repetir la aceptación con la versión identificada.

### Archivos de esta continuación

- ProductoFormController.java, AtencionFormController.java y ValidationUtils.java: filtros y precarga.
- views/modulos/finanzas.fxml: solo el encabezado sobre los cambios locales iniciales.
- AlmacenFormValidationTest.java y GuardadoFormularioTest.java: mantienen validación independiente.
- Nuevos LimitesEdicionFormularioTest.java, ProductoFlujoLimitesTest.java y FinanzasEncabezadoTest.java.
- Este README y ejecuciones.log: evidencia incremental, sin borrar resultados anteriores.

Se respaldaron los 164 PNG versionados antes de las suites que generan capturas. Se conservan
los cambios previos de 7C.4 y los cambios locales iniciales de Finanzas. Sin commit, push,
nueva rama, modificación de entidades o SQL. El resto de las modificaciones previas de 7C.4
se contrastó por SHA-256 y el FXML de Finanzas es idéntico al inicial fuera del encabezado.

Estado Git final de esta continuación: misma rama y HEAD; **17 archivos versionados
modificados y 10 archivos nuevos**, sin staging. Las capturas históricas regeneradas se
restauraron desde el respaldo inicial, comprobando los 164 hashes. La rama queda preparada
para repetir la aceptación manual, con la discrepancia del guardado anterior de Producto
expresamente pendiente de contraste de ejecución y dato persistido.
