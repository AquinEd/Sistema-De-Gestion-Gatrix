# 7B.1 — Exportación CSV de Empleados

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## Auditoría y alcance

Auditoría del 15/11/2026 (America/Lima), en `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`.
Rama obligatoria `fix/empleados-csv-seguro-7b1`, HEAD inicial `c2577eecd81b2d4ab68f0e0feecbb3bd5f5950f7`.
`git status --short` inicialmente vacío; `main` local apunta al mismo HEAD y el diff del controlador contra main era vacío. No se consultó ni actualizó un main remoto.

Se leyeron AGENTS.md, EmpleadosController, EmpleadoGestionService (incluido el record EmpleadoVista), empleados.fxml,
EmpleadosFiltrosTest, EmpleadosFiltrosJarIT y EmpleadosFiltrosVisualTest. Se revisaron los controles de acceso de Shell y AccesoService.
El controlador es un componente Spring prototype, con estado de filtros, página y caché por apertura. Los listeners se asocian a sus controles; este cambio no añade listeners, temporizadores ni estado compartido.
Shell restringe Empleados al administrador y el servicio comprueba ese permiso en sus operaciones. La exportación conserva el comportamiento de consumir la vista ya cargada: no reconsulta permisos ni repositorios ni altera sus reglas.

El único exportador CSV encontrado en `src/main/java` era éste. BoletaInternaController usa un selector para Word y no comparte esta lógica; no se modifica.

| Columna | Procedencia |
|---|---|
| Código | EmpleadoVista.codigo(), derivado del ID (`EMP-%04d`) |
| DNI | Empleado.dni, cadena |
| Nombres | Empleado.nombres |
| Apellidos | Empleado.apellidos |
| Cargo | Enum traducido: Administración, Recepción, Operaciones |
| Estado | Empleado.activo → Activo/Inactivo |
| Usuario | Usuario.nombreUsuario, nullable |
| Estado cuenta | Presencia de cuenta y usuarioActivo → Sin cuenta/Habilitada/Deshabilitada |

Nombres, apellidos y usuario son los principales textos controlables. El usuario permite guion inicial en la validación existente; no es correcto confiar sólo en la validación de alta. Se codifican todas las celdas exportadas, sin modificar entidades, vistas, validaciones, usuarios, claves, repositorios o esquema. EmpleadoVista no contiene contraseñas ni hashes; el serializador selecciona sólo las ocho columnas y tampoco exporta ultimoAcceso.

## Riesgo y RED real

El método original `csv(String)` únicamente rodeaba con comillas y duplicaba comillas internas. Una hoja de cálculo puede interpretar el contenido de una celda CSV citada como fórmula. Por ejemplo, `=1+1`, `+1+2`, `-1+2`, `@SUM(1;2)` o espacios antes de `=1+1` seguían sin tratamiento de texto. No se ejecutó ninguna fórmula.

Primero se añadió EmpleadosCsvCeldaTest sin cambios de producción. Un adaptador de prueba invocaba por reflexión `EmpleadosController.csv(String)` sobre `new EmpleadosController(null, null)`: no iniciaba JavaFX ni Spring.
La aserción exigía que la celda comenzara con comilla doble seguida de apóstrofo; para `=1+1` la implementación original devolvía `"=1+1"` y fallaba. Otras aserciones exigían que los saltos de línea de los datos no sobrevivieran como separadores físicos.

Comando: `./mvnw.cmd test '-Dtest=EmpleadosCsvCeldaTest'`.
Resultado: **37 casos, 28 fallos, 0 errores**; 22 fallos de neutralización y 6 de líneas físicas. Los nueve casos normales/null/vacío pasaban. Evidencia íntegra: [resumen histórico: red.log](../cierre-academico-7f3/archivos-retirados.tsv).
El nombre de paquete del test en RED era `controller`; tras la extracción se trasladó a `empleados.export` y el adaptador llama directamente a la misma responsabilidad, ahora sin reflexión.

Un primer `mvnw -v` sin JAVA_HOME quedó sin salida y fue cancelado. Se diagnosticó aparte fijando Temurin 21; ese problema de entorno no cuenta como RED.

## Estrategia y referencias

Fuentes primarias consultadas:

