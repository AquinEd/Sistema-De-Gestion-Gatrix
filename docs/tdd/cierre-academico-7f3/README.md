# 7F.3 — Cierre académico, documentación y distribución

19/11/2026, America/Lima. Preparado para revisión técnica; la aceptación humana
del destino sigue pendiente. Sin commit ni push.

## 1. Alcance final

Consolidación de documentación existente, retirada de evidencia regenerable,
protección de recursos productivos y verificación del JAR con Java 21. Se
conservan pruebas, reglas de negocio, permisos y transacciones. No se incorpora
caché, funcionalidad, instalador ni runtime Java empaquetado.

Excepción justificada: el arranque externo sin conexión demostró D-7F3-01,
un fallo al abrir la alerta inicial con un propietario sin Scene. Se corrigió
una expresión en JavaFxApplication y se añadió una prueba con alerta real.
No se alteró la clasificación segura de errores de 7F.2.

## 2. Auditoría e inventario inicial

- Worktree: `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`.
- Rama obligatoria y conservada: `docs/cierre-academico-7f3`.
- HEAD inicial: `c1a219c8e22f753613be99d573492e6bc21fb384`; estado inicial limpio.
- AGENTS.md, README, POM y Wrapper revisados. JDK efectivo Temurin 21.0.12.1,
  Maven 3.9.16, Wrapper 3.3.4, Windows 11 amd64. Ejecuciones Maven offline.
- Inventario inicial de `docs`: **661 archivos**, incluidos **72 Markdown**, 294
  logs y 86 PNG de evidencia. Se distinguieron por ubicación, contenido,
  referencias y productores; no se eliminó una carpeta completa por su nombre.
- **99 fuentes Java de pruebas** al inicio, incluidos auxiliares; no equivalen a
  99 clases ejecutadas. Se preservan todas. Se amplía InicioSeguroTest con un caso.
- Recursos productivos: **22 FXML, 10 CSS y 81 imágenes**, preservados. Ninguna
  captura de docs se lee como fixture: CierreVentanasTest y FinanzasFiltrosTest
  escribían allí; ahora sus mismas comprobaciones escriben en target.
- SQL 01 y 02 revisados como contrato académico vigente; sin modificaciones ni
  ejecución SQL en esta etapa. Se conservan los contratos estáticos y el arnés
  PostgreSQL de 7F.1. Su guarda no permite esta rama y no se evade.
- Configuración pública y ejemplo: datasource externo, dev por defecto,
  Hibernate validate y logging seguro de 7F.2. No se imprimieron credenciales
  locales. Se verificó la exclusión del archivo privado del JAR.
- MVC, permisos, informes TDD, instrumentos de rendimiento y exportación de
  evidencia se contrastaron con las rutas y servicios actuales.

El índice al final enlaza los informes históricos por etapa, incluidos sus
anexos desde cada README. Son registros de lo ejecutado entonces; sus cifras no
se presentan como nuevas ejecuciones ni como inventario actual.

## 3. Limpieza aplicada

| Categoría | Archivos retirados | Criterio |
|---|---:|---|
| Logs crudos Maven/PostgreSQL/compilación/entorno | 294 | Informes y totales resumidos conservan el resultado; salida extensa regenerable |
| Capturas de pruebas y respaldos versionados | 86 | Decisión expresa del propietario; ninguna era fixture de entrada |
| Copias históricas de Java/FXML/CSS por fase | 109 | Pruebas permanentes, diffs y Git conservan trazabilidad sin duplicar fuentes |
| Reportes/manifiestos redundantes | 9 | Listados por caso, hashes de capturas/copias retiradas y volcado de hilos |
| Volcados de medición repetidos | 36 | 32 archivos 7F.1 y cuatro agregados 7E.1 sustituidos por métricas tabulares |
| **Total versionado retirado** | **534** | **7 882 122 bytes**, antes de contar los nuevos resúmenes |

El [inventario exacto](archivos-retirados.tsv) enumera ruta, categoría, tamaño y
último resumen Maven disponible de cada log. Ese último resumen no suma las
fases de un archivo ni convierte un fallo de entorno en RED de producto. Cuando
no había total, se indica expresamente y el informe conserva su explicación.
Los archivos anteriores se pueden recuperar desde Git `c1a219c`; no hace falta
conservar el log completo en HEAD para mantener un resultado histórico.

