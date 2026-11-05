DO $contract$
DECLARE r record; tipo_actual text;
BEGIN
    FOR r IN SELECT * FROM (VALUES
        ('cliente', 'id_cliente', 'integer'),
        ('cliente', 'nombre_razon', 'character varying(150)'),
        ('cliente', 'tipo_documento', 'character varying(3)'),
        ('cliente', 'nro_documento', 'character varying(15)'),
        ('cliente', 'telefono', 'character varying(15)'),
        ('cliente', 'correo', 'character varying(100)'),
        ('vehiculo', 'id_vehiculo', 'integer'),
        ('vehiculo', 'id_cliente', 'integer'),
        ('vehiculo', 'placa', 'character varying(10)'),
        ('vehiculo', 'marca', 'character varying(50)'),
        ('vehiculo', 'modelo', 'character varying(50)'),
        ('vehiculo', 'color', 'character varying(30)'),
        ('vehiculo', 'tipo_vehiculo', 'character varying(30)'),
        ('empleado', 'id_empleado', 'integer'),
        ('empleado', 'dni', 'character varying(8)'),
        ('empleado', 'nombres', 'character varying(80)'),
        ('empleado', 'apellidos', 'character varying(80)'),
        ('empleado', 'cargo', 'character varying(20)'),
        ('empleado', 'activo', 'boolean'),
        ('usuario', 'id_usuario', 'integer'),
        ('usuario', 'id_empleado', 'integer'),
        ('usuario', 'nombre_usuario', 'character varying(30)'),
        ('usuario', 'clave_hash', 'character varying(255)'),
        ('usuario', 'activo', 'boolean'),
        ('usuario', 'fecha_creacion', 'timestamp without time zone'),
        ('usuario', 'ultimo_acceso', 'timestamp without time zone'),
        ('servicio', 'id_servicio', 'integer'),
        ('servicio', 'nombre', 'character varying(80)'),
        ('servicio', 'descripcion', 'character varying(250)'),
        ('servicio', 'precio_base', 'numeric(10,2)'),
        ('servicio', 'duracion_estimada_minutos', 'integer'),
        ('servicio', 'activo', 'boolean'),
        ('metodo_pago', 'id_metodo', 'integer'),
        ('metodo_pago', 'nombre', 'character varying(20)'),
        ('orden_atencion', 'id_orden', 'integer'),
        ('orden_atencion', 'id_cliente', 'integer'),
        ('orden_atencion', 'id_vehiculo', 'integer'),
        ('orden_atencion', 'id_recepcionista', 'integer'),
        ('orden_atencion', 'id_operario', 'integer'),
        ('orden_atencion', 'fecha_hora_ingreso', 'timestamp without time zone'),
        ('orden_atencion', 'fecha_hora_entrega_estimada', 'timestamp without time zone'),
        ('orden_atencion', 'fecha_hora_finalizacion', 'timestamp without time zone'),
        ('orden_atencion', 'fecha_hora_entrega_real', 'timestamp without time zone'),
        ('orden_atencion', 'estado', 'character varying(15)'),
        ('orden_atencion', 'observaciones', 'character varying(250)'),
        ('orden_atencion', 'total', 'numeric(10,2)'),
        ('detalle_orden', 'id_orden', 'integer'),
        ('detalle_orden', 'id_servicio', 'integer'),
        ('detalle_orden', 'cantidad', 'smallint'),
        ('detalle_orden', 'precio_aplicado', 'numeric(10,2)'),
        ('detalle_orden', 'subtotal', 'numeric(12,2)'),
        ('pago', 'id_pago', 'integer'),
        ('pago', 'id_orden', 'integer'),
        ('pago', 'id_metodo', 'integer'),
        ('pago', 'fecha_hora', 'timestamp without time zone'),
        ('pago', 'monto', 'numeric(10,2)'),
        ('pago', 'estado_pago', 'character varying(12)'),
        ('pago', 'nro_operacion', 'character varying(30)'),
        ('comprobante', 'id_comprobante', 'integer'),
        ('comprobante', 'id_pago', 'integer'),
        ('comprobante', 'tipo', 'character varying(7)'),
        ('comprobante', 'serie', 'character varying(4)'),
        ('comprobante', 'numero', 'integer'),
        ('comprobante', 'fecha_emision', 'timestamp without time zone'),
        ('comprobante', 'monto_total', 'numeric(10,2)'),
        ('producto', 'id_producto', 'integer'),
        ('producto', 'nombre', 'character varying(120)'),
        ('producto', 'categoria', 'character varying(60)'),
        ('producto', 'stock', 'integer'),
        ('producto', 'minimo', 'integer'),
        ('producto', 'costo', 'numeric(12,2)'),
        ('producto', 'proveedor', 'character varying(120)'),
        ('movimiento_inventario', 'id_movimiento', 'integer'),
        ('movimiento_inventario', 'id_producto', 'integer'),
        ('movimiento_inventario', 'tipo', 'character varying(12)'),
        ('movimiento_inventario', 'cantidad', 'integer'),
        ('movimiento_inventario', 'motivo', 'character varying(250)'),
        ('movimiento_inventario', 'fecha_hora', 'timestamp without time zone')
    ) AS esperado(tabla, columna, tipo) LOOP
        SELECT format_type(a.atttypid,a.atttypmod) INTO tipo_actual
        FROM pg_attribute a WHERE a.attrelid=to_regclass('public.'||r.tabla)
          AND a.attname=r.columna AND NOT a.attisdropped;
        IF tipo_actual IS NULL THEN
            IF (r.tabla='servicio' AND r.columna='duracion_estimada_minutos') OR (r.tabla='orden_atencion' AND r.columna IN ('fecha_hora_entrega_estimada','fecha_hora_finalizacion','fecha_hora_entrega_real')) THEN CONTINUE; END IF;
            RAISE EXCEPTION 'Falta %.%; esquema no soportado, requiere análisis específico',r.tabla,r.columna;
        END IF;
        IF tipo_actual <> r.tipo THEN
            RAISE EXCEPTION 'Tipo no compatible en %.%: %, esperado %',r.tabla,r.columna,tipo_actual,r.tipo;
        END IF;
    END LOOP;
    IF NOT EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid=to_regclass('public.detalle_orden')
                   AND attname='subtotal' AND attgenerated='s') THEN
        RAISE EXCEPTION 'detalle_orden.subtotal debe ser GENERATED STORED; no se reemplaza automáticamente';
    END IF;
END;
$contract$;
