> NOTA HISTÓRICA 7D.2: las rutas antiguas de scripts citadas aquí se retiraron del árbol actual.
> Se recuperan con `git show a3e1b60:RUTA`. Este informe conserva resultados de su etapa;
> sus comandos ya no son instrucciones de instalación vigentes. Consultar el README principal
> para los dos SQL académicos actuales. No existe actualización automatizada de bases antiguas.

# V4.5 — Estimación automática de Atención

Trabajo del 24/10/2026, America/Lima (UTC-05:00), en feature/alertas-v4. El HEAD inicial consta en baseline.txt. Antes de trabajar solo existía un cambio ajeno sin seguimiento: scripts/V4_5_duracion_servicios.sql. Se preservó íntegro; su hash inicial está en migracion-original.sha256. No se hicieron commits ni operaciones de integración Git.

## PostgreSQL: procedencia de la evidencia

El usuario confirmó que ejecutó en pgAdmin una migración transaccional con la columna servicio.duracion_estimada_minutos INTEGER NOT NULL y ck_servicio_duracion_positiva CHECK (duracion_estimada_minutos > 0). Confirmó estos valores: ID 1 Lavado básico 30, ID 2 Lavado completo 60, ID 3 Limpieza interior 45, ID 4 Encerado 40 minutos.

El archivo suministrado se encontró en scripts/V4_5_duracion_servicios.sql; la ruta inicialmente indicada scripts/migraciones/V4_5_duracion_servicios.sql no existe en este checkout. Se leyó el archivo y coincide con la estructura y valores informados. NO se ejecutó ni modificó; NO se verificó directamente la base desde esta tarea. La confirmación de ejecución pertenece al usuario, no al agente. No se modificaron script-inicial-prueba.sql ni fecha_hora_entrega, ni se cambió ddl-auto=validate.

## Comportamiento implementado

- Servicio.duracionEstimadaMinutos mapea el nombre real de la columna. Cada servicio seleccionado debe tener una duración entera positiva; el servicio de Atención valida los valores recargados del catálogo antes de escribir.
- EstimacionAtencionCalculator.calcular(ingreso, duraciones) es pura: LocalDateTime explícito más List<Integer>. Suma en long para evitar desbordamiento de int y añade minutos, conservando segundos/nanosegundos. Rechaza entradas ausentes, duraciones no positivas y desbordamiento de fechas.
- No se multiplican cantidades: Atención sigue creando un detalle por servicio seleccionado con cantidad 1. No se introduce planificación en paralelo ni una interfaz de mantenimiento del catálogo. Las duraciones se administran con SQL controlado.
- AUTOMATICA: el servidor recalcula desde ingreso y duraciones persistidas, ignorando la estimación de previsualización recibida.
- MANUAL: exige fecha y hora completas, no anteriores al ingreso; no las reemplaza con la suma automática.
- CONSERVAR: solo admite órdenes existentes y toma la estimación persistida exacta, incluso nula. No recalcula por cambios del catálogo ni por selección. Si se cambia el ingreso y queda después de una estimación conservada no nula, rechaza el guardado sin sobrescribir fechas.
- REGISTRADA y EN_PROCESO permiten edición. Una orden cerrada o con estado no editable se rechaza antes de guardar cliente, vehículo, orden o detalles. Finalización y entrega real no se recalculan.
- El ingreso por defecto del servidor y el formulario utilizan el Clock ya configurado; el calculador no consulta el reloj. La interfaz mantiene el ingreso inicial de ahora + 10 minutos, y permite editarlo en órdenes abiertas.

## Ciclo 1: calculador y reglas del servicio

Las pruebas se escribieron primero, antes de añadir campo, enum, calculador o modo al contrato del servicio.

| Archivo | Fin Maven, Lima | Resultado real |
|---|---|---|
| 00-ausencia.log | 18:23:53 | Compilación fallida por tipos/contratos aún inexistentes; ninguna prueba ejecutada |
| 01-red.log | 18:24:28 | 40 ejecuciones: 37 fallos, 0 errores, 0 omitidas, salida 1 |
| 02-green.log | 18:25:13 | 40 aprobadas, 0 fallos/errores/omitidas, salida 0 |
| 03-refactor.log | 18:25:52 | 82 aprobadas incluyendo regresión V4.3/V4.4, salida 0 |

Para obtener RED conductual se incorporaron el mapeo de duración, enum, firma y adaptación del llamador, con el calculador vacío (return null) y sin nuevas reglas en guardarOrden(). Los 14 casos del calculador fallaron. En servicio fallaron 23 de 26; los otros 3 ya estaban satisfechos por el comportamiento anterior (estimación manual válida en creación, igualdad manual con el ingreso y reemplazo manual en edición). Las pruebas ya verdes son caracterización, no se presentan como fallos nuevos. El fallo de compilación inicial no cuenta como RED conductual.

