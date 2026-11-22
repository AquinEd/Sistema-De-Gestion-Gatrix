# Etapa 3F — comprobantes internos / exportación Word v4.8

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Fecha: 10/11/2026 (America/Lima).
Rama: `fix/comprobantes-exportacion`.
HEAD inicial y final: `05e87b654ca388f9723b185cfb48403b9d7404bf`.
Worktree: `C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix`; inicialmente limpio.
Sin commit, push, scripts, migraciones, conexión a PostgreSQL ni arranque Spring Boot.
Se leyó AGENTS.md y se inspeccionaron los servicios, repositorios, entidad Comprobante,
exportador, BoletaInternaController, FinanzasController, PagoFormController, PagoService,
AlertManager, ValidationUtils y las pruebas relacionadas.

## Diagnóstico y causas

| Caso | Estado en HEAD inicial | Corrección o evidencia |
| --- | --- | --- |
| FACTURA con DNI o RUC no numérico/incompleto | Ya rechazado por servicio y vista previa | Caracterización ampliada; no se cambia el contrato documental |
| Guardar Word habilitado con vista inválida | Vigente: el botón no tenía estado de validación ni fx:id | Estado inicial deshabilitado; actualización al cambiar tipo y al configurar/recargar el receptor |
| Confirmación explícita de emisión/reexportación | Ausente | AlertManager.confirmar antes del selector; cancelar no escribe |
| Cancelación del selector sin emitir | Ya corregido | Regresión con FileChooser simulado; ninguna llamada al exportador ni a emisión |
| Éxito antes de terminar | Ya se notificaba después del retorno | Regresión de orden de ejecución; el proxy transaccional debe retornar antes del mensaje |
| Consulta repetida al establecer el tipo de un comprobante existente | Vigente: configure disparaba el listener al cambiar BOLETA a FACTURA | Bandera de actualización interna; una consulta de vista previa por actualización |
| Consulta doble de detalles al emitir | Vigente: armar antes y después de saveAndFlush | Se reutilizan las líneas e importes ya validados, incorporando número y fecha de emisión |
| Vista previa con tipo null | Vigente: armar aceptaba null | Misma exigencia de tipo que en emisión, después de autorizar |
| Reimpresión con importe distinto del persistido | Vigente: ignoraba montoTotal del comprobante | Rechazo explícito con compareTo; no se modifica el pago ni el comprobante |
| Fallo de escritura trunca el destino / deja temporal | Ya se usaba temporal y movimiento atómico | Regresión conserva documento anterior, no crea destino nuevo y limpia temporales |
| Fallo al cerrar POI después de reemplazar destino | Vigente: Files.move ocurría dentro del try de XWPFDocument | Cerrar documento y stream antes de publicar; fallo de cierre conserva el destino previo |
| Errores de archivo y persistencia indistinguibles | Vigente: catch genérico con el mismo mensaje | Avisos separados para validación, archivo, persistencia/transacción y fallo técnico |
| Errores técnicos en el listener del selector de tipo | Solo se capturaba IllegalArgumentException | Captura RuntimeException, delegación de autorización y aviso técnico |
| Emisiones repetidas secuenciales | Ya se consultaba por pago antes de insertar | Regresión conserva número, tipo y fecha; nunca saveAndFlush al reexportar |

El contrato de `ValidationUtils.isValidRuc` es `^[0-9]{11}$`: once dígitos ASCII,
además de `TipoDocumento.RUC`. No basta cualquier texto de once caracteres.
No comprueba dígito verificador, existencia ni situación ante SUNAT. No se amplía
ese contrato en esta etapa. BOLETA mantiene DNI, RUC y CE admitidos por la aplicación.

El receptor en este diálogo es de solo lectura (Labels), sin campos editables ni
propiedades JavaFX del cliente. Su estado se recarga en configure y al cambiar el
tipo; además se revalida obligatoriamente al guardar y en emisión. Una modificación
externa de base de datos no se refleja en vivo mientras el diálogo está inactivo.
No se añade polling ni refresco por foco que dispare consultas durante alertas.

## Orden real del flujo

Antes: seleccionar pago confirmado en Finanzas → abrir diálogo y consultar vista
previa BOLETA (o comprobante existente) → cambiar tipo y validar mediante vista
previa → Guardar verifica acceso y vuelve a consultar → selector de destino →
si hay destino, verifica acceso → transacción de exportación → emitirOConsultar
(consulta pago, comprobante y detalles; si nuevo, saveAndFlush y otra consulta de
detalles) → escribir temporal → mover al destino → cerrar POI → commit → mensaje.
No existía confirmación explícita entre validación y selector.

Ahora: vista previa autorizada → tipo/validación y estado del botón → Guardar
revalida mediante lectura → confirmación de emisión o reexportación → selector →
si hay destino, autorización y transacción → consultar existente o emitir →
escribir y cerrar completamente DOCX temporal → movimiento atómico → commit →
notificación de éxito. Cancelar confirmación o selector termina antes de emisión.
La protección de reentrada mantiene Guardar deshabilitado mientras se opera.

