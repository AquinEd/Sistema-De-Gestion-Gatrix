> NOTA HISTÓRICA 7D.2: las rutas antiguas de scripts citadas aquí se retiraron del árbol actual.

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.
> Se recuperan con `git show a3e1b60:RUTA`. Este informe conserva resultados de su etapa;
> sus comandos ya no son instrucciones de instalación vigentes. Consultar el README principal
> para los dos SQL académicos actuales. No existe actualización automatizada de bases antiguas.

# 7B.3 · Datos de emisión del comprobante interno

**7B.3 requiere la columna `public.comprobante.instantanea`. El script inicial actualizado ya la incluye. Las instalaciones que carecen de ella requieren la migración.** El documento sigue siendo de control interno. La fidelidad buscada abarca los datos, independientemente del empaquetado DOCX o futuras plantillas.

## Auditoría

Directorio sistemaGatrix, rama feature/comprobantes-historico-7b3, estado inicial limpio. HEAD y main en ffad779231d1cf6f12154c392c24425d1f7a8ffd. Se contrastaron los contratos [3F](../comprobantes-exportacion-v4.8/README.md) y [7B.2](../comprobantes-publicacion-segura-7b2/README.md) con ambos servicios, repositorio, entidades, controlador, exportador y fixtures. V4.6 declara PK de comprobante, FK única al pago, unicidad de tipo/serie/número, fecha TIMESTAMP y monto NUMERIC(10,2). En esa revisión faltaba la instantánea.

| Dato del DTO usado por la vista o Word | Origen en main | Riesgo antes de 7B.3 |
|---|---|---|
| ID de pago y operación interna | Pago.idPago, formato OP con ocho dígitos | Identidad estable, representación derivada cada vez |
| ID de orden | Asociación de Pago con OrdenAtencion | Dependencia de la relación actual |
| Tipo, serie y número | Comprobante, con formato de ocho dígitos | Identidad persistida, formato reaplicado |
| Fecha | Comprobante.fechaEmision tras emisión, fecha del pago durante la vista previa | Existía valor histórico solo para emitidos |
| Nombre o razón social | Cliente.nombreRazon | Edición del receptor |
| Documento mostrado | Cliente.tipoDocumento y nroDocumento | Edición y revalidación del RUC vigente |
| Descripción y placa | Vehiculo.marca, modelo y placa | Edición y normalización repetida |
| Método, referencia externa | MetodoPago.nombre y Pago.nroOperacion | Edición o sustitución del texto por defecto |
| Nombre y posición de cada línea | Servicio.nombre y ordenación por nombre en DetalleOrdenRepository | Renombrar puede alterar el orden |
| Cantidad y precio unitario | DetalleOrden.cantidad y precioAplicado | El precio aplicado es independiente del precio vigente de catálogo, pero depende del detalle consultado |
| Total de línea | Cantidad multiplicada por precio aplicado | Cambiar composición puede mantener el mismo total |
| Subtotal e IGV | División por 1.18 con redondeo y diferencia | Recalculados en cada exportación |
| Total | Pago.monto redondeado, contrastado con Comprobante.montoTotal | La igualdad monetaria no identifica textos ni líneas |
| Estado emitido | Existencia de fila | En una instantánea válida siempre es verdadero |

## Contrato y formato v1

La autorización de Finanzas precede a cualquier consulta. El servicio busca por la FK del pago. Si falta la fila, la vista previa calcula sin escribir. Emitir valida los datos vigentes, conserva la regla existente de IGV y materializa una lista ordenada. Se asignan serie, número y fecha local con precisión de microsegundos antes de serializar. El mismo DTO alimenta el exportador. Una sola inserción incluye cabecera e instantánea. La PK de comprobante sigue siendo generada por PostgreSQL. La protección de concurrencia depende de la unicidad instalada de id_pago; ante dos altas simultáneas una puede fallar y el usuario puede volver a consultar.