Todas las capturas de evidencia versionadas se retiraron; no quedó un bloqueo
por fixtures. Logos, iconos, imágenes productivas, FXML y CSS permanecen.
Las salidas regenerables nuevas van a target. `.gitignore` excluye logs y
capturas bajo docs, sin afectar images del classpath.

También se retiraron **2 333 salidas locales ignoradas de target (72 884 649
bytes)**: 861 logs (incluidos los nuevos de esta etapa una vez resumidos), 1 070
capturas/respaldos, 14 dumpstream y 388 reportes regenerables XML/TXT. Estas
cifras son independientes de los 534 archivos versionados. Se verificó cada
destino bajo target y se excluyeron directorios de datos PostgreSQL, clases y
recursos productivos/fixtures. No se borraron carpetas a ciegas. Las tres
carpetas temporales propias del ensayo externo se retiraron tras comprobar ruta
y contenido exactos; el JAR final permanece en target.

## 4. Evidencia TDD conservada

Se conservan los 72 documentos Markdown iniciales, sus matrices, secuencias
RED–GREEN–REFACTOR, explicación de fallos de fixtures/entorno, comandos y límites.
Permanecen 13 diffs históricos, baselines, contratos SQL, dos CSV de esquema,
instrumentos baseline de 7E.1/7E.2 y todas las fuentes de prueba funcionales.

7F.1 conserva inventario y suites por clase: **918 casos históricos**, de los
cuales 42 eran PostgreSQL y uno contextLoads. 7F.2 conserva suites y resultados
de intentos: **919 casos históricos sin datasource/JAR**, consolidados como
explica su informe. No se suman entre sí ni con los resultados de esta etapa.
Los listados detallados por caso duplicaban nombres que están en src/test y se
retiraron; los resúmenes por clase permiten auditar los totales.

- [7E.1: 122 registros de medición históricos](../consultas-rendimiento-7e1/evidencias/mediciones-resumen.tsv).
- [7F.1: 32 registros de medición históricos](../regresion-integral-7f1/evidencias/mediciones-resumen.tsv).
- [Inventario de pruebas de 7F.1](../regresion-integral-7f1/evidencias/inventario-pruebas.tsv).
- [Suites finales de 7F.1](../regresion-integral-7f1/evidencias/suites-finales.tsv).
- [Suites finales de 7F.2](../errores-registros-7f2/evidencias/suites-finales.tsv).
- [Intentos resumidos de 7F.2](../errores-registros-7f2/evidencias/resultados.tsv).

Las tablas de mediciones conservan operación, volumen, número de consultas,
entidades y nanosegundos originales. Son muestras completas de operación/ORM,
no percentiles de red ni tiempo exclusivo de servidor. El SQL repetido se retiró
por limpieza documental, sin volver a medir ni cambiar las cifras.

## 5. Enlaces, inventarios y productores reparados

Se sustituyeron inicialmente 124 enlaces a archivos retirados por el inventario
con resultados o notas de retirada; se consolidaron además las referencias a las
mediciones de 7E.1/7F.1, copias por fase y listas de capturas. Los informes antiguos
incluyen una nota de alcance histórico. Se mantiene el relato de observaciones
visuales hechas entonces, sin prometer imágenes inexistentes.

| Productor/documento | Resultado actual |
|---|---|
| README raíz | Instalación, JAR, pruebas, SQL opcional, arquitectura, permisos y deudas |
| Informes TDD históricos | Resúmenes o notas de retirada; reproducción RED anterior mediante Git aislado |
| CierreVentanasTest / FinanzasFiltrosTest | Mismas aserciones; capturas nuevas bajo target |
| Invoke-Regresion.ps1 / Export-Evidencia.ps1 | Salida bajo target/7f1-evidencias; sin cambios en guardas de aislamiento |
| Cuatro Invoke-Phase.ps1 históricos | Salida bajo target/evidencias con validación del destino; guardas históricas conservadas |
| Save-Snapshot.ps1 | Salida bajo target, nombre de fase validado y rutas Java actuales |
| Verificar-Documentacion.ps1 | Comprobación local de destinos/anclas y ausencia de logs/capturas en docs |

