# 7F.2 — Tratamiento de errores y registros seguros

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

19/11/2026, America/Lima. Preparación para revisión técnica y aceptación manual.

## Auditoría inicial y límites

- Rama obligatoria: `fix/errores-registros-7f2`; HEAD inicial `ba71fe0e9affe99f5c786cb1362b82a7710d8ad7`. Worktree principal limpio al comenzar. Se consultaron los otros worktrees sin modificarlos y se leyó AGENTS.md.
- 7F.1 está integrada mediante el merge #40, con padre de trabajo `ce460fb`. Su [informe histórico](../regresion-integral-7f1/README.md) acredita **918 casos únicos aprobados**, cero fallos/errores/omitidos en su selección final. Es evidencia anterior, no una nueva ejecución de esos 918 casos.
- Java efectivo: Eclipse Adoptium 21.0.12.1; Maven Wrapper 3.3.4 y Maven 3.9.16, offline. Se fijaron JAVA_HOME y MAVEN_USER_HOME para evitar el Java predeterminado del equipo.
- Se revisaron AlertManager, AlmacenAvisos, DialogManager, Navigator, AutorizacionUi, Login, controladores de los cuatro módulos, Task/Service/CompletableFuture, FxRequest/FxExecutor, servicios transaccionales, comprobantes, exportador, POM y configuración pública. Se buscaron printStackTrace, System.out/err, System.getLogger, getMessage y logs con Throwable.
- No se extrajeron ni imprimieron valores de conexión de la configuración privada ni del entorno. Una comprobación filtrada encontró el archivo local sin overrides de logging/show_sql; solo se buscaron esas claves, sin mostrar el datasource. No se arrancó un datasource, no se ejecutó SQL y no se modificaron bases, esquema, permisos ni límites transaccionales. Sin caché ni dependencias nuevas. Sin commit ni push.

## Matriz presentada antes de modificar código

| Origen | Excepción/situación | Mensaje visible anterior | Información registrada | Riesgo/evidencia | Corrección |
|---|---|---|---|---|---|
| Finanzas, abrir comprobante | Fallo del cargador | Concatena getMessage, incluso ruta FXML | Sin diagnóstico propio | Demostrado con pago confirmado y diálogo simulado que falla | Mensaje contextual seguro y registro separado |
| Empleados, cambiar estado | DataAccessException/JDBC | getMessage literal | Sin diagnóstico propio | Demostrado: SQL/tabla/valor/fragmento de stack del doble llegan al aviso | Clasificar el rechazo; conservar autorización primero |
| application.properties | SQL y diagnóstico detallado | No aplica | show-sql=true, aplicación DEBUG, BasicBinder TRACE | Configuración demostrada; no se afirma una fuga real de contraseña | SQL/bind/extract OFF, aplicación INFO |
| Dashboard, Shell, navegación, eventos FX | Fallo técnico | Generalmente mensajes fijos | Throwable completo y sus causas | Demostrado con excepción sintética que contiene secretos | Metadatos seguros, sin mensaje ni Throwable en el evento propio |
| Usuario.toString | Representación Lombok | No aplica | Puede incluir claveHash | Hash presente en representación, reproducido; no se encontró llamada productiva que lo registrase | Excluir claveHash |
| Formularios | UNIQUE/FK/CHECK/rollback/conexión | Mensajes genéricos o sin confirmar | Tipo aislado o sin diagnóstico | Falta de clasificación demostrada; UNIQUE ensayado con dobles | Utilidad compartida con causas y nextException |
| Pago, Empleado, Movimiento, Atención | Commit incierto | Pide verificar, pero permite otro envío | Tipo de excepción | Cuatro segundos envíos reproducidos con TransactionSystemException; Producto ya se protegía | Guarda por apertura y botón deshabilitado; conservar campos |
| Comprobante/Word | IOException después del commit | Abierto: ya informa persistencia. Cerrado: solo sin confirmar | Diagnóstico insuficiente | Garantía principal correcta de 7C/7E.2; presentación tras cierre mejorada con prueba específica | Avisar comprobante registrado, permitir reexportación histórica |
| Task/Service/Future/FxRequest | Fallos obsoletos, cierre, sesión anterior | Guardas de vigencia existentes | Diagnóstico incompleto en algunas rutas | No se atribuye un defecto general de alertas tardías; caracterización de onFailed | Mantener guardas, registrar solo después de comprobar vigencia |
| AlertManager/AlmacenAvisos | Presentación/respaldo | Texto recibido, sin panel de stack trace | System.err con tipo | No se halló UI que construya stack traces. Doble diálogo ante fallo parcial del adaptador era riesgo | Retirar System.err y no abrir respaldo si la invocación ya comenzó |
| Arranque JavaFX/Spring | Fallo al iniciar contexto | Puede terminar por excepción del lanzador | Causas de infraestructura | Endurecimiento preventivo; sin ensayo de conexión real | Diagnóstico seguro y aviso en FX antes de salir |

