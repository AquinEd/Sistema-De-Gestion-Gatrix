> NOTA HISTÓRICA 7D.2: las rutas antiguas de scripts citadas aquí se retiraron del árbol actual.

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.
> Se recuperan con `git show a3e1b60:RUTA`. Este informe conserva resultados de su etapa;
> sus comandos ya no son instrucciones de instalación vigentes. Consultar el README principal
> para los dos SQL académicos actuales. No existe actualización automatizada de bases antiguas.

# Etapa 6A — búsqueda de clientes desde Atención

Corrección posterior a las pruebas manuales satisfactorias: [estado visual de
Cliente y mensaje de documento obligatorio, 15/11/2026](correccion-validacion/README.md).
Las evidencias originales siguientes se conservan como histórico de la implementación.

## Entorno y auditoría

Directorio: `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`.
Rama obligatoria e inalterada: `feature/atencion-busqueda-cliente-6a`.
HEAD inicial: `246ec6f33182b44279ac4810f5abf987a72179ca`.
`git status --short` inicial vacío. Se revisaron worktrees, AGENTS.md,
README y diagrama MVC, formulario/controlador reales, CSS forms/general,
Cliente, TipoDocumento, repositorio, servicio, validaciones y máscaras,
Navigator, DialogManager, AlertManager, AccesoService, SesionManager,
ShortcutUtils, evidencias 4C y pruebas existentes de Atención.

JDK efectivo: Eclipse Temurin **21.0.12.1**, Maven Wrapper **3.9.16**;
JavaFX **21.0.6**. La invocación inicial del wrapper en sandbox no devolvió
salida y se interrumpió; fuera del sandbox funcionó con el JDK 21 explícito.
Este diagnóstico de entorno no se considera RED.

| Comportamiento observado | Riesgo | Cambio mínimo | Clases/recursos |
|---|---|---|---|
| No hay buscador ni ClienteService; el repositorio sí ofrece `findByTipoDocumentoAndNroDocumento` | Introducir otra identidad o persistencia | Consulta exacta autorizada en AtencionService | AtencionService, ClienteRepository (sin cambios) |
| Identidad compuesta por tipo y número; `trim()` al guardar | Confundir DNI/RUC/CE o alterar CE | Mismos validadores y normalización | ValidationUtils (sin cambios), controlador |
| `resolverCliente` reutiliza por documento **y actualiza** nombre, teléfono y correo al guardar | Cambiar silenciosamente el contrato existente o editar una ficha recuperada | Conservar API anterior y añadir ID recuperado opcional con recarga y comprobación documental | AtencionService |
| Formulario prototype y validación por apertura | Asociación o respuesta de una apertura anterior | Estado por controlador, cancelación al ocultar, versión documental | AtencionFormController |
| Enter/Escape locales con liberación 4C | Sustituirlos o acumular handlers | Mantener ShortcutUtils y registrar Ctrl+B solamente sobre Documento | Controlador, FXML; ShortcutUtils sin cambios |
| Cargas iniciales síncronas, sin infraestructura asíncrona reutilizable | Bloquear JavaFX con una consulta adicional | Task y un hilo virtual por búsqueda en curso | Controlador |
| El guardado extraía literalmente mensajes ERROR de PostgreSQL | Exponer detalles SQL y documento en un conflicto | Mensaje de integridad controlado, sin cambiar el flujo transaccional | AtencionFormController |

JPA y `scripts/db/v4.6/01_creacion_desde_cero.sql` declaran
`uq_cliente_documento(tipo_documento,nro_documento)`. No se verificó su
instalación en una base concreta y no se modificaron SQL, entidades ni repositorios.

## Diseño y contrato de guardado

Botón **Buscar cliente** junto al número, tooltip e indicación discreta de
Ctrl+B, usando CSS existente. Ambos llaman a `buscarCliente()`.
Ctrl+B opera exclusivamente con el foco en Documento, en la ventana visible
de ese formulario, sin Alt/Shift/Meta. Solo entonces consume el evento.
No se registra nada en Shell ni en aceleradores globales. La repetición de B
se ignora hasta soltar la tecla o perder el foco. El registro se sustituye al
reasignar Stage y se retira en WINDOW_HIDDEN. Enter/Escape conservan 4C.
El botón mantiene la navegación y activación nativas de JavaFX.