GREEN implementó el cálculo, los modos y las validaciones antes de cualquier escritura. REFACTOR extrajo resolverEstimacion() con un switch de modos; mantuvo las mismas pruebas y comportamiento.

Comando principal (PowerShell, desde la raíz):

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=EstimacionAtencionCalculatorTest,EstimacionAtencionServiceTest' test
```

## Ciclo 2: formulario FXML y ciclo de vida de listeners

Se escribieron seis pruebas del FXML y dos de observación de listas antes de implementar su comportamiento. Se incorporaron solo el contrato vacío observeList(), el parámetro Clock y los identificadores de controles necesarios para compilar/cargar las pruebas.

| Archivo | Fin Maven, Lima | Resultado real |
|---|---|---|
| 04-form-red.log, intento inicial | 18:27:30 | 8 ejecuciones: 3 fallos y 5 errores; fixture incompleto, no se cuenta como RED íntegro del formulario |
| 04-form-red.log, reintento corregido | 18:28:02 | 8 ejecuciones: 6 fallos de aserción, 0 errores/omitidas; salida 1 |
| 05-form-green.log | 18:29:11 | 8 aprobadas, 0 fallos/errores/omitidas, salida 0 |
| 06-form-refactor.log | 18:30:14 | 90 aprobadas, 0 fallos/errores/omitidas, salida 0 |

Incidencia real: root.lookup() no encontró controles del contenido de ScrollPane antes de crear su skin. Se corrigió el fixture para obtenerlos del namespace de FXMLLoader, sin cambiar aún el comportamiento de producción. Se preservan ambos intentos y la prueba original en 04-form-test-inicial.java.txt. Solo el reintento sin errores de infraestructura sustenta el RED conductual del segundo ciclo; dos escenarios ya estaban satisfechos por el comportamiento previo.

GREEN añadió los modos al formulario y la limpieza del listener de lista. REFACTOR eliminó una cellFactory redundante y simplificó imports; las pruebas se mantuvieron iguales desde el RED corregido.

La interfaz nueva calcula automáticamente al cambiar servicios o ingreso. El checkbox Ajustar manualmente la entrega estimada habilita los campos y suspende recálculos. Desmarcarlo vuelve explícitamente a automático. Al editar, se inicia conservando, se suprimen eventos de carga y se retienen las fechas originales exactas si no fueron editadas, aunque la presentación solo muestre minutos. Los modos son estado del formulario/argumentos del servicio; no se añade una columna para persistirlos.

FormValidationSession.observeList() registra y retira el listener al cerrar. Los demás listeners nuevos usan observe(). La sesión se sigue cerrando en WINDOW_HIDDEN. No se modifica el Timeline ni el calculador de urgencia V4.3 ni la lógica de entrega real V4.4.

## Cobertura y límites de lo probado

| Clase | Ejecuciones | Naturaleza |
|---|---:|---|
| EstimacionAtencionCalculatorTest | 14 | JUnit puro: una/varias duraciones, mínimo 1, cambio de año, año bisiesto, suma mayor que Integer.MAX_VALUE, precisión temporal, nulos, lista vacía, cero/negativos y overflow temporal |
| EstimacionAtencionServiceTest | 26 | Servicios reales y repositorios simulados: catálogo recargado, Clock fijo, automático/manual/conservar, límites temporales, duración inválida, servicio inexistente, preservación exacta/nula, nueve combinaciones estado cerrado × modo y ausencia de escrituras en rechazos |
| EstimacionAtencionFormTest | 6 | Integración local del FXML real/JavaFX con servicios simulados, en el hilo JavaFX, stages no mostrados |
| FormValidationSessionListTest | 2 | Cambios de lista y retirada de listener al cerrar; sesión cerrada rechaza registros |
| EntregarOrdenTest | 27 | Regresión V4.4 con mocks |
| ClockConfigTest | 1 | Cableado Spring aislado, sin JPA ni base de datos |
| EntregaUrgenciaCalculatorTest | 11 | Regresión V4.3 |
| AlertMessagesTest | 3 | Regresión de mensajes |
| Total final | 90 | 0 fallos, 0 errores, 0 omitidas |

Las seis pruebas de formulario cubren: recálculo por selección e ingreso con cruce de año; manual no sobrescrito y retorno explícito a automático; edición que conserva ingreso/estimación con segundos/nanosegundos al guardar; estimación histórica nula; guardado/recalculo bloqueados en orden cerrada; ingreso inválido que limpia la previsualización e impide llamar al servicio.

NO se ejecutó SistemaGatrixApplicationTests.contextLoads(), ni integración de persistencia/rollback/concurrencia en PostgreSQL. Verificar never().save() en mocks demuestra ausencia de llamadas en esos rechazos, no rollback real. Cargar FXML y comprobar controles con mocks no demuestra persistencia ni aspecto visual completo.

Comando de regresión final:

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=EstimacionAtencionCalculatorTest,EstimacionAtencionServiceTest,EstimacionAtencionFormTest,FormValidationSessionListTest,EntregarOrdenTest,ClockConfigTest,EntregaUrgenciaCalculatorTest,AlertMessagesTest' test
```

