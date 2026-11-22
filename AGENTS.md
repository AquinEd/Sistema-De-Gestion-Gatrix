# sistemaGatrix — Guía para agentes

## Entorno y comandos

Usa JDK 21 y el Maven Wrapper del repositorio. El POM declara Spring Boot 4.1.1, Spring Data JPA, el driver PostgreSQL, JavaFX Controls y FXML 21.0.6, Lombok, ControlsFX, Ikonli (JavaFX y FontAwesome 5), Spring Security Crypto y Spring Boot Starter Test. La exportación Word usa Apache POI OOXML 5.4.1.

| Operación | PowerShell |
|---|---|
| Verificar JDK y Maven efectivos | `./mvnw.cmd -v` |
| Compilar | `./mvnw.cmd compile` |
| Arrancar la aplicación | `./mvnw.cmd spring-boot:run` |
| Suite por defecto | `./mvnw.cmd test` |
| Prueba focalizada | `./mvnw.cmd test '-Dtest=ProductoServiceTest#editarTrasUnaSalidaConservaElStockVigente'` |
| Empaquetar sin ejecutar pruebas | `./mvnw.cmd package '-DskipTests'` |

En Unix usa `./mvnw`. Comprueba el datasource antes de arrancar la aplicación o ejecutar pruebas que carguen el contexto.

## MVC y ubicación de los cambios

El paquete raíz es `com.gatrix.sistemaGatrix`, bajo `src/main/java/com/gatrix/sistemaGatrix/`. Mantén los componentes que Spring debe descubrir bajo esa raíz. Consulta el [diagrama de paquetes](docs/arquitectura/mvc/README.md).

| Área | Responsabilidad actual |
|---|---|
| Model | `model.entity` contiene entidades JPA, identificadores y enumeraciones. `model.repository` declara repositorios Spring Data, consultas y bloqueos. `model.service` implementa los casos de uso, autorización de operaciones y límites transaccionales. |
| View | En `src/main/resources/views/`, los FXML se agrupan en `global`, `modulos`, `formularios`, `dialogos` y `usuario`. Las hojas de estilo están en `src/main/resources/css/` y las imágenes en `src/main/resources/images/`. |
| Controller | Bajo `controller`, los cinco subpaquetes homónimos reciben eventos, aplican validaciones de UI, llaman a servicios y presentan el resultado. `controller.AlmacenAvisos` permanece en el paquete padre y busca `util.alert.AlertManager` por nombre completo. |
| Seguridad y configuración | `security` contiene sesión, autorización y configuración del codificador de contraseñas. `config.ClockConfig` provee el reloj de la aplicación y `config.ValidationConfig` crea sesiones de validación. |
| Utilidades compartidas | `util.navigation` gestiona escenas y módulos, `util.dialog` reúne el cargador modal y su contrato. `util.alert`, `util.validation`, `util.animation`, `util.style` y `util.shortcuts` cubren alertas, reglas de formulario, animaciones, CSS y teclado. `WindowUtil` reside directamente en `util`. |
| Atención y Finanzas | `atencion.presentation` filtra, ordena y pagina órdenes y calcula indicadores de la vista. `atencion.calculation` contiene estimación y urgencia con entradas temporales explícitas. `finanzas.export` convierte los datos de comprobante del servicio en un DOCX. |

## JavaFX, Spring y ciclo de vida