Documento vacío, tipo ausente o documento inválido muestran advertencia de
AlertManager sin consultar ClienteRepository. Se reutiliza
`ValidationUtils.isValidDocumento`: DNI ocho dígitos, RUC once y CE con el
contrato existente. Las máscaras del formulario no cambian: numéricas para
DNI/RUC y límite de quince caracteres para CE. Normalización: **trim()**;
sin quitar caracteres internos ni convertir CE a mayúsculas.

La consulta es transaccional de solo lectura y exige `Modulo.ATENCION` antes
del repositorio. AccesoService recarga usuario y empleado activos; administrador
y recepcionista acceden, operario no. También se revalida al terminar la tarea,
fuera de JavaFX. No se registran documentos ni se consulta ningún servicio externo.

Se completan solo nombre/razón, teléfono y correo. Tipo y número visibles son
la entrada de la búsqueda. No se consulta ni selecciona un vehículo y no se
tocan placa, marca, modelo, color, servicios, operario, fechas ni estado.
Si algún valor no vacío es diferente se solicita una única confirmación mediante
AlertManager. Campos vacíos o exactamente iguales no requieren confirmación.
Cancelar conserva los textos y únicamente una asociación todavía compatible.

El cliente encontrado conserva su ID en `clienteRecuperado`; sus tres campos
quedan en **solo lectura**, con indicación visible, porque esta etapa no edita
fichas. Al guardar se recarga por ID dentro de la transacción existente y se
compara tipo/número con el documento normalizado. Si desapareció o ya no coincide,
se rechaza; no se crea un sustituto. No se invoca save de Cliente ni se modifican
sus propiedades. El vehículo y los detalles siguen usando el flujo anterior.

Sin cliente recuperado, la firma anterior de guardarOrden conserva su contrato:
resuelve por tipo/número, crea si no existe, o reutiliza **y actualiza** sus datos
si existe. No se ha introducido otra vía de creación. Por tanto, escribir manualmente
un documento existente sin aceptar una recuperación mantiene ese comportamiento
histórico. También se mantiene la protección de placa perteneciente a otro cliente.

## Integridad, concurrencia y cierre

Cada cambio efectivo del par tipo/número incrementa una versión. Un cambio de
formato cuyo trim produce el mismo documento mantiene la asociación. El cambio
A → B invalida inmediatamente el ID. Se limpian únicamente los valores que aún
son iguales a los recuperados y se conservan eventuales cambios manuales con
un aviso para revisarlos; los campos vuelven a ser editables.

Task consulta fuera del JavaFX Application Thread y presenta resultados en él.
Solo hay una búsqueda en curso: clics/repeticiones no lanzan otra, el botón se
deshabilita y guardar retorna mientras la consulta o su confirmación están pendientes.
No hay caché ni debounce nuevo ni temporizadores. Se descartan respuestas de una
versión anterior, incluso tras A → B → A. Se comprueba de nuevo la versión después
de la confirmación modal. WINDOW_HIDDEN cancela con interrupción, invalida respuestas,
retira handlers y cierra la sesión de validación. La cancelación JDBC es de mejor
esfuerzo: aunque el driver no interrumpa una consulta, su resultado no se aplica.

Optional vacío produce **Cliente no encontrado**, permite continuar y conserva
el documento y los datos manuales; no crea registros. Si una segunda consulta ya
no encuentra el cliente asociado, también retira esa asociación y los textos
recuperados intactos. El fallo técnico tiene otra alerta, con texto controlado;
no se convierte en ausencia. La autorización se delega a Navigator antes de tratar
errores técnicos, incluidas las respuestas de tareas obsoletas con sesión inválida.
También se eliminó la extracción literal del mensaje SQL al guardar ante
DataIntegrityViolationException. El formulario presenta un mensaje de conflicto
controlado; no expone nombres de restricciones ni documentos. Esto se reprodujo
con un RED específico antes de corregirlo.

