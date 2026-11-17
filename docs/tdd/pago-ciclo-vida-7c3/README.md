# 7C.3 · Ciclo de vida de Pago y cambios pendientes

## Auditoría inicial, antes de modificar producción

17 de noviembre de 2026. Worktree principal `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`, rama obligatoria `fix/pago-ciclo-vida-7c3`, HEAD `ad2e59db58b3bc4e6055921591ddc79334099d59`, estado inicial limpio. Se leyeron AGENTS.md y el README de 7C.2. No se crea otra rama ni se hace commit o push.

Se inspeccionaron PagoFormController, FinanzasController y todos sus llamadores, DialogManager, DialogController, Navigator, AlertManager, DescarteFormulario, ShortcutUtils, pago-form.fxml, PagoService, OrdenAtencion, AccesoService y las pruebas JavaFX de Finanzas, iconos, descarte y sesiones de Atención. No hay AGENTS.md anidados en src o docs.

El único llamador de producción es FinanzasController.pago: abre el selector sin orden preseleccionada y configura `this::actualizar`. No hay API de apertura para una orden concreta: las pruebas seleccionan A/B usando el ComboBox real. Cliente y monto son de solo lectura. Orden, método y operación sí son editables.

DialogManager construye FXMLLoader, árbol FXML, Scene y Stage en CADA apertura. Usa `applicationContext::getBean`, por lo que @Component sin @Scope devuelve el MISMO PagoFormController. Secuencia: inyección FXML → initialize → setDialogStage → configure → show → animación. Stage TRANSPARENT, propietario Navigator.stage, modalidad WINDOW_MODAL, sin X visible. No existe caché del FXML.

## Matriz previa de recursos y ciclo de vida

| Recurso/campo | Creación | Uso | Reinicio | Liberación previa | Riesgo de reutilización | Cobertura previa | Cambio mínimo recomendado |
|---|---|---|---|---|---|---|---|
| PagoFormController | Bean singleton por defecto | Fábrica Spring en cada load | Reinyección de campos, no instancia nueva | Ninguna por cierre | Mezcla de sesiones antiguas y nuevas | Carga FXML, sin aislamiento | prototype por apertura |
| orden e items | ComboBox nuevo por load; catálogo consultado en initialize | Selección editable y entrada al servicio | Valor vacío por FXML nuevo | Árbol anterior sin limpieza explícita | Control viejo conserva escucha al controlador | Carga y guardado de una apertura | Aislar instancia y retirar escucha |
| Listener de orden | Lambda nueva en cada initialize | mostrarDatosOrden consulta cliente/monto de instancia | Nunca se reasigna ni retira | Ninguna | Combo viejo puede escribir cliente/monto nuevos; no son listeners duplicados en el mismo ComboBox | Sin prueba específica | ChangeListener identificable y removeListener al ocultar |
| metodo | ComboBox nuevo y catálogo en initialize | Selección editable | Vacío en cada load | Sin limpieza explícita | No se demuestra arrastre directo del método; controlador conserva último árbol | Guardado simple | Mantener inicio vacío en instancia nueva |
| nroOperacion | TextField nuevo por load | Texto editable, trim solo al enviar | Vacío en cada load | Sin limpieza explícita | No se demuestra arrastre directo del texto | Trim al guardar | Instantánea literal y aislamiento |
| cliente/monto | TextField nuevo, no editable | Se derivan de orden seleccionada | clear al seleccionar null | Sin limpieza explícita | Escritura desde ComboBox de otra apertura | Sin selección consecutiva | Escucha local; excluir del descarte |
| error | Label nuevo por load | Vacío al guardar; error de servicio o catálogo vacío | Vacío por FXML nuevo | Sin limpieza explícita | No se demuestra arrastre entre aperturas | Carga general | Mantenerlo tras fallo; excluir del descarte |
| stage | Nuevo Stage por DialogManager, setDialogStage | Cancelar y guardar | Se sobrescribe en siguiente apertura | Campo retiene Stage cerrado | Botón antiguo usa Stage nuevo | Iconos y apertura | null en WINDOW_HIDDEN; impedir acciones cerradas |
| done | configure por apertura | Refresca Finanzas tras registrar | Se sobrescribe al configurar | Se conserva tras cierre | Árbol viejo puede usar callback de sesión nueva | Refresco único y filtros de Finanzas | null en WINDOW_HIDDEN; invocar una sola vez |
| Cancelar/cierre externo | Botón FXML / WINDOW_CLOSE_REQUEST | Abandono | No aplica | Cierre directo sin descarte | Pérdida de cambios | Sin prueba de Pago | Ruta común DescarteFormulario |
| Atajos/foco | No hay registro en Pago | Tabulación y ComboBox nativos | Controles nuevos | No aplica | No se demuestra fallo de foco | Atajos compartidos aparte | No añadir Escape ni Enter nuevos |