No se automatiza el copiado de resultados hacia docs. Antes de incorporar una
nueva evidencia se revisa y resume; no se publican propiedades JVM, datos reales
ni capturas. El helper VerificarFxmlJar.java de 4D queda como instrumento
histórico; las comprobaciones actuales de JAR están en src/test.

## 6. Arquitectura MVC final

La [arquitectura consolidada](../../arquitectura/mvc/README.md) y el
[diagrama PlantUML](../../arquitectura/mvc/diagrama-paquetes-mvc.puml) describen
JavaFX y Spring dentro del mismo proceso, JPA/Hibernate con JDBC directo a
PostgreSQL, servicios transaccionales, repositorios, sesión y navegación.
Incluyen FxExecutor/FxRequest de 7E.2, errores seguros de 7F.2 y publicación Word
posterior al commit. No se describe una API REST inexistente ni asincronía total
que todavía no se midió.

## 7. Matriz de permisos

La [matriz vigente](../../seguridad/permisos.md) contrasta AccesoService.Modulo,
servicios y pruebas. Administrador accede a Dashboard, Atención, Clientes y
vehículos, Almacén, Finanzas y Empleados; recepcionista a Dashboard, Atención,
Clientes y vehículos y Finanzas; operario a Dashboard, Mis Atenciones propias y
Almacén. Documenta agregados compartidos, actividad reciente, avisos y permisos
de operación. La visibilidad JavaFX no concede autoridad. AGENTS.md se actualiza
para incluir los dos módulos que faltaban en su resumen.

## 8. Instalación y ejecución académica

Procedimiento vigente en el [README principal](../../../README.md): Java 21,
PostgreSQL accesible (7F.1 validó 18.3) y pgAdmin. Crear base NUEVA Y VACÍA,
seleccionarla en Query Tool y ejecutar completo
[SQL 01](../../../scripts/01_instalacion_desde_cero.sql); opcionalmente ejecutar
una sola vez [SQL 02](../../../scripts/02_datos_prueba.sql), con datos sintéticos.
No se usan como mecanismo actual las migraciones antiguas ni se limpian bases.

Proporcionar DB_URL, DB_USERNAME y DB_PASSWORD por entorno, o un
application.properties externo junto al JAR. Hibernate validate comprueba el
esquema; no lo crea ni actualiza. admin/admin1234 y demo1234 son claves conocidas
exclusivamente académicas: cambiar desde Empleados antes de otro uso. No hay
cambio obligatorio de clave en el primer acceso.

Empaquetar con Wrapper y ejecutar el JAR copiado a una carpeta independiente.
El receptor necesita Java 21 y PostgreSQL; no necesita Maven ni el repositorio.
No existe EXE/MSI ni runtime integrado. Word se genera con POI y logo del
classpath, sin una plantilla externa; sigue siendo comprobante interno.

## 9. Configuración segura y SQL de demostración

Valores por defecto conservados: `spring.jpa.show-sql=false`,
`spring.jpa.properties.hibernate.show_sql=false` y
`spring.jpa.properties.hibernate.format_sql=false`; bind/extract en OFF.
No se debilita el diagnóstico sanitizado de 7F.2.

Solo para demostración local con datos sintéticos:

```powershell
java -jar target/sistemaGatrix-0.0.1-SNAPSHOT.jar --spring.jpa.show-sql=true --spring.jpa.properties.hibernate.format_sql=true
```

La propiedad explícita hibernate.show_sql puede prevalecer: añadir
`--spring.jpa.properties.hibernate.show_sql=true` si no se muestran consultas.
En distribución, omitir target del nombre del JAR. No habilitar TRACE de valores,
contraseñas ni SQL detallado sobre datos reales. Reiniciar sin los argumentos
restaura el comportamiento seguro. La demostración SQL con base viva no se
ejecutó en 7F.3.

## 10. Verificación del JAR y defecto D-7F3-01

Artefacto final: `target/sistemaGatrix-0.0.1-SNAPSHOT.jar`, **71 834 003 bytes**;
SHA-256 `05D9917D5AF352F2CB68371F1E519489DAF446D3010232D7534DDCAFFB3F7BEB`.
Contiene **230 clases, 22 FXML, 10 CSS y 81 imágenes** de la aplicación.
Las pruebas comparan clases/recursos con target/classes,
comprueban manifest Boot, FXML/CSS/imágenes y exclusión de application-dev.properties.
No se modificaron recursos gráficos ni el POM. La revisión de entradas propias
del JAR no encontró claves privadas, archivos de entorno ni configuración local.
Se conserva el ejemplo público; la búsqueda en fuentes Java/FXML/CSS y
configuración pública no encontró rutas personales absolutas.