Las lecturas de autorización, pago, comprobante y detalles necesarias para vista
previa/emisión se conservan. No se llama a actualizar de Finanzas ni se hacen
consultas desde las alertas. La prueba modal verifica que una invocación reentrante
no vuelve a consultar ni escribe. Se preservan los controles de seguridad 3A/3B.

## Evidencia TDD y comandos reales

JDK efectivo: Eclipse Adoptium 21.0.12.1; Maven Wrapper 3.9.16; JavaFX del POM 21.0.6.
Se estableció JAVA_HOME solo para los procesos de verificación:

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
$env:PATH="$env:JAVA_HOME/bin;$env:PATH"
./mvnw.cmd -v
./mvnw.cmd test '-Dtest=Comprobante*Test,FinanzasFormRegressionTest'
./mvnw.cmd test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT'
./mvnw.cmd compile
git diff --check
```

| Fase | Resultado real | Evidencia depurada |
| --- | --- | --- |
| RED sobre producción original | 31 pruebas, 7 fallos de aserción, 0 errores de ejecución | red-final.log |
| GREEN | 31 pruebas, 0 fallos, 0 errores | green-final.log |
| REFACTOR y regresiones adicionales | 35 pruebas, 0 fallos, 0 errores | refactor.log |
| Regresión disponible sin datasource | 272 pruebas, 0 fallos, 0 errores, 0 omitidas dentro de la selección | regresion.log |
| Compilación explícita con Java 21 | BUILD SUCCESS | compile.log |
| Diff | git diff --check sin errores | Verificación final de la entrega |

Los siete RED: botón habilitado con factura inválida, ausencia de confirmación,
aviso de archivo indistinguible, dos consultas de detalles, vista previa sin tipo,
importe de reimpresión diferente y reemplazo del destino antes de cerrar POI.
Los 24 casos que pasaron antes del cambio se consideran caracterización/regresión,
incluidos validación de servicio, cancelación del selector, rollback simulado,
no escritura ante error de persistencia y riesgo de commit posterior al archivo.

La primera ejecución dentro del aislamiento se bloqueó al adjuntar Mockito
(canal nativo/pipe). Se repitió fuera de ese aislamiento con Java 21: los RED
anteriores son fallos de comportamiento, no de entorno. Se corrigieron dos
restubs de Mockito usando doReturn al sustituir respuestas que lanzaban excepciones;
no se atribuyeron esos errores del test al producto. Los logs conservados eliminan
stack traces generales y rutas de usuario innecesarias. Solo contienen resúmenes
de Maven, nombres de pruebas y aserciones con datos sintéticos.

REFACTOR: reutilización de datos validados para evitar la consulta repetida,
actualización centralizada de vista/botón y clasificación exterior de errores al
guardar para evitar alertas técnicas duplicadas. Regresiones nuevas: reentrada
modal, cambio interno de tipo sin otra consulta, un solo error técnico y fallo al
publicar contra un directorio no vacío sin borrar su contenido.

ComprobanteFlujoUiTest carga el FXML real en JavaFX Application Thread con
GenericApplicationContext y `FXMLLoader.setControllerFactory(context::getBean)`.
Se inyecta el controlador real mediante Spring y dependencias simuladas, sin
arrancar contexto Boot ni datasource. Los archivos se prueban con @TempDir:
DOCX real reabierto por POI; fallos parciales y de cierre inyectados; directorio
inexistente y fallo real de publicación. El aspecto de las tablas Word no cambia.

Las transacciones se prueban con proxy/interceptor Spring y transaction manager
simulado. No equivalen a una comprobación de rollback/commit en PostgreSQL real.
Se excluyen explícitamente SistemaGatrixApplicationTests y ProductoStockPostgresIT
porque requieren una base aislada autorizada. No se ejecutó la suite predeterminada
sin exclusiones ni se leyó la configuración local con credenciales.

## Coordinación PostgreSQL / DOCX: límites y alternativa

La transacción revierte ante IOException y otras excepciones de exportación, pero
PostgreSQL no revierte Files.move. Se conserva esta limitación y se caracteriza
con `falloDeCommitPuedeDejarArchivoPublicado`: un manager simulado lanza en commit
DESPUÉS de escribir un archivo aislado, y el archivo permanece.

Un fallo de commit, desconexión con resultado desconocido o caída del proceso
entre publicación y commit puede dejar Word publicado sin emisión confirmada.
Si se eligió reemplazar, el archivo anterior ya pudo haber sido sustituido.
La UI no anuncia éxito y advierte que debe verificarse el registro antes de usar
ese Word. No borra/restaura destinos automáticamente: podrían ser documentos del
usuario y un commit con respuesta perdida podría haberse confirmado realmente.
El test no simula atomicidad distribuida ni asegura recuperación tras caída.

La sustitución atómica exige soporte del filesystem. Si no existe, falla sin
fallback que trunque el archivo. Permisos, archivos abiertos o carpeta retirada
pueden impedir publicar o limpiar el temporal; si también falla la limpieza, se
conserva esa excepción como suppressed sin ocultar la causa original. Una caída
del proceso puede dejar un .gatrix-*.docx.tmp huérfano. No hay limpieza global de
archivos por prefijo ni borrado de documentos ajenos.

Alternativa concreta para una siguiente etapa acotada: separar generación de un
staging privado y publicación; completar la emisión en una transacción con límite
explícito, y publicar después del commit, devolviendo un resultado que distinga
«emitido, exportación pendiente» y permita reintentar sobre el mismo comprobante.
Preferir un destino nuevo por defecto y confirmar sustitución de existentes. Si
falla la publicación, conservar staging identificado para recuperación controlada.
Así un fallo de commit no reemplaza el documento del usuario, a cambio de admitir
una emisión sin archivo final y reintento. Para soportar caídas y resultado de
commit desconocido hace falta además un protocolo duradero de recuperación; no se
introduce de forma implícita en esta etapa ni se crea otra tabla/migración.

Histórico: la tabla actual conserva tipo, serie, número, fecha e importe, pero no
una instantánea de receptor, vehículo, medio de pago o líneas. La reexportación
mantiene esa identidad y rechaza cambios de importe, pero no puede reconstruir
textos originales que hayan sido editados posteriormente. Para reproducción
histórica exacta debe conservarse el DOCX original inmutable o aprobar una
instantánea versionada en una etapa posterior. No se afirma resolverlo con los
datos actuales. Las emisiones concurrentes tampoco se ensayaron con PostgreSQL:
se conserva la consulta por pago y el mapeo de unicidad existente; la instalación
real de las restricciones y su comportamiento requieren un entorno autorizado.

## Archivos modificados

Producción:

- src/main/java/com/gatrix/sistemaGatrix/controller/dialogos/BoletaInternaController.java
- src/main/java/com/gatrix/sistemaGatrix/model/service/ComprobanteService.java
- src/main/java/com/gatrix/sistemaGatrix/model/service/ComprobanteExportacionService.java (comentario sobre el límite transaccional)
- src/main/java/com/gatrix/sistemaGatrix/finanzas/export/ComprobanteWordExporter.java
- src/main/resources/views/dialogos/boleta-interna.fxml (identificación/estado del botón)

Pruebas:

- src/test/java/com/gatrix/sistemaGatrix/controller/ComprobanteFlujoUiTest.java (nuevo)
- src/test/java/com/gatrix/sistemaGatrix/model/service/ComprobanteValidacionTest.java
- src/test/java/com/gatrix/sistemaGatrix/model/service/ComprobanteExportacionTest.java
- src/test/java/com/gatrix/sistemaGatrix/util/ComprobanteWordExporterTest.java

Evidencia: este README y cinco logs depurados en esta carpeta.
Sin cambios en tablas Word, impuestos, reglas de pago, paquetes, dependencias,
seguridad, repositorios, entidad Comprobante ni SQL. Sigue siendo un documento
interno, sin validez tributaria electrónica por sí mismo.

## Pruebas manuales recomendadas

En una base de pruebas aislada y expresamente autorizada, con registros sintéticos:

1. Abrir pago confirmado con DNI; BOLETA permite guardar; FACTURA muestra RUC inválido y deshabilita Guardar; volver a BOLETA lo habilita.
2. Probar RUC vacío, letras de longitud 11 y tipo DNI con 11 dígitos; cambiar receptor fuera del diálogo y reabrir/configurar; comprobar estado actualizado.
3. Cancelar confirmación y selector; verificar que no aparezca un comprobante nuevo, no cambie el pago y no se cree archivo.
4. Exportar a carpeta temporal; abrir DOCX en Word y comprobar tablas, datos, número, fecha y leyenda de control interno. Reexportar y comprobar que solo exista una emisión.
5. Probar archivo abierto en Word, carpeta sin permisos, carpeta retirada y documento existente con contenido identificable; comprobar aviso de archivo y preservación del anterior cuando falle antes de publicar.
6. En entorno aislado, simular error de persistencia, caída de conexión/commit y exportaciones concurrentes del mismo pago; verificar el registro antes de usar cualquier archivo resultante. No realizarlo sobre desarrollo o producción.
7. Modificar información histórica sintética y comprobar los límites descritos: importe distinto bloquea reimpresión; cambios de textos requieren conservar el original.
8. Invalidar sesión/revocar permiso durante apertura o selector; verificar el tratamiento de autorización existente y ausencia de éxito indebido.

## Estado para revisión

Cambios locales sin staged, commit ni push en la rama obligatoria; HEAD sin cambios.
Compilación, 35 focalizadas, 272 de regresión y diff comprobados. Se conserva la
evidencia previa del repositorio. Las limitaciones de atomicidad distribuida e
instantánea histórica quedan explícitas para revisión, sin introducir una
reestructuración ni un modelo de persistencia nuevo.