## Evidencias TDD

Todos los datos de prueba son sintéticos. Los logs no contienen credenciales,
consultas de una base real ni datos personales reales.

Para los comandos Maven se configuró en el proceso:

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
./mvnw.cmd -v
```

| Evidencia | Comando/resultado observado |
|---|---|
| `01-red.log` | `./mvnw.cmd test '-Dtest=BusquedaClienteServiceTest,AtencionEdicionTest'`: 5 pruebas, 2 fallos y 2 errores por método ausente; la caracterización existente AtencionEdicionTest pasa |
| `02-red-ui.log` | `./mvnw.cmd test '-Dtest=BusquedaClienteFormTest'`: FXML real mediante Spring; falla porque no existe btnBuscarCliente |
| `03-green-inicial.log` | Primera integración: 19 pruebas, un error en limpieza de EstimacionAtencionFormTest; no se etiqueta como GREEN completo |
| `04-green.log` | `./mvnw.cmd test '-Dtest=BusquedaClienteServiceTest,BusquedaClienteFormTest,AtencionClientePersistenciaTest,AtencionEdicionTest,EstimacionAtencionFormTest'`: 32 pruebas correctas |
| `05-refactor.log` | Mismo comando: 39 pruebas correctas tras extraer desvinculación común, usar invocación directa en tests y ampliar seguridad/cierre/CE |
| `06-regresion.log` | `./mvnw.cmd test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' '-Dgatrix.busqueda.capture=true'`: 514 pruebas, 2 errores de configuración JAR y 2 omitidas; no se considera regresión correcta |
| `07-red-integridad.log` | `./mvnw.cmd test '-Dtest=BusquedaClienteFormTest#conflictoDeUnicidadAlGuardarNoMuestraSqlNiDocumento'`: reproduce la exposición de un mensaje SQL sintético al guardar |
| `08-green-final.log` | Comando focalizado de 04 con `'-Dgatrix.busqueda.capture=true'`: 43 pruebas, cero fallos/errores, una omitida por necesitar el JAR |
| `09-compile.log` | `./mvnw.cmd compile`: BUILD SUCCESS, JDK 21 |
| `10-package.log` | `./mvnw.cmd package '-DskipTests'`: BUILD SUCCESS, JAR ejecutable empaquetado; no se arrancó |
| `11-regresion-final.log` | Regresión final con ambas propiedades JAR: **516 pruebas, cero fallos, errores y omisiones**, BUILD SUCCESS |

El RED de servicio usó reflexión para observar la capacidad ausente sin un fallo
de compilación; después se sustituyó por invocación directa. No se atribuye un RED
individual a todos los casos añadidos después. Las dos pruebas explícitas
`caracterizacionFlujoAnterior...` documentan creación y actualización histórica;
se añadieron con la cobertura de persistencia durante GREEN.

El error de `03-green-inicial.log` se originó al ejecutar
`Navigator.init(stageAnterior)` con null en el finally de la prueba existente,
cuando se ejecuta sin Navigator previo. Se corrigió solo la limpieza del fixture:
restaura el stage nulo por reflexión si corresponde. No cambió Navigator productivo.

En `06-regresion.log` se incluyeron dos IT de recursos mediante el patrón `*`.
EmpleadosFiltrosJarIT y FinanzasJarIT necesitan `gatrix.testJar`; otras pruebas
de recursos se omiten si no se proporciona `gatrix.resourceJar`. Se diagnosticó
su falta y se empaquetó antes de repetirlas. No se las excluyó para conseguir GREEN.

```powershell
./mvnw.cmd test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' `
  '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' `
  '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' `
  '-Dgatrix.busqueda.capture=true'