No se encontraron logs explícitos de contraseñas, tokens, documentos Word o BYTEA en código propio. El riesgo demostrado era registrar causas no controladas y representar el hash. Comprobante ya excluía su instantánea de toString; se conserva.

## Mensajes y clasificación finales

| Situación | Texto principal |
|---|---|
| Validación de aplicación | Se conserva el mensaje específico correcto: nombre, stock, RUC, placa, fechas, etc. |
| UNIQUE | Ya existe un registro con esos datos. Revisa los datos ingresados. |
| FK | El registro está relacionado con otros datos. Actualiza la lista y revisa la selección. |
| CHECK/NOT NULL/integridad | Revisa los datos ingresados. Alguno no cumple los requisitos del registro. |
| Conexión en lectura | No se pudo conectar con la base de datos. Comprueba la conexión e inténtalo nuevamente. |
| Timeout en lectura | La operación tardó demasiado. Actualiza la lista antes de intentarlo nuevamente. |
| Conflicto/bloqueo en lectura | Otro usuario está modificando estos datos. Actualiza la lista y revisa los cambios. |
| Permiso | No tienes permisos para realizar esta operación. |
| Sesión inválida | AutorizacionUi conserva el aviso de cuenta/sesión inválida y el retorno a Login. El clasificador ofrece: Tu sesión ya no está disponible. Inicia sesión nuevamente. |
| Escritura incierta | No se pudo confirmar [operación]. Verifica el registro en el módulo antes de repetir la operación. |
| Word después de emisión | El comprobante permanece registrado. Revisa el destino y vuelve a exportarlo. |
| Fallo técnico de lectura | Mensaje contextual del módulo, sin detalles internos; nunca se presupone que toda avería es conexión. |

ErroresSeguros recorre causas y SQLException.nextException con identidad de objetos, protección de ciclos y límite de 64 causas. Incluye la excepción original de TransactionSystemException. No busca frases PostgreSQL en español/inglés. Reconoce 23505, 23503, clase 23, clase 08, 40003, 40001, 40P01, 55P03 y 57014, además de tipos Spring y JPA de conexión, integridad, bloqueo y timeout. SQLSTATE solo aparece en logs si tiene cinco caracteres alfanuméricos válidos.

Un rechazo de integridad, validación local conocida, UnexpectedRollbackException o imposibilidad de crear transacción permite corrección explícita. Una desconexión, timeout o error técnico durante escritura no prueba rollback: conserva el formulario, pide comprobar el módulo y bloquea otro envío en esa apertura. No hay reintentos automáticos. IllegalStateException arbitrario **no** se considera validación: solo se preservan tres rechazos locales conocidos, además de IllegalArgumentException de aplicación sin causas técnicas y con mensaje apto para UI. Las excepciones de parsing y mensajes con indicadores técnicos usan alternativa segura.

## Política de logging

