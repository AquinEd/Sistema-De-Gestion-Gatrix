-- SOLO LECTURA. Tolera tablas ausentes y las cuatro columnas nuevas; no contiene pruebas UPDATE.
BEGIN READ ONLY;
SELECT current_database() AS base_actual, current_user AS usuario_actual,
       current_setting('server_version') AS version, current_setting('TimeZone') AS zona;
SELECT table_name, column_name, data_type, character_maximum_length,
       numeric_precision, numeric_scale, is_nullable, column_default, is_identity, is_generated,
       generation_expression
FROM information_schema.columns WHERE table_schema='public' ORDER BY table_name, ordinal_position;
SELECT conrelid::regclass AS tabla, conname, contype, convalidated,
       pg_get_constraintdef(oid) AS definicion
FROM pg_constraint WHERE connamespace='public'::regnamespace ORDER BY 1,2;
SELECT tablename,indexname,indexdef FROM pg_indexes WHERE schemaname='public' ORDER BY 1,2;
SELECT t.tgrelid::regclass AS tabla,t.tgname,t.tgenabled,pg_get_triggerdef(t.oid) AS definicion
FROM pg_trigger t JOIN pg_class c ON c.oid=t.tgrelid
WHERE c.relnamespace='public'::regnamespace AND NOT t.tgisinternal ORDER BY 1,2;
SELECT p.oid::regprocedure AS funcion,pg_get_functiondef(p.oid) AS definicion
FROM pg_proc p WHERE p.pronamespace='public'::regnamespace AND p.prokind='f'
 AND p.proname IN ('fn_validar_roles_orden','fn_validar_fecha_ingreso_orden',
                  'fn_recalcular_total_orden','fn_validar_comprobante');
-- Dependencias de la fecha antigua; no se elimina ni se renombra.
SELECT d.deptype,pg_describe_object(d.classid,d.objid,d.objsubid) AS objeto_dependiente
FROM pg_depend d JOIN pg_attribute a ON a.attrelid=d.refobjid AND a.attnum=d.refobjsubid
WHERE a.attrelid=to_regclass('public.orden_atencion') AND a.attname='fecha_hora_entrega';

-- Informes de datos en Messages/Notices (pgAdmin/psql). Sin hashes ni datos de contacto.
DO $diagnostico$
DECLARE r record; informe record;
BEGIN
 FOR r IN SELECT * FROM (VALUES
  ('orden_atencion','estados', 'SELECT estado, count(*) cantidad FROM public.orden_atencion GROUP BY estado'),
  ('orden_atencion','fechas', $q$SELECT id_orden,estado,fecha_hora_ingreso,
     to_jsonb(o)->>'fecha_hora_entrega' antigua,
     to_jsonb(o)->>'fecha_hora_entrega_estimada' estimada,
     to_jsonb(o)->>'fecha_hora_finalizacion' finalizacion,
     to_jsonb(o)->>'fecha_hora_entrega_real' entrega_real FROM public.orden_atencion o ORDER BY id_orden$q$),
  ('servicio','duraciones', $q$SELECT id_servicio,nombre,
     to_jsonb(s)->>'duracion_estimada_minutos' duracion FROM public.servicio s$q$),
  ('producto','duplicados_normalizados', $q$SELECT lower(btrim(nombre)) normalizado,count(*) cantidad,
     array_agg(id_producto ORDER BY id_producto) ids FROM public.producto
     GROUP BY lower(btrim(nombre)) HAVING count(*)>1$q$),
  ('cliente','telefonos_pendientes', $q$SELECT id_cliente FROM public.cliente
     WHERE telefono IS NULL OR telefono !~ '^9[0-9]{8}$'$q$),
  ('movimiento_inventario','movimientos', 'SELECT tipo,count(*) cantidad FROM public.movimiento_inventario GROUP BY tipo'),
  ('empleado','cargos', 'SELECT cargo,activo,count(*) cantidad FROM public.empleado GROUP BY cargo,activo'),
  ('pago','pagos', 'SELECT estado_pago,count(*) cantidad FROM public.pago GROUP BY estado_pago'),
  ('comprobante','comprobantes', 'SELECT tipo,count(*) cantidad FROM public.comprobante GROUP BY tipo')
 ) AS informes(tabla,nombre,consulta) LOOP
  IF to_regclass('public.'||r.tabla) IS NOT NULL THEN
   FOR informe IN EXECUTE r.consulta LOOP
    RAISE NOTICE '%: %',r.nombre,row_to_json(informe);
   END LOOP;
  ELSE
   RAISE NOTICE 'Tabla ausente: %',r.tabla;
  END IF;
 END LOOP;
END;
$diagnostico$;
-- Su existencia no autoriza su creación ni demuestra que la aplicación las utilice.
SELECT to_regclass('public.comprobante_venta') AS tabla_futura_no_utilizada,
       to_regclass('public.detalle_comprobante_venta') AS detalle_futuro_no_utilizado;
COMMIT;
