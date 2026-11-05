-- SOLO LECTURA. Compatible con instalación nueva o migración completada.
BEGIN READ ONLY;
DO $guard$
DECLARE base_objetivo text := 'CAMBIAR_BASE_OBJETIVO';
BEGIN
    IF base_objetivo = 'CAMBIAR_BASE_OBJETIVO' OR current_database() <> base_objetivo THEN
        RAISE EXCEPTION 'Base incorrecta o sin configurar: %. Revise base_objetivo.', current_database();
    END IF;
END;
$guard$;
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
            IF false THEN CONTINUE; END IF;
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
-- Fragmento de solo lectura: falla explícitamente; no repara ni recalcula historia.
DO $datos$
BEGIN
 IF EXISTS(SELECT 1 FROM public.producto GROUP BY lower(btrim(nombre)) HAVING count(*)>1) THEN
  RAISE EXCEPTION 'Productos duplicados normalizados: resolver con autorización, sin borrar movimientos';
 END IF;
 IF EXISTS(SELECT 1 FROM public.orden_atencion o WHERE total IS DISTINCT FROM
    COALESCE((SELECT SUM(d.subtotal) FROM public.detalle_orden d WHERE d.id_orden=o.id_orden),0)) THEN
  RAISE EXCEPTION 'Total de orden no coincide con detalles; revisar precios históricos/pagos, no corregir automáticamente';
 END IF;
 IF EXISTS(SELECT 1 FROM public.detalle_orden WHERE subtotal IS DISTINCT FROM cantidad::numeric*precio_aplicado) THEN
  RAISE EXCEPTION 'Subtotal generado incompatible con cantidad por precio';
 END IF;
 IF EXISTS(SELECT 1 FROM public.orden_atencion WHERE
   (estado IN ('FINALIZADA','PAGADA','ENTREGADA') AND fecha_hora_finalizacion IS NULL)
   OR (estado='ENTREGADA' AND fecha_hora_entrega_real IS NULL)
   OR (estado<>'ENTREGADA' AND fecha_hora_entrega_real IS NOT NULL)
   OR (estado IN ('REGISTRADA','EN_PROCESO') AND fecha_hora_finalizacion IS NOT NULL)) THEN
  RAISE EXCEPTION 'Estado y fechas históricas incompletos/incoherentes; requiere evidencia y decisión explícita';
 END IF;
 IF EXISTS(SELECT 1 FROM public.orden_atencion o WHERE estado IN ('PAGADA','ENTREGADA') AND NOT EXISTS(
   SELECT 1 FROM public.pago p WHERE p.id_orden=o.id_orden AND p.estado_pago='CONFIRMADO' AND p.monto=o.total)) THEN
  RAISE EXCEPTION 'Orden pagada/entregada sin pago completo confirmado';
 END IF;
 IF EXISTS(SELECT 1 FROM public.pago p JOIN public.orden_atencion o USING(id_orden)
   WHERE p.monto<>o.total OR o.fecha_hora_finalizacion IS NULL
    OR (p.estado_pago='CONFIRMADO' AND o.estado NOT IN ('PAGADA','ENTREGADA'))
    OR (p.estado_pago<>'CONFIRMADO' AND o.estado<>'FINALIZADA')
    OR p.fecha_hora<o.fecha_hora_finalizacion) THEN
  RAISE EXCEPTION 'Pago incompatible con importe/estado/finalización; no se cambia automáticamente';
 END IF;
 IF EXISTS(SELECT 1 FROM public.comprobante co JOIN public.pago p USING(id_pago)
   JOIN public.orden_atencion o USING(id_orden) JOIN public.cliente c USING(id_cliente)
   WHERE p.estado_pago<>'CONFIRMADO' OR co.monto_total<>p.monto
    OR co.fecha_emision<p.fecha_hora
    OR (co.tipo='FACTURA' AND (c.tipo_documento<>'RUC' OR c.nro_documento !~ '^[0-9]{11}$'))) THEN
  RAISE EXCEPTION 'Comprobante incompatible con pago/documento/fecha';
 END IF;