| Ajuste | Antes | Después |
|---|---|---|
| spring.jpa.show-sql | true | false |
| hibernate.show_sql | implícito | false explícito |
| format_sql | true | false |
| org.hibernate.SQL | implícito | OFF |
| org.hibernate.orm.jdbc.bind / extract | implícito | OFF |
| BasicBinder antiguo | TRACE | OFF |
| com.gatrix | DEBUG | INFO |
| root | INFO | INFO |
| Throwable propio | En varias llamadas completas | Operación constante, UUID diagnóstico, categoría, clases, SQLSTATE validado y hasta tres puntos de código por causa |
| Consola de bibliotecas | Mensajes y trazas arbitrarios | Conversor seguro; sin mensajes arbitrarios ni impresión automática de excepción |

La consola usa Logback ya incluido por Spring Boot, un XML pequeño y un conversor. No hay plataforma externa, ruta fija del desarrollador ni archivo permanente de logs. Los mensajes libres sin excepción se resumen como Evento de infraestructura, conservando fecha, nivel y logger. Solo el canal central ErroresSeguros conserva texto construido por la aplicación; esto también protege el arranque que Spring registra bajo el nombre de la clase principal. Si hay excepción se conservan metadatos diagnósticos seguros. Los logs propios auditados usan operaciones constantes: nunca pasar nombres, documentos, contraseñas, hashes, URL JDBC, parámetros ni objetos de negocio como operación o texto de log. El patrón desactiva la impresión automática de Throwable con nopex. La causa original sigue disponible en memoria para clasificar; no se entrega al logger propio.

Esto sacrifica deliberadamente mensajes libres de drivers y bibliotecas: para investigar se usan operación, tipo, código y puntos de código, más reproducción controlada con datos sintéticos. No se habilitan DEBUG/TRACE/SQL sobre datos reales. Los overrides externos pueden debilitar la política, especialmente show_sql que escribe directamente en stdout; revisar la configuración del destino. El .example advierte conservar los valores seguros. El JAR sigue excluyendo application-dev.properties.

## JavaFX, autorización y fronteras de commit

- AlertManager conserva su diseño y no crea contenido expandible de excepción. Los mensajes se clasifican antes de entregárselos; también se protegen labels de formulario.
- FxRequest registra onFailed solo después de sus guardas de cierre, revisión e identidad; también registra el fallo del presentador de una lectura exitosa, antes de entregarlo una sola vez al callback de error. Task y Service presentan en FX; CompletableFuture vuelve con Platform.runLater y conserva sus guardas. El trabajador no abre ventanas.
- Se mantienen ejecutor/cola acotados, captura de identidad y protección de escrituras de 7E.2. Task.cancel no representa rollback. Cerrar una lectura descarta callbacks; cerrar una escritura conserva el callback de confirmación existente.
- Autorización se delega primero a Navigator/AutorizacionUi. Los mensajes de conexión no absorben sesión inválida ni falta de permisos. La sesión inválida sigue cerrando ventanas y regresando a Login una sola vez; la denegación ordinaria conserva sesión.
- El handler FX de respaldo deja de reenviar una causa privada al handler anterior. Registra metadatos seguros y muestra un solo aviso. Las pruebas antiguas de ese contrato se adaptaron expresamente a la política 7F.2. Los textos de denegación se uniformaron manteniendo la sesión activa.
- Antes del commit, el rechazo conserva campos y permite corregir. Tras retorno confirmado del servicio, el refresco visual conserva el aviso de éxito parcial. El cambio de estado de empleado también separa ambas fases. Tras resultado incierto bloquea ese ID y descarta lecturas anteriores; solo una lectura posterior confirmada desbloquea el cambio. Una lectura fallida no lo desbloquea. Es estado transitorio de la UI, sin caché de datos ni reintentos.
- ComprobanteExportacionService y ComprobanteService **no cambian**: Propagation.NEVER exterior, commit de emisión previo al Word, número, instantánea BYTEA y reimpresión histórica permanecen intactos. IOException de publicación conserva emisión confirmada y no comunica rollback.

## TDD y evidencias nuevas

Resultados y comandos exactos se completan en la sección de regresión y en evidencias/resultados.tsv. Los logs crudos de esta etapa quedan en target/7f2-*.log, ignorados por Git; los resúmenes publicables no copian propiedades JVM ni valores sintéticos de las excepciones.