## Decisión: singleton frente a prototype

A: mantener singleton requeriría retirar la escucha ANTES de reinyección FXML, aislar acciones antiguas, liberar Stage/callback y gestionar campos reemplazados. Limpiar solo al cerrar no aísla aperturas simultáneas ni callbacks asociados a árboles anteriores.

B: prototype entrega una instancia por apertura con la fábrica Spring ya existente. Dependencias AccesoService/PagoService/AlertManager son servicios singleton sin controles; no dependen de la identidad de PagoFormController. Ningún componente inyecta este controlador; se obtiene exclusivamente del FXMLLoader. Se elige B con limpieza explícita del listener y Stage/callback en WINDOW_HIDDEN. No es suficiente cambiar únicamente el scope.

## Reglas financieras observadas

PagoService verifica FINANZAS antes de consultar repositorios. Recarga orden y método por ID; exige orden FINALIZADA, total positivo, método válido, operación de hasta 30 caracteres y ausencia de pago previo. Persiste el total recargado y pasa la orden a PAGADA en la transacción existente. validarPagoCompleto usa BigDecimal.compareTo. No se cambian esos contratos ni comprobantes Word.

En el código base NO hay confirmación final de registro, botón deshabilitado durante guardado ni guardia explícita de doble clic en Pago. No se atribuyen esas protecciones a la versión original. No se incorpora una nueva confirmación de registro ajena al objetivo: la confirmación nueva será solo la de descarte. La protección local contra reentrada y acciones posteriores al cierre pertenece al ciclo de vida.

## Defectos reproducidos y evidencia RED

Pruebas creadas ANTES del cambio de producción, usando DialogManager real, FXML real y AnnotationConfigApplicationContext que registra la clase (no un supplier que fuerce el scope). PagoService y AccesoService están simulados, con dos órdenes sintéticas completas A/B, métodos e identidades explícitos.

`PagoCicloVidaTest` inicial: **5 pruebas, 3 fallos, 0 errores, 0 omitidas**. Log local: `target/red-7c3.log`.

```text
aperturaAnteriorNoPuedeCambiarLosDatosDeLaOrdenVigente:
  expected: <Cliente B> but was: <Cliente A>
cadaAperturaObtieneUnControladorDistintoDeSpring:
  expected: not same but was: <PagoFormController ...>
unBotonDeUnaVentanaCerradaNoPuedeRegistrarNiCerrarLaNueva:
  NeverWantedButInvoked: registrarPago(orden id=2, metodo id=1, OP-B)
Tests run: 5, Failures: 3, Errors: 0, Skipped: 0
```

Los dos primeros escenarios de comportamiento retienen deliberadamente controles de la apertura anterior y les entregan un cambio de selección o acción tardía. Demuestran el acoplamiento entre árboles FXML y la ausencia de una barrera de sesión; NO demuestran que se pueda pulsar físicamente una ventana ya cerrada ni que una secuencia ordinaria sin eventos anteriores registre automáticamente una orden equivocada. El fallo de identidad documenta la arquitectura elegida; los otros dos reproducen efectos observables. No se registraron pagos reales.

Las **dos caracterizaciones pasaron** en la implementación original: tres cargas consecutivas producen método/referencia vacíos; la selección vigente actualiza cliente y monto y null los limpia. No se afirma arrastre directo de texto/método, duplicación de listeners en un mismo ComboBox, defecto de foco ni alteración del total persistido. Existía un listener por árbol, sin retirada, que consultaba campos mutables del singleton.

RED de descarte, también antes del cambio: `PagoCicloVidaTest#cadaCampoEditableProtegeCancelarYRevertirElValorInicialPermiteCerrar+descarteUsaUnaSolaConfirmacionYLiberaLaSesion`: **5 pruebas, 5 fallos, 0 errores**. Los tres campos editables permitían cerrar sin preguntar y las dos rutas de cierre no invocaban confirmación. Log: `target/red-descarte-7c3.log`.