**Carpeta independiente del mismo ordenador:** se copió únicamente JAR y
application.properties sintético a una carpeta nueva del directorio temporal,
fuera del repositorio. Java 21 se invocó desde allí con `java -jar`. Se reservó
un puerto loopback sin listener PostgreSQL; no se conectó a una base existente,
no hubo SQL ni escrituras. El aviso real dijo que no se pudo conectar con la
base de datos; al aceptarlo, el proceso terminó con código **0**. El árbol de
accesibilidad permitió observar el mensaje sin guardar capturas de evidencia.
Consola sin URL JDBC, contraseña, NullPointerException ni stack libre; solo
metadatos seguros y el warning conocido de JavaFX en unnamed module.

**Defecto demostrado y ciclo TDD:**

| Fase | Resultado real |
|---|---|
| Hallazgo externo original | exit 1; NullPointerException en HeavyweightDialog.initOwner: ventana inicial sin Scene |
| RED, código original | InicioSeguroTest con alerta real: 1 caso, 1 fallo de aserción, 0 errores/omitidos |
| GREEN | Propietario null mientras falta Scene; misma clasificación/mensaje. 28 casos de arranque, alertas y logging aprobados |
| Revisión posterior | Expresión localizada, sin refactor adicional; nuevo package, arranque externo observado y regresión completa |

La prueba anterior simulaba AlertManager y no detectaba el defecto. El caso
nuevo observa diálogo real, contenido seguro, propietario, aceptación y limpieza
del error en memoria. No inicia datasource. Una repetición intermedia con
Start-Process Hidden no expuso ventana utilizable: se detuvo exclusivamente ese
proceso sin escrituras y se repitió mediante ejecución directa. Su salida forzada
no se cuenta como aceptación ni como fallo nuevo del producto.

**Límite:** esta comprobación externa es de arranque sin conexión y salida
segura. No demuestra Login con validate exitoso desde esa carpeta. El smoke
positivo con PostgreSQL de 7F.1 es histórico y se ejecutó desde el repositorio.
Repetirlo aquí requeriría una ejecución autorizada compatible con la guarda del
arnés. No se cambia la rama, no se reutilizan clústeres anteriores ni se crea un
arnés alternativo para eludirla.

## 11. Pruebas ejecutadas y resultados

| Ejecución / comprobación | Resultado real |
|---|---|
| Wrapper -v | Temurin 21.0.12.1, Maven 3.9.16 |
| compile inicial | BUILD SUCCESS; 17,345 s, advertencias de API obsoleta y tipos no comprobados |
| package inicial y final con -DskipTests | BUILD SUCCESS; último 5,198 s; JAR final indicado arriba |
| Regresión previa al hallazgo | 919/919 aprobadas; 2 min 34 s |
| RED D-7F3-01 | 1 caso, 1 fallo de aserción, cero errores/omitidos; 13,335 s |
| GREEN focal | 28/28 aprobadas; 19,672 s; recompila la corrección |
| **Regresión final sin datasource, con JAR** | **920 casos, 90 clases, 0 fallos, 0 errores, 0 omitidos; 2 min 30 s** |
| Recursos del JAR | 21 casos incluidos en los 920; no sumarlos otra vez. Comparación de clases, FXML, CSS, imágenes, manifest y exclusión privada |
| Word/CSV y rutas históricas | Incluidos en la regresión: POI y filesystem, contratos estáticos y pruebas JavaFX; sin reducción de aserciones |
| Guarda 7F.1 | Seis casos aprobados, cero conexiones PostgreSQL; arnés idéntico a HEAD salvo destino de evidencia |
| Sintaxis PowerShell | Ocho scripts históricos parseados, cero errores; el comprobador nuevo también se ejecutó |
| Documentación | 77 Markdown, 303 enlaces locales y una ancla comprobados, cero rotos; cero capturas/logs en docs |
| Arranque externo negativo corregido | Diálogo de conexión ausente observado, aceptación y exit 0; sin base ni SQL |
| Procesos de pruebas | Cero procesos Java de esta sesión restantes tras finalizar |
| SQL, POM y recursos productivos | Diff vacío; no se modificaron ni ejecutaron los SQL |
| git diff --check | Sin errores |

