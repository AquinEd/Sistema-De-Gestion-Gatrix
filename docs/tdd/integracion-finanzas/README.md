# Integración Finanzas y Empleados — 26/10/2026

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## Alcance y estado

Worktree verificado antes de editar: `C:\Users\Eduardo\GitHub-Proyectos\sistemaGatrix-integracion-final`.
Rama: `integration/modulos-v4`.
HEAD inicial: `ae18dbb5e815a20814eb21ceb1c66b8db3f70a02`.
MERGE_HEAD y `origin/feature/ui-finanzas`: `52b6fb6ed15ccca585214f51a502ba76363d9365`.
No se hicieron commits, push, movimientos de paquetes, cambios de credenciales ni migraciones.

## Comparación explícita y resolución de conflictos

| Archivo | Ours (integración) | Theirs (Finanzas) | Resultado |
| --- | --- | --- | --- |
| `AtencionService.java` | Modos AUTOMATICA/MANUAL/CONSERVAR; duración positiva; cálculo desde catálogo recargado; edición limitada a REGISTRADA/EN_PROCESO | Validación de operario activo con conservación histórica; servicios activos, únicos y precios válidos; resolución por documento/placa; Clock para finalización | Se combinaron ambas reglas. Las validaciones de duración y estimación preceden las escrituras. Se preserva el estado abierto estricto de ours, el cálculo y los tres modos; se incorporan las validaciones compatibles de theirs. |
| `atencion-form.fxml` | `ajusteManual`, `btnGuardar`, etiquetas de entrega estimada | Elimina checkbox e id del botón; agrega `editable="true"` al ingreso y cambia etiquetas | Se preservan checkbox, id del botón y etiquetas V4.5.1; se incorpora el ingreso explícitamente editable. No se aceptó íntegramente ninguna versión. |

El control real es **`ajusteManual`**, con texto «Ajustar manualmente la entrega estimada». Desmarcado significa cálculo automático. Su evento se conecta mediante `validation.observe(ajusteManual.selectedProperty(), ...)`, no mediante `onAction` en FXML. Los formularios existentes comienzan en CONSERVAR; el usuario opta explícitamente por AUTOMATICA o MANUAL. Se preservan segundos/nanosegundos de fechas no editadas. No se agregó columna persistida para el modo.

`EstimacionAtencionCalculator`, `ModoEstimacion`, `FormValidationSession`, `FormValidationSessionFactory`, `ValidationUtils` y `AlertManager` mantienen sus implementaciones de integración.

## Auditoría de fusiones automáticas

- `AtencionController`: se conservan filtros, paginación, detalles, selección, urgencia y ciclo de vida del Timeline; Finanzas agrega comprobación de permisos al entregar. Sus 14 pruebas pasan.
- `AtencionFormController`: se mantienen preview, selección de servicios, cierre de sesión de validación y bloqueo de órdenes cerradas. Se incorpora el operario histórico y la comprobación de permisos al guardar. Las pruebas existentes se adaptaron al nuevo constructor, sin retirar aserciones. Se agregó una caracterización del guardado AUTOMATICA al editar y seleccionar dos servicios.
- `FinalizarServicioController` y `PagoFormController`: cambios compatibles de autorización y manejo de excepciones; no se sustituyeron reglas de finalización/pago/entrega. Se verificó su carga FXML.
- `ProductoFormController`: conserva el formulario de Almacén View 2.0; el cambio entrante agrega alcance prototype. `ProductoService` conserva normalización y `saveAndFlush`, e incorpora validaciones y lectura bloqueada para movimientos. No se instaló ningún índice SQL.
- `ShellController` y `LoginController`: se conservan Perfil y Notificaciones; se agrega Empleados y autorización central en navegación. Se caracterizó la matriz de permisos con repositorio simulado, incluida la revocación de acceso por empleado inactivo.
- **Regresión corregida:** Notificaciones inyectaba una shell independiente tras el cambio a prototype. Sus enlaces ahora usan `Navigator.showModule()`, que navega en la shell visible y mantiene su comprobación de permisos.
- `OrdenAtencionRepository`: restaurado `@Lock(PESSIMISTIC_WRITE)` en `findByIdParaEntrega`. `entregarOrden` sigue siendo público y transaccional: recarga bloqueada → valida estado, finalización y pago → toma Clock → registra entrega → `saveAndFlush`. La prueba declarativa verifica anotaciones; las pruebas de entrega verifican el flujo con mocks.
- `DetalleOrdenRepository`: la consulta adicional para comprobantes usa EntityGraph de servicio; se conserva el borrado de detalles de edición.
- `pom.xml`: se conserva Apache POI entrante para Word, sin cambiar Spring Boot ni el nivel de compilación 21.