## Archivos y reproducción

Producción:

- src/main/java/com/gatrix/sistemaGatrix/model/entity/Servicio.java
- src/main/java/com/gatrix/sistemaGatrix/model/service/AtencionService.java
- src/main/java/com/gatrix/sistemaGatrix/util/EstimacionAtencionCalculator.java (nuevo)
- src/main/java/com/gatrix/sistemaGatrix/util/ModoEstimacion.java (nuevo)
- src/main/java/com/gatrix/sistemaGatrix/util/FormValidationSession.java
- src/main/java/com/gatrix/sistemaGatrix/controller/AtencionFormController.java
- src/main/resources/views/formularios/atencion-form.fxml

Pruebas nuevas permanentes:

- src/test/java/com/gatrix/sistemaGatrix/util/EstimacionAtencionCalculatorTest.java
- src/test/java/com/gatrix/sistemaGatrix/model/service/EstimacionAtencionServiceTest.java
- src/test/java/com/gatrix/sistemaGatrix/controller/EstimacionAtencionFormTest.java
- src/test/java/com/gatrix/sistemaGatrix/util/FormValidationSessionListTest.java

AGENTS.md se actualizó con código ya existente/implementado: V4.4, Clock, V4.5, pruebas y sus límites, observeList y corrección de la sobrecarga de máscara de placa. No se declara una verificación independiente de PostgreSQL. mostrarError()/AlertManager sigue documentado como deuda futura y no se unificó en esta tarea.

Los directorios 01-red/, 02-green/, 03-refactor/, 04-form-red/, 05-form-green/ y 06-form-refactor/ conservan las fuentes .java.txt y FXML de cada fase. Los diffs 01-a-02.diff, 02-a-03.diff, 04-a-05.diff y 05-a-06.diff proceden de git diff --no-index (salida 1 indica diferencias). Save-Snapshot.ps1 conserva los snapshots; Invoke-Phase.ps1 guarda stdout/stderr completos y añade comando, fecha y código de salida. El resumen de consola es deliberadamente breve.

Para reproducir, usar una copia aislada del HEAD de baseline.txt. Colocar solo las fuentes de la fase correspondiente en sus rutas de paquetes, en orden. Los tests del segundo ciclo deben incorporarse a partir de 04-form-red; no dejar tests de fases posteriores al reproducir una fase anterior. Ejecutar el comando del ciclo sin sobrescribir los logs históricos. Las pruebas del calculador/servicio son idénticas entre RED, GREEN y REFACTOR; las del formulario son idénticas desde el RED corregido. Las pruebas JavaFX necesitan runtime gráfico local. Los logs se generaron realmente con Maven fuera del sandbox para acceder a Java y dependencias, sin mostrar ventanas ni conectar la aplicación a la base.

SHA256SUMS.txt contiene hashes de logs, snapshots y diffs; permiten detectar cambios, no sustituyen una firma ni un sello de tiempo externo. Se buscaron credenciales y cadenas de conexión en todos los logs: no hay contraseñas ni cadenas JDBC.

## Comprobaciones manuales pendientes

1. Iniciar la aplicación con su configuración local autorizada y comprobar que Hibernate valida el nuevo mapeo contra la migración ya aplicada; no volver a ejecutarla.
2. Nueva Atención: comprobar Lavado básico 30, Completo 60, Interior 45, Encerado 40; la selección de todos suma 175 minutos. Cambiar ingreso y comprobar cruce de fecha.
3. Activar manual, escribir otra estimación y cambiar servicios/ingreso: no debe sobrescribirse. Desactivar manual: vuelve al cálculo automático. Guardar y volver a abrir para comprobar persistencia.
4. Editar una orden abierta existente: mantener inicialmente estimación e ingreso exactos, incluida estimación nula, y verificar que solo un ajuste explícito los sustituye.
5. Intentar editar órdenes finalizadas, pagadas y entregadas: no se deben modificar sus fechas, pagos ni detalles. La ausencia de escrituras se probó con mocks; falta comprobarla contra PostgreSQL.
6. Revisar apariencia, mensajes, navegación con teclado, cierre/reapertura del diálogo, tamaños de ventana, selección y scroll del módulo Atención. El FXML se probó funcionalmente sin mostrar la ventana; falta revisión visual en la aplicación.
7. Las pruebas reales de transacción, rollback y bloqueo PostgreSQL de V4.4 siguen pendientes y no se consideran cubiertas por esta regresión.

