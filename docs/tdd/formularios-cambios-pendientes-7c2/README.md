# 7C.2 · Cambios sin guardar

Auditoría del 16 de noviembre de 2026 en `fix/formularios-cambios-pendientes-7c2`, con worktree inicialmente limpio en `55ef686d779cda6612dcd6a95be7cd34671e03cf`. Se revisaron las sesiones por apertura de 4A, los errores junto al campo de 4B, los atajos de 4C, las confirmaciones de 4D y la máscara DNI de 7C.1.

## Matriz previa al cambio

Los cinco formularios de negocio se abren con FXML y fábrica Spring mediante `DialogManager.show`. Reciben un Stage transparente con propietario y modalidad WINDOW_MODAL. La columna «solicitud externa» corresponde al evento que generaría la X de una ventana decorada. Estos FXML carecen de un botón X propio.

| Formulario | Campos y estado inicial | Guardado | Abandono | Confirmaciones previas y riesgo | Cobertura previa | Decisión |
|---|---|---|---|---|---|---|
| Empleado, prototype | DNI, nombres, apellidos, cargo, activo, opción de cuenta, usuario, contraseña y cuenta activa. En alta se marcan ambos estados activos. En edición se carga la ficha y la clave queda vacía | EmpleadoGestionService.guardarEmpleado y callback | Cancelar y solicitud externa | Sin descarte. Se podía perder incluso la clave recién escrita | FXML, máscara, cuenta, validación, guardado y reapertura | Incorporado |
| Producto, prototype | Nombre, categoría, proveedor, mínimo, costo y stock de apertura. En edición se carga el catálogo y el stock queda bloqueado | Guardar catálogo y refrescar Almacén | Cancelar y solicitud externa | Pregunta antes de guardar. Se podía perder la edición de catálogo | FXML, reglas, duplicados, errores y sesiones | Incorporado |
| MovimientoInventario, prototype | Tipo, producto, cantidad y motivo. Alta sobre catálogo cargado | Registrar movimiento y refrescar | Cancelar y solicitud externa | Pregunta antes de registrar. Se podía perder la propuesta | FXML, rangos, confirmación, aislamiento y debounce | Incorporado |
| Atención, prototype | Cliente, documento, contacto, vehículo, operario, servicios, ingreso, modo de estimación, entrega manual y observaciones. En alta propone ingreso según Clock. En edición carga orden, vínculos y fechas | AtencionService.guardarOrden y callback | Cancelar, Escape o solicitud externa | Hay advertencias de validación y confirmaciones de reemplazo. Se podía perder una orden en preparación | FXML, búsqueda, estimación, permisos, Enter, Escape y aperturas con DialogManager | Incorporado |
| Pago, singleton | Orden, método y operación. Cliente y monto se derivan de la selección | PagoService y refresco | Cancelar y solicitud externa | Sin pregunta de descarte. Riesgo adicional por el listener de orden que accede a campos de instancia reutilizados | Regresión de Finanzas | Pendiente de 7C.3 |

Los módulos de Atención, Almacén, Finanzas y Empleados abren los formularios desde la Shell. Sus filtros, los filtros modales y las selecciones de tablas controlan la presentación. Historial de producto, notificaciones, cierre de caja, perfil y vista del comprobante permiten consultar o iniciar operaciones específicas. Cliente y vehículo se editan dentro de Atención. Login, logout y salida de la aplicación siguen su flujo propio en Navigator, incluida la confirmación global.

## Comparación y ciclo de vida

Cada controlador declara sus valores en `estadoEditable()`. El registro local `DescarteFormulario` toma esa instantánea en WINDOW_SHOWN, después de initialize, setDialogStage y configure. La vuelve a calcular únicamente ante una solicitud de cierre. Los campos de texto conservan espacios, mayúsculas y ceros. Un control con texto nulo representa la misma entrada visible que uno vacío. Las selecciones se comparan por valor o ID, y los servicios de Atención por conjunto de IDs. La hora y fecha de entrega intervienen cuando se propone una estimación manual. La contraseña empieza vacía en alta y edición, por lo que basta comparar su presencia. La instantánea nunca guarda su contenido.

Cancelar y el Escape existente de Atención envían WINDOW_CLOSE_REQUEST al Stage del formulario. Un filtro consulta la instantánea y, si difiere, usa AlertManager.confirmar con ese Stage como propietario. En Almacén se utiliza el adaptador existente AlmacenAvisos. Un «No» consume el evento y conserva los controles, los errores y la sesión. Un «Sí» permite que JavaFX procese el cierre original. La reinstalación en la misma ventana es idempotente y una solicitud reentrante durante la pregunta se consume.