## Correcciones

1. Contraseñas: se rechazan claves nuevas vacías y claves de solo espacios/tabuladores en formulario y servicio. En edición de una cuenta existente, vacío sigue significando conservar el hash anterior. No se recortan contraseñas válidas ni se altera la política existente de longitud mínima.
2. Factura: la validación ocurre antes de construir el selector de destino. Se exige tipo RUC y la validación existente de 11 dígitos. Los errores se muestran con AlertManager y no indican éxito.
3. Exportación: `ComprobanteExportacionService` agrupa emisión y escritura en una transacción con rollback para excepciones comprobadas, incluida IOException. El exportador escribe en un temporal del mismo directorio y reemplaza atómicamente el destino solo al terminar. Ante fallo de escritura limpia el temporal y conserva el destino anterior.
4. Selección de pagos: CSS agrega fondo azul a la fila seleccionada, incluso al pasar el cursor.
5. Notificaciones: navegación a la shell visible mediante Navigator.

## Pruebas y evidencia real

Se resolvieron los conflictos de compilación y se adaptaron fixtures antes de ejecutar RED. Eso es trabajo de integración, **no** una fase RED funcional. Los tests heredados son regresión/caracterización, no se afirma TDD retroactivo.

| Comando | Resultado | Evidencia |
| --- | --- | --- |
| `./mvnw.cmd compile` | BUILD SUCCESS, release 21 | Salida de ejecución de la sesión |
| `./mvnw.cmd test '-Dtest=EmpleadoClaveTest,EntregaContratoTest,FinanzasFormRegressionTest'` | 8 pruebas, 5 fallos, 1 error del fixture FileChooser | `red.log`; ese error no se cuenta como RED funcional |
| `./mvnw.cmd test '-Dtest=EmpleadoClaveTest,EntregaContratoTest,FinanzasFormRegressionTest,ComprobanteValidacionTest'` | 13 pruebas, 11 fallos esperados, 0 errores | `red-corregido.log`, antes de las correcciones |
| `./mvnw.cmd test '-Dtest=EmpleadoClaveTest,EntregaContratoTest,FinanzasFormRegressionTest,ComprobanteValidacionTest,EstimacionAtencion*Test,EntregarOrdenTest,AtencionVistaTest,AtencionEdicionTest,AtencionOperarioHistoricoTest,ProductoServiceTest'` | 109 pruebas, 0 fallos/errores | `green-inicial.log` |
| `./mvnw.cmd test '-Dtest=ComprobanteExportacionTest,ComprobanteWordExporterTest'` | 3 pruebas, 2 fallos esperados | `red-exportacion.log`: falta rollback y destino truncado. La secuencia original se extrajo a un servicio sin transacción antes del RED. |
| `./mvnw.cmd test '-Dtest=ComprobanteExportacionTest,ComprobanteWordExporterTest,FinanzasFormRegressionTest,EstimacionAtencionFormTest'` | 12 pruebas, 0 fallos/errores | `green-exportacion.log` |
| `./mvnw.cmd test '-Dtest=FinanzasFormRegressionTest#notificacionNavegaEnLaShellVisible'` | 1 prueba, 1 fallo esperado | `red-notificaciones.log` |
| `./mvnw.cmd test` | 166 pruebas, 0 fallos/errores/omitidas | `suite-completa.log`, incluye GREEN de Notificaciones |
| `./mvnw.cmd test '-Dtest=FinanzasFormRegressionTest'` | 4 pruebas, 0 fallos/errores | `fxml.log`, añade carga de 13 vistas con controladores reales y dependencias simuladas |

