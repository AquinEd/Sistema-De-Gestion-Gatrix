# Permisos de Clientes y vehículos — 6D

| Operación | ADMINISTRADOR | RECEPCIONISTA | OPERARIO | Sin sesión / cuenta o empleado inactivo |
|---|---|---|---|---|
| Ver entrada Shell | Sí | Sí | No | No con estado de sesión inválido |
| Abrir ruta directamente | Sí | Sí | AccesoDenegadoException | SesionInvalidaException |
| Buscar y paginar clientes | Sí | Sí | Denegado antes del repositorio | Rechazado antes del repositorio |
| Consultar ficha y vehículos | Sí | Sí | Denegado antes del repositorio | Rechazado antes del repositorio |
| Modificar cliente o vehículo desde este módulo | No existe | No existe | No existe | No existe |

La visibilidad inicial de Shell sigue el mecanismo actual de sesión; si una
cuenta cambia en PostgreSQL con la pantalla abierta, el servicio y la apertura
de ruta revalidan el cargo persistido. La visibilidad del botón no concede
autoridad. No se añade polling para modificar el menú.

Módulo central: `CLIENTES_VEHICULOS`. Ruta:
`/views/modulos/clientes-vehiculos.fxml`. Ningún permiso anterior cambia;
`MIS_ATENCIONES` conserva su contrato específico de operario de 6C.

La ficha reúne detalle y vehículos bajo una misma operación autorizada. No
existe un método público de vehículos que omita la autorización. No se aceptan
cargos desde JavaFX. No se devuelven pagos, usuarios, contraseñas ni órdenes.
Una sesión inválida se entrega a `Navigator.tratarAutorizacion` para el cierre
centralizado. Una denegación ordinaria conserva la sesión y limpia los datos.
