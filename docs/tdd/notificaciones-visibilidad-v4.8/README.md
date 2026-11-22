# Etapa 3B: autorización de lecturas compartidas

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Corrección posterior de sesión invalidada: [evidencia y revisión manual](sesion-invalidada/README.md). Los resultados siguientes conservan la ejecución original de 3B.

2026-11-05, America/Lima. Rama `fix/notificaciones-visibilidad`, base `d5a45a8415f83238dd46d2355c88122244373e10`. Sin commit/push ni operaciones de integración.

## Política y origen

| Cargo vigente | Avisos | Dashboard | Detalles |
|---|---|---|---|
| ADMINISTRADOR | Atención y Almacén | Los cuatro agregados | Todos sus módulos |
| RECEPCIONISTA | Atención | Los cuatro agregados | Atención y Finanzas |
| OPERARIO | Almacén | Los cuatro agregados | Almacén |

Los cuatro agregados ya se autorizaban mediante `DASHBOARD`; se conserva ese contrato explícito, incluido ingresos del operario, sin ampliar permisos sobre pagos detallados:

- Servicios hoy: número de órdenes con ingreso en el día, sin filtrar por estado. `AtencionService.contarServiciosHoy` → `OrdenAtencionRepository.contarIngresosEnPeriodo`.
- Programadas: mismo día y estado actual REGISTRADA. `contarOrdenesProgramadasHoy` → `contarEstadoEnPeriodo`.
- Productos bajos: stock menor o igual al mínimo. `ProductoService.contarProductosBajoStock` → `ProductoRepository.contarBajoStock`.
- Ingresos: suma de pagos CONFIRMADOS del día, cero si no hay pagos. `PagoService.totalIngresosHoy` → `PagoRepository.sumarEnPeriodo`.

Los intervalos diarios son `[inicio, inicio del siguiente día)`. Se conserva el Clock de Atención y el calendario local que ya usaba Finanzas.

`NotificacionesService.consultar` obtiene permisos actuales de `AccesoService.modulosPermitidos`, sin caché ni consultas de módulos excluidos. Sus proyecciones contienen solo nombre/stock/mínimo o ID/ingreso/nombre de cliente. Atención conserva órdenes REGISTRADAS desde hoy hasta el séptimo día inclusive (`[hoy, hoy+8 días)`, Clock inyectado). Almacén conserva stock <= mínimo; se preservan orden y clasificación de los avisos.

Dashboard consulta agregados al cargar/actualizar. Notificaciones consulta al abrir/actualizar/cambiar filtro/accionar un aviso; categorías, tarjetas y contadores derivan del resultado autorizado. Ante revocación elimina datos anteriores y advierte; un fallo técnico se informa como error. La navegación final sigue siendo la de 3A.

## Inspección y cambios

Login autentica y registra último acceso; no consulta órdenes/productos/pagos. Splash abre Shell y Dashboard. Los consumidores restantes de listados son Atención, Almacén y sus formularios; ahora requieren sus permisos respectivos. Las tres métricas antiguas de Atención sin consumidores siguen sujetas a Atención mediante `listarOrdenes`. Finanzas mantiene su protección del listado de pagos. No se agregaron temporizadores.

Archivos funcionales: AccesoService; AtencionService, ProductoService y PagoService (solo lecturas); nuevo NotificacionesService; sus tres repositorios; DashboardController y NotificacionesController. AGENTS.md documenta el contrato ya verificado. No cambian escritura, entidades, transacciones de negocio, navegación 3A, FXML, CSS, dependencias ni SQL.

Pruebas nuevas: LecturasVisibilidadTest, NotificacionesVisibilidadTest, NotificacionesServiceTest y ConsultasCompartidasHqlTest. Se adaptaron los fixtures de FinanzasFormRegressionTest, NavegacionPermisosTest y la antigua expectativa de listados compartidos en AutorizacionServiciosTest; 3A conserva los casos de denegación simulando avisos anteriores al cambio de cargo.

## TDD y resultados reales

Java Temurin 21.0.12.1 y Maven Wrapper 3.9.16. `JAVA_HOME=C:\Users\Eduardo\.jdks\temurin-21.0.12.1`, con su `bin` primero en PATH.

| Fase | Pruebas | Fallos | Errores |
|---|---:|---:|---:|
| RED original | 12 | 11 | 0 |
| GREEN | 12 | 0 | 0 |
| REFACTOR y verificación ampliada | 63 | 0 | 0 |
| Regresión disponible | 228 | 0 | 0 |

RED/GREEN usaron:

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=LecturasVisibilidadTest,NotificacionesVisibilidadTest' test
```

El caso positivo de administrador ya pasaba en RED: es caracterización. Los casos adicionales de consultas/HQL amplían la verificación, sin atribuirles un RED previo. REFACTOR repite las doce originales, añade esos contratos y ejecuta seguridad/3A; su comando exacto está en `03-refactor.log`.

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' test
```

Los logs adyacentes son extractos literales esenciales. Los completos y el entorno efectivo permanecen en `target/notificaciones-visibilidad/`, fuera de Git. La compilación forma parte de estas ejecuciones; `git diff --check` pasó. Se conservaron las capturas históricas que regenera la suite de Atención.

## Límites y revisión manual

Repositorios simulados, servicios reales, FXML/JavaFX real y fábrica de beans Spring en las pruebas de UI; AlertManager simulado. Se compiló semánticamente el HQL de seis consultas con metadatos Hibernate reales y proveedor sin conexiones: esto **no prueba ejecución SQL, materialización de proyecciones ni PostgreSQL**. Las dos clases que requieren base quedan excluidas hasta disponer de una base aislada autorizada.

En esa base, comprobar los tres cargos; contadores y categorías; stock agotado/igual al mínimo/superior; órdenes REGISTRADAS de hoy, último día y día siguiente; desaparición al cambiar estado/stock; ingresos confirmados y límites diarios; navegación 3A. Cambiar cargo o desactivar cuenta con la vista abierta y repetir filtro/actualización/acción: no deben quedar datos restringidos ni excepciones JavaFX. Verificar visualmente las advertencias y estados vacíos. No se ejecutó SQL ni se usó la base de desarrollo.