1. Pruebas nuevas contra producción original: exposición en Empleados, hash en toString, cuatro reenvíos inciertos, configuración insegura y Throwable íntegro. Producto ya pasaba la protección de reenvío.
2. El primer fixture de Finanzas no creó Scene y después seleccionó un pago pendiente: sus fallos se registran como errores del arnés, **no** como RED del producto. Corregido el fixture, se verificó el controlador exacto de HEAD con un pago confirmado: un caso/un fallo por mensaje con ruta FXML/JDBC. Se restauró la corrección con try/finally sin cambiar referencias Git.
3. GREEN aplica clasificación, diagnóstico y guardas mínimas. Los casos adicionales de JDBC enlazado, tipos JPA/Spring, autorización, Word y vigencia son regresión/caracterización; no se presentan como fallos originales si no se ensayaron sobre HEAD.
4. Durante REFACTOR se añadió un RED real para IllegalStateException técnico sin causa: devolvía Session/EntityManager is closed como validación. Se limitaron los estados públicos conocidos y se volvió a ejecutar.
5. Incidencias independientes: intento restringido de Mockito agotó tiempos; se repitió fuera del sandbox. Se corrigió la mezcla incompatible de anotaciones Lombok y el uso de API de Logback en la prueba (Supplier de conversor, MDCAdapter del contexto aislado). Un fixture de inicio ejecutó Platform.exit durante el stubbing y cerró el toolkit del JVM de pruebas; se separó la presentación del fallo y se repitió en un JVM nuevo. Estos incidentes no se cuentan como defectos de negocio.
6. La primera selección amplia produjo 917 casos, cuatro fallos y cero errores/omitidos: tres expectativas conservaban textos literales de denegaciones y una exigía reenviar un pago tras resultado incierto. Se actualizaron esas expectativas de presentación sin retirar aserciones de sesión/campos/autorización. El caso técnico de Pago ahora exige botón deshabilitado, cero segundo envío y aislamiento de una nueva apertura; el rechazo de validación conserva su reintento explícito. La selección completa se repitió después de empaquetar: 917/917 aprobados en esa revisión.
7. Auditoría final: dos RED adicionales demostraron que el cambio de estado de empleado se enviaba dos veces tras resultado incierto y que mensajes de Spring bajo el logger de la aplicación podían incluir identidad/ruta de arranque. Se bloqueó el ID hasta una lectura confirmada y se limitó la salida libre al canal central seguro. Se añadió un caso nuevo (43 casos nuevos en esa revisión). Un restubbing de Mockito con when sobre un método configurado para lanzar produjo una incidencia de fixture; se corrigió con doReturn, sin modificar producción para satisfacerla.
8. Un RED final reprodujo pérdida de diagnóstico cuando una lectura terminaba bien y fallaba su callback de presentación. FxRequest ahora registra metadatos seguros antes de entregar ese error al único callback existente. Se mantiene la misma causa en memoria y se verifican callback único, descarte y concurrencia. Este caso eleva a 44 las pruebas nuevas de 7F.2.

## Regresión y selección

**Selección final consolidada: 919 casos únicos aprobados en 90 clases; cero fallos, errores u omitidos en los resultados finales por clase.** Son 875 casos anteriores sin datasource/JAR y 44 nuevos: ErroresRegistrosUiTest (15), ErroresAsincronosTest (5), InicioSeguroTest (1), LoggingSeguroTest (3) y ErroresSegurosTest (20). No equivalen a los 918 históricos de 7F.1, que incluían PostgreSQL/contexto.

