DO $indexes$
DECLARE r record; idx regclass;
BEGIN
 FOR r IN SELECT * FROM (VALUES
('idx_movimiento_producto','movimiento_inventario','id_producto'),
('ix_vehiculo_cliente','vehiculo','id_cliente'),
('ix_orden_cliente','orden_atencion','id_cliente'),
('ix_orden_vehiculo','orden_atencion','id_vehiculo'),
('ix_orden_recepcion','orden_atencion','id_recepcionista'),
('ix_orden_operario','orden_atencion','id_operario'),
('ix_orden_fecha','orden_atencion','fecha_hora_ingreso'),
('ix_detalle_servicio','detalle_orden','id_servicio'),
('ix_pago_metodo','pago','id_metodo'),
('ix_pago_fecha','pago','fecha_hora')
 ) AS esperado(nombre,tabla,columna) LOOP
  idx:=to_regclass('public.'||r.nombre);
  IF idx IS NULL THEN
   EXECUTE format('CREATE INDEX %I ON public.%I (%I)',r.nombre,r.tabla,r.columna);
  ELSIF NOT EXISTS(SELECT 1 FROM pg_index i JOIN pg_class c ON c.oid=i.indexrelid
   JOIN pg_am a ON a.oid=c.relam WHERE i.indexrelid=idx AND i.indrelid=to_regclass('public.'||r.tabla)
    AND i.indisvalid AND i.indisready AND i.indpred IS NULL AND a.amname='btree'
    AND i.indnkeyatts=1 AND i.indnatts=1 AND pg_get_indexdef(idx,1,true)=r.columna) THEN
   RAISE EXCEPTION 'Índice % existe con otra definición; revisión necesaria',r.nombre;
  END IF;
 END LOOP;
END;
$indexes$;
