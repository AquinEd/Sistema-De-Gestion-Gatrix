# Etapa 4D — Alertas de finalización

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Trabajo sobre `refactor/alertas-finalizacion`, HEAD inicial
`da2d7935d8178ebbcabf88ceb03752033b31b3b9`, árbol inicialmente limpio.
Sin commit, push, SQL, PostgreSQL ni cambios en servicios, entidades o transacciones.

## Diagnóstico y contrato preservado

| Aspecto | Antes | Ahora |
|---|---|---|
| Entrada | Botón Finalizar de Atención → DialogManager → FXML | Mismo botón → AlertManager.confirmar |
| Identificación | Cliente y placa | Cliente y placa, además del ID ATN disponible |
| Datos solicitados | Ninguno: dos labels y dos botones | Ninguno |
| Confirmación | Cancelar / Finalizar | No / Sí; X también devuelve false |
| Propietario / modalidad | Stage de Navigator, WINDOW_MODAL, overlay transparente | Ventana de la tabla, WINDOW_MODAL nativo de AlertManager |
| Caso de uso | Verificar acceso UI → finalizarOrden | Las mismas verificaciones, exactamente una llamada tras aceptar |
| Resultado correcto | Callback actualizar → cerrar diálogo, sin aviso de éxito | Actualizar tabla, indicadores y selección → un aviso de éxito |
| Rechazo de estado | Texto de error en la descripción y animación | Advertencia nativa con el mensaje del servicio |
| Autorización | Navigator.tratarAutorizacion en errores capturados | Misma delegación, antes de clasificar otros errores |
| Fallo técnico | Podía escapar del evento FXML | Error nativo, sin éxito ficticio |
| Fallo de refresco | Mezclado con el resultado de guardar; diálogo podía seguir abierto | Advertencia explícita de finalización registrada y vista sin actualizar |

La sustitución es segura para este contrato: el FXML no tenía fechas editables,
selector de empleado, advertencias adicionales ni ninguna entrada obligatoria.
Se preservan la decisión, la identidad y los rechazos; la presentación del error
cambia a la alerta nativa existente. Cancelar o cerrar no consulta servicios ni
escribe, y conserva selección y estado. No se amplía la API de AlertManager.

`finalizando` impide reentrada durante los bucles modales. Un conjunto local de IDs
completados impide repetir la operación desde datos antiguos si falla el refresco.
No modifica entidades para aparentar un resultado persistido. El servicio sigue
recargando la orden y comprobando cargo, estado y fecha de ingreso con su Clock.

## Archivos y retirada del diálogo

- `AtencionController`: confirma, delega, clasifica errores y separa refresco de guardado.
- Eliminados `controller/dialogos/FinalizarServicioController.java` y
  `views/dialogos/finalizar-servicio.fxml`: sin consumidores tras sustituir la única apertura.
- `FinanzasFormRegressionTest`: retirada únicamente la entrada antigua de su inventario FXML.
- `AtencionVistaTest`: nuevas pruebas de finalización; carga Atención mediante un
  GenericApplicationContext de Spring y `contexto::getBean`, con servicios simulados.
- `AlertManagerFinalizacionTest`: alertas JavaFX reales para Sí, No y X;
  propietario, WINDOW_MODAL, CSS y botones que reciben foco por teclado.
- `FinalizarOrdenTest`: caracterización de servicio real con repositorios simulados.
- Esta carpeta conserva comandos, resultados y la fuente de caracterización retirada.
- `VerificarFxmlJar.java`: comprobación independiente del FXML, CSS e imagen
  desde el JAR empaquetado, usando Spring controllerFactory y servicios simulados.

La inspección abarcó el controlador y FXML originales completos, llamadas de
Atención, DialogManager, Navigator, Shell, cargas FXMLLoader, reflexión y recursos
FXML (incluidos `fx:include`), además del inventario dinámico de regresión. No hay
generación dinámica del nombre del diálogo ni otros destinos que lo abran.
La búsqueda global encontró también referencias en evidencias históricas de
4A, estimación, entrega, integración Finanzas y Atención: se conservan como
historia, no son consumidores ejecutables. La compilación limpia elimina las
clases y recursos antiguos de target; la verificación del JAR comprueba su ausencia.

## Caracterización y RED–GREEN–REFACTOR

| Evidencia | Resultado real |
|---|---|
| `01-caracterizacion.log` | 4 errores de timeout por autoacople de Mockito; diagnóstico de entorno, no RED funcional |
| `02-caracterizacion-agente.log` | 4 casos originales de UI + 6 de servicio, todos pasan |
| `03-caracterizacion-alertas.log` | Sí / No / X ya funcionan: 3 pasan, sin inventar RED ni cambiar AlertManager |
| `04-red-tecnico.log` | Caso nuevo en controlador original: una excepción técnica simulada escapa del evento; BUILD FAILURE, 1 error envolviendo la aserción |
| `05-green.log` | Migración y clasificación de errores: 35 pasan, incluido el equivalente del defecto técnico en Atención |
| `06-refactor.log` | Spring controllerFactory y rechazo de permisos en servicio: 36 pasan |
| `07-regresion.log` | 331 ejecutados; 0 fallos de aserción, 5 errores AccessDenied al mover temporales Word en el sandbox |
| `08-diagnostico-temporales.log` | Las 9 pruebas Word pasan con java.io.tmpdir dentro de target, sin cambios de código |
| `09-regresion-final.log` | 331 pruebas, 0 fallos, 0 errores; no se ejecutan las dos pruebas con base de datos |
| `10-compile.log`, `11-package.log` | Compilación y empaquetado correctos con JDK 21 |
| `12-fxml-jar.log` | Atención carga desde el JAR con Spring controllerFactory; CSS e imagen relativos también cargan |
| `13-verificacion.txt` | Recursos retirados ausentes del JAR, recursos de alertas presentes, diff y estado Git final |

