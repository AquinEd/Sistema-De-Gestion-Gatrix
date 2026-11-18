-- OPCIONAL: ejecutar TODO en Query Tool después de 01, una sola vez en la base académica recién creada.
-- Todos los datos son sintéticos. Las cuatro cuentas demo usan demo1234, solo para demostración.
-- No borra ni actualiza filas anteriores. Una colisión UNIQUE revierte la carga completa.
-- No crea comprobantes: generar sus instantáneas reales desde Finanzas en la aplicación Java.
BEGIN;
SET LOCAL search_path = pg_catalog, public;
SET LOCAL TIME ZONE 'America/Lima';

INSERT INTO public.servicio(nombre,descripcion,precio_base,duracion_estimada_minutos,activo)
VALUES ('DEMO Pulido','Servicio sintetico para demostracion',40.00,50,true);

DO $datos$
DECLARE
    fila record;
    id_empleado_nuevo integer;
    id_cliente_nuevo integer;
    id_vehiculo_nuevo integer;
    clientes integer[] := ARRAY[]::integer[];
    vehiculos integer[] := ARRAY[]::integer[];
    id_producto_nuevo integer;
    id_orden_nueva integer;
    id_recepcion integer;
    id_operario integer;
    id_servicio_actual integer;
    id_metodo_actual integer;
    precio_actual numeric(10,2);
    minutos_actuales integer;
    ingreso timestamp;
    total_persistido numeric(10,2);
