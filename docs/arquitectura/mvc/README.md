# Paquetes MVC de sistemaGatrix

El [diagrama de paquetes](diagrama-paquetes-mvc.puml) refleja la arquitectura de escritorio consolidada en 7F.3. Sigue una acción desde los recursos FXML y sus controladores hasta los servicios, repositorios y PostgreSQL. Los nombres de los paquetes Java se abrevian respecto de `com.gatrix.sistemaGatrix`. JavaFX y Spring se ejecutan en el mismo proceso; Hibernate accede directamente por JDBC a PostgreSQL. No existe una capa REST ni un servidor HTTP de Gatrix.

Azul identifica la vista, ocre los controladores y verde el modelo. Una flecha continua indica que código del grupo de origen utiliza un tipo del destino. Una flecha discontinua representa un vínculo en ejecución: declaración de controlador en FXML, carga de un recurso o persistencia mediante JDBC. Se muestran dependencias seleccionadas; por ejemplo, el exportador Word consume tipos de datos definidos en el servicio de comprobantes.

En VS Code, abre el archivo `.puml` con la extensión **PlantUML** de jebbs y ejecuta **PlantUML: Preview Current Diagram** desde la paleta de comandos. Para renderizado local, configura Java y Graphviz según tu instalación.

Actualiza el diagrama cuando se muevan paquetes o vistas, cambie la fábrica de controladores o se modifiquen las dependencias entre UI, servicios, seguridad, exportación y persistencia. Contrasta cada flecha con los imports, el cargador FXML o la configuración de persistencia correspondientes.

La consulta 6D incorpora `ClientesVehiculosController` en `controller.modulos` y
`/views/modulos/clientes-vehiculos.fxml`. `ClienteConsultaService` autoriza cada
lectura con `Modulo.CLIENTES_VEHICULOS`; los repositorios construyen los records
de lectura declarados en `model.service`. El controlador recibe una página de
resúmenes o una ficha con detalle y vehículos, sin entidades ni relaciones LAZY.
La paginación se ejecuta mediante `Pageable` en Spring Data JPA.

## Responsabilidades y ciclo de vida

| Componente | Responsabilidad |
|---|---|
| Model: `model.entity` | Entidades JPA, estados e identificadores; no presenta errores UI |
| Model: `model.repository` | Repositorios Spring Data, proyecciones, consultas, paginación y bloqueos pesimistas |
| Model: `model.service` | Casos de uso, autorización vigente, validación de dominio y transacciones |
| View: `views`, `css`, `images` | Recursos del classpath incluidos en el JAR; cinco grupos FXML: global, módulos, formularios, diálogos y usuario |
| Controller: `controller` | Eventos JavaFX, validación de entrada, selección de tareas, llamadas a servicios y presentación |
| `atencion.presentation` / `atencion.calculation` | Presentación de órdenes y cálculos puros con fechas explícitas; no se confunden con persistencia |
| `finanzas.export` / `empleados.export` | DOCX interno y CSV; conversiones y publicación en filesystem |
| `security` / `config` | Sesión, permisos, BCrypt, Clock y fábrica de sesiones de validación |
| `util.concurrent`, `util.navigation`, `util.dialog`, `util.alert` | I/O asíncrono, navegación, carga modal, autorización UI y errores seguros |

`SistemaGatrixApplication.main` lanza `JavaFxApplication`. `init()` crea el
contexto Spring; `start()` entrega ese contexto a Navigator/DialogManager y
muestra Login. Los FXMLLoader de navegación, Shell y diálogos usan
`applicationContext::getBean`. Los controladores con estado por apertura usan
scope prototype donde corresponde; no se crea un contenedor Spring por ventana.
`stop()` espera el ejecutor de I/O y cierra Spring/JPA/Hikari.

Shell autoriza antes de cargar un módulo. Navigator protege escenas y descarta
cargas pendientes al regresar a Login. `AccesoService` recarga usuario y empleado
activos para cada operación sensible; la sesión identifica al actor. Una
denegación conserva la sesión; una identidad inválida pasa por `AutorizacionUi`,
limpia sesión y vuelve a Login con un único aviso. Los controles visuales no
sustituyen la [autorización en servicios](../../seguridad/permisos.md).

## Asincronía y errores

7E.2 incorpora `FxExecutor`: cuatro trabajadores, cola de 32 y rechazo explícito
sin ejecutar I/O en el hilo FX. `FxRequest` conserva la identidad y devuelve la
presentación al JavaFX Application Thread, descarta lecturas obsoletas y libera
su ciclo de vida al cerrar. Protege escrituras en curso, sin reintento automático
ni interpretación de `Task.cancel()` como rollback. Dashboard, Almacén,
Finanzas, Empleados, carga/guardado de Producto y Word tienen recorridos auditados;
esto no afirma que todo I/O de la aplicación esté fuera de FX. Los detalles y
operaciones no medidas están en [7E.2](../../tdd/javafx-hilo-interfaz-7e2/README.md).

7F.2 centraliza clasificación y diagnóstico en `ErroresSeguros` y sanitiza la
consola mediante `MensajeLogSeguro`/`logback-spring.xml`. Los controladores delegan
primero autorización a Navigator, distinguen validación de fallo técnico y no
muestran mensajes JDBC, rutas, credenciales ni stack libre. Un resultado de
escritura incierto bloquea el reenvío en esa apertura hasta verificarlo según el
flujo. Esto no es recuperación persistente tras reiniciar. Véase
[7F.2](../../tdd/errores-registros-7f2/README.md).

## Fronteras de transacción y exportación

Las escrituras se delimitan en servicios Spring llamados a través de sus proxies.
Stock e historial se confirman juntos; edición de producto y movimientos
comparten bloqueo. Finalización y entrega recargan la orden bloqueada. El pago
completo confirma la orden; la entrega exige finalización, pago persistido y
ausencia de entrega previa. Las lecturas compuestas de Atención y Clientes usan
sus fronteras consistentes; no se lleva EntityManager a otros hilos.

`ComprobanteService` distingue vista previa y emisión/consulta de la instantánea
BYTEA. `ComprobanteExportacionService` declara `Propagation.NEVER`: obtiene el
comprobante por el servicio transaccional y publica el DOCX **después del commit**.
Un fallo al escribir el archivo no borra la emisión confirmada. POI construye el
documento y usa el logo del classpath, sin plantilla externa. Es control interno;
la emisión SUNAT queda fuera de alcance.

Los contratos, regresión y límites de concurrencia se enlazan desde
[7F.3](../../tdd/cierre-academico-7f3/README.md). No se incorporó caché en 7E.3.