- `SistemaGatrixApplication.main` lanza JavaFX. `JavaFxApplication.init` arranca Spring y `start` entrega el contexto a `Navigator` y `DialogManager`. Estos cargadores y `ShellController.showContent` usan `FXMLLoader` con la fábrica de controladores de Spring en la aplicación. `stop` cierra el contexto.
- Para una vista nueva, elige el grupo según su uso, declara el FQCN en `fx:controller` y registra el controlador con `@Component`. Inyecta dependencias por constructor. Abre módulos a través de la Shell y diálogos mediante `DialogManager`. Si el controlador necesita la ventana, implementa `util.dialog.DialogController.setDialogStage(Stage)`. Comprueba también las rutas dinámicas de las pruebas.
- Usa rutas de classpath como `/views/global/login.fxml`. Comprueba los enlaces relativos de CSS e imágenes desde el FXML y desde el JAR. Coloca las nuevas utilidades junto a la responsabilidad que comparten; conserva los cálculos de dominio y la exportación en sus paquetes específicos.
- Shell autoriza antes de cargar el destino. `showContent`, `Navigator.showModule` y `showShell` devuelven si se abrió la vista. Gestiona `AccesoDenegadoException` con una advertencia y los fallos técnicos con un error diferenciado. Notificaciones solo cierra su diálogo tras una navegación exitosa.
- `SesionInvalidaException` distingue una identidad ausente, eliminada o desactivada de una falta de permisos del cargo. `AutorizacionUi` reconoce causas envueltas, muestra un único aviso y después limpia la sesión y vuelve a Login; una denegación ordinaria conserva la sesión. Navigator protege las escenas y descarta cargas que hubieran quedado en curso al regresar a Login. `DialogManager.show` devuelve null si se rechaza o cancela la apertura y cierra cualquier ventana parcial. Los controladores que capturan errores de servicios deben delegar primero los de autorización mediante `Navigator.tratarAutorizacion`; conserva aparte los errores de validación y técnicos.
- Los servicios usan el scope singleton por defecto. Tienen scope prototype los controladores de Login, Shell, Atención, Finanzas, Empleados, los formularios de Atención, Empleado y Producto, y Boleta interna. Los demás controladores usan el scope predeterminado. Para una nueva vista con estado por apertura, decide explícitamente cómo se aísla y libera ese estado.
- Carga y manipula escenas, controles y ventanas en el JavaFX Application Thread. Devuelve a ese hilo los resultados de tareas en segundo plano. Libera listeners, temporizadores y atajos al cerrar. `AtencionController` detiene su Timeline al desacoplar la vista u ocultar la ventana.
- En formularios con validación por sesión, sigue `AtencionFormController` y `EmpleadoFormController`: crea una sesión por apertura con `FormValidationSessionFactory.create()` (ObjectProvider de un bean prototype). Registra reglas con `FormValidator`, observa cambios con `observe` y `observeList`, y llama a `validateAll()` antes de guardar. Distingue errores bloqueantes y advertencias opcionales mediante `ValidationResult`. `AlertManager` expone métodos de instancia.
- Cierra la sesión en `WINDOW_HIDDEN`, incluida la cancelación. `close()` es idempotente y libera registros, timers y estilos; `clearStyles()` solo limpia la presentación. Mantén el debounce en validación de entrada, la revalidación de campos dependientes y las máscaras de `ValidationUtils`. Usa los formatos compartidos `HH:mm` y `dd/MM/yyyy HH:mm`.

## Reglas que deben preservar los cambios

**Autorización.** La sesión identifica al actor. `AccesoService.cargoVigente()` vuelve a cargar usuario y empleado y comprueba que ambos estén activos. Los servicios sensibles verifican el permiso antes de acceder a los repositorios de negocio. Conserva además los controles de la interfaz. El recepcionista registrado en una orden y la asignación histórica de operario son datos de esa orden; la autoridad para modificarla procede del actor vigente.

| Cargo | Módulos permitidos |
|---|---|
| ADMINISTRADOR | Dashboard, Atención, Clientes y vehículos, Almacén, Finanzas y Empleados (gestión de empleados y usuarios). |
| RECEPCIONISTA | Dashboard, Atención, Clientes y vehículos y Finanzas. |
| OPERARIO | Dashboard, Mis Atenciones (solo asignaciones propias) y Almacén. |

Mis Atenciones es exclusivo del operario. Véase la
[matriz consolidada](docs/seguridad/permisos.md).

