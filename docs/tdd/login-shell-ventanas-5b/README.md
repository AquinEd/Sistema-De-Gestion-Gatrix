# Etapa 5B — Login, Shell y ventanas

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## Diagnóstico previo a modificar producción

Base: rama `fix/login-shell-ventanas`, HEAD `25f18824f45b89c7c5abdaf400db962acd7cfaa1`, worktree limpio.

- Login ya dirige los campos vacíos a sus respectivos controles. Se caracteriza ese comportamiento. En fallos del servicio solo anima PasswordField y muestra literalmente la excepción (incluida información de cuenta inactiva o errores técnicos).
- `ingresando` se activa después de `autenticar`: permite reentrada durante el servicio. El FXML no identifica ni deshabilita el botón. La llamada síncrona bloquea JavaFX durante consulta y verificación de hash.
- `Animator.shake` crea transiciones sin cancelar la anterior y termina en -5: deja desplazamiento y permite acumulación.
- `Navigator.showLogin` reutiliza correctamente el Stage y cierra descendientes, pero solo cambia Scene: conserva maximización/fullscreen y dimensiones de Shell. Login tiene un diseño con tamaños mínimos y carece de política explícita de ventana.
- El único logout voluntario está en Perfil: invalida inmediatamente, cierra Perfil y navega sin confirmación. El otro camino es `AutorizacionUi.invalidarSesion`, obligatorio por seguridad y con aviso no cancelable. No hay botón independiente de logout en Shell: su X sale de la aplicación.
- Login y Shell llaman directamente a `Stage.close()`. `JavaFxApplication` no instala `WINDOW_CLOSE_REQUEST`; no hay confirmación. El Stage es UNDECORATED, mínimo 960×620; maximización desde botones y doble clic en la barra; no hay entrada explícita a fullscreen. DialogManager usa ventanas WINDOW_MODAL propietarias del Stage principal.
- Login y Splash tienen callbacks diferidos sin cancelación al abandonar la escena. Splash podría abrir Shell tras regresar a Login o cerrar la ventana.
- No existe contrato fiable de cambios pendientes. Las sesiones de validación detectan validez, no diferencias respecto de datos guardados. No se ampliará el alcance de formularios: Atención, Empleado, Producto, Movimiento, Pago y credenciales de usuario requieren un trabajo posterior para advertencias específicas.
- FXML/CSS se cargan por classpath y fábrica Spring. No se necesitan cambios de rutas, permisos, persistencia ni dependencias.

## Resultado y flujo de la implementación inicial

Los dos ajustes posteriores a aceptación manual se describen más abajo y sustituyen el mensaje genérico para cuenta deshabilitada y el fade de logout de esta primera versión. Se conservan las evidencias originales de 69 focalizadas y 368 de regresión.

- Antes: autenticar en el hilo FX, bloquear reentrada después de autenticar y mostrar el texto de la excepción. Ahora: bloquear botón, campos y reentrada antes de iniciar un `Service<Usuario>` JavaFX; recuperar los controles al fallar y mostrar un mensaje genérico en ambos campos. Enter usa el mismo botón predeterminado. Los campos vacíos conservan sus validaciones individuales y el password visible recibe su propia animación.
- El shake cancela su ejecución previa y restaura X=0. El controlador cancela tarea, callbacks y transiciones al retirar la vista u ocultar la ventana; desvincula y vacía la contraseña. Una respuesta tardía del servicio no instala una sesión. La cancelación no garantiza que un driver JDBC ignore o interrumpa una operación ya iniciada; sí impide usar su resultado en una vista descartada.
- Antes: Perfil limpiaba sesión y navegaba directamente. Ahora: `Navigator.solicitarLogout` revalida cuenta/empleado con `AccesoService.cargoVigente`; una revocación usa el aviso y cierre obligatorio de 3B. Para la sesión activa muestra `AlertManager.confirmar`: No o X conservan sesión y vista; Sí limpia una vez la sesión, cierra ventanas descendientes y ejecuta un fade de 140 ms antes de Login. Durante el fade la vista y nuevas cargas quedan bloqueadas. Se restaura la opacidad/estado anterior al terminar o cancelar; la invalidación de seguridad vuelve directamente a Login, sin fade.
- Se reutilizan Stage y contexto Spring. Login sale de fullscreen, maximización y minimización, vuelve a 1080×680 (limitado al área visible), con mínimos 960×620 ajustados a la pantalla, centrado en el monitor actual y foco en Usuario. Login no se redimensiona ni maximiza; se retira su botón de maximización y el doble clic respeta `resizable`. Shell vuelve a permitir redimensionar/maximizar al cargar. No se añade entrada a fullscreen: se prueba el estado real mediante la API de Stage.
- Antes: X de Login/Shell llamaba a `Stage.close()`. Ahora ambas X y el cierre nativo pasan por un solo `WINDOW_CLOSE_REQUEST`, instalado en `Navigator.init`. No/X consumen el cierre; Sí cierra descendientes, limpia sesión y cierra el Stage una vez. El cierre implícito de JavaFX llama a `JavaFxApplication.stop`, que cierra Spring. Los manejadores no se reinstalan al cambiar de usuario.
- Splash pasa a prototype y libera todas sus animaciones/callbacks al descartarse. Esto evita que el temporizador de una apertura anterior abra otra Shell.

