# Evidencia TDD: urgencia de entrega (V4.3)

Fecha de trabajo: 24 de octubre de 2026, America/Lima (UTC-05:00).

## Objetivo y alcance

Probar una función pura que recibe EstadoOrden, fecha estimada y momento actual explícito, y devuelve EntregaUrgencia. Sin JavaFX, Spring, base de datos ni reloj del sistema dentro del calculador. Se conserva la prioridad ENTREGADA sobre cualquier estimación y el cálculo continúa para FINALIZADA y PAGADA.

El contexto V4 se contrastó con pom.xml, AGENTS.md, OrdenAtencion, EstadoOrden, AtencionController, Navigator, ShellController, atencion.fxml y modules.css. Coinciden las cinco columnas previas, FilteredList y política de anchura. ShellController reemplaza el nodo al navegar; no existe una interfaz de ciclo de vida de módulos. El SQL inicial sigue desactualizado respecto de las cuatro fechas y el índice normalizado de productos (documentado previamente en AGENTS.md); esta funcionalidad no modifica SQL ni persistencia.

## Casos JUnit

Fuente permanente: `src/test/java/com/gatrix/sistemaGatrix/util/EntregaUrgenciaCalculatorTest.java`.

Todas las fechas se calculan respecto de 2026-10-24T10:00, valor fijo e independiente de la fecha de ejecución.

| Caso | Estado | Estimación relativa | Resultado |
|---|---|---|---|
| Entregada vencida | ENTREGADA | -1 segundo | ENTREGADA |
| Entregada sin estimación | ENTREGADA | null | ENTREGADA |
| Abierta sin estimación | EN_PROCESO | null | SIN_ESTIMACION |
| Vencida un segundo | EN_PROCESO | -1 segundo | RETRASADA |
| Igual a ahora | EN_PROCESO | 0 | POR_VENCER |
| Quince minutos | REGISTRADA | +15 minutos | POR_VENCER |
| Treinta minutos | EN_PROCESO | +30 minutos | POR_VENCER |
| Límite superior excedido | EN_PROCESO | +30 minutos y 1 segundo | A_TIEMPO |
| Cuarenta y cinco minutos | EN_PROCESO | +45 minutos | A_TIEMPO |
| Finalizada vencida | FINALIZADA | -1 segundo | RETRASADA |
| Pagada vencida | PAGADA | -1 segundo | RETRASADA |

## Ejecuciones reales y secuencia

Las pruebas se escribieron antes que el enum y el calculador. Los logs contienen salida real combinada de stdout/stderr de Maven, más encabezados añadidos con fecha, comando y código de salida. No se han sustituido salidas por ejemplos.

| Fase / archivo | Fin registrado por Maven (Lima) | Resultado |
|---|---|---|
| RED: `01-red.log`, primer comando corregido | 12:01:12 | Compilación fallida: EntregaUrgencia no existe; ninguna prueba ejecutada |
| RED conductual: mismo log, contrato vacío | 12:01:33 | 11 ejecutadas, 11 fallos de aserción, 0 errores, 0 omitidas; salida 1 |
| GREEN: `02-green.log` | 12:01:48 | 11 ejecutadas, 0 fallos, 0 errores, 0 omitidas; salida 0 |
| REFACTOR: `03-refactor.log` | 12:02:22 | 14 ejecutadas, 0 fallos, 0 errores, 0 omitidas; salida 0 |
| Integración: `04-integracion.log` | 12:03:24 | Compilación de la integración y 14 pruebas unitarias aprobadas; salida 0 |

Incidencias preservadas: el primer intento en el entorno restringido se detuvo sin salida de Maven; el reintento inicial fuera de ese entorno falló por el argumento PowerShell sin comillas `-Dstyle.color=never` (Maven recibió `.color=never`). Se corrigieron los argumentos y se reejecutó. Ninguna de estas incidencias se cuenta como RED conductual.

Para cumplir el RED conductual exigido por AGENTS.md, después de comprobar la ausencia de los tipos se añadió exclusivamente el enum y el contrato de calcular(...) con `return null`. Aún no había reglas implementadas. Las once aserciones fallaron: esperaban cada categoría y recibieron null. Este es el RED ejecutado que sustenta el ciclo, distinto del fallo inicial de compilación.

GREEN implementó las cinco decisiones en orden, comparando fechas directamente para no truncar segundos. REFACTOR extrajo el umbral de treinta minutos a una constante con nombre y expandió las ramas para legibilidad, sin cambiar las pruebas ni su comportamiento.

Comando RED/GREEN (PowerShell, desde la raíz):

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=EntregaUrgenciaCalculatorTest' test
```

Comando REFACTOR/verificación final:

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=EntregaUrgenciaCalculatorTest,AlertMessagesTest' test
```

