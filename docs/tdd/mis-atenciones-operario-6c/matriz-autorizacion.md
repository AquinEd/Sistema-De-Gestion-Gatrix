# Autorización de Mis atenciones

| Cargo | Antes | Después |
|---|---|---|
| Administrador | Dashboard, Atención, Almacén, Finanzas, Empleados | Mismos cinco módulos |
| Recepcionista | Dashboard, Atención, Finanzas | Mismos tres módulos |
| Operario | Dashboard, Almacén | Dashboard, Mis atenciones, Almacén |

| Operación | Control efectivo |
|---|---|
| Mostrar enlace | Shell configura visible y managed según el cargo de la sesión. |
| Abrir por menú o ruta | Antes de cargar el FXML, Shell llama a verificarAccesoModulo. Solo OPERARIO tiene MIS_ATENCIONES. |
| Listar y contar si existe página siguiente | operarioVigente recarga por ID de usuario y comprueba usuario y empleado activos, cargo y clave persistente. El predicado por empleado precede a la agrupación, ordenación y paginación. |
| Consultar detalle | Una consulta independiente combina idOrden e idEmpleado del actor. Usa el mismo rechazo para orden inexistente o ajena. |
| Finalizar | Comprueba la sesión que confirmó, vuelve a autorizar, bloquea por orden y asignación y compara el trabajo visible con la proyección vigente. Después aplica la transición compartida. |
| Administrar Atención | ATENCION sigue limitado a administrador y recepcionista, también en los servicios. |
| Editar, entregar, cobrar y emitir | La vista y el servicio restringido solo ofrecen consulta y finalización. Los servicios generales conservan sus permisos. |

Los agregados de Dashboard y las consultas de Notificaciones mantienen sus contratos independientes de 6C. Una denegación ordinaria conserva la sesión. Una sesión inválida sigue el flujo de aviso y regreso a Login mediante Navigator y AutorizacionUi.
