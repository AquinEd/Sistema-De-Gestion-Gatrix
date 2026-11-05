DO $keys$
DECLARE r record;
BEGIN
 FOR r IN SELECT * FROM (VALUES
('cliente','p','id_cliente','',''),
('cliente','u','tipo_documento,nro_documento','',''),
('vehiculo','p','id_vehiculo','',''),
('vehiculo','u','placa','',''),
('vehiculo','f','id_cliente','cliente','id_cliente'),
('empleado','p','id_empleado','',''),
('empleado','u','dni','',''),
('usuario','p','id_usuario','',''),
('usuario','u','id_empleado','',''),
('usuario','u','nombre_usuario','',''),
('usuario','f','id_empleado','empleado','id_empleado'),
('servicio','p','id_servicio','',''),
('servicio','u','nombre','',''),
('metodo_pago','p','id_metodo','',''),
('metodo_pago','u','nombre','',''),
('orden_atencion','p','id_orden','',''),
('orden_atencion','f','id_cliente','cliente','id_cliente'),
('orden_atencion','f','id_vehiculo','vehiculo','id_vehiculo'),
('orden_atencion','f','id_recepcionista','empleado','id_empleado'),
('orden_atencion','f','id_operario','empleado','id_empleado'),
('detalle_orden','p','id_orden,id_servicio','',''),
('detalle_orden','f','id_orden','orden_atencion','id_orden'),
('detalle_orden','f','id_servicio','servicio','id_servicio'),
('pago','p','id_pago','',''),
('pago','u','id_orden','',''),
('pago','f','id_orden','orden_atencion','id_orden'),
('pago','f','id_metodo','metodo_pago','id_metodo'),
('comprobante','p','id_comprobante','',''),
('comprobante','u','id_pago','',''),
('comprobante','u','tipo,serie,numero','',''),
('comprobante','f','id_pago','pago','id_pago'),
('producto','p','id_producto','',''),
('movimiento_inventario','p','id_movimiento','',''),
('movimiento_inventario','f','id_producto','producto','id_producto')
 ) AS esperado(tabla,tipo,columnas,referencia,referidas) LOOP
  IF NOT EXISTS(SELECT 1 FROM pg_constraint c
    WHERE c.conrelid=to_regclass('public.'||r.tabla) AND c.contype::text=r.tipo AND c.convalidated
    AND (SELECT string_agg(a.attname,',' ORDER BY u.n)
      FROM unnest(c.conkey) WITH ORDINALITY u(num,n) JOIN pg_attribute a
      ON a.attrelid=c.conrelid AND a.attnum=u.num)=r.columnas
    AND (r.tipo<>'f' OR (c.confrelid=to_regclass('public.'||r.referencia)
     AND (SELECT string_agg(a.attname,',' ORDER BY u.n)
       FROM unnest(c.confkey) WITH ORDINALITY u(num,n) JOIN pg_attribute a
       ON a.attrelid=c.confrelid AND a.attnum=u.num)=r.referidas))) THEN
    RAISE EXCEPTION 'Falta clave validada tipo % en %(%), referencia %(%). Requiere adaptación revisada.',
      r.tipo,r.tabla,r.columnas,r.referencia,r.referidas;
  END IF;
  IF r.tipo='p' AND position(',' IN r.columnas)=0
     AND pg_get_serial_sequence(format('public.%I',r.tabla),r.columnas) IS NULL THEN
   RAISE EXCEPTION 'Falta generación identity/serial de %.%; no se ajustan secuencias automáticamente',r.tabla,r.columnas;
  END IF;
 END LOOP;
END;
$keys$;