Se eligió una columna BYTEA nullable, mapeada a byte[] sin @Lob, de solo inserción en JPA. Una tabla hija requeriría otra identidad o FK, asociación y escrituras adicionales. La columna admite los legados y mantiene en una sola fila la unidad que se confirma. El callback JPA exige fecha e instantánea para altas. El getter entrega una copia y el servicio nunca reemplaza el histórico. Estas garantías de aplicación presuponen control de acceso a la base y a sus respaldos.

InstantaneaComprobante escribe con DataOutputStream en orden fijo: versión int32, ID de pago y orden int32, tipo, serie/número mostrado y fecha ISO local; operación, referencia, cliente, documento, vehículo, placa y método; subtotal, IGV y total; número de líneas int32 y las líneas en orden (nombre, cantidad int32, precio y total). Los campos de texto opcionales llevan marca de presencia. Los textos usan writeUTF del JDK, limitado a 65 535 bytes UTF modificados por campo, por encima de las longitudes de V4.6. Los decimales usan la representación de BigDecimal que conserva escala. El lector comprueba la huella SHA-256 final de 32 bytes, versión, estructura completa, coherencia aritmética y fin del contenido. La huella detecta daño accidental; un escritor con acceso directo podría sustituir contenido y huella. Mantener el lector v1 al introducir otra versión.

La lectura contrasta ID del pago solicitado, tipo, serie/número, fecha y monto con la cabecera. Entrega los importes almacenados. El controlador usa esa misma lectura para la vista previa y fija el tipo original. La ausencia, daño, incompatibilidad o discordancia de cabecera bloquea la generación antes de tocar el destino. El mensaje orienta a conservar el documento original. Los datos legados permanecen intactos sin relleno automático.

El coordinador de 7B.2 mantiene NEVER y delega en el proxy REQUIRED. Un error de serialización ocurre antes de insertar. Un fallo de flush o commit impide llegar al exportador. Tras un commit confirmado, un fallo Word permite reintentar manualmente la misma fila. El exportador mantiene su archivo temporal y la publicación al terminar.

## Instalación de la columna histórica

| Estado del esquema | Acción para 7B.3 |
|---|---|
| Instalación nueva de la versión actual (7D.2) | Usar exclusivamente el [instalador canónico](../../../scripts/01_instalacion_desde_cero.sql). Incluye directamente `instantanea BYTEA` nullable sin default. No aplicar después la migración 7B.3. La ejecución real queda pendiente de la [aceptación aislada 7D.2](../instalacion-unica-7d2/README.md). |
| Antecedente histórico script-inicial-prueba.sql (antecedente: `git show a3e1b60:scripts/script-inicial-prueba.sql`) | Incluye `instantanea BYTEA`, pero **no es un instalador compatible con todo el modelo vigente**: conserva `fecha_hora_entrega` y faltan las tres fechas separadas. No usar para instalaciones nuevas; consultar la ruta aclarada en 7D.1 (antecedente: `git show a3e1b60:scripts/README.md`). La presencia de `instantanea` solo permite omitir su adición, no otras actualizaciones necesarias. |
| Base existente con public.comprobante y sin la columna | Completar y verificar los prerrequisitos de V4.6 (antecedente: `git show a3e1b60:scripts/db/v4.6/README.md`). Aplicar una sola vez la migración aditiva 7B.3 (antecedente: `git show a3e1b60:scripts/db/7b3/01_instantanea_comprobante.sql`). Esta ruta también corresponde a una base nueva creada con el script histórico V4.6 (antecedente: `git show a3e1b60:scripts/db/v4.6/01_creacion_desde_cero.sql`), que todavía crea la tabla sin instantanea. |

Ambos caminos definen la misma columna PostgreSQL, de tipo `bytea`, nullable y sin valor predeterminado. La [entidad Comprobante](../../../src/main/java/com/gatrix/sistemaGatrix/model/entity/Comprobante.java) la mapea a `byte[]` con `columnDefinition = "bytea"` y `updatable = false`. La nulabilidad permite leer comprobantes legados. Para las nuevas emisiones, el callback JPA exige la instantánea antes de insertar. Esta equivalencia se refiere a la columna de 7B.3.