[Resumen nuevo por clase](pruebas-resumen.tsv), extraído únicamente de los
reportes de la ejecución definitiva: conserva conteos sin propiedades JVM,
salidas de consola ni datos de negocio. Los 920 casos incluyen el nuevo caso
de arranque; no se suman con las selecciones focales ni históricas.

Comandos de reproducción, desde la raíz y con JAVA_HOME en JDK 21:

```powershell
./mvnw.cmd -v
./mvnw.cmd -o compile
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test '-Dtest=InicioSeguroTest#falloDeInicioSinEscenaMuestraAlertaRealSinExponerDatosPrivados' '-Dsurefire.forkedProcessTimeoutInSeconds=60'
./mvnw.cmd -o test '-Dtest=InicioSeguroTest,AlertManagerFinalizacionTest,ErroresSegurosTest,LoggingSeguroTest' '-Dsurefire.forkedProcessTimeoutInSeconds=90'
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test '-Dtest=*Test,!SistemaGatrixApplicationTests,*JarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dsurefire.forkedProcessTimeoutInSeconds=300'
./docs/tdd/regresion-integral-7f1/Comprobar-Ramas.ps1
./docs/tdd/cierre-academico-7f3/Verificar-Documentacion.ps1
git diff --check
```

RED solo falla con la implementación original; con el código final debe pasar.
El primer intento restringido de regresión no completó un resultado funcional:
Mockito no pudo abrir su pipe de instrumentación (acceso denegado). Se interrumpió
y se repitió fuera de ese entorno, sin cambiar producción para sortearlo. No se
cuenta como RED. Antes del hallazgo externo pasaron 919 casos; no se suman con la
regresión posterior que incorpora el caso nuevo.

Excluidas deliberadamente: SistemaGatrixApplicationTests.contextLoads y cinco
clases *PostgresIT (ProductoStock, Finalizacion, RegistroAtencion,
ConsultasRendimiento y RegresionIntegral), sin permisos de ejecución del arnés
en esta rama. No se afirma rollback físico nuevo, pruebas destructivas ni una
suite predeterminada completa con datasource. Los tests JAR sí están habilitados.

## 12. Aceptación manual pendiente en otro Windows

- [ ] Crear base NUEVA/VACÍA en pgAdmin; SQL 01 completo y SQL 02 opcional,
      comprobar objetos y cambiar las claves académicas si corresponde.
- [ ] Copiar solo JAR, instalar/verificar Java 21, configurar conexión externa;
      superar Hibernate validate y observar Login sin el repositorio disponible.
- [ ] Recorrer permisos con los tres cargos, revocación de cuenta y sesión;
      verificar Mis Atenciones propias, consulta Clientes y notificaciones.
- [ ] Registrar/editar/finalizar/pagar/entregar; catálogo/movimientos e historial;
      comprobar fechas y totales persistidos.
- [ ] Generar, abrir y reimprimir DOCX en el procesador Word del destino;
      ensayar carpeta inaccesible/archivo abierto con datos sintéticos.
- [ ] Revisar DPI, monitores, teclado, filtros y cierre normal sin trabajadores
      pendientes, esperando las escrituras activas.
- [ ] Repetir los escenarios humanos pertinentes de 7F.1/7F.2 y registrar
      responsable, entorno y resultado sin publicar capturas ni datos personales.

No se dispone de una segunda máquina Windows verificada en esta sesión. La
carpeta temporal del ordenador de desarrollo no equivale a otro equipo. No hay
instalador Windows para aceptar en esta entrega.

## 13. Defectos y deudas técnicas

[Registro consolidado y priorizado](../../DEUDAS-TECNICAS.md): concurrencia de
catálogo, volumen de listas, I/O FX no medido, latencia/commit real, recuperación
incierta tras reinicio, períodos históricos, aceptación y distribución, síntoma
de alerta de Almacén, espera del ejecutor, claves académicas, DPI/filesystem,
diagnóstico y avisos de compilación. Incluye evidencia y evaluación futura por
cada deuda. D-7F3-01 se considera corregido dentro de los casos ensayados.
7E.3 permanece cerrada sin caché; SUNAT queda fuera de alcance. No se implementan
las deudas durante este cierre.

