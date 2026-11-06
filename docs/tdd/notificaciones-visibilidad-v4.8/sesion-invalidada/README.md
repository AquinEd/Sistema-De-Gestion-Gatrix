# Sesión invalidada: corrección de UI de 3B

2026-11-06, America/Lima. Rama `fix/notificaciones-visibilidad`, HEAD `d5a45a8415f83238dd46d2355c88122244373e10`. Se conservaron los cambios pendientes y las evidencias anteriores de 3B. Sin commit/push, SQL ni acceso a PostgreSQL.

## Causa y corrección

Historial llama a `ProductoService.listarMovimientos` durante el callback `configure` de `DialogManager.show`. AccesoService usaba la misma excepción para sesión inválida y cargo sin permisos; DialogManager la envolvía en RuntimeException y el manejador FXML podía añadir InvocationTargetException/LoadException. La excepción escapaba al hilo JavaFX.

`SesionInvalidaException` distingue identidad ausente/eliminada, cuenta o empleado desactivado. Sigue siendo compatible con AccesoDenegadoException. `AutorizacionUi` examina causas por tipo, con protección ante ciclos, y centraliza el aviso y cierre. Una sesión inválida muestra exactamente el mensaje solicitado; después de aceptar reutiliza `SesionManager.cerrarSesion()` y `Navigator.showLogin()`. La falta de permisos ordinaria solo advierte.

El manejador evita reentrada y avisos repetidos; protege eventos de las escenas y tiene un respaldo para callbacks del hilo FX que conserva el tratamiento técnico anterior. Los errores técnicos de eventos se registran y presentan como error, sin cerrar sesión. DialogManager conserva su excepción técnica para el llamador.

Login descarta la Shell anterior, desacopla su contenido y cierra ventanas propias, incluidas hijas anidadas. Una versión de vista impide que una carga pendiente reemplace Login. DialogManager devuelve null para aperturas rechazadas/canceladas y cierra ventanas parciales. Una sesión nueva puede navegar normalmente. No cambian permisos, consultas de 3B, reglas de negocio ni escrituras.

## Archivos de esta corrección

- Núcleo: AccesoService; nuevos SesionInvalidaException y AutorizacionUi; Navigator, DialogManager y JavaFxApplication.
- Delegación de errores ya capturados: Shell, Dashboard, Notificaciones, Atención, Almacén, Finanzas, Empleados; formularios Atención, Empleado, Producto, Pago y MovimientoInventario; diálogos BoletaInterna y FinalizarServicio. Solo se enrutan errores de autorización al manejador común. Atención libera su sesión de validación si se aborta initialize.
- Pruebas: nuevo SesionInvalidadaUiTest y FXML auxiliar de pruebas; adaptación de NavegacionPermisosTest al cierre de sesión por revocación. AGENTS.md documenta el contrato actualizado. Sin cambios de FXML/CSS de producción, dependencias ni SQL.

## Evidencia real

Java Temurin 21.0.12.1, Maven Wrapper 3.9.16; JAVA_HOME apunta al JDK 21 y su bin precede en PATH.

| Ejecución | Pruebas | Fallos | Errores |
|---|---:|---:|---:|
| RED original | 15 | 13 | 0 |
| GREEN inicial | 15 | 0 | 0 |
| GREEN ampliado | 78 | 0 | 0 |
| REFACTOR final | 78 | 0 | 0 |
| Regresión final | 249 | 0 | 0 |

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=SesionInvalidadaUiTest' test
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' test
```

Los comandos exactos de las ejecuciones ampliadas constan en sus logs adyacentes. Son extractos literales esenciales; salidas completas, entorno y ejecuciones intermedias permanecen en `target/sesion-invalidada/`, fuera de Git. Las dos caracterizaciones originales que pasaban en RED eran apertura activa y conservación del error técnico. Después de GREEN se ampliaron los contratos; el REFACTOR final extrajo la secuencia de invalidación sin cambiar su comportamiento y repitió los 78 casos. `git diff --check` pasó.

Los 21 casos nuevos usan JavaFX/FXML reales, fábrica Spring, autorización real y repositorios/AlertManager simulados. Cubren las causas de invalidación, acceso válido, permiso insuficiente, wrappers reales de FXML, eventos directos, respaldo de callbacks, aviso reentrante único, interrupción de carga en Dashboard/Notificaciones, ventanas hijas, reingreso y errores técnicos. Se comprueba que la denegación ocurre antes de consultar o escribir repositorios de negocio.

## Pendiente manual

En PostgreSQL de pruebas: desactivar cuenta y empleado con sesión abierta; abrir Historial; verificar un solo aviso, cierre tras aceptarlo y Login sin diálogos huérfanos. Repetir desde Dashboard, Notificaciones y formularios abiertos. Probar cargo sin permisos conservando sesión y selección; reactivar y autenticarse de nuevo. AlertManager estaba simulado: la presentación y aceptación reales de la advertencia requieren esta revisión. Contexto completo/PostgreSQL siguen sin ejecutarse; se excluyeron sus dos clases. Las capturas históricas de Atención se conservaron.