## Corrección, GREEN y refactor

Solo se modifica PagoFormController en producción:

- Scope prototype resuelto por la fábrica Spring existente. Cada apertura recibe sus controles, estado y callback propios.
- ChangeListener nombrado `cambioOrden`, instalado en initialize y retirado en WINDOW_HIDDEN. También se retira el handler de limpieza, y Stage/callback pasan a null. No se añaden listeners globales ni controles static.
- Guardia de guardado en curso, pago ya registrado y Stage ausente. Impide reentrada síncrona, doble acción tardía y guardados desde formularios descartados.
- Las validaciones y llamadas de autorización siguen dentro del mismo flujo. Ante fallo se conservan ventana, mensajes y valores y se permite corregir/reintentar.
- Tras éxito se marca el pago como registrado, se captura localmente el callback, se cierra directamente y se ejecuta ese callback una sola vez. Cerrar ANTES del refresco permite liberar la sesión incluso si falla el refresco. Ese error ya no se presenta como un registro fallido que invite a repetir el pago; sigue el tratamiento técnico de la escena protegida por Navigator.

Primera ejecución ampliada: 33 pruebas, 0 fallos, 2 errores de preparación de Mockito al sustituir un thenThrow mediante when. Se diagnosticaron en la línea de reconfiguración del mock, no en el evento guardar. Se sustituyó por doReturn. Esta ejecución (`target/green-7c3.log`) NO se cuenta como RED del producto.

GREEN ampliado: **93 pruebas, 0 fallos, 0 errores, 1 omitida** (carga JAR de Almacén condicionada a propiedad aún ausente). Incluyó las 19 pruebas iniciales de Pago, 14 caracterizaciones del servicio, Finanzas, iconos y la regresión de descarte de 7C.2. Log: `target/green-ampliado-7c3.log`.

Refactor: se elimina el espacio sobrante del bloque de registro y se amplían las verificaciones de liberación, autorización y el llamador real de Finanzas. **37/37**, sin fallos, errores ni omisiones: 23 de Pago y 14 del servicio. Log: `target/refactor-7c3.log`.

## Integración con DescarteFormulario

setDialogStage instala el mecanismo compartido sin modificarlo. La instantánea se toma en WINDOW_SHOWN, después de initialize y configure. Contiene ID de orden, ID de método y texto literal de operación; null y texto vacío se normalizan como en 7C.2. No recorta espacios para comparar, aunque el contrato del servicio conserva trim al enviar.

No entran en la instantánea cliente, monto, error, foco ni estilos. Precargar una orden antes de mostrar no cuenta como edición. Cambiar orden/método/operación sí cuenta; revertir exactamente permite salir sin otra pregunta.

Cancelar envía WINDOW_CLOSE_REQUEST; la solicitud externa atraviesa el mismo filtro. Una sola confirmación AlertManager, propiedad del Stage de Pago, WINDOW_MODAL. «No» conserva datos, mensajes y ventana; «Sí» cierra sin registrar pagos. Las solicitudes reentrantes se consumen. No hay Escape previsto por el formulario o su mecanismo actual; se caracteriza que Escape NO abandona ni registra. No se añaden atajos nuevos ni X al diálogo transparente.

El guardado exitoso cierra directamente sin descarte. El cierre forzado de Navigator por sesión inválida continúa siendo directo, coherente con 7C.2.

## Aperturas sucesivas y regresión financiera

PagoCicloVidaTest cubre:

- Dos árboles FXML aislados y scope prototype comprobado en Spring; tres aperturas con controles editables vacíos.
- Cambio A → B y selección null con cliente/monto correctos; eventos desde el ComboBox antiguo sin efectos en la nueva ventana.
- Tres guardados A/B/A con trim, orden seleccionada exacta y callback único; acción tardía y reentrada sin segunda escritura.
- Tres cancelaciones con limpieza verificable de Stage, callback y listener; reinstalación del mismo Stage sin acumulación.
- Cada campo editable, reversión exacta, Cancelar/cierre externo sin cambios, seguir editando y descarte sin pagos.
- Confirmación REAL mediante AlertManager para ambas respuestas, con una única ventana, propietario y modalidad comprobados. Se responde al diálogo desde el hilo JavaFX; no es una revisión visual humana.
- Fallos sintéticos de validación y técnicos, conservación de datos/mensaje, corrección, nuevo guardado y reapertura sin referencia/método/error anterior.
- Denegación antes del servicio y denegación envuelta desde el servicio, delegadas al AutorizacionUi real sin mensaje técnico adicional.
- Botón REAL de Finanzas → DialogManager → Pago → callback REAL de actualización: una recarga de pagos/métodos y conservación de filtros efectivos.