La caracterización anterior tenía cuatro casos y un quinto RED técnico. Su copia de fuente se retiró en 7F.3; para la regresión actual se conserva el equivalente GREEN permanente `AtencionVistaTest.falloTecnicoNoEscapaDelEventoNiSeConfundeConPermisos`. El helper VerificarFxmlJar.java es un instrumento histórico: la distribución actual se verifica con *JarIT y los casos condicionados a JAR de src/test.

Comandos PowerShell desde la raíz (JDK verificado: Temurin 21.0.12.1; Maven 3.9.16):

```powershell
$env:JAVA_HOME="$env:USERPROFILE/.jdks/temurin-21.0.12.1"
./mvnw.cmd -v
$agente="-javaagent:$env:USERPROFILE/.m2/repository/net/bytebuddy/byte-buddy-agent/1.18.11/byte-buddy-agent-1.18.11.jar"
./mvnw.cmd test '-Dtest=FinalizacionAnteriorTest,FinalizarOrdenTest' "-DargLine=$agente"
./mvnw.cmd test '-Dtest=AlertManagerFinalizacionTest' "-DargLine=$agente"
./mvnw.cmd test '-Dtest=FinalizacionAnteriorTest#falloTecnicoNoEscapaDelEventoJavaFx' "-DargLine=$agente"
./mvnw.cmd test '-Dtest=FinalizarOrdenTest,AlertManagerFinalizacionTest,AtencionVistaTest,FinanzasFormRegressionTest' "-DargLine=$agente"
./mvnw.cmd clean test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' "-DargLine=$agente"
New-Item -ItemType Directory -Force target/test-temp | Out-Null
$argumentos="-Djava.io.tmpdir=$((Get-Location).Path.Replace('\','/'))/target/test-temp $agente"
./mvnw.cmd test '-Dtest=ComprobanteWordExporterTest' "-DargLine=$argumentos"
./mvnw.cmd test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' "-DargLine=$argumentos"
./mvnw.cmd compile
./mvnw.cmd package '-DskipTests'
git diff --check
```

Comprobación adicional del JAR (usa el classpath de la regresión anterior):

```powershell
[xml]$reporte=Get-Content target/surefire-reports/TEST-com.gatrix.sistemaGatrix.controller.AtencionVistaTest.xml -Raw
$cp=$reporte.SelectSingleNode("/testsuite/properties/property[@name='java.class.path']").value
& "$env:JAVA_HOME/bin/java.exe" $agente --class-path $cp docs/tdd/alertas-finalizacion-4d/VerificarFxmlJar.java target/sistemaGatrix-0.0.1-SNAPSHOT.jar
```

Los comandos con FinalizacionAnteriorTest corresponden a la fase anterior a
retirar los archivos. El agente es el Byte Buddy ya transitivo de Mockito, sin
dependencias nuevas. Logs depurados de rutas del perfil y temporales del sandbox.

## Límites y revisión manual

No se ejecutaron `SistemaGatrixApplicationTests` ni `ProductoStockPostgresIT`:
requieren un datasource/base aislada autorizada. Las pruebas usan mocks de
servicios o repositorios; no prueban persistencia ni rollback reales.

La protección contra duplicados cubre reentrada, selección antigua y el rechazo
secuencial del servicio. La concurrencia entre clientes contra PostgreSQL no se
ensaya ni se altera: finalizarOrden mantiene su findById y transacción actuales.
El foco nativo real y el retorno visual del foco deben revisarse manualmente en
el escritorio habitual: abrir confirmación, recorrer botones con Tab, aceptar,
rechazar, cerrar con X y comprobar que no quedan ventanas detrás de la Shell.
Comprobar también un rechazo por ingreso futuro y el aviso de éxito.

Inconsistencias fuera de alcance observadas: entregar tiene su propio flujo de
confirmación/refresco; otros diálogos/formularios aún presentan errores en labels
o animaciones. No se unifican aquí. Se conserva el pendiente de Almacén descrito
en AGENTS.md. No cambian atajos 4C, validaciones 4A/4B, pagos, entrega, asignación,
stock, comprobantes Word ni la matriz de permisos.

Estado final: misma rama y HEAD inicial; únicamente los cambios enumerados arriba
quedan sin confirmar, preparados para revisión manual. `git diff --check` pasa.