El guardado exitoso sigue cerrando directamente el Stage. Los caminos de validación y error de servicio conservan la ventana y sus mensajes. WINDOW_HIDDEN retira los tres manejadores de descarte y su registro. Los controladores conservan la limpieza de sesiones, búsquedas y atajos que les corresponde. La decisión de abandono solo lee controles y valores ya cargados.

## Evidencia TDD y regresión

Se ejecutó el Wrapper con Temurin 21.0.12.1 y Maven 3.9.16, en modo offline y sin datasource. Para reproducir las pruebas se utilizó el agente de Mockito que ya declara el proyecto.

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:Path="$env:JAVA_HOME/bin;$env:Path"
$env:MAVEN_USER_HOME="$env:USERPROFILE/.m2"
$agente="-DargLine=-javaagent:$env:USERPROFILE/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -v
./mvnw.cmd -o test $agente '-Dtest=DescarteEmpleadoTest'
```

- **RED**. Antes de editar producción, las dos pruebas de Empleado fallaron en la aserción de visibilidad. Tras introducir un DNI, tanto el botón Cancelar como WINDOW_CLOSE_REQUEST ocultaban la ventana sin preguntar. Hubo 2 fallos y 0 errores.
- **GREEN inicial**. `compile test` con DescarteEmpleadoTest, EmpleadoMascarasTest, AlmacenFormValidationTest y EstimacionAtencionFormTest ejecutó 39 pruebas con 0 fallos, errores u omisiones.
- **Pruebas ampliadas**. Empleado verifica ambas respuestas, preservación y borrado de clave, propietario y modalidad de la alerta real. Almacén usa el botón del FXML y el evento externo, comprueba el número de avisos, la reversión y ausencia de escrituras. Atención combina el botón con Escape y cierre externo, reinstala el Stage y comprueba que el error de guardado permite conservar o descartar la nota escrita.
- **Regresión de guardado y limpieza**. Se conservan las pruebas de DNI, confirmaciones y errores, tiempos de validación, sesiones liberadas, controladores prototype y atajos retirados al cerrar. Dos pruebas de presentación de Almacén cierran su ventana directamente durante la limpieza para evitar una pregunta interactiva ajena a su propósito.

## Archivos para revisión

### Ejecución final

```powershell
./mvnw.cmd -o compile test $agente '-Dtest=DescarteEmpleadoTest,EmpleadoMascarasTest,AlmacenFormValidationTest,EstimacionAtencionFormTest'
./mvnw.cmd -o compile package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests,EmpleadoMascarasJarIT,EmpleadosFiltrosJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
./mvnw.cmd -o test $agente '-Dtest=AlmacenFormValidationTest' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

Las focalizadas ampliadas pasaron 45/45. Compilación y empaquetado finalizaron con BUILD SUCCESS. La regresión con propiedades de JAR pasó 678/678, incluidos Empleados, Almacén, Atención, permisos, atajos y Finanzas. Después se amplió la comprobación de Almacén para abrir directamente ambos FXML del JAR y aplicar sus tres CSS. La repetición de esa clase pasó 19/19. Son ejecuciones con cobertura superpuesta. Se excluyeron el contexto dependiente de datasource y las IT de PostgreSQL. Los logs locales están bajo `target/` como `focal-7c2.log`, `package-7c2.log`, `final-7c2.log` y `almacen-jar-7c2.log`.

### Estado del worktree

Producción comprende los cuatro controladores de formularios afectados y el nuevo `util/dialog/DescarteFormulario.java`. Pruebas comprende `DescarteEmpleadoTest.java`, `AlmacenFormValidationTest.java` y `EstimacionAtencionFormTest.java`. Este README completa la entrega documental. Los scripts, modelos, servicios, FXML y CSS conservan sus versiones previas.

Los cambios están sin preparar para commit. La suite también regeneró cuatro capturas históricas en `docs/tdd/login-shell-ventanas-5b/visuals-ajustes/` (login-tras-logout y splash-logout en normal, maximizado y fullscreen). La revisión automática rechazó restaurarlas por el riesgo de sobrescribir modificaciones locales. Esos cuatro PNG siguen modificados y son ajenos a la implementación 7C.2.

## Seguimiento

En 7C.3 corresponde reproducir la reutilización de PagoFormController con FXML real, aislar el listener de orden y probar aperturas consecutivas antes de incorporar descarte. El cierre forzado por sesión inválida y el cierre programático posterior al guardado permanecen bajo el control de sus flujos actuales. Cada futuro botón de abandono de estos cuatro formularios debe solicitar el cierre de su ventana mediante la misma ruta.