```

Se inspeccionó visualmente la captura del FXML real con general.css, modules.css
y forms.css: *(captura de evidencia retirada en 7F.3)*. Se corrigió la alineación superior
del tipo de documento y se colocó el botón en la misma fila que el número, con
la indicación debajo. El estado vacío no reserva espacio. El scroll y los botones
Guardar/Cancelar permanecen accesibles.

## Cobertura y límites

| Requisitos | Evidencia ejecutable |
|---|---|
| Consulta exacta, trim, tipo, inválidos sin repositorio, error diferente de ausencia | BusquedaClienteServiceTest |
| Autorización real por cargo y usuario desactivado | BusquedaClienteServiceTest.permisosRealesPorCargo, regresión AccesoServiceTest/AutorizacionServiciosTest |
| Solo campos cliente, ID al guardar, confirmación/aceptación/cancelación, iguales sin confirmación | BusquedaClienteFormTest |
| A → B, CE con espacios equivalentes, cambio de tipo, error tras cambiar documento | BusquedaClienteFormTest |
| Respuesta tardía A → B y A → B → A, una consulta en curso, cierre/cancelación | BusquedaClienteFormTest |
| Ctrl+B local, repetición y reinstalación, FXML real con controllerFactory Spring y CSS | BusquedaClienteFormTest |
| Guardado sin duplicar ni modificar ficha, ID ajeno y cliente eliminado, flujo anterior | AtencionClientePersistenciaTest |
| Enter/Escape, reaperturas prototype, estimaciones y órdenes cerradas | EstimacionAtencionFormTest, ShortcutUtilsTest |
| Atención existente, permisos, filtros y paginación anteriores | Regresión sin PostgreSQL |

Los controles, Stage y Scene son JavaFX reales con servicios/repositories simulados;
no son pulsaciones físicas ni una prueba de accesibilidad con lector de pantalla.
No se inicia Spring Boot con datasource. Se excluyen expresamente
SistemaGatrixApplicationTests.contextLoads y ProductoStockPostgresIT: no existe
autorización ni configuración de una base aislada para esta tarea. La atomicidad
y unicidad reales en PostgreSQL no se vuelven a certificar mediante mocks.

## Archivos y revisión

Producción: AtencionFormController.java, AtencionService.java y atencion-form.fxml.
Pruebas nuevas: BusquedaClienteServiceTest.java, AtencionClientePersistenciaTest.java
y BusquedaClienteFormTest.java. Prueba existente: limpieza de EstimacionAtencionFormTest.java.
Documentación y evidencias: esta carpeta. Se reutiliza CSS sin modificarlo.

Pendiente de 6B: búsqueda explícita de vehículos y decisión sobre sus vínculos con
cliente; esta etapa conserva la validación de propietario por placa. Sin búsqueda
por nombre, autocompletado, edición de fichas, permisos nuevos, dependencias,
entidades, migraciones ni cambios en filtros/paginación 5C/5G.4.

Revisión manual sugerida: foco y tooltip de Ctrl+B, activación por Space del botón,
confirmación de reemplazo, documento A → B y placa de otro propietario. La ficha
recuperada usa datos de solo lectura; para cambiar de cliente se modifica el
documento y se busca nuevamente.

Estado final: rama `feature/atencion-busqueda-cliente-6a` y HEAD
`246ec6f33182b44279ac4810f5abf987a72179ca` conservados. Cuatro archivos
versionados modificados, tres pruebas nuevas y esta carpeta documental nueva;
índice vacío. `git diff --check` correcto. Compilación y empaquetado correctos;
regresión final de **516 pruebas correctas**, sin omisiones dentro de la selección.
Las dos pruebas dependientes de PostgreSQL se excluyeron mediante el comando.

La regresión existente regeneró cuatro PNG de `login-shell-ventanas-5b/visuals-ajustes`.
Se repusieron únicamente esas salidas generadas con sus blobs originales de HEAD,
comprobando sus hashes. No quedan modificaciones de evidencias históricas.
Sin commit, push ni operaciones Git destructivas. El estado completo se conserva
en [resumen histórico: 12-estado-final.log](../cierre-academico-7f3/archivos-retirados.tsv).