## 14. Riesgos residuales

La regresión con dobles/JavaFX no reemplaza aceptación humana ni caída real
durante commit. Cancelar una tarea no prueba rollback JDBC y el cierre puede
esperar I/O pendiente. Las garantías de PostgreSQL requieren el esquema
instalado y el contexto correcto; no se atribuyen a una base no inspeccionada.
La instalación académica conserva claves públicas conocidas hasta cambiarlas.
El arranque externo positivo y la verificación en otro Windows siguen pendientes.

## 15. Estado Git y archivos modificados

Misma rama y HEAD inicial. Sin staging, commit ni push; no se modificaron otros
worktrees. SQL 01/02, POM, repositorios, servicios de negocio, entidades y recursos
productivos permanecen sin cambios.

Estado final: **60 archivos rastreados modificados, 534 retirados y ocho archivos
nuevos**, todos sin staging. El inventario de retirados identifica las bajas;
los cambios restantes están agrupados a continuación. Los resultados generados
en target y el JAR no se incorporan a Git.

- README, AGENTS, MVC/PlantUML y documentación TDD: consolidación y enlaces.
- Nuevos matriz de permisos, registro de deudas, este informe, inventario de
  retirados, comprobador documental y resúmenes tabulares de medición/pruebas.
- `.gitignore`, siete scripts de producción de evidencia y dos destinos de
  capturas de tests: salidas regenerables bajo target.
- JavaFxApplication y un caso nuevo en InicioSeguroTest: corrección D-7F3-01.
- 534 archivos documentales retirados, enumerados en el TSV.

Para revisar todos los cambios sin ruido de finales de línea:

```powershell
git status --short
git diff --stat
git diff -- src/main src/test .gitignore
```

## Índice de documentación TDD anterior

Las subetapas y anexos se enlazan desde cada informe. Las fechas, ramas y estados
Git de esos documentos describen su ejecución original, no la rama actual.

