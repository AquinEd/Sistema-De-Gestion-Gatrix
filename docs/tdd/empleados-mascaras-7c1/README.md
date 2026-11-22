# Etapa 7C.1 — Restricción de entrada de DNI en Empleados

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## 1. Auditoría inicial

Trabajo en `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`, rama obligatoria
`fix/empleados-mascaras-7c1`, HEAD inicial `d9534a3452fda32f71878f285406d095081e737b`.
`git worktree list`, `git branch --show-current`, `git rev-parse HEAD` y
`git status --short` confirmaron el worktree correcto y un árbol inicialmente limpio.
Se leyó `AGENTS.md`. No se creó otra rama ni se hizo commit/push.

Se inspeccionaron `EmpleadoFormController`, `EmpleadosController`, el FXML
`views/formularios/empleado-form.fxml`, `EmpleadoGestionService`, `EmpleadoService`,
`Empleado`, `EmpleadoRepository`, `ValidationUtils`, `FormValidationSession`,
`DialogManager`, los SQL versionados V4.6 y las pruebas existentes de Empleados,
validación, selección y atajos. No se arrancó Spring Boot ni se conectó PostgreSQL.

El módulo abre el formulario por `DialogManager` con un controlador Spring prototype.
`initialize()` crea una sesión de validación; `configure()` carga los datos; Guardar
valida antes de llamar al servicio, ejecuta el callback de refresco y cierra.
Cancelar cierra sin guardar. `WINDOW_HIDDEN` libera la sesión, sus observadores y estilos.
La nueva restricción no añade listeners ni cambia ese ciclo.

## 2. Campos y reglas verificadas

| Campo real | Entrada y obligatoriedad existentes | Alcance 7C.1 |
| --- | --- | --- |
| `dni` (TextField) | Obligatorio, exactamente 8 dígitos ASCII | Filtro de 0 a 8 dígitos durante edición; 8 al validar |
| `nombres`, `apellidos` | Obligatorios, hasta 80 caracteres tras trim | Sin cambios |
| `cargo` (ComboBox) | Obligatorio | Sin cambios |
| `nombreUsuario` | Si se asigna cuenta: 4–30 caracteres `[A-Za-z0-9._-]` | Sin cambios |
| `clave` (PasswordField) | Cuenta nueva: mínimo 8, no solo espacios; vacía en cuenta existente conserva hash | Sin cambios |

**No existe teléfono en Empleados**, ni en el formulario, DTO o entidad. La regla
de teléfono de 9 dígitos que comienza en 9 pertenece a Clientes y no se aplica aquí.
La cuenta es opcional; DNI no lo es. No se restringieron búsquedas ni otros controles.

`ValidationUtils.isValidDni()` usa `[0-9]{8}`. El servicio comprueba `\d{8}` sobre
el documento limpiado por su función existente `limpiar`; conserva además unicidad,
autorización y reglas de cuentas. El DNI es `String` en DTO, entidad y servicio.
El SQL V4.6 declara `VARCHAR(8) NOT NULL`, unicidad y
`ck_v46_empleado_dni CHECK (dni ~ '^[0-9]{8}$')`.
Esto describe los scripts versionados: no se verificó su instalación en ninguna BD.

## 3. Defectos reproducidos y propuesta previa

Antes del cambio no había TextFormatter ni filtro de teclado en DNI. Las inserciones
y sustituciones aceptaban letras, símbolos y más de 8 caracteres. El pegado también
los aceptaba; el rechazo solo ocurría al validar. El `trim()` de la validación local
permitía que un histórico con espacios llegara al servicio y pudiera normalizarse.

Se comunicó antes de implementar: proteger solo DNI mediante un filtro local,
rechazar la operación inválida completa, conservar históricos sin modificarlos al abrir
y mantener la validación de negocio. La máscara numérica compartida elimina letras
de una entrada mixta; reutilizarla habría transformado arbitrariamente lo pegado.

## 4. RED real y diagnóstico separado

`red-confirmado.log`: **7 pruebas, 4 fallos, 0 errores**, contra el controlador original.
Fallos observables: insertar `7` sobre `00123456` produce `001234567`; pegar
`123456789` reemplaza el DNI; un histórico con espacios invoca el servicio sin
corrección explícita. La prueba de ciclo también detectó la ausencia de formatter.
Las otras tres pruebas caracterizaban comportamientos que ya funcionaban.