PagoServiceCaracterizacionTest prueba el servicio real con repositorios simulados: orden y método con identidad y existentes, longitud de operación, total nulo/no positivo, todos los estados distintos de FINALIZADA (incluida PAGADA), pago duplicado, operación opcional y uso del total persistido en vez del de una entidad desactualizada. No cambia el servicio ni prueba commits/rollback reales.

La regresión existente añade permisos por rol/sesión, importes completos con compareTo, entrega y comprobantes de 7B.2/7B.3. No se añaden dependencias, entidades, repositorios ni migraciones.

## Comandos y regresión final

Java efectivo: Temurin **21.0.12.1**. Wrapper: Maven **3.9.16**. Ejecución offline, sin iniciar Spring Boot completo ni datasource. La primera invocación sin MAVEN_USER_HOME no devolvió versión y se interrumpió; con el directorio del Wrapper ya instalado se comprobó el entorno correctamente. No se interpreta como fallo de código.

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:Path="$env:JAVA_HOME/bin;$env:Path"
$env:MAVEN_USER_HOME="$env:USERPROFILE/.m2"
$agente="-DargLine=-javaagent:$env:USERPROFILE/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -v
# RED inicial, sobre producción original
./mvnw.cmd -o test $agente '-Dtest=PagoCicloVidaTest'
./mvnw.cmd -o test $agente '-Dtest=PagoCicloVidaTest#cadaCampoEditableProtegeCancelarYRevertirElValorInicialPermiteCerrar+descarteUsaUnaSolaConfirmacionYLiberaLaSesion'
# GREEN ampliado
./mvnw.cmd -o test $agente '-Dtest=PagoCicloVidaTest,PagoServiceCaracterizacionTest,FinanzasAccionesFiltrosTest,FinanzasFormRegressionTest,VentanasIconoTest,DescarteEmpleadoTest,AlmacenFormValidationTest,EstimacionAtencionFormTest,EmpleadoMascarasTest'
# Refactor
./mvnw.cmd -o test $agente '-Dtest=PagoCicloVidaTest,PagoServiceCaracterizacionTest'
# Compilación y empaquetado
./mvnw.cmd -o compile package '-DskipTests'
# Regresión sin datasource y recursos empaquetados
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests,PagoJarIT,FinanzasJarIT,EmpleadoMascarasJarIT,EmpleadosFiltrosJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

Compilación y empaquetado: **BUILD SUCCESS**, `target/package-7c3.log`. El JAR se genera en `target/sistemaGatrix-0.0.1-SNAPSHOT.jar`.

Regresión final del 17 de noviembre de 2026: **718 pruebas, 0 fallos, 0 errores y 0 omitidas; BUILD SUCCESS**, duración Maven 2 min 20 s. Log: `target/regresion-final-7c3.log`. Se ejecutaron, entre otras, estas coberturas (subconjuntos de las 718, no ejecuciones adicionales):

| Cobertura | Pruebas | Resultado |
|---|---:|---|
| PagoCicloVidaTest | 23 | Todas pasan |
| PagoServiceCaracterizacionTest | 14 | Todas pasan |
| PagoJarIT | 1 | Pasa |
| FinanzasAccionesFiltrosTest / FinanzasFiltrosTest / FinanzasFormRegressionTest / FinanzasJarIT | 9 / 5 / 4 / 1 | Todas pasan |
| DescarteEmpleadoTest / AlmacenFormValidationTest / EstimacionAtencionFormTest / EmpleadoMascarasTest | 5 / 19 / 15 / 7 | Todas pasan, incluida carga JAR condicionada |
| AutorizacionServiciosTest / EntregarOrdenTest | 19 / 27 | Todas pasan |
| ComprobanteFlujoUiTest / ComprobanteExportacionTest / ComprobanteHistoricoTest / ComprobanteValidacionTest / ComprobanteWordExporterTest | 10 / 5 / 13 / 16 / 9 | Todas pasan |