| Ejecución | Resultado real | Alcance |
|---|---|---|
| RED inicial | 10 casos, nueve fallos; uno de ellos era fixture de Finanzas | Ocho rechazos genuinos en ese intento, Producto ya protegido; no sumar fallos de arnés |
| RED Finanzas con controlador exacto de HEAD y fixture corregido | 1 caso, 1 fallo | Ruta/JDBC literal en mensaje visible |
| RED de logging con handler original y captura corregida | 1 caso genuino dentro de selección de dos | Throwable íntegro; el otro caso aún era fixture de Finanzas |
| RED de revisión de IllegalStateException | 1 caso, 1 fallo | No tratar estado técnico como validación |
| GREEN/REFACTOR focal | 89/89 aprobados | Mensajes, ciclos de vida, autorización, UI, SQLSTATE y Word |
| Primera regresión amplia | 917 casos, cuatro fallos de expectativas antiguas | Se documentan y adaptan los contratos de presentación |
| Repetición amplia previa a últimos dos hallazgos | 917/917 aprobados | Sin datasource, con los 21 casos JAR |
| RED de auditoría final | 2 casos, 2 fallos | Reenvío de cambio de estado y logger de arranque |
| Barrido previo al último ajuste de diagnóstico | 918 casos: 917 aprobados, un error de fixture, cero fallos/omitidos | El mock lanzaba durante when al intentar restub; producción/JAR no cambiaron al corregirlo |
| Repetición final de toda la clase afectada | 15/15 aprobados | doReturn corrige el fixture; incluye fallo de refresco y posterior lectura confirmada |
| GREEN final de diagnóstico/concurrencia | 62/62 aprobados | Ocho clases, incluido el nuevo caso de presentación; no hay cambios productivos posteriores |
| Verificación JAR después del último empaquetado | 6/6 aprobados | Todos los *JarIT, clases/recursos idénticos y exclusión privada |
| Compilación y package -DskipTests | Aprobados | JDK 21 y Wrapper, artefacto final |
| Inspección JAR y diff --check | Aprobados | Recursos públicos idénticos; configuración privada ausente |

La consolidación toma el último resultado completo de cada clase del barrido amplio y las repeticiones focales posteriores de UI, diagnóstico/concurrencia y JAR. LoggingSeguroTest añade un caso después de ese barrido. **No se suman 918 + 15 ni los RED/focales/repeticiones.** No se afirma que el último barrido de 918 terminara SUCCESS: tuvo la incidencia de fixture descrita y se reejecutó la clase afectada. Después se modificó únicamente el registro de fallos de presentación en FxRequest: se volvió a ejecutar la selección focal de diagnóstico/concurrencia y se empaquetó y verificó el JAR actualizado. Los resultados de esas selecciones se incorporan sin duplicar casos. [resumen histórico: Casos finales](../cierre-academico-7f3/archivos-retirados.tsv), [suites finales](evidencias/suites-finales.tsv) y [todos los intentos resumidos](evidencias/resultados.tsv).

Pasaron las validaciones 7C de límites, máscaras, edición, pago, registro y Word; GuardadoFormulario/FronteraGuardado; Acceso/Auth/Autorizacion/SesionInvalidadaUi/NavegacionPermisos; ComprobanteHistorico/Validacion/Exportacion; y FxThreadAudit/FxWriteAudit/FxConcurrency/FxProductoConcurrency/FxWordConcurrency. Se cargaron FXML reales con fábricas Spring parciales, incluidos los tres formularios con nuevo fx:id de botón. Los 21 casos de JAR incluyen recursos/clases, FXML/CSS/imágenes y exclusión de configuración privada. Tras el último ajuste de diagnóstico se repitieron los seis casos *JarIT sobre el JAR definitivo; los otros 15 casos condicionados a JAR pertenecen al barrido anterior. No se modificaron rutas, FXML, CSS o imágenes en ese último ajuste; la prueba del artefacto definitivo compara también todas las clases y recursos compilados. Son pruebas gráficas reales con servicios simulados, sin contexto JPA ni servidor PostgreSQL.

Comandos usados (JAVA_HOME apuntando a JDK 21 y MAVEN_USER_HOME preparado):

