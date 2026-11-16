# 7B.2 — Publicación del Word tras confirmar la emisión

15/11/2026. Rama `fix/comprobante-publicacion-segura-7b2`, HEAD inicial `b34ad3ffde1046ff7910acba9f21a66458e158fe`, worktree inicialmente limpio.

## Flujo y frontera efectiva

En 3F el interceptor de `exportar` abría una transacción REQUIRED. El servicio de emisión participaba en ella. Tras el flush se cerraba y movía el Word, y solo al retornar el coordinador se intentaba el commit. Un fallo en ese punto podía sustituir el destino previo. La [caracterización histórica](../comprobantes-exportacion-v4.8/README.md) conserva el resultado original.

1. El diálogo verifica Finanzas, consulta la vista previa y valida el pago y el receptor. El usuario confirma emisión o reexportación, elige destino y, si ya existe, confirma su reemplazo. Cancelar termina aquí. El diálogo bloquea reentrada y vuelve a verificar el acceso.
2. El único llamador de producción, `BoletaInternaController`, invoca el proxy de `ComprobanteExportacionService.exportar`. NEVER rechaza una transacción exterior antes de entrar en el método. Esto evita que un futuro llamador confunda una transacción participante con un commit independiente.
3. El proxy de `ComprobanteService.emitirOConsultar` abre la transacción REQUIRED, revalida el acceso y el pago y busca por id de pago. Valida tipo e importe del existente o guarda la nueva fila con flush. Spring intenta el commit y limpia los recursos antes de entregar el DTO, cuyas líneas e importes ya están materializados.
4. El coordinador llama a POI con ese DTO. El exportador cierra el stream y el documento, y publica el temporal de la carpeta destino con ATOMIC_MOVE. El diálogo anuncia éxito al retornar la publicación.

Rechazar la llamada transaccional exterior permite conservar el contrato de emisión de los demás llamadores. REQUIRES_NEW implicaría confirmar una emisión independientemente del resultado de la operación exterior y, por sí solo, devolvería el control a esa transacción durante la escritura.

## Resultados visibles y recuperación manual

| Punto de fallo | Efecto y aviso |
| --- | --- |
| Lectura previa, autorización o validación | Error de consulta, tratamiento de sesión/permisos o motivo de validación antes de publicar. FACTURA conserva el requisito de RUC y BOLETA sus documentos admitidos. |
| Fallo de persistencia o respuesta de commit incierta | El exportador no recibe el DTO. El destino previo queda intacto. Se pide verificar el comprobante de ese pago antes de volver a exportar. No hay reintento automático. |
| Fallo de POI, permisos, escritura, cierre o movimiento posterior al commit | «El comprobante permanece registrado. Revisa el destino y vuelve a exportarlo». El control de tipo queda bloqueado. El siguiente intento consulta el mismo pago y reutiliza tipo, serie, número y fecha. |
| Publicación completa | El diálogo indica que el Word está guardado. |

Los errores técnicos del diálogo usan texto público fijo. La publicación mantiene el movimiento atómico sin copia directa y la limpieza exclusiva del temporal creado en esa llamada. Un fallo de generación o cierre conserva el destino previo. El resultado del reemplazo atómico de un archivo existente depende del proveedor NIO. La confirmación de reemplazo se refiere al estado observado al seleccionar el destino. Otro proceso puede modificar ese nombre después.

## TDD y reproducción sin datasource

JDK Temurin 21.0.12.1 y Maven Wrapper 3.9.16. Comandos PowerShell:

```powershell
$env:JAVA_HOME="$env:USERPROFILE/.jdks/temurin-21.0.12.1"
$env:PATH="$env:JAVA_HOME/bin;$env:PATH"
./mvnw.cmd -v
./mvnw.cmd test '-Dtest=ComprobanteExportacionTest#falloDeCommitNoPublicaArchivo'
./mvnw.cmd test '-Dtest=Comprobante*Test,Finanzas*Test'
./mvnw.cmd compile
./mvnw.cmd package '-DskipTests'
./mvnw.cmd test '-Dtest=*Test,!SistemaGatrixApplicationTests,FinanzasJarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
git diff --check
```