La suite existente imprime un error de Notificaciones por un resumen nulo en su carga genérica con mocks, y mensajes de fallos técnicos provocados por otras pruebas. Los informes de Surefire terminan sin fallos ni errores; esos logs no se presentan como un defecto introducido en Pago. No se modifica esa prueba ajena para silenciarla.

PagoJarIT carga pago-form.fxml desde BOOT-INF/classes del JAR con fábrica Spring, aplica general/modules/forms.css desde URLs jar:, carga el logo, selecciona B y registra sintéticamente verificando cierre y liberación. FinanzasJarIT comprueba FXML/CSS/imágenes del módulo. Estas pruebas ejecutan clases del classpath de pruebas con RECURSOS del JAR; no arrancan el ejecutable java -jar contra una base. Las IT PostgreSQL y SistemaGatrixApplicationTests quedan excluidas expresamente. No se ejecutan scripts SQL.

## Riesgos residuales y comprobaciones manuales

- No se prueba concurrencia entre procesos ni garantías de unicidad de una base concreta. La prevención local y la comprobación existente de PagoService no se presentan como garantía transaccional entre clientes concurrentes.
- No se realiza análisis de heap/GC. Se verifica eliminación de listener, handlers compartidos, Stage y callback; el árbol JavaFX cerrado puede seguir existiendo si un consumidor externo retiene sus controles, pero no puede accionar la sesión nueva.
- Pago sigue usando servicios síncronos en el hilo JavaFX como antes. No se cambia el rendimiento de consultas ni se rediseña Finanzas.
- No se demuestra un problema de foco; las pruebas verifican que cambiarlo no produce descarte. Queda para revisión humana la comodidad de navegación con teclado en el escritorio real.
- Un fallo posterior al registro durante el refresco de Finanzas corresponde al tratamiento técnico global; no permite repetir el pago desde la ventana cerrada.

Lista para revisión manual (NO ejecutada como prueba humana ni contra datos financieros reales):

1. Con administrador o recepcionista, abrir Pago desde Finanzas; comprobar selector vacío, ventana transparente, sin X visible y foco/tabulación.
2. Seleccionar A, cambiar método y referencia, Cancelar → No; verificar datos. Solicitar cierre externo → Sí; verificar que no hay pago.
3. Abrir B, comprobar método/referencia vacíos y cliente/monto correctos; cambiar selección y volver a la inicial.
4. Registrar un pago únicamente en un entorno sintético autorizado; comprobar cierre sin descarte y filtros/tabla actualizados. Reabrir tres veces.
5. Revisar errores de validación y denegación de Finanzas, así como Word existente de 7B.2/7B.3, sin emitir documentos reales durante la revisión de interfaz.

## Archivos modificados y estado Git

- `src/main/java/com/gatrix/sistemaGatrix/controller/formularios/PagoFormController.java`: único componente de producción modificado.
- `src/test/java/com/gatrix/sistemaGatrix/controller/PagoCicloVidaTest.java`: regresión JavaFX/FXML/Spring por apertura.
- `src/test/java/com/gatrix/sistemaGatrix/controller/PagoJarIT.java`: carga desde el JAR.
- `src/test/java/com/gatrix/sistemaGatrix/model/service/PagoServiceCaracterizacionTest.java`: servicio sin modificar con repositorios simulados.
- `src/test/java/com/gatrix/sistemaGatrix/controller/FinanzasAccionesFiltrosTest.java` y `VentanasIconoTest.java`: adaptación del constructor a AlertManager inyectado.
- Este README.

Los logs de ejecución son locales en target; las aserciones RED y sus resultados quedan preservados arriba. Antes de la regresión amplia se respaldaron las 84 capturas PNG históricas versionadas de docs en `target/snapshots-previos-7c3`, con SHA-256. La suite modificó cuatro PNG de login/splash; se recuperaron exclusivamente esas salidas generadas desde el respaldo y se verificaron sus hashes. Ninguna captura histórica queda modificada. No hay cambios de comportamiento en controladores de otros módulos, FXML, CSS, servicios, comprobantes, modelos ni configuración de datos.

Estado final: rama `fix/pago-ciclo-vida-7c3`, mismo HEAD `ad2e59db58b3bc4e6055921591ddc79334099d59`; tres archivos versionados modificados y cuatro nuevos (incluido este README), todos sin staging. `git diff --check` pasa. No se hace commit ni push. La rama queda preparada para revisión manual.