**Lecturas compartidas.** Dashboard conserva para los tres cargos únicamente sus cuatro agregados: órdenes ingresadas hoy, órdenes REGISTRADAS de hoy, productos con stock menor o igual al mínimo e ingresos CONFIRMADOS de hoy. Sus consultas cuentan o suman sin recuperar entidades completas. Los listados detallados de órdenes, productos y pagos exigen permiso de Atención, Almacén y Finanzas respectivamente. `NotificacionesService.consultar()` recarga los permisos vigentes y consulta proyecciones mínimas solo de los módulos autorizados: administrador recibe Atención y Almacén; recepcionista, Atención; operario, Almacén. Los avisos programados abarcan desde hoy hasta el séptimo día inclusive. Notificaciones revalida al abrir, actualizar, cambiar filtros o iniciar una navegación; una denegación limpia los datos anteriores sin sustituirla por un resultado exitoso.

**Atención.** Una orden nueva con ingreso futuro queda REGISTRADA; en otro caso, EN_PROCESO. Solo ambos estados permiten editar. Distingue los cuatro LocalDateTime: ingreso programado o efectivo, entrega estimada, finalización real del servicio y entrega real al cliente. Finalizar registra la finalización y pasa a FINALIZADA. El pago completo confirmado la pasa a PAGADA. La entrega recarga la fila mediante `findByIdParaEntrega()` con PESSIMISTIC_WRITE dentro de una transacción, exige pago de esa orden por el total persistido, finalización y ausencia de entrega previa. Registra una entrega igual o posterior a la finalización y pasa a ENTREGADA.

**Estimaciones.** Valida las duraciones positivas del catálogo recargado antes de escribir. AUTOMATICA suma una duración por servicio seleccionado (cantidad 1). MANUAL exige fecha completa igual o posterior al ingreso. CONSERVAR es para edición y usa la estimación persistida, incluso nula. En órdenes existentes conserva la precisión de las fechas sin editar. Un cambio manual o el retorno explícito a automático autoriza el reemplazo. Los cálculos puros reciben fechas explícitas; en el servicio y formulario respeta el Clock inyectado.

**Almacén.** Al editar catálogo, recarga el producto con el mismo bloqueo pesimista que los movimientos. Copia nombre, categoría, mínimo, costo y proveedor; conserva el stock de la fila bloqueada. Un alta con saldo positivo registra una ENTRADA de apertura. ENTRADA suma, SALIDA descuenta sin exceder las existencias y AJUSTE fija el saldo a la cantidad positiva indicada. Stock e historial se escriben en la misma transacción. Conserva las restricciones numéricas y el control de desbordamiento. El repositorio compara nombres con `LOWER(TRIM(nombre))` y excluye el ID actual al editar. El SQL V4.6 declara el índice único equivalente sobre `lower(btrim(nombre))`; verifica su instalación antes de atribuir esa garantía a una base concreta.

**Finanzas.** Registra un pago completo sobre una orden FINALIZADA. La comprobación de importe usa `BigDecimal.compareTo`. `ComprobanteService` distingue vista previa y emisión o consulta del comprobante existente. `ComprobanteExportacionService` exige una llamada sin transacción exterior y publica el Word después del commit de emisión. El DOCX es un comprobante de control interno; la emisión electrónica ante SUNAT queda fuera de este flujo.

## Pruebas, base de datos y Git