## Archivos de la implementación inicial

Producción: `LoginController`, `ShellController`, `SplashController`, `PerfilController`, `Navigator`, `WindowUtil`, `Animator`, `JavaFxApplication` y `views/global/login.fxml`. Se reutiliza AlertManager sin modificarlo. No se cambian CSS, rutas, permisos, servicios de autenticación, entidades, repositorios, dependencias ni SQL.

Pruebas nuevas: `LoginVentanasTest` y `CierreVentanasTest`, con FXML reales y fábrica de un contexto Spring sin Boot/datasource. La regresión conserva los tests anteriores de permisos, invalidación de sesión, formularios, finalización, atajos y tablas.

## Evidencias y comandos

Todas las ejecuciones usan el Wrapper del repositorio y `JAVA_HOME=C:/Users/Eduardo/.jdks/temurin-21.0.12.1`, añadido al PATH del proceso. `./mvnw.cmd -v`: Maven 3.9.16, Eclipse Temurin 21.0.12.1, Windows 11.

| Fase / log | Comando (tras configurar JDK 21) | Resultado real |
|---|---|---|
| Entorno / `ambiente-sandbox.log` | `./mvnw.cmd test '-Dtest=LoginVentanasTest,AlertManagerFinalizacionTest'` | Agente Mockito sin acceso a su pipe dentro del sandbox; 5 timeouts. **No es RED funcional**. La repetición fuera del sandbox permite probar ventanas reales. |
| RED / `red-funcional.log` | mismo comando | 10 casos: 4 pasan, 6 fallan por aserciones sobre desplazamiento -5, botón habilitado/reentrada, mensaje revelado, maximización conservada y cancelación de logout/salida no respetada. Los fallos dentro de FutureTask aparecen como Errors de Surefire por ExecutionException. |
| GREEN / `green-inicial.log` | `./mvnw.cmd test '-Dtest=LoginVentanasTest,AlertManagerFinalizacionTest,SesionInvalidadaUiTest,NavegacionPermisosTest,AuthServiceTest'` | 46/46 pasan. |
| Ampliación / `green-ampliado.log` | anterior añadiendo `CierreVentanasTest` | 63/63 pasan. |
| REFACTOR / `refactor.log` | mismo conjunto ampliado | 67/67 pasan tras extraer el bloqueo de entrada, mejorar descarte de vistas y probar el regreso completo a Shell con otra cuenta. |
| RED revocación / `red-revocacion.log` | `./mvnw.cmd test '-Dtest=CierreVentanasTest#cuentaRevocadaConPerfilAbiertoNoOfreceConfirmacionCancelableNiAnimacion'` | La sesión permanecía activa al pedir logout después de revocar la cuenta. Añadida revalidación antes de confirmar. |
| Focalizadas finales / `focalizadas-final.log` | conjunto ampliado | 69/69 pasan, incluida geometría de controles dentro de Scene y revocación antes de logout. |
| Compilación / `compile-final.log` | `./mvnw.cmd compile` | BUILD SUCCESS con Java 21. |
| Regresión inicial / `regresion.log` | `./mvnw.cmd test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT'` | 367/367 pasan. |
| Regresión final / `regresion-final.log` | mismo comando | 368/368 pasan; 0 fallos, 0 errores, 0 omitidas dentro de la selección. |