| Directorio / informe | Tema registrado |
|---|---|
| [alertas-finalizacion-4d](../alertas-finalizacion-4d/README.md) | Etapa 4D — Alertas de finalización |
| [almacen-filtros-5g3](../almacen-filtros-5g3/README.md) | Almacén — filtros 5G.3 |
| [almacen-ux-filtros-5d](../almacen-ux-filtros-5d/README.md) | Almacén — UX y filtros, etapa 5D |
| [atajos-compartidos-4c](../atajos-compartidos-4c/README.md) | Etapa 4C — atajos compartidos |
| [atencion-concurrencia-finalizacion-7a2](../atencion-concurrencia-finalizacion-7a2/README.md) | 7A.2 · Finalización concurrente de atenciones |
| [atencion-filtros-5g4](../atencion-filtros-5g4/README.md) | Atención — pulido de filtros 5G.4 |
| [atencion-filtros-periodo-5c](../atencion-filtros-periodo-5c/README.md) | Atención — filtros de período, etapa 5C |
| [atencion-ui-v4.5.1](../atencion-ui-v4.5.1/README.md) | V4.5.1 — Presentación del módulo Atención |
| [autorizacion-servicios-v4.7](../autorizacion-servicios-v4.7/README.md) | Etapa 1A · Autorización de servicios |
| [busqueda-cliente-6a](../busqueda-cliente-6a/README.md) | Etapa 6A — búsqueda de clientes desde Atención |
| [busqueda-vehiculo-6b](../busqueda-vehiculo-6b/README.md) | Etapa 6B · Búsqueda de vehículos en el registro de Atención |
| [catalogo-edicion-obsoleta-7a4](../catalogo-edicion-obsoleta-7a4/README.md) | 7A.4 · Edición obsoleta del catálogo |
| [clientes-vehiculos-consulta-6d](../clientes-vehiculos-consulta-6d/README.md) | Clientes y vehículos — etapa 6D de solo consulta |
| [comprobantes-exportacion-v4.8](../comprobantes-exportacion-v4.8/README.md) | Etapa 3F — comprobantes internos / exportación Word v4.8 |
| [comprobantes-historico-7b3](../comprobantes-historico-7b3/README.md) | 7B.3 · Datos de emisión del comprobante interno |
| [comprobantes-publicacion-segura-7b2](../comprobantes-publicacion-segura-7b2/README.md) | 7B.2 — Publicación del Word tras confirmar la emisión |
| [consultas-rendimiento-7e1](../consultas-rendimiento-7e1/README.md) | 7E.1 — Consultas repetidas, N+1 y cargas excesivas |
| [dashboard-actividad-reciente-5e](../dashboard-actividad-reciente-5e/README.md) | Dashboard — Actividad reciente, etapa 5E |
| [empleados-csv-seguro-7b1](../empleados-csv-seguro-7b1/README.md) | 7B.1 — Exportación CSV de Empleados |
| [empleados-filtros-5g2](../empleados-filtros-5g2/README.md) | Empleados — filtros 5G.2 |
| [empleados-mascaras-7c1](../empleados-mascaras-7c1/README.md) | Etapa 7C.1 — Restricción de entrada de DNI en Empleados |
| [entrega-urgencia](../entrega-urgencia/README.md) | Evidencia TDD: urgencia de entrega (V4.3) |
| [entregar-orden](../entregar-orden/README.md) | V4.4 — Entrega real del vehículo: evidencia TDD |
| [errores-registros-7f2](../errores-registros-7f2/README.md) | 7F.2 — Tratamiento de errores y registros seguros |
| [errores-validacion-campos-4b](../errores-validacion-campos-4b/README.md) | Etapa 4B — errores debajo de los campos de Almacén |
| [esquema-fecha-entrega-7d1](../esquema-fecha-entrega-7d1/README.md) | 7D.1 — Auditoría y retirada controlada de fecha_hora_entrega |
| [estimacion-atencion](../estimacion-atencion/README.md) | V4.5 — Estimación automática de Atención |
| [finanzas-pulido-visual-5g](../finanzas-pulido-visual-5g/README.md) | Etapa 5G — Finanzas e icono de ventanas |
| [formularios-cambios-pendientes-7c2](../formularios-cambios-pendientes-7c2/README.md) | 7C.2 · Cambios sin guardar |
| [instalacion-unica-7d2](../instalacion-unica-7d2/README.md) | 7D.2 — Despliegue académico con dos SQL |
| [integracion-finanzas](../integracion-finanzas/README.md) | Integración Finanzas y Empleados — 26/10/2026 |
| [javafx-hilo-interfaz-7e2](../javafx-hilo-interfaz-7e2/README.md) | 7E.2 — Trabajo bloqueante en JavaFX Application Thread |
| [login-shell-ventanas-5b](../login-shell-ventanas-5b/README.md) | Etapa 5B — Login, Shell y ventanas |
| [mis-atenciones-operario-6c](../mis-atenciones-operario-6c/README.md) | Mis atenciones del operario · Etapa 6C |
| [navegacion-permisos](../navegacion-permisos/README.md) | Fix de navegación y permisos |
| [notificaciones-interactivas-5f](../notificaciones-interactivas-5f/README.md) | Notificaciones interactivas · Etapa 5F |
| [notificaciones-visibilidad-v4.8](../notificaciones-visibilidad-v4.8/README.md) | Etapa 3B: autorización de lecturas compartidas |
| [pago-ciclo-vida-7c3](../pago-ciclo-vida-7c3/README.md) | 7C.3 · Ciclo de vida de Pago y cambios pendientes |
| [postgresql-concurrencia-inventario-7a1](../postgresql-concurrencia-inventario-7a1/README.md) | Etapa 7A.1 · Concurrencia y rollback de inventario |
| [regresion-integral-7f1](../regresion-integral-7f1/README.md) | 7F.1 — Regresión integral con Java 21 y PostgreSQL |
| [rollback-integridad-transaccional-7a3](../rollback-integridad-transaccional-7a3/README.md) | 7A.3 · Rollback e integridad transaccional |
| [stock-catalogo-v4.7](../stock-catalogo-v4.7/README.md) | Etapa 1B · Stock e historial al editar el catálogo |
| [tablas-seleccion-5a](../tablas-seleccion-5a/README.md) | Etapa 5A — selección de tablas |
| [validaciones-formularios-4a](../validaciones-formularios-4a/README.md) | Etapa 4A — auditoría y validación de Almacén |
| [validaciones-guardado-7c4](../validaciones-guardado-7c4/README.md) | 7C.4 — Validaciones y errores posteriores al guardado |