- Cambios de comportamiento: RED con fallo observable en la implementación original, GREEN con el cambio mínimo y REFACTOR con nueva ejecución. Registra comandos y resultados reales. Una avería de entorno o compilación requiere diagnóstico independiente. Etiqueta las pruebas de caracterización como tales.
- Movimientos estructurales: compila con Java 21, ejecuta la regresión y carga los FXML afectados con la fábrica Spring. Si cambian rutas, verifica CSS, imágenes y carga desde el JAR. Los cambios documentales solo requieren comprobar contenido, rutas y diff.
- Distingue unitarias con mocks, pruebas JavaFX con FXML real (requieren entorno gráfico), contexto Spring y PostgreSQL real. `SistemaGatrixApplicationTests.contextLoads()` requiere un datasource adecuado. `ProductoStockPostgresIT` prueba bloqueo y rollback con dos tablas sintéticas; se ejecuta explícitamente con `./mvnw.cmd test '-Dtest=ProductoStockPostgresIT'`, entorno aislado preparado y `GATRIX_STOCK_IT=aislado`. Consulta sus requisitos en `docs/tdd/stock-catalogo-v4.7/README.md`. Preserva evidencias históricas y separa los resultados de nuevas ejecuciones.
- El perfil predeterminado es dev y Hibernate usa `ddl-auto=validate`. Usa exclusivamente bases de prueba aisladas y autorizadas para las pruebas con persistencia. `DB_URL`, `DB_USERNAME` y `DB_PASSWORD` se proporcionan por entorno o configuración local; usa la plantilla `src/main/resources/application-dev.properties.example`. Mantén credenciales, datos personales y archivos de configuración local fuera de Git y de los logs.
- Despliegue académico 7D.2: `scripts/` contiene exclusivamente `01_instalacion_desde_cero.sql` y `02_datos_prueba.sql`. Se ejecutan completos desde Query Tool de pgAdmin, sin editar variables, sobre una base NUEVA y VACÍA; el segundo es opcional y de una sola ejecución. El primero incluye catálogos y admin/admin1234 con BCrypt: credenciales exclusivamente académicas, nunca para una red operativa. La contraseña puede sustituirse en Empleados → Editar. No hay migraciones ni verificador SQL adicional en HEAD; los antecedentes se recuperan en Git `a3e1b60` y los informes permanecen en `docs/tdd`. Se retiró la ruta automatizada de actualización de bases anteriores: estos dos SQL no actualizan ni limpian bases existentes. Consultar README.md y `docs/tdd/instalacion-unica-7d2/README.md`. El contrato estático está en `src/test/resources/schema/contrato-v46.properties`; conserva las estructuras V4.6 más bytea de 7B.3, con FK de detalle sin borrado automático. La regresión PostgreSQL efímera se documenta en 7F.1; la aceptación manual con pgAdmin sigue pendiente. No se ejecuta SQL sin autorización específica.
- Antes de editar, comprueba worktree, rama, HEAD y estado. Respeta cambios ajenos, evita reset, clean y sobrescrituras destructivas. Haz commit o push únicamente por indicación expresa.

## Pendientes conocidos

- El cierre documental 7F.3 retira capturas de evidencia y logs crudos por decisión
  del propietario; conserva informes, diffs, instrumentos y resúmenes históricos.
  Las nuevas salidas regenerables van a `target`, no a `docs`. No restaurar
  capturas históricas durante la regresión. Inventario y resultados nuevos en
  [7F.3](docs/tdd/cierre-academico-7f3/README.md); deudas en
  [registro consolidado](docs/DEUDAS-TECNICAS.md).

- La regresión automatizada PostgreSQL de 7F.1 se documenta en `docs/tdd/regresion-integral-7f1/README.md`; su arnés crea clústeres nuevos en `target`, verifica identidad real antes del DDL y los detiene al terminar. La aceptación manual sigue pendiente. No reutilizar bases habituales para reproducirla. El JAR excluye `application-dev.properties`; la conexión de distribución se proporciona por entorno o configuración externa.

- Investigar la consulta o refresco de Almacén percibido mientras se muestra una alerta al guardar producto. El formulario consulta duplicados y el callback de guardado llama a actualizar; falta aislar qué provoca el síntoma durante la alerta.
- El bloqueo conserva el stock ante ediciones de catálogo concurrentes con movimientos. Dos formularios con datos de catálogo antiguos todavía pueden sobrescribir los campos de catálogo entre sí.
- Atención filtra por fecha de ingreso en Hoy, Semana y Mes. La consulta histórica o por rango personalizado queda pendiente.