END;
$datos$;
-- Fragmento: ejecutado bajo bloqueo de escrituras en migración 03.
DO $indice$
DECLARE idx regclass := to_regclass('public.uq_producto_nombre_normalizado');
BEGIN
 IF EXISTS(SELECT 1 FROM public.producto GROUP BY lower(btrim(nombre)) HAVING count(*)>1) THEN
  RAISE EXCEPTION 'No se puede instalar unicidad: hay productos duplicados normalizados';
 END IF;
 IF idx IS NULL THEN
  RAISE EXCEPTION 'Falta uq_producto_nombre_normalizado';
 ELSIF NOT EXISTS(
  SELECT 1 FROM pg_index i JOIN pg_class c ON c.oid=i.indexrelid JOIN pg_am a ON a.oid=c.relam
  WHERE i.indexrelid=idx AND i.indrelid='public.producto'::regclass AND a.amname='btree'
   AND i.indisunique AND i.indisvalid AND i.indisready AND i.indpred IS NULL
   AND i.indnkeyatts=1 AND i.indnatts=1
   AND regexp_replace(pg_get_indexdef(idx,1,true),'::text|[()[:space:]]','','g')='lowerbtrimnombre'
 ) THEN
  RAISE EXCEPTION 'El índice existente con ese nombre NO coincide; inspeccionar, no reemplazar a ciegas';
 END IF;
END;
$indice$;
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
   RAISE EXCEPTION 'Falta índice de consulta %',r.nombre;
  ELSIF NOT EXISTS(SELECT 1 FROM pg_index i JOIN pg_class c ON c.oid=i.indexrelid
   JOIN pg_am a ON a.oid=c.relam WHERE i.indexrelid=idx AND i.indrelid=to_regclass('public.'||r.tabla)
    AND i.indisvalid AND i.indisready AND i.indpred IS NULL AND a.amname='btree'
    AND i.indnkeyatts=1 AND i.indnatts=1 AND pg_get_indexdef(idx,1,true)=r.columna) THEN
   RAISE EXCEPTION 'Índice % existe con otra definición; revisión necesaria',r.nombre;
  END IF;
 END LOOP;
END;
$indexes$;

