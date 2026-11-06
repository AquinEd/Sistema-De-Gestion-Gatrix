# Fix de navegación y permisos

Fecha: 2026-11-05 (America/Lima). Base: `d3e507ba18469005636eef1dae17943e7315cff0`, rama `fix/navegacion-permisos`.

## Defecto y contrato

Dashboard → `Navigator.showModule` → `ShellController.showContent` → `AccesoService.verificarAccesoModulo` propagaba una `IllegalStateException`. Notificaciones además cerraba el diálogo antes de navegar.

Las denegaciones explícitas usan `AccesoDenegadoException`, compatible con los consumidores de `IllegalStateException`. Shell las informa mediante `AlertManager.advertencia` antes de cargar el destino. Los errores técnicos conservan su causa en el logger y muestran `AlertManager.error`. La matriz de permisos permanece igual. La navegación devuelve `true` únicamente al abrir la vista; Notificaciones solo cierra entonces. Una apertura inicial rechazada conserva la escena anterior.

## Ejecuciones reales

Java 21.0.12.1 (Temurin), Maven Wrapper 3.9.16; `JAVA_HOME=C:\Users\Eduardo\.jdks\temurin-21.0.12.1`, con su `bin` al principio de PATH.

| Fase | Pruebas | Fallos | Errores |
|---|---:|---:|---:|
| RED contra implementación original | 17 | 12 | 0 |
| GREEN | 17 | 0 | 0 |
| REFACTOR | 17 | 0 | 0 |
| Regresión sin PostgreSQL | 201 | 0 | 0 |

Comando focalizado (también compila):

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=NavegacionPermisosTest,AccesoServiceTest' test
```

Regresión:

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' test
```

Los cuatro `.log` adyacentes son extractos literales de comandos, fechas, fallos y totales reales. Los logs completos están localmente en `target/navegacion-permisos/`, fuera de Git. Allí se conservan también los diagnósticos iniciales: tres aserciones auxiliares de Dashboard dependían del skin del ScrollPane; se corrigieron y se repitió RED contra las fuentes originales. Una primera restauración de GREEN conservó fechas antiguas y Maven reutilizó clases RED; se actualizaron las marcas de tiempo y se verificó la recompilación. Ninguno de esos intentos se cuenta como GREEN válido.

## Cobertura y límites

`AccesoServiceTest`: cuatro casos de lógica de autorización, repositorio simulado. `NavegacionPermisosTest`: trece casos con JavaFX/FXML real, autorización real y fábrica Spring; comprueba además inyección de Shell prototype. Datos y AlertManager simulados: no prueba la apariencia de la advertencia ni persistencia. Incluye recepcionista → Almacén, operario → Atención/Finanzas, Dashboard, Notificaciones, conservación de contenido/selección/diálogo, cuenta revocada, navegación autorizada, inicio rechazado y errores técnicos de consulta/inicialización.

Refactor: retorno de fallo común, delegación de navegación simplificada y fixture con inyección Spring real. Se actualizaron AccesoService, ShellController, Navigator, NotificacionesController y el contrato obsoleto de AGENTS.md; se añadieron la excepción específica y las pruebas. Sin cambios de FXML, CSS, SQL ni reglas de negocio.

Pendiente manual: repetir los accesos por cargo desde Dashboard y Notificaciones; cerrar la advertencia y comprobar módulo/selección/diálogo; comprobar navegación autorizada y cierre del diálogo. PostgreSQL/contexto completo excluidos por requerir una base aislada autorizada. La visibilidad de avisos y agregados por cargo, y la selección de registros desde notificaciones, quedan fuera de este fix. Sin commit ni push.