- [OWASP CSV Injection](https://community.owasp.org/attacks/CSV_Injection).
- [OWASP ASVS 5.0.0, V1.2.10](https://github.com/OWASP/ASVS/blob/master/5.0/docs_en/OWASP_Application_Security_Verification_Standard_5.0.0_en.json).

La codificación ocurre por celda, exclusivamente en EmpleadosCsv:

1. `null` y vacío producen una celda vacía citada.
2. Se inspecciona el prefijo por puntos de código, sin aplicar trim. Se atraviesan espacios Unicode (`isWhitespace`/`isSpaceChar`), controles ISO (C0/C1) y caracteres de formato Unicode (categoría Cf).
3. Un primer carácter significativo `=`, `+`, `-`, `@`, o su variante de ancho completo `＝`, `＋`, `－`, `＠`, exige tratamiento de texto. Un control o carácter Cf en el tramo inicial también lo exige, aunque no haya fórmula después. Incluye TAB, NUL, CR, LF, ESC, BOM, espacio de ancho cero y word joiner.
4. Se antepone un apóstrofo al valor completo, **antes** del escape CSV; no se eliminan los espacios iniciales legítimos.
5. Los saltos de línea de datos se representan visiblemente: CR → `\r`, LF → `\n`, NEL → `\u0085`, separadores Unicode de línea/párrafo → `\u2028`/`\u2029`. Son caracteres literales de salida: cada registro ocupa una sola línea física. Esta representación no pretende ser una codificación reversible (un texto que ya contiene `\n` puede verse igual).
6. Se duplican todas las comillas dobles y se encierra cada celda de datos entre comillas dobles. Separadores y comillas dentro de un valor permanecen en esa celda. Un signo de fórmula en medio de texto normal no requiere prefijo porque no puede iniciar otra celda tras el escape.

Se mantiene la cabecera literal sin comillas, el separador `;`, BOM UTF-8, CRLF entre registros y ausencia de CRLF final, igual que antes. No hay dependencia nueva. EmpleadosCsv es una clase pura en un paquete de exportación específico del módulo, siguiendo el precedente de finanzas.export.

### Compatibilidad y decisión apóstrofo/tabulación

ASVS 5.0 V1.2.10 recomienda apóstrofo para los caracteres especiales iniciales y escape estructural CSV. Se elige ese tratamiento explícito y verificable, aplicándolo sólo a valores peligrosos. El apóstrofo puede resultar visible o formar parte del texto importado según el programa.

OWASP advierte que Excel puede retirar comillas o escapes al guardar y reabrir CSV; la protección inicial no garantiza protección después de esa transformación. Su alternativa para Excel es anteponer TAB dentro de la celda citada, pero TAB pasa a formar parte del valor y su comportamiento puede diferir en otras aplicaciones. No se añade TAB ni se combinan técnicas sin pruebas de compatibilidad; las tabulaciones que ya proceden del dato se mantienen después del apóstrofo. **No se afirma protección universal, ni resistencia comprobada al guardado/reapertura.**

CSV no expresa tipos de columna: las comillas preservan `00123456` en los bytes exportados, pero no obligan a Excel a conservar los ceros si detecta un número. Se debe importar DNI como texto. No se usa una fórmula del tipo `="00123456"` para forzar el formato.

## GREEN, refactor y pruebas

Entorno comprobado: Maven Wrapper 3.9.16, Temurin **21.0.12.1**, JavaFX 21.0.6; POM Spring Boot 4.1.1 sin cambios.

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:Path="$env:JAVA_HOME/bin;$env:Path"
$agente="-DargLine=-javaagent:$env:USERPROFILE/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -v
./mvnw.cmd test '-Dtest=EmpleadosCsvCeldaTest' # RED antes de corregir
./mvnw.cmd -o test '-Dtest=EmpleadosCsvCeldaTest' # GREEN
./mvnw.cmd -o test $agente '-Dtest=EmpleadosCsvCeldaTest,EmpleadosCsvTest,EmpleadosCsvExportacionTest,EmpleadosFiltrosTest'
./mvnw.cmd -o compile package '-DskipTests'
./mvnw.cmd -o test $agente '-Dtest=EmpleadosCsvCeldaTest,EmpleadosCsvTest,EmpleadosCsvExportacionTest,EmpleadosFiltrosTest,EmpleadosFiltrosVisualTest,EmpleadosFiltrosJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests'
git diff --check
```

La extracción retira la serialización del controlador. El refactor posterior elimina el adaptador redundante de las pruebas de celda; la nueva ejecución cubre también FXML/CSS/imágenes desde el JAR con fábrica Spring y servicios simulados.

| Ejecución | Resultado |
|---|---|
| RED original | 37 casos; 28 fallos; 0 errores |
| GREEN de celdas | 37/37 aprobados |
| CSV y filtros JavaFX | 53/53 aprobados |
| Refactor, JavaFX visual y recursos JAR | 55/55 aprobados |
| Compilación y empaquetado | BUILD SUCCESS |
| Regresión sin datasource | 635 casos: 630 aprobados, 5 omitidos, 0 fallos y 0 errores |
| `git diff --check` | Sin incidencias |

Evidencias de estas ejecuciones: [resumen histórico: GREEN](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: focalizadas](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: refactor y JAR](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: compilación y empaquetado](../cierre-academico-7f3/archivos-retirados.tsv), [resumen histórico: regresión](../cierre-academico-7f3/archivos-retirados.tsv). Los logs GREEN y posteriores son extractos reales de resúmenes Maven; los logs completos quedan en `target/7b1-*.log`.
Los cinco omitidos de esta regresión son variantes de carga desde JAR de Almacén, Atención, búsqueda de cliente, Clientes/Vehículos y navegación, condicionadas a propiedades de JAR ausentes en ese comando. La prueba JAR de Empleados sí se ejecutó explícitamente antes, con éxito.

Las pruebas de celda cubren los cuatro prefijos ASCII y de ancho completo, blancos Unicode, controles/invisibles iniciales, separadores/comillas, saltos de línea, null, vacío, Ñ, tildes y espacios legítimos. Las de documento verifican BOM en bytes, cabecera exacta, traducciones, DNI con ceros, inmutabilidad de la vista y ocho columnas mediante un lector pequeño que consume comillas duplicadas y exige cierre correcto de campos. No se añadió analizador externo.

La integración JavaFX usa empleados.fxml real y un contexto Spring mínimo, sin Boot/datasource. Simula sólo el FileChooser nativo y utiliza archivos temporales para escribir; verifica exportación de diez resultados repartidos en dos páginas, filtros combinados, orden de entrada, cero resultados, cancelación sin acceso a Files y error de escritura con AlertManager. El error esperado registra sólo el tipo técnico, sin ruta, contenido, mensaje de excepción ni stack trace para el usuario.

El orden histórico exportado es el de `filtrados` (servicio ordena por apellidos/nombres). La ordenación por cabecera de TableView se aplica a la página visible y nunca ordenó ese conjunto; se caracteriza y conserva esa diferencia. La exportación no consulta el servicio. La confirmación de sobrescritura sigue en el FileChooser nativo; no se introducen borrados ni confirmaciones sustitutas. Su comprobación interactiva queda pendiente.

Se excluye SistemaGatrixApplicationTests y no se seleccionan los PostgresIT. No se arranca la aplicación ni se accede a PostgreSQL. Las capturas históricas regeneradas por pruebas se preservan byte a byte mediante copia previa; las nuevas capturas visuales de Empleados quedan en target.

## Procedimiento manual preparado

Se detectó Microsoft Office Professional Plus 2016 y Excel MUI 2016 en el registro de aplicaciones instaladas. No se abrió Excel, no se instaló software y no se verificó su funcionamiento. **Compatibilidad manual pendiente** por la instrucción de no ejecutar programas externos.

1. Usar exclusivamente un entorno de prueba y empleados ficticios. Incluir nombres `José Ñúñez`, DNI `00123456`, nombre `=1+1` y otro nombre con `;` y comillas dobles. No cambiar las validaciones normales ni insertar estos ejemplos en producción. Si la UI no admite una variante, generar la muestra desde el serializador en un test, sin persistencia.
2. Exportar desde Empleados con filtros que abarquen más de una página; verificar el número esperado. Cancelar una segunda exportación y confirmar que no aparece archivo. Para un destino existente, cancelar la confirmación nativa de sobrescritura y verificar que conserva su contenido.
3. En Excel usar Datos → Desde texto/CSV (o asistente de importación de texto en Excel 2016), seleccionar UTF-8, delimitador punto y coma y calificador comilla doble. Importar DNI como **Texto**. En Calc usar Archivo → Abrir, UTF-8, separador `;`, delimitador de texto `"`, columna DNI tipo Texto; registrar también la opción de detección de números y evaluación de fórmulas.
4. Confirmar exactamente ocho columnas, acentos correctos y DNI `00123456`. Comprobar tanto el valor como la barra de fórmulas/tipo de celda: `=1+1` debe aparecer como texto (el apóstrofo puede verse) y nunca como resultado `2`. La cadena con comillas y `;` debe ocupar una sola celda. Repetir para `+1+2`, `-1+2`, `@SUM(1;2)`, espacios, controles e invisibles iniciales y ancho completo, sin evaluar fórmulas.
5. Para detectar diferencias del programa, repetir con la apertura directa del CSV sobre una copia. Registrar cualquier pérdida de ceros o cambio de interpretación; no confundir importación como Texto con garantía de apertura automática.
6. Guardar una **copia** CSV, cerrar y reabrir con los mismos ajustes y después mediante apertura directa, si es viable. Comprobar de nuevo que `=1+1` no se vuelve fórmula y que no aparecen celdas extra. Si el programa elimina la protección, registrar versión, configuración, resultado y considerar ese flujo no validado; no habilitar fórmulas ni contenido externo.
7. Anotar programa, versión exacta, configuración regional, método de apertura, delimitador, UTF-8, tipos de columna, visibilidad del apóstrofo, resultados iniciales y tras reapertura. Hasta entonces no se declara compatibilidad con Excel ni Calc.

## Archivos y estado de entrega

- Producción: `controller/modulos/EmpleadosController.java` y nuevo `empleados/export/EmpleadosCsv.java`.
- Pruebas: `EmpleadosCsvCeldaTest`, `EmpleadosCsvTest`, lector auxiliar `CsvLectura` y `controller/EmpleadosCsvExportacionTest`.
- Documentación y evidencias: esta carpeta.

No se modifican FXML/CSS, POM, entidades, servicios ni repositorios. Verificación final: rama `fix/empleados-csv-seguro-7b1`, HEAD `c2577eecd81b2d4ab68f0e0feecbb3bd5f5950f7`, sin cambios en el índice, sin commits ni push. El único archivo previamente versionado modificado es EmpleadosController; los demás archivos de esta entrega son nuevos. Las capturas históricas están intactas. Todos los cambios quedan sin stage para revisión manual.