## Verificación y aceptación

1. Para actualizar una base existente, confirmar base, propietario y esquema public, cerrar escritores, respaldar la base completa y ensayar su restauración. Registrar cantidad de filas, claves, fechas e importes antes de intervenir. Usar datos sintéticos para el ensayo en una base aislada autorizada.
2. Antes de migrar, comprobar si la columna ya existe en public.comprobante. Si existe con la definición indicada, continuar con la verificación del paso 3. Si su definición difiere, revisar la discrepancia antes de proceder. Si falta, configurar en una copia local de la migración solo el inicializador de base_objetivo con el nombre autorizado y conservar la comparación con el marcador. Ejecutar en una ventana autorizada. El script usa ADD COLUMN sin IF NOT EXISTS y adquiere un bloqueo con tiempo de espera limitado.
3. Verificar en information_schema.columns que public.comprobante.instantanea sea bytea nullable sin valor predeterminado. Comparar todas las filas previas y sus campos con el control anterior, comprobar NULL en sus instantáneas, y probar Hibernate ddl-auto=validate con el JAR nuevo contra ese entorno.
4. Insertar mediante el servicio una emisión sintética; desde otra transacción y con contexto de persistencia nuevo leer por pago, comprobar PK, unicidad y todos los campos incluyendo precisión temporal, decimal y orden. Modificar fichas y detalles, reabrir vista y DOCX y comparar con la primera emisión.
5. Inyectar fallo de escritura dentro de la transacción de prueba, verificar ausencia de fila desde otra conexión. Forzar fallo Word después de commit, comprobar fila con histórico y recuperación mediante reexportación. Ensayar carreras de dos sesiones y legados, corrupción y versión desconocida. Repetir sobre esquema fresco y actualizado.
6. Probar apertura en Microsoft Word, reemplazo con archivo abierto y comportamiento del filesystem de destino. Restringir y respaldar los históricos como datos privados.
7. Reversión conservadora: detener escritores, conservar la columna y los datos confirmados. Si se vuelve al binario previo, mantener deshabilitado operativamente el flujo de emisión y reexportación porque ese binario admite altas sin histórico y reconstruye textos. Restaurar una copia solo con autorización y conciliación de operaciones posteriores. Validar recuperación en el entorno aislado antes de habilitar producción.

## Evidencia local

JDK Temurin 21.0.12.1 y Maven Wrapper 3.9.16. Las ejecuciones usan el repositorio Maven local offline. El primer intento con autoattach de Mockito informó error de acceso al pipe de attach. Se repitió con el JAR de mockito-core del classpath como agente explícito del fork de Surefire.

- RED antes de editar producción: mvnw.cmd -o test -Dtest=ComprobanteHistoricoTest con agente. Cuatro ejecuciones, cuatro fallos de igualdad, cero errores. Cada caso emite, conserva la fila simulada, modifica cliente, vehículo, servicio o referencia manteniendo el importe y reexporta.
- GREEN inicial: mvnw.cmd -o test -Dtest=Comprobante*Test,Finanzas*Test con agente. 60 pruebas superadas, sin omisiones. Incluye flujos de cancelación, doble clic, validación RUC, fallo de commit, fallo de flush y recuperación tras fallo Word. POI genera y vuelve a abrir archivos temporales.
- REFACTOR y ampliación: el callback exige instantánea en altas; se agregaron casos de integridad, orden, escalas, lectura tras cambio de documento y denegación previa a repositorios. Repositorios y gestor transaccional simulados; las consultas SQL, el ciclo de persistencia y la durabilidad en otra conexión siguen pendientes.

## Archivos de la etapa

- model/entity/Comprobante.java, model/service/ComprobanteService.java y model/service/InstantaneaComprobante.java bajo src/main/java/com/gatrix/sistemaGatrix.
- ComprobanteHistoricoTest.java y ComprobanteValidacionTest.java bajo src/test/java/com/gatrix/sistemaGatrix/model/service.
- scripts/script-inicial-prueba.sql (columna incluida al crear la tabla), scripts/db/7b3/01_instantanea_comprobante.sql (actualización de una tabla existente) y este README.