```powershell
./mvnw.cmd -v
./mvnw.cmd -o compile
./mvnw.cmd -o test '-Dtest=ErroresRegistrosUiTest,LoggingSeguroTest' '-Dsurefire.forkedProcessTimeoutInSeconds=120'
./mvnw.cmd -o test '-Dtest=ErroresSegurosTest#unEstadoTecnicoSinCausaNoSeConfundeConValidacionDeNegocio'
./mvnw.cmd -o test '-Dtest=ErroresRegistrosUiTest#cambiarEstadoInciertoNoSeRepiteHastaUnaLecturaConfirmada,ErroresSegurosTest#consolaRealNoEmiteSqlValoresNiThrowableDeBibliotecas'
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test '-Dtest=*Test,!SistemaGatrixApplicationTests,*JarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dsurefire.forkedProcessTimeoutInSeconds=300'
./mvnw.cmd -o test '-Dtest=ErroresRegistrosUiTest' '-Dsurefire.forkedProcessTimeoutInSeconds=120'
./mvnw.cmd -o test '-Dtest=LoggingSeguroTest,ErroresSegurosTest,ErroresAsincronosTest,ErroresRegistrosUiTest,FxConcurrencyTest,FxProductoConcurrencyTest,FxWordConcurrencyTest,InicioSeguroTest' '-Dsurefire.forkedProcessTimeoutInSeconds=180'
./mvnw.cmd -o package '-DskipTests'
./mvnw.cmd -o test '-Dtest=*JarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dsurefire.forkedProcessTimeoutInSeconds=180'
git diff --check
```

Los RED solo se reproducen con las implementaciones originales correspondientes; con el código final se espera GREEN. Se ejecutó también la selección focal de 89 casos detallada arriba y las selecciones de intentos de [resultados.tsv](evidencias/resultados.tsv). Herramientas: [herramientas.txt](evidencias/herramientas.txt). Artefacto: target/sistemaGatrix-0.0.1-SNAPSHOT.jar, **71 833 935 bytes**, SHA-256 **198BBC28F7E70B50EAB39747E3A5348F71010A78BEC1E89E10C1E51F45D35A4A**. [Inspección explícita del JAR](evidencias/jar.txt).

Durante 7F.2 se regeneraron siete capturas y se preservaron los originales. La comparación histórica de 652 archivos entonces conservó sus bytes. En 7F.3 se retiraron todas las capturas y el manifiesto redundante; ese resultado de 7F.2 no se presenta como inventario actual.


No se repiten las 42 IT PostgreSQL ni contextLoads ni el smoke de arranque real contra PostgreSQL: no se modificaron transacciones, consultas, repositorios, reglas de persistencia, exportación o esquema. El único cambio de entidad excluye un campo de toString y no altera el mapeo. Se cubren la presentación y los límites de commit con dobles y las pruebas existentes; **no** se atribuye a esos dobles rollback físico ni un commit incierto real. El arnés 7F.1 se conserva intacto: su guarda no autoriza esta rama y no se evade ni se cambia de rama para ejecutarlo. Si la revisión amplía el alcance a persistencia, deberá prepararse una ejecución autorizada del arnés efímero.

## Aceptación manual pendiente

Usar solo una instalación académica aislada y autorizada, con datos sintéticos. No interrumpir una transacción real en curso para ensayar commit incierto: se cubre con dobles controlados.

- [ ] Login con contraseña incorrecta: aviso útil sin logs de credenciales. Desactivar una cuenta desde otra sesión: un único aviso, cierre de diálogos y regreso a Login.
- [ ] Acceso sin permiso con recepcionista/operario: aviso y conservación de sesión; verificar ausencia de datos anteriores.
- [ ] Producto duplicado por nombre normalizado: mensaje comprensible, campos conservados y corrección posible. Confirmar índice instalado en la base aislada antes de atribuirle garantía física.
- [ ] Formularios de Atención, Producto, Movimiento, Empleado y Pago: validaciones específicas, sin SQL ni detalles internos.
- [ ] Conexión temporalmente no disponible durante **lectura**, en instancia aislada: mensaje de conexión; recuperar y refrescar manualmente. No usar servidores compartidos.
- [ ] Error de guardado simulado/controlado: rechazo conserva datos; resultado incierto pide verificar y bloquea reenvío. No interpretar cancelación como rollback.
- [ ] Word a carpeta inexistente, protegida, inaccesible o archivo abierto: aviso sin ruta interna ni contenido del documento.
- [ ] Emitir comprobante y fallar la publicación Word: comprobar persistencia, número estable y reexportación fiel; verificar aviso también si se oculta la ventana.
- [ ] Navegar, cambiar filtros y cerrar lecturas pendientes: sin avisos tardíos ni datos de sesión anterior. Escritura pendiente: una sola solicitud y una confirmación de su resultado.
- [ ] Arranque con conexión/configuración errónea del entorno aislado: aviso breve en FX y consola con metadatos seguros, sin URL/contraseña/stack libre.
- [ ] Revisar los archivos DOCX en el procesador Word del equipo de destino. El comprobante sigue siendo de control interno, sin emisión SUNAT.