BEGIN
    -- EMPLEADOS_DEMO: cuatro nuevas cuentas, además del admin inicial. Hashes BCrypt reales.
    FOR fila IN SELECT * FROM (VALUES
        ('99000011', 'DEMO Recepcion', 'Uno', 'RECEPCIONISTA', 'demo.recepcion1', '$2a$10$nLqzA8HRUQmrnJdWg8bYd.CjYbd7jUP8CYBZUgAnhHV89Dl9c0jhC'),
        ('99000012', 'DEMO Recepcion', 'Dos', 'RECEPCIONISTA', 'demo.recepcion2', '$2a$10$idJLQoSZZHIIQtbAe2BZa.aJNA1hB7k/4hdczrBNoyGICYxwxpK9u'),
        ('99000013', 'DEMO Operario', 'Uno', 'OPERARIO', 'demo.operario1', '$2a$10$KfitVneBig5TZ03GqYeZieNOccaJJPhB2HFFTApKTa5Wcw8iwKJyq'),
        ('99000014', 'DEMO Operario', 'Dos', 'OPERARIO', 'demo.operario2', '$2a$10$WV6PmJH78lrSCghpRw0Gi.A60/lg0.o8K4ry.KueBhRknrUgZ7DLW')
    ) AS e(dni,nombres,apellidos,cargo,usuario,hash) LOOP
        INSERT INTO public.empleado(dni,nombres,apellidos,cargo,activo)
        VALUES (fila.dni,fila.nombres,fila.apellidos,fila.cargo,true)
        RETURNING id_empleado INTO id_empleado_nuevo;
        INSERT INTO public.usuario(id_empleado,nombre_usuario,clave_hash,activo)
        VALUES (id_empleado_nuevo,fila.usuario,fila.hash,true);
    END LOOP;

    -- CLIENTES_DEMO: documentos solo sintéticos, sin validación de identidad ante RENIEC/SUNAT.
    FOR fila IN SELECT * FROM (VALUES
        ('DEMO Cliente Uno',   'DNI', '99000101',    '999000101', 'DZX-101'),
        ('DEMO Cliente Dos',   'DNI', '99000102',    '999000102', 'DZX-102'),
        ('DEMO Cliente Tres',  'DNI', '99000103',    '999000103', 'DZX-103'),
        ('DEMO Empresa Cuatro','RUC', '20990000104', '999000104', 'DZX-104'),
        ('DEMO Cliente Cinco','CE',  'DEMO00105',   '999000105', 'DZX-105')
    ) AS c(nombre,tipo,documento,telefono,placa) LOOP
        INSERT INTO public.cliente(nombre_razon,tipo_documento,nro_documento,telefono,correo)
        VALUES (fila.nombre,fila.tipo,fila.documento,fila.telefono,NULL)
        RETURNING id_cliente INTO id_cliente_nuevo;
        INSERT INTO public.vehiculo(id_cliente,placa,marca,modelo,color,tipo_vehiculo)
        VALUES (id_cliente_nuevo,fila.placa,'DEMO','Modelo academico','Gris','Auto')
        RETURNING id_vehiculo INTO id_vehiculo_nuevo;
        clientes := array_append(clientes,id_cliente_nuevo);
        vehiculos := array_append(vehiculos,id_vehiculo_nuevo);
    END LOOP;

    -- PRODUCTOS_DEMO: el saldo inicial se respalda con una ENTRADA por producto.
    FOR fila IN SELECT * FROM (VALUES
        ('DEMO Producto Uno',   20, 5, 12.50),
        ('DEMO Producto Dos',    8,10,  8.00),
        ('DEMO Producto Tres',   2, 3, 18.00),
        ('DEMO Producto Cuatro',15, 5, 20.00),
        ('DEMO Producto Cinco',  4, 5,  6.00)
    ) AS p(nombre,stock,minimo,costo) LOOP
        INSERT INTO public.producto(nombre,categoria,stock,minimo,costo,proveedor)
        VALUES (fila.nombre,'DEMO Insumos',fila.stock,fila.minimo,fila.costo,'DEMO Proveedor')
        RETURNING id_producto INTO id_producto_nuevo;
        INSERT INTO public.movimiento_inventario(id_producto,tipo,cantidad,motivo)
        VALUES (id_producto_nuevo,'ENTRADA',fila.stock,'DEMO apertura de inventario');
    END LOOP;

    SELECT u.id_empleado INTO STRICT id_recepcion FROM public.usuario u
    WHERE u.nombre_usuario='demo.recepcion1';

    -- ORDENES_DEMO: ordinales de arrays locales; nunca son IDs supuestos de PostgreSQL.
    FOR fila IN SELECT * FROM (VALUES
        (1, 'REGISTRADA', 'Lavado basico',   'demo.operario1', NULL),
        (2, 'EN_PROCESO', 'Lavado completo', 'demo.operario2', NULL),
        (3, 'FINALIZADA', 'Limpieza interior','demo.operario1',NULL),
        (4, 'PAGADA',     'Encerado',        'demo.operario2','EFECTIVO'),
        (5, 'ENTREGADA',  'DEMO Pulido',     'demo.operario1','YAPE')
    ) AS o(ordinal,estado,servicio,operario,metodo) LOOP
        SELECT u.id_empleado INTO STRICT id_operario FROM public.usuario u
        WHERE u.nombre_usuario=fila.operario;
        SELECT s.id_servicio,s.precio_base,s.duracion_estimada_minutos
        INTO STRICT id_servicio_actual,precio_actual,minutos_actuales
        FROM public.servicio s WHERE s.nombre=fila.servicio;
        -- Ejemplos cerrados de ejecución rápida (30 segundos), sin falsear el ingreso histórico.
        -- CURRENT_TIMESTAMP es el inicio de esta transacción, también usado por el trigger.
        ingreso := CASE WHEN fila.estado='REGISTRADA' THEN CURRENT_TIMESTAMP + INTERVAL '1 day'
                        ELSE CURRENT_TIMESTAMP - INTERVAL '30 seconds' END;
        INSERT INTO public.orden_atencion(id_cliente,id_vehiculo,id_recepcionista,id_operario,
            fecha_hora_ingreso,fecha_hora_entrega_estimada,fecha_hora_finalizacion,
            fecha_hora_entrega_real,estado,observaciones)
        VALUES (clientes[fila.ordinal],vehiculos[fila.ordinal],id_recepcion,id_operario,
            ingreso,ingreso + make_interval(mins => minutos_actuales),
            CASE WHEN fila.estado IN ('FINALIZADA','PAGADA','ENTREGADA')
                 THEN CURRENT_TIMESTAMP - INTERVAL '10 seconds' ELSE NULL END,
            CASE WHEN fila.estado='ENTREGADA' THEN CURRENT_TIMESTAMP ELSE NULL END,
            fila.estado,'DEMO orden sintetica de aceptacion')
        RETURNING id_orden INTO id_orden_nueva;
        INSERT INTO public.detalle_orden(id_orden,id_servicio,cantidad,precio_aplicado)
        VALUES (id_orden_nueva,id_servicio_actual,1,precio_actual);
        -- El trigger calcula subtotal/total. Leer el total persistido antes de preparar el pago.
        SELECT o.total INTO STRICT total_persistido FROM public.orden_atencion o
        WHERE o.id_orden=id_orden_nueva;
        IF total_persistido IS DISTINCT FROM precio_actual THEN
            RAISE EXCEPTION 'El total de la orden DEMO no coincide con su detalle';
        END IF;
        IF fila.metodo IS NOT NULL THEN
            SELECT m.id_metodo INTO STRICT id_metodo_actual FROM public.metodo_pago m
            WHERE m.nombre=fila.metodo;
            INSERT INTO public.pago(id_orden,id_metodo,fecha_hora,monto,estado_pago,nro_operacion)
            VALUES (id_orden_nueva,id_metodo_actual,CURRENT_TIMESTAMP - INTERVAL '5 seconds',
                total_persistido,'CONFIRMADO','DEMO-PAGO-' || fila.ordinal);
        END IF;
    END LOOP;
END;
$datos$;

COMMIT;