Los logs se depuran a comandos/resultados y resúmenes de aserciones, sin volcados de configuración ni credenciales. Los errores técnicos simulados por tests de navegación son esperados. No se ejecutan `SistemaGatrixApplicationTests.contextLoads()` ni `ProductoStockPostgresIT`; no se abre una base de desarrollo ni se ejecutan migraciones. Las consultas HQL se validan con metadatos sin conexión.

## Ajustes posteriores a aceptación manual

Se continúa en `fix/login-shell-ventanas`, sin crear rama, commit ni push. Los cambios previos de 5B forman parte de esta misma entrega y se conservan. La aceptación manual inicial fue reportada como prácticamente satisfactoria por el usuario.

### Cuenta deshabilitada

Causa: el manejador `onFailed` de Login convertía cualquier excepción en credenciales incorrectas. Además, AuthService revisaba cuenta/empleado activo **antes** de comprobar la contraseña: exponer aquella excepción directamente habría permitido consultar su estado con una clave incorrecta.

El flujo ahora es buscar identidad → verificar contraseña → revisar estado activo → registrar acceso y retornar usuario. Se distinguen por tipo `CredencialesInvalidasException` y `CuentaDeshabilitadaException`; esta última solo se lanza tras verificar la contraseña y no deriva de las excepciones de autorización de una sesión ya iniciada. No se comparan mensajes de excepciones. Usuario inexistente y contraseña incorrecta producen el mismo rechazo genérico. Cuenta/empleado inactivo con contraseña válida no registra acceso, no guarda usuario y no instala sesión.

Login presenta credenciales incorrectas en ambos campos con shake; muestra la advertencia específica mediante AlertManager para cuenta deshabilitada, sin atribuirlo a la contraseña; y presenta un mensaje técnico seguro para errores inesperados, sin exponer la excepción. En todos los rechazos se recuperan botón y campos. La revocación de una sesión iniciada conserva `AutorizacionUi` y el regreso obligatorio directo a Login.

### Splash de logout

Se reutilizan `SplashController` y `splash.fxml`. `Destino.SHELL` mantiene el inicio exitoso de sesión y los 1800 ms existentes. `Destino.LOGIN` usa las mismas animaciones a una velocidad de 2.25 (800 ms), con «Cerrando sesión...» / «Hasta pronto». Se elimina el fade de 140 ms de Animator.

No/X en la confirmación de logout mantienen exactamente sesión/vista, sin cargar Splash. Sí revalida la cuenta, cierra la sesión una vez y las ventanas dependientes, invalida las cargas anteriores, muestra Splash y termina en Login con la geometría y foco de 5B. Durante el Splash de logout no se permiten nuevas cargas ni autenticaciones; no se recupera ninguna sesión. Una revocación usa el regreso directo de seguridad y descarta inmediatamente cualquier Splash activo.

Las animaciones de Splash forman una sola transición raíz. El cargador define su destino antes de iniciarla. `WindowUtil.onDiscard` cancela esa transición y elimina su callback cuando la vista sale de Scene o se oculta la ventana. La confirmación de salida pausa Splash; No/X lo reanudan y Sí cierra la aplicación, sin navegación posterior. Esto también permite salir durante Splash de logout. No se altera la opacidad del Stage ni se crean ventanas adicionales.

Archivos de estos ajustes: `AuthService.java`, `CredencialesInvalidasException.java`, `CuentaDeshabilitadaException.java`, `LoginController.java`, `SplashController.java`, `Navigator.java`, `Animator.java`, `views/global/splash.fxml`; pruebas `AuthServiceTest.java`, `LoginVentanasTest.java`, `CierreVentanasTest.java` y esta evidencia. AccesoService, AutorizacionUi, WindowUtil y AlertManager se inspeccionaron y se reutilizan sin cambios adicionales en estos ajustes.

### Evidencia adicional (JDK 21 y Wrapper indicados arriba)