La ejecución final completa (`./mvnw.cmd test`), con la prueba FXML adicional: **167 pruebas, 0 fallos, 0 errores, 0 omitidas; BUILD SUCCESS**, en `suite-final.log`.
Los logs de esta integración normalizan espacios al final de línea; los de suites completas tienen la URL JDBC redactada. Los logs históricos de otros trabajos no se modificaron.

Entorno observado: Java **25.0.1** ejecutando Maven; compilación con `--release 21`, JavaFX 21.0.6. No se afirma una ejecución bajo JDK 21. El primer intento de Maven dentro del sandbox quedó sin salida y se interrumpió; las ejecuciones útiles se hicieron con autorización fuera del sandbox.

`contextLoads()` sí abrió conexión PostgreSQL y arrancó Spring con perfil dev y validación Hibernate. **No** se ejecutaron pruebas de escritura/concurrencia/rollback sobre PostgreSQL. Los tests de servicio usan mocks; el test de rollback de exportación usa el interceptor real de Spring y un transaction manager simulado. El exportador se prueba con archivos temporales, incluyendo lectura de un DOCX válido.

## Límites y comprobaciones manuales pendientes

- Verificar dos entregas simultáneas en una base de pruebas autorizada: bloqueo efectivo, una sola transición y rollback. La anotación y los mocks no lo prueban.
- Verificar rollback real de emisión ante un disco sin espacio y concurrencia de emisión de comprobantes en PostgreSQL.
- Archivo y base de datos no comparten una transacción distribuida: un fallo de commit posterior a publicar el Word puede dejar un archivo generado sin emisión confirmada. La corrección garantiza rollback por error de escritura y reemplazo atómico del archivo, no atomicidad distribuida frente a fallos de commit o caída del proceso.
- Recorrer visualmente los módulos por cargo, Perfil/Notificaciones, stock/historial y la selección de pagos. La carga de FXML con mocks no sustituye la revisión visual ni el flujo de extremo a extremo con datos persistidos.
- Probar cancelación, BOLETA válida, FACTURA con RUC válido y cambio manual/automático en la aplicación real.
- Sigue pendiente verificar/instalar deliberadamente el índice de unicidad normalizada de producto. No se modificaron scripts, índices ni `ddl-auto`.
- Si la plataforma no admite reemplazo atómico de archivos, la exportación falla conservando el destino. Repetir también la suite en JDK 21 cuando esté disponible.

## Propuesta de paquetes para otro commit

Bajo `com.gatrix.sistemaGatrix`: `atencion`, `almacen`, `finanzas`, `empleados`, `perfil`, `notificaciones`, cada uno con sus subpaquetes de controller/service/repository/entity según necesidad; `shared` para validación, navegación, diálogos y estilos; `security` y `config` transversales. Empleados incluiría administración de usuarios; autenticación permanecería en security. Antes de mover, acordar propiedad de entidades compartidas y actualizar de forma conjunta fx:controller, imports y pruebas. **No se movió ninguna clase en este merge.**

## Revisión y confirmación por el usuario

```powershell
Set-Location 'C:\Users\Eduardo\GitHub-Proyectos\sistemaGatrix-integracion-final'
git branch --show-current
git status
git diff --cached --check
git diff --cached --stat
git diff --cached
git ls-files -u
# Solo cuando decidas confirmar el merge:
git commit
```

No hace falta repetir `git merge`. No se propone push automático.

## Índice final

Todos los conflictos resueltos y archivos preparados; merge pendiente de confirmación por el usuario. `git ls-files -u` y `git diff --name-only` no muestran entradas. Inventario completo en `archivos-preparados.txt`.
