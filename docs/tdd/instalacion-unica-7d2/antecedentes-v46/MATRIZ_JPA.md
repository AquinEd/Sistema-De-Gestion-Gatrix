> EVIDENCIA HISTÓRICA V4.6. Rutas SQL retiradas; recuperables en Git a3e1b60. No seguir como instalación actual.

# Matriz PostgreSQL / JPA V4.6

Comparación estática de las anotaciones actuales; no certifica el esquema desplegado.

| Tabla | Entidad | Claves y relaciones |
| --- | --- | --- |
| `cliente` | `Cliente` | PK id_cliente; UQ tipo_documento+nro_documento |
| `vehiculo` | `Vehiculo` | PK id_vehiculo; FK cliente; UQ placa |
| `empleado` | `Empleado` | PK id_empleado; UQ dni |
| `usuario` | `Usuario` | PK id_usuario; FK/UQ empleado; UQ nombre_usuario |
| `servicio` | `Servicio` | PK id_servicio; UQ nombre |
| `metodo_pago` | `MetodoPago` | PK id_metodo; UQ nombre |
| `orden_atencion` | `OrdenAtencion` | PK id_orden; FK cliente, vehículo, recepcionista y operario |
| `detalle_orden` | `DetalleOrden + DetalleOrdenId` | PK id_orden+id_servicio; FK orden (DELETE CASCADE) y servicio |
| `pago` | `Pago` | PK id_pago; FK/UQ orden; FK método |
| `comprobante` | `Comprobante` | PK id_comprobante; FK/UQ pago; UQ tipo+serie+numero |
| `producto` | `Producto` | PK id_producto; índice UQ lower(btrim(nombre)) |
| `movimiento_inventario` | `MovimientoInventario` | PK id_movimiento; FK producto |

## Contrato de columnas

`Sí` significa NOT NULL. Las PK simples son INTEGER con generación IDENTITY; detalle usa clave compuesta. Todas las fechas son TIMESTAMP sin zona. El CSV permite comparar automáticamente las 78 columnas.

| Tabla | Columna | Tipo PostgreSQL | Obligatoria |
| --- | --- | --- | --- |
| `cliente` | `id_cliente` | `integer` | Sí |
| `cliente` | `nombre_razon` | `character varying(150)` | Sí |
| `cliente` | `tipo_documento` | `character varying(3)` | Sí |
| `cliente` | `nro_documento` | `character varying(15)` | Sí |
| `cliente` | `telefono` | `character varying(15)` | Sí |
| `cliente` | `correo` | `character varying(100)` | No |
| `vehiculo` | `id_vehiculo` | `integer` | Sí |
| `vehiculo` | `id_cliente` | `integer` | Sí |
| `vehiculo` | `placa` | `character varying(10)` | Sí |
| `vehiculo` | `marca` | `character varying(50)` | Sí |
| `vehiculo` | `modelo` | `character varying(50)` | No |
| `vehiculo` | `color` | `character varying(30)` | No |
| `vehiculo` | `tipo_vehiculo` | `character varying(30)` | No |
| `empleado` | `id_empleado` | `integer` | Sí |
| `empleado` | `dni` | `character varying(8)` | Sí |
| `empleado` | `nombres` | `character varying(80)` | Sí |
| `empleado` | `apellidos` | `character varying(80)` | Sí |
| `empleado` | `cargo` | `character varying(20)` | Sí |
| `empleado` | `activo` | `boolean` | Sí |
| `usuario` | `id_usuario` | `integer` | Sí |
| `usuario` | `id_empleado` | `integer` | Sí |
| `usuario` | `nombre_usuario` | `character varying(30)` | Sí |
| `usuario` | `clave_hash` | `character varying(255)` | Sí |
| `usuario` | `activo` | `boolean` | Sí |
| `usuario` | `fecha_creacion` | `timestamp without time zone` | Sí |
| `usuario` | `ultimo_acceso` | `timestamp without time zone` | No |
| `servicio` | `id_servicio` | `integer` | Sí |
| `servicio` | `nombre` | `character varying(80)` | Sí |
| `servicio` | `descripcion` | `character varying(250)` | No |
| `servicio` | `precio_base` | `numeric(10,2)` | Sí |
| `servicio` | `duracion_estimada_minutos` | `integer` | Sí |
| `servicio` | `activo` | `boolean` | Sí |
| `metodo_pago` | `id_metodo` | `integer` | Sí |
| `metodo_pago` | `nombre` | `character varying(20)` | Sí |
| `orden_atencion` | `id_orden` | `integer` | Sí |
| `orden_atencion` | `id_cliente` | `integer` | Sí |
| `orden_atencion` | `id_vehiculo` | `integer` | Sí |
| `orden_atencion` | `id_recepcionista` | `integer` | Sí |
| `orden_atencion` | `id_operario` | `integer` | Sí |
| `orden_atencion` | `fecha_hora_ingreso` | `timestamp without time zone` | Sí |
| `orden_atencion` | `fecha_hora_entrega_estimada` | `timestamp without time zone` | No |
| `orden_atencion` | `fecha_hora_finalizacion` | `timestamp without time zone` | No |
| `orden_atencion` | `fecha_hora_entrega_real` | `timestamp without time zone` | No |
| `orden_atencion` | `estado` | `character varying(15)` | Sí |
| `orden_atencion` | `observaciones` | `character varying(250)` | No |
| `orden_atencion` | `total` | `numeric(10,2)` | Sí |
| `detalle_orden` | `id_orden` | `integer` | Sí |
| `detalle_orden` | `id_servicio` | `integer` | Sí |
| `detalle_orden` | `cantidad` | `smallint` | Sí |
| `detalle_orden` | `precio_aplicado` | `numeric(10,2)` | Sí |
| `detalle_orden` | `subtotal` | `numeric(12,2)` | No |
| `pago` | `id_pago` | `integer` | Sí |
| `pago` | `id_orden` | `integer` | Sí |
| `pago` | `id_metodo` | `integer` | Sí |
| `pago` | `fecha_hora` | `timestamp without time zone` | Sí |
| `pago` | `monto` | `numeric(10,2)` | Sí |
| `pago` | `estado_pago` | `character varying(12)` | Sí |
| `pago` | `nro_operacion` | `character varying(30)` | No |
| `comprobante` | `id_comprobante` | `integer` | Sí |
| `comprobante` | `id_pago` | `integer` | Sí |
| `comprobante` | `tipo` | `character varying(7)` | Sí |
| `comprobante` | `serie` | `character varying(4)` | Sí |
| `comprobante` | `numero` | `integer` | Sí |
| `comprobante` | `fecha_emision` | `timestamp without time zone` | Sí |
| `comprobante` | `monto_total` | `numeric(10,2)` | Sí |
| `producto` | `id_producto` | `integer` | Sí |
| `producto` | `nombre` | `character varying(120)` | Sí |
| `producto` | `categoria` | `character varying(60)` | Sí |
| `producto` | `stock` | `integer` | Sí |
| `producto` | `minimo` | `integer` | Sí |
| `producto` | `costo` | `numeric(12,2)` | Sí |
| `producto` | `proveedor` | `character varying(120)` | No |
| `movimiento_inventario` | `id_movimiento` | `integer` | Sí |
| `movimiento_inventario` | `id_producto` | `integer` | Sí |
| `movimiento_inventario` | `tipo` | `character varying(12)` | Sí |
| `movimiento_inventario` | `cantidad` | `integer` | Sí |
| `movimiento_inventario` | `motivo` | `character varying(250)` | No |
| `movimiento_inventario` | `fecha_hora` | `timestamp without time zone` | Sí |