## Resultado de regresión y estado Git

- Compilación y empaquetado con el wrapper, `-o compile package -DskipTests`, satisfactorios.
- Regresión sin datasource con `-o test '-Dtest=*Test,!SistemaGatrixApplicationTests,FinanzasJarIT'`, propiedades gatrix.testJar y gatrix.resourceJar apuntando a target/sistemaGatrix-0.0.1-SNAPSHOT.jar y agente Mockito. **650 pruebas, cero fallos, errores u omisiones.** Incluye carga FXML/CSS desde JAR y regresiones JavaFX. Las cuatro imágenes históricas que regenera CierreVentanasTest se repusieron y verificaron contra los blobs originales.
- Focalizada final tras ampliar pruebas con documento incompleto de huella válida, fallo de codificación y comparación de texto de dos DOCX reabiertos mediante POI después de modificar las fichas. `-o test '-Dtest=Comprobante*Test,Finanzas*Test,FinanzasJarIT'`, propiedad gatrix.testJar y agente Mockito. **70 pruebas, cero fallos, errores u omisiones.** La ejecución incluye casos de la regresión anterior; los conteos no se suman.
- Evidencia de ejecución local en target/7b3-red-agent.log, target/7b3-green.log, target/7b3-package.log, target/7b3-regresion.log y target/7b3-final.log. Comparar el contenido de los DOCX prueba el contrato de datos en archivos temporales. La apertura visual en Microsoft Word y la integración PostgreSQL quedan pendientes.
- git diff --check satisfactorio. Rama feature/comprobantes-historico-7b3 en ffad779. Tres archivos versionados modificados y cuatro nuevos enumerados arriba, sin staging, commit ni push. Ningún SQL ejecutado.

## Corrección tras la aceptación manual · comprobantes legados

El responsable del proyecto comunicó que las pruebas manuales de PostgreSQL, conservación histórica, Word y regresión pasaron. Durante la aceptación de JavaFX encontró que, para una fila preexistente con instantanea NULL, el diálogo abría con campos vacíos y sin un aviso perceptible. Los pagos aún sin comprobante abrían correctamente. Esta corrección se probó con datos sintéticos y repositorios simulados.

**Causa.** Tras autorizar Finanzas y encontrar la fila por pago, ComprobanteService llamaba al lector. InstantaneaComprobante.leer(null) lanzaba IllegalArgumentException. BoletaInternaController.actualizarVista la trataba como un error de validación ordinario, asignaba el texto a mensajeImpresion y devolvía null antes de pintar. Al abrir, configure ignoraba ese resultado. DialogManager continuaba hasta show() con la hoja vacía, el selector de tipo visible y Guardar deshabilitado. El servicio nunca devolvió un DTO vacío. El texto de estado sí se asignaba en código, pero la apertura no invocaba AlertManager.

**Corrección.** El lector señala específicamente la ausencia mediante ComprobanteLegadoException. La vista previa y el intento de guardar reconocen ese estado terminal. BoletaInternaController oculta y retira del diseño la hoja y Guardar, conserva una explicación de solo lectura con Cerrar y muestra una única advertencia modal. Durante configure la alerta tiene como propietario a Finanzas porque el Stage del comprobante aún no se ha mostrado. Si el defecto se detecta durante la revalidación o exportación, se usa la ventana del comprobante ya visible. Los mensajes de validación de RUC y de instantánea dañada o incompatible mantienen su tratamiento propio. La cabecera persistida permitiría mostrar tipo, serie, número, fecha y monto en una consulta parcial futura. Esta corrección muestra únicamente el aviso.

**Aviso de AlertManager**

