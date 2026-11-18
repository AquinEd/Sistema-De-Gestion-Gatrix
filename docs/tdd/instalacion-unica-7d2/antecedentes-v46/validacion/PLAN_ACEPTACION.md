> EVIDENCIA HISTÓRICA V4.6. Rutas SQL retiradas; recuperables en Git a3e1b60. No seguir como instalación actual.

# Aceptación pendiente en PostgreSQL y aplicación

Este plan **no fue ejecutado**. Requiere base de pruebas autorizada y respaldo. No usar producción. No ejecutar Maven aquí como sustituto de revisión estática, porque `contextLoads()` conecta a PostgreSQL.

## Instalación y mapeo

1. Ejecutar la ruta nueva completa en base vacía; segunda ejecución de creación debe fallar sin borrar objetos/datos.
2. Consultar metadatos de las 12 tablas y cotejar el CSV de 78 columnas, identidad/seriales, precisión/longitud y subtotal generado. Probar una secuencia que no empiece en 1: las demos no deben depender del valor inicial.
3. Ejecutar verificación final y comparar las definiciones de funciones/triggers/CHECK, no solo sus nombres. Probar la detección de un índice de mismo nombre pero expresión incorrecta en una copia descartable.
4. Conectar la aplicación con `ddl-auto=validate` y comprobar arranque. Esto no verifica todas las reglas SQL.

## Fechas y roles

1. INSERT normal con fecha pasada debe fallar por la política de un minuto; demostrar que las demos cargan historia sin desactivar triggers y que estos siguen activos después.
2. Nueva orden con recepcionista/operario de cargo incorrecto o inactivo debe fallar.
3. Crear orden válida, cambiar el cargo o actividad del empleado y actualizar la orden sin reasignarlo: debe conservarse la asignación histórica. Reasignar a otro empleado inválido debe fallar.
4. Probar estimación anterior al ingreso, finalización anterior al ingreso y entrega anterior/sin finalización. Probar igualdad de timestamps permitida.
5. Probar en formulario AUTOMATICA/MANUAL/CONSERVAR y que cambiar servicios en automático suma duraciones persistidas. El SQL no sustituye ese comportamiento Java.

## Totales y concurrencia

1. INSERT de dos detalles → suma exacta; UPDATE cantidad/precio → nuevo total; DELETE de un detalle → resta; DELETE del último → cero.
2. Mover un detalle a otra orden compatible → recalcular ambos padres; si la PK de destino existe, debe fallar toda la operación sin alterar totales.
3. Varias filas en una sentencia y operaciones sucesivas dentro de una transacción, incluyendo rollback completo.
4. Dos sesiones sobre la misma orden: una mantiene la transacción abierta; la otra inserta/modifica detalles. Confirmar bloqueo y SUM final con ambas operaciones, sin pérdida de actualización. En aislamiento más fuerte/deadlock, reintentar toda la transacción y verificar nuevamente; no se afirma ausencia absoluta de deadlocks.
5. Probar un total que exceda NUMERIC(10,2): debe fallar/revertir, no truncar dinero.
6. A través de AtencionService, dos entregas simultáneas: solo una transición a ENTREGADA, con pago completo y finalización; confirmar bloqueo y rollback reales.

## Finanzas

1. Pago completo de FINALIZADA sin pago; segundo pago de la misma orden rechazado por UNIQUE.
2. Comprobante con pago pendiente/anulado o monto/detalles diferentes: rechazo. FACTURA con DNI o número RUC incorrecto: rechazo. BOLETA y FACTURA válidas: aceptación.
3. Confirmar que emisión no cambia por sí misma fechas/estados ni crea tablas SUNAT.
4. Probar exportación Word exitosa, cancelada y con error de escritura; comprobar registro/rollback real. Los scripts no solucionan la atomicidad distribuida archivo/base ante caída del proceso.
5. Pagos PENDIENTE de DEMO deben verse en filtros; no esperar una función de confirmación que la aplicación no tiene.

## Almacén y migración

1. Stock reconstruido desde último AJUSTE absoluto + entradas − salidas debe coincidir en DEMO. Verificar que un movimiento de la aplicación no afecte stock dos veces.
2. Insertar dos nombres que solo difieran en mayúsculas/espacios exteriores, también desde sesiones concurrentes: el índice debe impedir el segundo. Tildes y espacios interiores no se normalizan.
3. Ensayar migración desde histórico exacto y desde base que ya tenga columnas V4.5; comprobar que conserva valores existentes y la columna antigua.
4. Duplicados, duración ausente, teléfono ausente, pago incoherente y mapa de fechas sin evidencia deben detener el paso correspondiente sin reparación silenciosa.
5. Probar una restricción/trigger desconocido: detenerse y revisar. Confirmar recuperación tras fallo de cada etapa con respaldo.

## UI y entorno

Recorrer módulos por cargo, Perfil/Notificaciones, filtros/paginación/gráficos con cada perfil por separado. No cargar los tres perfiles juntos. Tras corregir el servicio en otro commit, verificar el rechazo de teléfono vacío tanto por llamada directa al servicio como por la validación local ya existente en el formulario. Registrar versión PostgreSQL, JDK, perfil, comandos, resultados y evidencia sin contraseñas ni hashes.