`red.log` conserva la primera ejecución. El portapapeles nativo no devolvía texto
al control, incluso mostrando una ventana (`red-pegado.log`). Ese fallo de entorno
no se contabiliza como defecto del producto. Se repitió RED usando `Clipboard`
simulado y `TextField.paste()` real, como en `MascaraDocumentoAtencionTest`.
No se confundió una avería de portapapeles con un rechazo válido del filtro.

El primer `mvnw -v` sin JAVA_HOME quedó sin salida; fue cancelado. Se diagnosticó
aparte y se comprobó Maven Wrapper 3.9.16 con Temurin **21.0.12.1**. No cuenta como RED.

## 5. Implementación y refactor

Un `TextFormatter<String>` en `initialize()` filtra el texto resultante completo
con `[0-9]{0,8}` y devuelve `null` ante un cambio inválido. No convierte a números,
no recorta ni elimina caracteres pegados y devuelve los cambios admitidos intactos,
preservando el comportamiento normal de selección y cursor de JavaFX.

`configure()` permite cargar el DNI persistido literalmente mediante una bandera
de instancia limitada con `try/finally`. Los históricos inválidos pueden borrarse
parcial o totalmente, o sustituirse por un valor válido; no se permiten inserciones
que dejen un resultado inválido. La validación local ya no usa trim y exige corrección
antes de guardar. El trim preexistente del servicio se conserva para no cambiar sus
reglas en esta etapa; el formulario no normaliza silenciosamente el documento.

El filtro se instala una vez por instancia, no al configurar o mostrar la ventana.
No añade referencias estáticas, observadores, dependencias ni utilidades genéricas.
Se mantuvo el filtro local: solo hay un control afectado y no hay duplicación que extraer.
El refactor ajustó la legibilidad y reforzó pruebas de caracteres y estilos locales;
se volvió a ejecutar la regresión focalizada.

FXML, CSS, entidades, repositorios, servicios, SQL y migraciones permanecen intactos.
No se implementó detección de cambios sin guardar (7C.2).

## 6. GREEN y comandos reproducibles

Todos los comandos Maven usan estas variables, sin datasource:

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:Path="$env:JAVA_HOME/bin;$env:Path"
$agente="-DargLine=-javaagent:$env:USERPROFILE/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -v
./mvnw.cmd -o test $agente '-Dtest=EmpleadoMascarasTest' # RED original
./mvnw.cmd -o test $agente '-Dtest=EmpleadoMascarasTest,EmpleadoDniTest,EmpleadoClaveTest'
./mvnw.cmd -o test $agente '-Dtest=EmpleadoMascarasTest,EmpleadoDniTest,EmpleadoClaveTest,EmpleadosFiltrosTest,EmpleadosFiltrosVisualTest,EmpleadosCsvExportacionTest,FinanzasFormRegressionTest,TablasSeleccionTest,ShortcutUtilsTest'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests'
./mvnw.cmd -o compile package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=EmpleadoMascarasJarIT,EmpleadosFiltrosJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

`green.log`: **20 pruebas, 0 fallos/errores/omitidas**.
`refactor-focalizadas.log`: **54 pruebas, 0 fallos/errores/omitidas**.
`regresion.log`: **668 pruebas, 0 fallos, 0 errores, 5 omitidas** por condiciones de
pruebas existentes: cuatro requieren `gatrix.resourceJar` y la de búsqueda de cliente
requiere `gatrix.testJar`; esas propiedades no se pasan a la suite general.
La comprobación de JAR de Empleados se ejecuta explícitamente después de empaquetar.
`package.log`: **BUILD SUCCESS**, compilación y empaquetado con pruebas omitidas
en ese comando; las suites se ejecutaron por separado.
`jar.log`: **2 pruebas, 0 fallos/errores/omitidas**, recursos de formulario y módulo.
`git diff --check`: sin incidencias.

La regresión regeneró cuatro PNG versionados de la etapa 5B. Como esos archivos
estaban limpios en la auditoría inicial, se restauraron exclusivamente esas salidas
de pruebas para preservar la evidencia histórica. No forman parte del cambio 7C.1.

## 7. Teclado y pegado automatizados