> **Comprobante antiguo sin información histórica**
>
> Este comprobante fue emitido antes de incorporar el almacenamiento de datos históricos y no dispone de una instantánea original.
>
> No es posible garantizar una reexportación fiel de sus datos. Si conservas el archivo Word original, utilízalo como referencia.
>
> El comprobante registrado y sus datos de emisión permanecerán sin cambios.

**RED.** Con Java 21.0.12.1, Wrapper 3.9.16 y Mockito como javaagent, la selección ComprobanteFlujoUiTest#legadoSinInstantaneaAbreSoloAvisoYCerrar falló antes de editar producción: 1 prueba, 1 fallo, 0 errores. Mockito informó que advertencia no se invocó. La prueba carga boleta-interna.fxml con fábrica Spring y usa la vista previa real contra una fila sintética con instantánea nula. Comprueba la advertencia, hoja y Guardar ocultos, una consulta por pago y ausencia de lectura de fichas, escritura o exportación. Una segunda prueba cubre la revalidación al pulsar Guardar y comprueba que no se abre el selector ni se duplica el aviso.

**Prueba manual de la primera corrección (histórica).** Desde una sesión autorizada en Finanzas, usar un pago confirmado que ya tenga comprobante legado. Abrir Generar boleta/factura, comprobar que el aviso aparece sobre Finanzas una sola vez, aceptarlo y verificar que solo quedan la explicación y Cerrar. Cerrar y comprobar que se conserva la sesión y la selección del pago. Verificar que la fila conserva su identidad, cabecera e instantánea NULL y que el archivo original sigue intacto. No se requiere preparar datos nuevos ni volver a aplicar la migración para repetir esta prueba.

**GREEN y regresión final.** El Wrapper ejecutó la selección Comprobante*Test,Finanzas*Test con 70 pruebas aprobadas. El empaquetado offline con -DskipTests terminó correctamente. La suite final seleccionó *Test,!SistemaGatrixApplicationTests,FinanzasJarIT y recibió gatrix.testJar y gatrix.resourceJar apuntando al JAR recién construido. Resultado: **654 pruebas, cero fallos, errores u omisiones**. Incluye los diez casos de ComprobanteFlujoUiTest, los históricos con instantánea válida, corrupta o incompatible, validación de FACTURA/RUC, cancelación, permisos, publicación posterior al commit, Word temporal y carga FXML/CSS desde JAR. Los resultados focalizados se solapan con los de la suite. Evidencia local en target/7b3-legado-{red,green,package,suite}.log. Las capturas históricas que regeneró la suite se repusieron desde sus blobs originales.

Archivos de esta corrección: InstantaneaComprobante.java, la nueva ComprobanteLegadoException.java, BoletaInternaController.java, ComprobanteFlujoUiTest.java y este informe. git diff --check satisfactorio. Continúa el trabajo sin staging, commit ni push en feature/comprobantes-historico-7b3, HEAD ffad779.

### Aviso único al volver a Finanzas

La siguiente comprobación manual detectó que el aviso con estilo aparecía una vez y, al aceptarlo, DialogManager mostraba también la hoja de solo lectura con el mismo mensaje y el botón Cerrar. Esa segunda presentación se elimina. DialogManager comprueba permiteApertura() después de configure y antes de show(). Para el comprobante legado, el controlador cancela la apertura tras la advertencia. Si la hoja ya estaba abierta al revalidar Guardar, el controlador la cierra al aceptar el aviso. Los otros diálogos permiten su apertura por defecto.

RED con el DialogManager y FXML reales: la alerta ya se había invocado y show() devolvía un BoletaInternaController abierto. La regresión exige una sola llamada a AlertManager, que Finanzas siga visible y que ninguna ventana del comprobante quede abierta.

Comprobación manual pendiente: abrir el pago legado desde Finanzas y aceptar la advertencia con su estilo habitual. Debe quedar visible Finanzas sin un segundo mensaje ni otro botón Cerrar.

GREEN con Java 21 y Maven Wrapper: 106 pruebas focalizadas de comprobantes, Finanzas y diálogos aprobadas, sin omisiones. git diff --check satisfactorio.