- RED antes de editar producción. Se invirtió la expectativa del caso 3F manteniendo el interceptor, el fallo del manager en commit y la escritura a disco. Una prueba, un fallo, cero errores: `expected: <false> but was: <true>` en la comprobación de existencia del destino. La ejecución aislada quedó detenida durante la instrumentación de Mockito. El RED de comportamiento procede de la repetición fuera del aislamiento.
- GREEN focalizado. 56 pruebas, cero fallos, errores u omisiones. La cobertura nueva usa dos proxies Spring, el servicio de emisión real, repositorios simulados y un AbstractPlatformTransactionManager de prueba. Spring aplica la propagación y la limpieza. El gestor cuenta intentos, commits satisfactorios y rollbacks. El exportador comprueba el contador y la ausencia de transacción activa.
- Se ejercitan transacción exterior, validación fallida, fallo en saveAndFlush, una única tentativa de commit incierto y conservación de un destino previo. Tras un commit simulado y fallo de escritura, el reintento manual consulta la fila sintética capturada y genera un DOCX en TempDir con una única inserción en las dos llamadas.
- La regresión 3F conserva pruebas de importe, identidad, RUC, doble clic, cancelación, contenido Word y reapertura con POI. Sus fallos de escritura parcial, cierre, directorio ausente y movimiento sobre directorio ocupado ejercitan el sistema de archivos temporal. JavaFX carga el FXML con controladores Spring, selector simulado y AlertManager. Se comprueban cancelación y aceptación de reemplazo, aviso de registro confirmado y aviso de resultado incierto sin detalle SQL.

## Integración PostgreSQL pendiente

La prueba del gestor establece el orden observado por el código. La durabilidad, las restricciones instaladas y el comportamiento del driver en una desconexión requieren una base aislada y autorizada. En ese entorno, con pagos sintéticos:

1. Desde una segunda conexión consultar la fila al entrar en el exportador. Forzar fallo de escritura y verificar que la fila sigue visible. Reexportar y comparar recuentos de comprobantes, pagos y órdenes, tipo, serie, número y fecha.
2. Provocar fallo de flush y fallo diferido en commit por separado. Verificar destino previo byte por byte y ausencia de invocación al exportador. Simular pérdida de respuesta al commit y consultar por pago desde una conexión independiente antes de decidir un reintento.
3. Ejecutar dos emisiones simultáneas del mismo pago, comprobar la unicidad instalada y revisar ambos resultados. Probar también sustitución con un Word abierto en el sistema de archivos de destino.

Una caída tras el commit puede dejar la emisión sin Word, o un temporal huérfano si ya comenzó la generación. No hay recuperación automática ni garantía de atomicidad entre PostgreSQL y disco. La reexportación reconstruye los textos desde los datos disponibles en ese momento. El histórico exacto pertenece a 7B.3.

## Archivos para revisión

- `AGENTS.md` actualiza la regla de Finanzas.
- `ComprobanteExportacionService.java` y `BoletaInternaController.java` implementan la frontera y la comunicación al usuario.
- `ComprobanteExportacionTest.java`, `ComprobanteValidacionTest.java` y `ComprobanteFlujoUiTest.java` cubren coordinación, datos sintéticos compartidos y diálogo.
- Este README registra decisiones y ejecuciones.

## Verificación final

Compilación y empaquetado satisfactorios. Regresión posterior al ajuste del aviso de lectura y del bloqueo del tipo: 639 casos seleccionados, 635 aprobados, cero fallos o errores y cuatro casos de recursos omitidos por requerir la propiedad gatrix.resourceJar. FinanzasJarIT sí cargó FXML, CSS e imágenes desde el JAR. Los cuatro casos condicionales se ejecutaron después con el mismo artefacto: cuatro aprobados, cero omitidos.

```powershell
./mvnw.cmd test '-Dtest=AlmacenUxFiltrosTest#fxmlIncluidoYCssCarganDesdeJarConFabricaSpring,AtencionVistaTest#recursosEmpaquetadosConFabricaSpring,ClientesVehiculosTest#recursosCarganDesdeJar,NavegacionPermisosTest#misAtencionesCargaRecursosRelativosDesdeJar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
```

La regresión de ventanas regeneró cuatro capturas históricas de login/logout. Se restauró su contenido inicial y se verificó el estado final. Diff comprobado sin errores de espacios. Se excluyeron el contexto Boot con datasource y las pruebas PostgreSQL. Los cambios quedan en el worktree, sin staging, commit ni push.