DO $verify$
DECLARE r record; hallados integer;
BEGIN
 FOR r IN SELECT * FROM (VALUES
('cliente','id_cliente'),
('cliente','nombre_razon'),
('cliente','tipo_documento'),
('cliente','nro_documento'),
('cliente','telefono'),
('vehiculo','id_vehiculo'),
('vehiculo','id_cliente'),
('vehiculo','placa'),
('vehiculo','marca'),
('empleado','id_empleado'),
('empleado','dni'),
('empleado','nombres'),
('empleado','apellidos'),
('empleado','cargo'),
('empleado','activo'),
('usuario','id_usuario'),
('usuario','id_empleado'),
('usuario','nombre_usuario'),
('usuario','clave_hash'),
('usuario','activo'),
('usuario','fecha_creacion'),
('servicio','id_servicio'),
('servicio','nombre'),
('servicio','precio_base'),
('servicio','duracion_estimada_minutos'),
('servicio','activo'),
('metodo_pago','id_metodo'),
('metodo_pago','nombre'),
('orden_atencion','id_orden'),
('orden_atencion','id_cliente'),
('orden_atencion','id_vehiculo'),
('orden_atencion','id_recepcionista'),
('orden_atencion','id_operario'),
('orden_atencion','fecha_hora_ingreso'),
('orden_atencion','estado'),
('orden_atencion','total'),
('detalle_orden','id_orden'),
('detalle_orden','id_servicio'),
('detalle_orden','cantidad'),
('detalle_orden','precio_aplicado'),
('pago','id_pago'),
('pago','id_orden'),
('pago','id_metodo'),
('pago','fecha_hora'),
('pago','monto'),
('pago','estado_pago'),
('comprobante','id_comprobante'),
('comprobante','id_pago'),
('comprobante','tipo'),
('comprobante','serie'),
('comprobante','numero'),
('comprobante','fecha_emision'),
('comprobante','monto_total'),
('producto','id_producto'),
('producto','nombre'),
('producto','categoria'),
('producto','stock'),
('producto','minimo'),
('producto','costo'),
('movimiento_inventario','id_movimiento'),
('movimiento_inventario','id_producto'),
('movimiento_inventario','tipo'),
('movimiento_inventario','cantidad'),
('movimiento_inventario','fecha_hora')
 ) AS e(tabla,columna) LOOP
  IF NOT EXISTS(SELECT 1 FROM pg_attribute WHERE attrelid=to_regclass('public.'||r.tabla)
    AND attname=r.columna AND attnotnull) THEN
   RAISE EXCEPTION 'Falta NOT NULL %.%',r.tabla,r.columna;
  END IF;
 END LOOP;
 FOR r IN SELECT * FROM (VALUES
('servicio','ck_v46_servicio_duracion'),
('servicio','ck_v46_servicio_precio'),
('cliente','ck_v46_cliente_telefono'),
('cliente','ck_v46_cliente_documento'),
('empleado','ck_v46_empleado_dni'),
('empleado','ck_v46_empleado_cargo'),
('usuario','ck_v46_usuario_nombre'),
('orden_atencion','ck_v46_orden_atencion_estado'),
('orden_atencion','ck_v46_orden_atencion_total'),
('orden_atencion','ck_v46_orden_atencion_estimada'),
('orden_atencion','ck_v46_orden_atencion_finalizacion'),
('orden_atencion','ck_v46_orden_atencion_entrega'),
('detalle_orden','ck_v46_detalle_orden_precio'),
('detalle_orden','ck_v46_detalle_orden_cantidad'),
('pago','ck_v46_pago_monto'),
('pago','ck_v46_pago_estado'),
('comprobante','ck_v46_comprobante_importe'),
('comprobante','ck_v46_comprobante_numero'),
('comprobante','ck_v46_comprobante_tipo'),
('producto','ck_v46_producto_stock'),
('producto','ck_v46_producto_minimo'),
('producto','ck_v46_producto_costo'),
('movimiento_inventario','ck_v46_movimiento_inventario_cantidad'),
('movimiento_inventario','ck_v46_movimiento_inventario_tipo')
 ) AS e(tabla,nombre) LOOP
  IF NOT EXISTS(SELECT 1 FROM pg_constraint WHERE conrelid=to_regclass('public.'||r.tabla)
    AND conname=r.nombre AND contype='c' AND convalidated) THEN
   RAISE EXCEPTION 'Falta CHECK validado %.%',r.tabla,r.nombre;
  END IF;
 END LOOP;
 SELECT count(*) INTO hallados FROM pg_trigger WHERE NOT tgisinternal AND tgenabled='O'
  AND ((tgrelid='public.orden_atencion'::regclass AND tgname IN ('trg_orden_valida','trg_orden_validar_ingreso'))
   OR (tgrelid='public.detalle_orden'::regclass AND tgname='trg_detalle_total')
   OR (tgrelid='public.comprobante'::regclass AND tgname='trg_comprobante_valida'));
 IF hallados<>4 THEN RAISE EXCEPTION 'Faltan triggers activos: esperados 4, encontrados %',hallados; END IF;
END;
$verify$;
-- Comparar DEFINICIONES, no solo nombres. Esta salida es parte de la aceptación manual.
SELECT conrelid::regclass,conname,pg_get_constraintdef(oid) FROM pg_constraint
 WHERE connamespace='public'::regnamespace ORDER BY 1,2;
SELECT tgrelid::regclass,tgname,pg_get_triggerdef(oid) FROM pg_trigger
 WHERE NOT tgisinternal AND tgrelid IN ('public.orden_atencion'::regclass,'public.detalle_orden'::regclass,'public.comprobante'::regclass);
SELECT pg_get_functiondef(p.oid) FROM pg_proc p WHERE p.pronamespace='public'::regnamespace
 AND p.proname IN ('fn_validar_roles_orden','fn_validar_fecha_ingreso_orden','fn_recalcular_total_orden','fn_validar_comprobante');
SELECT table_name,column_name,identity_generation,column_default,generation_expression
FROM information_schema.columns WHERE table_schema='public' AND (is_identity='YES' OR is_generated='ALWAYS');
SELECT estado,count(*) FROM public.orden_atencion GROUP BY estado;
SELECT estado_pago,count(*) FROM public.pago GROUP BY estado_pago;
SELECT tipo,count(*) FROM public.comprobante GROUP BY tipo;
COMMIT;