## Anotaciones y consultas relevantes

- `DetalleOrden.subtotal` es de solo lectura en JPA (`insertable=false, updatable=false`); SQL lo genera como cantidad × precio aplicado, NUMERIC(12,2). No se inserta desde Java ni demos.
- `OrdenAtencion` conserva tres timestamps adicionales al ingreso; el modo de estimación no es persistido. La columna histórica extra puede permanecer en una base migrada sin mapearse en JPA.
- `Usuario.claveHash` usa longitud JPA predeterminada 255; se almacena BCrypt desde PasswordEncoder. El paquete no cambia hashes existentes.
- `Cliente.telefono` exige NOT NULL por JPA y por decisión del usuario; el servicio debe alinearse en un commit posterior; la validación del formulario ya rechaza el vacío.
- Identidades generadas ALWAYS para entidades históricas y BY DEFAULT para Producto/Movimiento conservan el diseño inicial y son compatibles con GenerationType.IDENTITY; no se insertan IDs explícitos en demos.
- Defaults nuevos siguen callbacks existentes: ingreso/estado/total de orden, fecha/estado de pago, fecha de usuario/comprobante/movimiento; los defaults de stock/mínimo/costo proceden del SQL histórico. Los booleanos y duración requieren valor explícito. Una migración conserva defaults existentes; Java proporciona sus valores con callbacks.
- Los repositorios de entrega y movimientos usan PESSIMISTIC_WRITE dentro de los servicios transaccionales. No hay un índice que sustituya esos bloqueos.
- ProductoRepository compara LOWER(TRIM(nombre)); el índice normalizado tiene la misma semántica para espacios exteriores. VehiculoRepository consulta placa sin distinguir mayúsculas, pero el UNIQUE mapeado sigue siendo sobre placa literal; no se inventa un nuevo índice insensible a mayúsculas.
- EmpleadoRepository busca cargo/actividad, UsuarioRepository nombre exacto y empleado único; OrdenAtencionRepository carga relaciones/detalles y últimas órdenes por empleado; PagoRepository mantiene un pago por orden; DetalleOrdenRepository incorpora consulta de comprobantes con servicio. Se conservan FK e índices históricos de acceso.
- No se crean tablas de Perfil/Notificaciones: esas vistas consultan las entidades existentes. No hay tablas futuras SUNAT en el modelo actual.

## Alcance de compatibilidad

El analizador contrasta tipos, longitudes, precisión/escala y obligatoriedad con anotaciones, además de presencia de las columnas. El preflight PostgreSQL verifica claves por columnas/relaciones y tipo de columna generado. La comprobación final muestra definiciones de constraints/triggers/funciones para revisión humana. Hibernate validate no reemplaza esos controles ni resuelve reglas contradictorias del formulario.