| Fase / log nuevo | Selección de `./mvnw.cmd test '-Dtest=...'` | Resultado |
|---|---|---|
| RED / `ajustes-red-autenticacion.log` | `AuthServiceTest,LoginVentanasTest#cuentaDeshabilitadaConClaveValidaAdvierteSinInstalarSesion` | 8 casos: 1 pasa y 7 rechazos observables; faltan advertencias y las excepciones no distinguen de forma segura los estados. Se añadieron primero los tipos de excepción como contrato, sin cambiar el comportamiento. |
| GREEN / `ajustes-green-autenticacion.log` | `AuthServiceTest,LoginVentanasTest` | 21/21 pasan tras ordenar la verificación y separar presentación. |
| Ampliación / `ajustes-focalizadas.log` | `LoginVentanasTest,CierreVentanasTest,AuthServiceTest,SesionInvalidadaUiTest,NavegacionPermisosTest,AlertManagerFinalizacionTest` | 84/84 pasan. El reemplazo estético del fade se cubre con caracterización previa conservada y regresión, sin llamarlo RED funcional. |
| Compilación / `ajustes-compile.log` | `./mvnw.cmd compile` | BUILD SUCCESS con Java 21. |
| REFACTOR / `ajustes-refactor-focalizadas.log` | mismo conjunto focalizado | 86/86 pasan tras agrupar las animaciones, explicitar su destino y cubrir invalidación inmediata durante Splash. |
| Regresión / `ajustes-regresion.log` | `*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT` | 385/385 pasan; 0 fallos, 0 errores y 0 omitidas dentro de la selección. Se mantienen las dos exclusiones de persistencia. |
| Capturas / `ajustes-capturas.log` | `CierreVentanasTest#logoutYLuegoAccesoDeOtraCuenta` | 3/3 pasan. Regeneradas con `Scene.snapshot` para capturar exactamente el área visible, tras corregir el recorte de la evidencia, sin cambio funcional. |

La cobertura adicional incluye usuario/empleado deshabilitado con claves correctas e incorrectas, errores técnicos, reintento con otra cuenta, Sí/No/X en logout, ambos destinos de Splash, tres ciclos completos login→Splash→Shell→logout→Splash→Login, ventana normal/maximizada/fullscreen, foco en Usuario, cierre nativo durante Splash, pausa con confirmación abierta más que la duración del logout e invalidación obligatoria durante ambos Splash. Las cuatro capturas nuevas se generan en `visuals-ajustes/`; se inspeccionaron el Splash normal/maximizado/fullscreen y Login restaurado, con el texto correcto y controles visibles. No sustituyen imágenes históricas de otras etapas.

Revisión manual final de estos ajustes: comprobar advertencia con clave válida y ausencia de ella con clave incorrecta en cuenta/empleado inactivo, acceso posterior con otra cuenta, duración y aspecto del Splash en logout normal/maximizado, No/X sin Splash, salida durante Splash y cierre obligatorio tras revocar. Usar únicamente una base de pruebas aislada y autorizada para esos casos reales; las automatizadas usan mocks y no abren PostgreSQL.

## Límite y revisión manual inicial

No se afirma que un formulario tenga cambios pendientes: no existe un detector fiable. Se conserva una advertencia general para revisar los datos guardados al salir o cerrar sesión. Quedan para un PR posterior snapshots/contratos de cambios en Atención, Empleado, Producto, Movimiento, Pago y usuario; no se modifican esos formularios.

Pendiente de aceptación manual con una base **de pruebas aislada y autorizada**: aspecto/foco con escalado DPI y varios monitores; doble clic y Enter durante autenticación lenta; repetir logout desde normal/maximizado; otra cuenta y sus módulos; No/X en ambas confirmaciones; salir también desde Login/Splash; revocar cuenta con Perfil abierto y cerrar el proceso comprobando liberación de conexiones. Las automatizadas ya ejercitan Stage/Scene nativos, Sí/No/X, fullscreen real, cierre de descendientes, cancelación de tareas y callbacks, una confirmación por operación y cambio de cuenta hasta Shell. No se inició la aplicación contra un datasource real.

Estado de la entrega inicial: sin commit ni push, rama y HEAD conservados; 9 archivos de producción modificados, 2 clases de pruebas y esta carpeta de evidencia nuevas. Durante esa etapa se preservaron las capturas históricas regeneradas. En 7F.3 se retiraron; las nuevas salidas de pruebas van a target.

Estado final con los ajustes: rama `fix/login-shell-ventanas`, HEAD `25f18824f45b89c7c5abdaf400db962acd7cfaa1`, sin commit, push ni staging. Se conservan los cambios originales de 5B y se añaden los archivos enumerados en la sección de ajustes. No hay cambios de otras etapas, permisos, persistencia, atajos, validación ni tablas. `git diff --check` sin errores. La evidencia adicional se depura por separado con el prefijo `ajustes-`; los logs anteriores se preservan.