La suite pertinente incluye las once ejecuciones parametrizadas del calculador y los tres tests existentes de AlertMessagesTest. No se ejecutó SistemaGatrixApplicationTests.contextLoads(): inicia Spring y requiere configuración PostgreSQL. No se afirma que toda la suite ni la interfaz hayan sido verificadas.

## Conservación y reproducción

- `01-red-test.java.txt`: prueba escrita antes de implementar; coincide con la prueba final.
- `enum.java.txt`: contrato del enum, igual en las tres fases.
- `01-red-calculator.java.txt`: contrato vacío que produjo los once fallos.
- `02-green-calculator.java.txt`: implementación mínima aprobada.
- `03-refactor-calculator.java.txt`: calculador final refactorizado.
- `01-a-02.diff` y `02-a-03.diff`: diferencias reales generadas con git diff --no-index; su salida 1 significa que existen diferencias.
- `SHA256SUMS.txt`: hashes SHA-256 de los cuatro logs para detectar cambios posteriores; no constituyen una firma ni un sello de tiempo externo.

Para reproducir, utilizar una copia aislada del repositorio con sus dependencias, poner el test y enum conservados en sus paquetes y sustituir el calculador por cada snapshot en orden; ejecutar los comandos anteriores. No reemplazar el código actual ni los logs históricos durante una revisión. La ejecución inicial sin tipos requiere además retirar la integración JavaFX en esa copia; el RED conductual se puede reproducir directamente con el contrato vacío.

No se hicieron commits. Se conservaron los intentos fallidos; no se inició Spring ni se imprimieron variables de entorno o configuración de conexión. Los logs se revisaron buscando contraseñas y cadenas de conexión. No contienen credenciales ni cadenas JDBC.

## Archivos creados o modificados

- `src/test/java/com/gatrix/sistemaGatrix/util/EntregaUrgenciaCalculatorTest.java`: once escenarios JUnit.
- `src/main/java/com/gatrix/sistemaGatrix/util/EntregaUrgencia.java`: cinco categorías de resultado, sin añadir estados a EstadoOrden.
- `src/main/java/com/gatrix/sistemaGatrix/util/EntregaUrgenciaCalculator.java`: lógica pura con momento actual explícito.
- `src/main/java/com/gatrix/sistemaGatrix/controller/AtencionController.java`: sexta columna con etiquetas y refresco temporal observable.
- `src/main/resources/views/modulos/atencion.fxml`: columna Entrega entre Hora y Estado.
- `src/main/resources/css/modules.css`: colores aplicados únicamente a las etiquetas.
- `docs/tdd/entrega-urgencia/`: logs, snapshots, diferencias, hashes y este documento.

AGENTS.md ya estaba modificado/sin seguimiento al iniciar esta tarea; no se cambió en este ciclo.

## Decisiones de integración y pendientes

El controlador de Atención ahora es prototype para que cada carga FXML tenga su propia vista y temporizador. El Timeline actualiza una propiedad observable cada minuto y las celdas recalculan su categoría; no consulta PostgreSQL, no cambia la lista y no usa tabla.refresh(). Las celdas vacías/reutilizadas limpian gráfico, texto y clases de la etiqueta.

Se observa la conexión de la tabla a una Scene y la asociación a una Window visible para iniciar/detener el reloj. Al navegar, ShellController retira el nodo y se detiene el Timeline. Al ocultarse la ventana también se detiene. Se retiran listeners de ventanas/escenas anteriores. cerrar() ofrece limpieza explícita adicional; no se confía en @PreDestroy automático, porque Spring no destruye automáticamente beans prototype.

Pendiente de verificación en la aplicación (no ejecutada en esta tarea):

1. Iniciar con `./mvnw.cmd spring-boot:run` y configuración local autorizada.
2. Abrir Atención con órdenes de las cinco categorías; comprobar textos y colores, incluida prioridad de ENTREGADA, FINALIZADA y PAGADA vencidas.
3. Seleccionar una fila, buscar, desplazar la tabla y redimensionar la ventana; verificar selección azul suave, cursor y ausencia de regresión del scrollbar.
4. Dejar una estimación cruzar los límites de treinta minutos y de vencimiento; comprobar actualización dentro del siguiente minuto, sin saltos de scroll ni pérdida de selección.
5. Cambiar repetidamente de módulo, volver y cerrar ventana/sesión; con depurador verificar que el reloj de la vista anterior queda STOPPED y no acumula ticks. No se afirma que esta comprobación de ejecución esté realizada.

No se implementó entregarOrden(), estimación automática ni consolidación SQL (V4.4–V4.6).