## Riesgos residuales y 7F.3

- La aceptación humana, desconexiones reales de red, permisos del filesystem de otro Windows y distribución fuera del repositorio siguen pendientes.
- No hay recuperación de una escritura incierta después de caída del proceso ni clave de idempotencia nueva. Verificar el registro antes de abrir otro formulario y repetir.
- Los mensajes de validación son texto de aplicación: cualquier validación nueva debe evitar insertar datos sensibles o mensajes de terceros. Otras entidades tienen toString con datos personales; no se encontró su uso en logging y no se hizo un refactor general preventivo.
- La consola segura resume mensajes de infraestructura: para diagnóstico profundo se necesita reproducción aislada; no activar logs de parámetros sobre datos reales.
- El respaldo de AlmacenAvisos evita un segundo diálogo tras fallo parcial, pero una avería del propio sistema de alertas puede impedir mostrarlo. Queda diagnóstico seguro.
- Se mantienen las deudas de edición concurrente de catálogo, volumen de listados, rango histórico de Atención y experiencia de instalación de 7F.1/AGENTS.md.
- La política de conservación de 7F.2 se sustituyó por decisión del propietario en 7F.3: permanecen informes, matrices y resúmenes; capturas, logs y reportes duplicados se retiraron sin cambiar resultados históricos.
- **Candidatos a revisión en 7F.3**, sin borrar aquí: logs repetidos de intentos/compilación bajo target/7f2-*, reportes Surefire crudos, respaldos de capturas bajo target/7f2-historico, JAR y directorios efímeros ya detenidos de etapas previas. Separar capturas regeneradas de sus originales. No decidir eliminación solo por nombre o antigüedad.

## Archivos y estado Git

- Utilidad y consola nuevas: util/alert/ErroresSeguros.java, MensajeLogSeguro.java y logback-spring.xml.
- JavaFxApplication, AutorizacionUi, Navigator, FxRequest y AlmacenAvisos: límites de presentación/diagnóstico. AlertManager, DialogManager y FxExecutor fueron auditados y conservan su código.
- Controladores de Login, Shell, Dashboard, Atención, Almacén, Finanzas, Empleados, notificaciones, cliente/vehículo, Mis Atenciones, cinco formularios y boleta interna: mensajes seguros, diagnóstico y guardas.
- Usuario.java: únicamente toString, sin modificar el mapeo.
- application.properties y .example: valores seguros y orientación operativa. Tres FXML: fx:id de botón Guardar para reflejar resultado incierto sin cambiar diseño.
- Cinco clases de pruebas nuevas; expectativas de presentación actualizadas en AtencionVistaTest, PagoCicloVidaTest, EstimacionAtencionFormTest y SesionInvalidadaUiTest. Se mantienen aserciones de negocio y autorización.
- README raíz: enlace operativo a esta política. Esta carpeta contiene informe y resúmenes nuevos; no se alteran informes/evidencias previos.

El [inventario completo](evidencias/archivos-modificados.txt) enumera todos los archivos modificados o nuevos. POM, SQL, repositorios y servicios de negocio/exportación permanecen sin cambios.


Misma rama y HEAD. Cambios sin staging, sin commit ni push. Verificación final y comparación de evidencia histórica en evidencias/verificacion.txt.