`EmpleadoMascarasTest` usa el FXML real con fábrica Spring, sesión de validación real
y servicios/alertas simulados. Todo acceso a controles ocurre en el hilo FX.

| Operación | Resultado comprobado |
| --- | --- |
| Inserción carácter a carácter de `00123456` | Acepta los 8 caracteres y conserva ceros |
| Letras, espacios, signos, dígitos Unicode y noveno dígito | Rechaza el cambio |
| Pegado válido `00123456` | Acepta literalmente |
| Pegado mixto, con espacios o demasiado largo | Conserva valor, selección y cursor anteriores |
| Sustituir selección intermedia con `98` | Sustituye solo el rango y sitúa cursor al final de lo insertado |
| Pegar sobre `0012` el texto `3456` | Completa `00123456` |
| Pegar en campo completo sin espacio disponible | Rechaza sin mover el cursor |
| Borrar carácter intermedio, seleccionar todo y borrar | Permite edición temporal y vacío |
| Reemplazar todo | Conserva ceros y acepta un nuevo DNI válido |
| Cargar históricos inválidos | Muestra el original, bloquea guardar hasta corregir |

La escritura se simula mediante operaciones de edición reales (`replaceSelection`,
`insertText`, `deletePreviousChar`, `deleteNextChar`, `selectAll`); no son pulsaciones
físicas. `selectAll` más borrado ejercita el efecto de Ctrl+A y Delete. El pegado
invoca `paste()` con fuente simulada, sin depender del portapapeles nativo.

## 8. Regresión JavaFX y servicio

Se cubren alta y edición sin cuenta (datos opcionales), ceros transmitidos al servicio,
callback único, cierre tras guardar, error de negocio mostrado con el mecanismo existente,
DNI vacío/corto con advertencia, resumen y estilo local, carga histórica y cancelación.
Tres aperturas independientes verifican el formatter por instancia, cierre de sesión y
ausencia de guardado al cancelar. Las pruebas del servicio son de caracterización,
con repositorios mock: demuestran que rechaza DNI inválidos aun sin formulario.

La regresión incluye filtros, paginación, selección, exportación CSV, pruebas visuales
automatizadas, validación de contraseñas y los atajos compartidos. No se introducen
handlers de teclas. Empleados no instala actualmente los atajos de diálogo compartidos;
esta etapa conserva su comportamiento existente de Enter/Escape.
El FXML mantiene sus etiquetas, prompts, orden de navegación y presentación de errores.
No se realizó una auditoría manual de lector de pantalla.

`EmpleadoMascarasJarIT` y `EmpleadosFiltrosJarIT` cargan FXML y recursos relativos
desde `BOOT-INF/classes` del JAR empaquetado con fábrica Spring y mocks. Los controladores
se ejecutan desde el classpath de prueba; no es un arranque del ejecutable con BD.

## 9. Comprobaciones manuales pendientes y límites

- Escribir y pegar con teclado/ratón y portapapeles real de Windows, incluido Ctrl+A/Delete.
- Revisar percepción de rechazo de pegado inválido, foco, Tab, Enter y Escape en la aplicación.
- Revisar con lector de pantalla los mensajes y las etiquetas existentes.
- Alta, edición y cancelación en una ejecución interactiva autorizada del sistema.
- Los históricos inválidos requieren corrección explícita para guardar; no se migran datos.

No se afirma haber realizado pruebas manuales en pantalla. Las ventanas creadas por
JUnit forman parte de las pruebas automatizadas. No se usó PostgreSQL real ni se
ejecutaron migraciones. `SistemaGatrixApplicationTests` y las IT PostgreSQL quedan
fuera de la regresión sin datasource por diseño.

## 10. Archivos y estado Git

- Modificado: `src/main/java/com/gatrix/sistemaGatrix/controller/formularios/EmpleadoFormController.java`.
- Nuevos: `src/test/java/com/gatrix/sistemaGatrix/controller/EmpleadoMascarasTest.java` y `EmpleadoMascarasJarIT.java`.
- Nuevo: `src/test/java/com/gatrix/sistemaGatrix/model/service/EmpleadoDniTest.java`.
- Nuevos: este README y logs de evidencia en `docs/tdd/empleados-mascaras-7c1/`.

Rama `fix/empleados-mascaras-7c1`, HEAD sin cambios. Sin commit ni push.
