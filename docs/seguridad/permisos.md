# Permisos vigentes de sistemaGatrix

Consolidación 7F.3, contrastada con `AccesoService.Modulo`, servicios y pruebas.
Sí significa que el cargo puede solicitar la operación; siguen vigentes sus
validaciones, estados, identidad y restricciones de datos.

| Operación | Administrador | Recepcionista | Operario | Protección de servicio |
|---|---|---|---|---|
| Dashboard: cuatro agregados del día | Sí | Sí | Sí | Atención/Producto/Pago verifican DASHBOARD; count/sum sin listado completo |
| Actividad reciente y navegación desde Dashboard | Atención, Finanzas, Almacén | Atención, Finanzas | Almacén | ActividadRecienteService filtra proyecciones por módulos vigentes y revalida al navegar |
| Atención: consultar, filtrar, paginar y ver detalle | Sí | Sí | No | AtencionService, ATENCION |
| Registrar/editar orden, buscar cliente/documento o vehículo/placa en formulario | Sí | Sí | No | AtencionService; ATENCION, sin modificar la ficha recuperada |
| Finalizar desde Atención y entregar orden pagada/finalizada | Sí | Sí | No | AtencionService; estado, pago y fila bloqueada |
| Mis Atenciones: listar y ver asignaciones propias | No | No | Sí | MisAtencionesService + operarioVigente; consulta filtrada por actor |
| Mis Atenciones: finalizar asignación propia | No | No | Sí | Identidad de confirmación, bloqueo, asignación y selección vigentes; nunca órdenes ajenas |
| Clientes y vehículos: buscar, paginar y ver ficha | Sí | Sí | No | ClienteConsultaService, CLIENTES_VEHICULOS |
| Almacén: listar productos, indicadores, categorías y duplicados | Sí | No | Sí | ProductoService, ALMACEN |
| Almacén: alta/edición de producto, movimientos e historial | Sí | No | Sí | ProductoService, ALMACEN; transacciones y bloqueo de saldo |
| Finanzas: pagos, pendientes, métodos e ingresos detallados | Sí | Sí | No | PagoService, FINANZAS |
| Finanzas: pago completo, vista previa/emisión/reimpresión/exportación Word | Sí | Sí | No | PagoService/ComprobanteService y emisión mediante proxy antes de publicar Word |
| Empleados/usuarios: listar, consultar, crear, editar, activar/desactivar, exportar CSV | Sí | No | No | EmpleadoGestionService, verificarAdministrador; CSV nace del listado autorizado |
| Selector de operarios activos para Atención | Sí | Sí | No | EmpleadoService verifica ATENCION; no habilita gestión de empleados |
| Notificaciones: consultar/actualizar/filtrar/navegar | Atención y Almacén | Atención | Almacén | NotificacionesService recarga permisos y usa proyecciones mínimas; UI revalida acciones |

Los cuatro agregados compartidos son órdenes ingresadas hoy, REGISTRADAS de hoy,
productos con stock menor o igual al mínimo e ingresos CONFIRMADOS de hoy.
No otorgan acceso a los listados subyacentes. Actividad reciente añade únicamente
eventos de módulos permitidos, con límite de ocho. Los avisos programados cubren
desde hoy hasta el séptimo día inclusive.

Clientes y vehículos es una consulta: no tiene edición independiente. La
asignación histórica de un operario o recepcionista no concede autoridad; cuenta
el actor vigente. No existe un permiso general de administrador para entrar en
Mis Atenciones de un operario. No se implementó emisión electrónica SUNAT.

## Restricciones JavaFX y sesión

Shell configura `visible` y `managed` de los botones según el cargo de sesión.
Esa visibilidad inicial no se actualiza por polling. Antes de cargar el destino,
Shell/Navigator verifican el permiso persistido; DialogManager rechaza aperturas
no autorizadas y cierra ventanas parciales. Los servicios sensibles verifican
antes de acceder a repositorios de negocio; acceder a un FXML directamente no
otorga acceso al dato.

`AccesoService.cargoVigente()` vuelve a cargar usuario y empleado y exige ambos
activos. Sin identidad, cuenta eliminada o inactiva: `SesionInvalidaException` y
tratamiento central de `AutorizacionUi` (un aviso, cierre de sesión y Login).
Denegación de cargo: `AccesoDenegadoException`, conservando sesión. Los errores
envueltos se reconocen; UI no muestra SQL ni mensajes internos. Notificaciones
limpia resultados anteriores al denegar y no presenta el rechazo como éxito.

## Evidencia y mantenimiento

Código: [AccesoService](../../src/main/java/com/gatrix/sistemaGatrix/security/AccesoService.java),
[ShellController](../../src/main/java/com/gatrix/sistemaGatrix/controller/global/ShellController.java)
y [servicios](../../src/main/java/com/gatrix/sistemaGatrix/model/service).
Pruebas: `AccesoServiceTest`, `AutorizacionServiciosTest`, `LecturasVisibilidadTest`,
`ClientesPermisosTest`, `MisAtencionesTest`, `NavegacionPermisosTest`,
`NotificacionesServiceTest`, `NotificacionesVisibilidadTest`,
`SesionInvalidadaUiTest` y `ActividadRecienteServiceTest`.

La [matriz específica 6D](../tdd/clientes-vehiculos-consulta-6d/matriz-permisos.md)
conserva sus casos detallados. Los resultados reales de PostgreSQL son históricos
de [7F.1](../tdd/regresion-integral-7f1/README.md); la regresión actual y la
aceptación humana pendiente figuran en [7F.3](../tdd/cierre-academico-7f3/README.md).
