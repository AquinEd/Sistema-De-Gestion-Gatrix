-- GATRIX V4.6. Preparado para revisión; NO ejecutado contra PostgreSQL.
-- Cambiar CAMBIAR_BASE_OBJETIVO tras verificar respaldo y conexión.
-- Ejecutar el archivo completo; si falla: ROLLBACK y detener la secuencia.
BEGIN;
SET LOCAL lock_timeout = '10s';
SET LOCAL statement_timeout = '120s';
SET LOCAL search_path = public, pg_catalog;
SET LOCAL TIME ZONE 'America/Lima';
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
-- Fragmento de inspección estricta para una migración, sin modificar objetos.
DO $objetos$
DECLARE t record;
BEGIN
 IF EXISTS(SELECT 1 FROM pg_constraint WHERE connamespace='public'::regnamespace AND conname LIKE 'ck_v46_%') THEN
  RAISE EXCEPTION 'Se detectan restricciones V4.6: verificar instalación, no repetir la migración completa';
 END IF;
 FOR t IN SELECT tgrelid::regclass AS tabla,tgname FROM pg_trigger
 WHERE NOT tgisinternal AND tgrelid IN (
    to_regclass('public.orden_atencion'),to_regclass('public.detalle_orden'),
    to_regclass('public.comprobante'),to_regclass('public.producto'),to_regclass('public.movimiento_inventario'))
 AND NOT ((tgrelid=to_regclass('public.orden_atencion') AND tgname IN ('trg_orden_valida','trg_orden_validar_ingreso'))
       OR (tgrelid=to_regclass('public.detalle_orden') AND tgname='trg_detalle_total')
       OR (tgrelid=to_regclass('public.comprobante') AND tgname='trg_comprobante_valida')) LOOP
  RAISE EXCEPTION 'Trigger no previsto %.%: revisar su interacción antes de migrar',t.tabla,t.tgname;
 END LOOP;
 IF EXISTS(SELECT 1 FROM public.producto GROUP BY lower(btrim(nombre)) HAVING count(*)>1) THEN
  RAISE EXCEPTION 'Hay productos duplicados normalizados. No se fusionan ni borran automáticamente';
 END IF;
 IF EXISTS(SELECT 1 FROM public.movimiento_inventario WHERE tipo NOT IN
     ('Entrada','Salida','Ajuste','ENTRADA','SALIDA','AJUSTE')) THEN
  RAISE EXCEPTION 'Movimiento desconocido: no se interpreta ni normaliza automáticamente';
 END IF;
END;
$objetos$;

-- Ventana de mantenimiento: detener escrituras de la aplicación durante TODOS los pasos.
LOCK TABLE public.cliente,public.vehiculo,public.empleado,public.usuario,public.servicio,
 public.metodo_pago,public.orden_atencion,public.detalle_orden,public.pago,public.comprobante,
 public.producto,public.movimiento_inventario IN ACCESS EXCLUSIVE MODE;
-- Solo reemplazar checks de tipo conocidos. No borrar checks desconocidos por conkey a ciegas.
DO $$
DECLARE r record; tipo_att smallint;
BEGIN
 SELECT attnum INTO tipo_att FROM pg_attribute WHERE attrelid='public.movimiento_inventario'::regclass AND attname='tipo';
 FOR r IN SELECT conname FROM pg_constraint WHERE conrelid='public.movimiento_inventario'::regclass
  AND contype='c' AND tipo_att=ANY(conkey) LOOP
  IF r.conname NOT IN ('movimiento_inventario_tipo_check','ck_movimiento_inventario_tipo') THEN
   RAISE EXCEPTION 'CHECK de movimientos no previsto: %. Revisar antes de sustituir.',r.conname;
  END IF;
  EXECUTE format('ALTER TABLE public.movimiento_inventario DROP CONSTRAINT %I',r.conname);
 END LOOP;
END $$;
UPDATE public.movimiento_inventario SET tipo=upper(tipo) WHERE tipo IN ('Entrada','Salida','Ajuste');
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
-- Conservar columna y datos, retirar SOLO el CHECK reconocido que limita ediciones nuevas.
DO $legacy$
DECLARE r record; antigua smallint;
BEGIN
 SELECT attnum INTO antigua FROM pg_attribute
 WHERE attrelid='public.orden_atencion'::regclass AND attname='fecha_hora_entrega' AND NOT attisdropped;
 IF antigua IS NOT NULL THEN
  FOR r IN SELECT conname,pg_get_constraintdef(oid) definicion FROM pg_constraint
   WHERE conrelid='public.orden_atencion'::regclass AND contype='c' AND antigua=ANY(conkey) LOOP
   IF r.conname <> 'ck_orden_fechas' OR
      regexp_replace(lower(r.definicion),'[()[:space:]]','','g') <>
      'checkfecha_hora_entregaisnullorfecha_hora_entrega>=fecha_hora_ingreso' THEN
    RAISE EXCEPTION 'Restricción sobre fecha antigua no reconocida: %. Requiere revisión.',r.conname;
   END IF;
   ALTER TABLE public.orden_atencion DROP CONSTRAINT ck_orden_fechas;
  END LOOP;
 END IF;
END;
$legacy$;
-- Fragmento: falla sin inventar valores si todavía existen NULL.
ALTER TABLE public.cliente ALTER COLUMN id_cliente SET NOT NULL;
ALTER TABLE public.cliente ALTER COLUMN nombre_razon SET NOT NULL;
ALTER TABLE public.cliente ALTER COLUMN tipo_documento SET NOT NULL;
ALTER TABLE public.cliente ALTER COLUMN nro_documento SET NOT NULL;
ALTER TABLE public.cliente ALTER COLUMN telefono SET NOT NULL;
ALTER TABLE public.vehiculo ALTER COLUMN id_vehiculo SET NOT NULL;
ALTER TABLE public.vehiculo ALTER COLUMN id_cliente SET NOT NULL;
ALTER TABLE public.vehiculo ALTER COLUMN placa SET NOT NULL;
ALTER TABLE public.vehiculo ALTER COLUMN marca SET NOT NULL;
ALTER TABLE public.empleado ALTER COLUMN id_empleado SET NOT NULL;
ALTER TABLE public.empleado ALTER COLUMN dni SET NOT NULL;
ALTER TABLE public.empleado ALTER COLUMN nombres SET NOT NULL;
ALTER TABLE public.empleado ALTER COLUMN apellidos SET NOT NULL;
ALTER TABLE public.empleado ALTER COLUMN cargo SET NOT NULL;
ALTER TABLE public.empleado ALTER COLUMN activo SET NOT NULL;
ALTER TABLE public.usuario ALTER COLUMN id_usuario SET NOT NULL;
ALTER TABLE public.usuario ALTER COLUMN id_empleado SET NOT NULL;
ALTER TABLE public.usuario ALTER COLUMN nombre_usuario SET NOT NULL;
ALTER TABLE public.usuario ALTER COLUMN clave_hash SET NOT NULL;
ALTER TABLE public.usuario ALTER COLUMN activo SET NOT NULL;
ALTER TABLE public.usuario ALTER COLUMN fecha_creacion SET NOT NULL;
ALTER TABLE public.servicio ALTER COLUMN id_servicio SET NOT NULL;
ALTER TABLE public.servicio ALTER COLUMN nombre SET NOT NULL;
ALTER TABLE public.servicio ALTER COLUMN precio_base SET NOT NULL;
ALTER TABLE public.servicio ALTER COLUMN duracion_estimada_minutos SET NOT NULL;
ALTER TABLE public.servicio ALTER COLUMN activo SET NOT NULL;
ALTER TABLE public.metodo_pago ALTER COLUMN id_metodo SET NOT NULL;
ALTER TABLE public.metodo_pago ALTER COLUMN nombre SET NOT NULL;
ALTER TABLE public.orden_atencion ALTER COLUMN id_orden SET NOT NULL;
ALTER TABLE public.orden_atencion ALTER COLUMN id_cliente SET NOT NULL;
ALTER TABLE public.orden_atencion ALTER COLUMN id_vehiculo SET NOT NULL;
ALTER TABLE public.orden_atencion ALTER COLUMN id_recepcionista SET NOT NULL;
ALTER TABLE public.orden_atencion ALTER COLUMN id_operario SET NOT NULL;
ALTER TABLE public.orden_atencion ALTER COLUMN fecha_hora_ingreso SET NOT NULL;
ALTER TABLE public.orden_atencion ALTER COLUMN estado SET NOT NULL;
ALTER TABLE public.orden_atencion ALTER COLUMN total SET NOT NULL;
ALTER TABLE public.detalle_orden ALTER COLUMN id_orden SET NOT NULL;
ALTER TABLE public.detalle_orden ALTER COLUMN id_servicio SET NOT NULL;
ALTER TABLE public.detalle_orden ALTER COLUMN cantidad SET NOT NULL;
ALTER TABLE public.detalle_orden ALTER COLUMN precio_aplicado SET NOT NULL;
ALTER TABLE public.pago ALTER COLUMN id_pago SET NOT NULL;
ALTER TABLE public.pago ALTER COLUMN id_orden SET NOT NULL;
ALTER TABLE public.pago ALTER COLUMN id_metodo SET NOT NULL;
ALTER TABLE public.pago ALTER COLUMN fecha_hora SET NOT NULL;
ALTER TABLE public.pago ALTER COLUMN monto SET NOT NULL;
ALTER TABLE public.pago ALTER COLUMN estado_pago SET NOT NULL;
ALTER TABLE public.comprobante ALTER COLUMN id_comprobante SET NOT NULL;
ALTER TABLE public.comprobante ALTER COLUMN id_pago SET NOT NULL;
ALTER TABLE public.comprobante ALTER COLUMN tipo SET NOT NULL;
ALTER TABLE public.comprobante ALTER COLUMN serie SET NOT NULL;
ALTER TABLE public.comprobante ALTER COLUMN numero SET NOT NULL;
ALTER TABLE public.comprobante ALTER COLUMN fecha_emision SET NOT NULL;
ALTER TABLE public.comprobante ALTER COLUMN monto_total SET NOT NULL;
ALTER TABLE public.producto ALTER COLUMN id_producto SET NOT NULL;
ALTER TABLE public.producto ALTER COLUMN nombre SET NOT NULL;
ALTER TABLE public.producto ALTER COLUMN categoria SET NOT NULL;
ALTER TABLE public.producto ALTER COLUMN stock SET NOT NULL;
ALTER TABLE public.producto ALTER COLUMN minimo SET NOT NULL;
ALTER TABLE public.producto ALTER COLUMN costo SET NOT NULL;
ALTER TABLE public.movimiento_inventario ALTER COLUMN id_movimiento SET NOT NULL;
ALTER TABLE public.movimiento_inventario ALTER COLUMN id_producto SET NOT NULL;
ALTER TABLE public.movimiento_inventario ALTER COLUMN tipo SET NOT NULL;
ALTER TABLE public.movimiento_inventario ALTER COLUMN cantidad SET NOT NULL;
ALTER TABLE public.movimiento_inventario ALTER COLUMN fecha_hora SET NOT NULL;
-- Fragmento: incluido en instalación y migración 03.
ALTER TABLE public.servicio ADD CONSTRAINT ck_v46_servicio_duracion CHECK (duracion_estimada_minutos > 0);
ALTER TABLE public.servicio ADD CONSTRAINT ck_v46_servicio_precio CHECK (precio_base >= 0);
ALTER TABLE public.cliente ADD CONSTRAINT ck_v46_cliente_telefono CHECK (telefono ~ '^9[0-9]{8}$');
ALTER TABLE public.cliente ADD CONSTRAINT ck_v46_cliente_documento CHECK ((tipo_documento='DNI' AND nro_documento ~ '^[0-9]{8}$') OR (tipo_documento='RUC' AND nro_documento ~ '^[0-9]{11}$') OR (tipo_documento='CE' AND btrim(nro_documento)<>''));
ALTER TABLE public.empleado ADD CONSTRAINT ck_v46_empleado_dni CHECK (dni ~ '^[0-9]{8}$');
ALTER TABLE public.empleado ADD CONSTRAINT ck_v46_empleado_cargo CHECK (cargo IN ('ADMINISTRADOR','RECEPCIONISTA','OPERARIO'));
ALTER TABLE public.usuario ADD CONSTRAINT ck_v46_usuario_nombre CHECK (char_length(nombre_usuario) BETWEEN 4 AND 30 AND nombre_usuario ~ '^[A-Za-z0-9._-]+$');
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_estado CHECK (estado IN ('REGISTRADA','EN_PROCESO','FINALIZADA','PAGADA','ENTREGADA'));
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_total CHECK (total >= 0);
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_estimada CHECK (fecha_hora_entrega_estimada IS NULL OR fecha_hora_entrega_estimada >= fecha_hora_ingreso);
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_finalizacion CHECK (fecha_hora_finalizacion IS NULL OR fecha_hora_finalizacion >= fecha_hora_ingreso);
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_entrega CHECK (fecha_hora_entrega_real IS NULL OR (fecha_hora_finalizacion IS NOT NULL AND fecha_hora_entrega_real >= fecha_hora_finalizacion));
ALTER TABLE public.detalle_orden ADD CONSTRAINT ck_v46_detalle_orden_precio CHECK (precio_aplicado >= 0);
ALTER TABLE public.detalle_orden ADD CONSTRAINT ck_v46_detalle_orden_cantidad CHECK (cantidad > 0);
ALTER TABLE public.pago ADD CONSTRAINT ck_v46_pago_monto CHECK (monto > 0);
ALTER TABLE public.pago ADD CONSTRAINT ck_v46_pago_estado CHECK (estado_pago IN ('PENDIENTE','CONFIRMADO','ANULADO'));
ALTER TABLE public.comprobante ADD CONSTRAINT ck_v46_comprobante_importe CHECK (monto_total > 0);
ALTER TABLE public.comprobante ADD CONSTRAINT ck_v46_comprobante_numero CHECK (numero > 0);
ALTER TABLE public.comprobante ADD CONSTRAINT ck_v46_comprobante_tipo CHECK (tipo IN ('BOLETA','FACTURA'));
ALTER TABLE public.producto ADD CONSTRAINT ck_v46_producto_stock CHECK (stock >= 0);
ALTER TABLE public.producto ADD CONSTRAINT ck_v46_producto_minimo CHECK (minimo >= 0);
ALTER TABLE public.producto ADD CONSTRAINT ck_v46_producto_costo CHECK (costo >= 0);
ALTER TABLE public.movimiento_inventario ADD CONSTRAINT ck_v46_movimiento_inventario_cantidad CHECK (cantidad > 0);
ALTER TABLE public.movimiento_inventario ADD CONSTRAINT ck_v46_movimiento_inventario_tipo CHECK (tipo IN ('ENTRADA','SALIDA','AJUSTE'));
-- Fragmento: ejecutado bajo bloqueo de escrituras en migración 03.
DO $indice$
DECLARE idx regclass := to_regclass('public.uq_producto_nombre_normalizado');
BEGIN
 IF EXISTS(SELECT 1 FROM public.producto GROUP BY lower(btrim(nombre)) HAVING count(*)>1) THEN
  RAISE EXCEPTION 'No se puede instalar unicidad: hay productos duplicados normalizados';
 END IF;
 IF idx IS NULL THEN
  CREATE UNIQUE INDEX uq_producto_nombre_normalizado ON public.producto(lower(btrim(nombre)));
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
-- Fragmento compartido, incluido íntegramente en instalación y migración 03.
-- NO ejecutar aisladamente. No instala un trigger de stock: Java ya lo actualiza.

CREATE OR REPLACE FUNCTION public.fn_validar_roles_orden()
RETURNS trigger LANGUAGE plpgsql SET search_path = pg_catalog, public AS $$
DECLARE
    revisar_recepcion boolean := TG_OP = 'INSERT';
    revisar_operario boolean := TG_OP = 'INSERT';
BEGIN
    IF TG_OP = 'UPDATE' THEN
        revisar_recepcion := NEW.id_recepcionista IS DISTINCT FROM OLD.id_recepcionista;
        revisar_operario := NEW.id_operario IS DISTINCT FROM OLD.id_operario;
    END IF;
    IF revisar_recepcion THEN
        PERFORM 1 FROM public.empleado
        WHERE id_empleado = NEW.id_recepcionista AND activo
          AND cargo IN ('RECEPCIONISTA', 'ADMINISTRADOR') FOR SHARE;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Recepcionista % inexistente, inactivo o con cargo inválido', NEW.id_recepcionista;
        END IF;
    END IF;
    IF revisar_operario THEN
        PERFORM 1 FROM public.empleado
        WHERE id_empleado = NEW.id_operario AND activo AND cargo = 'OPERARIO' FOR SHARE;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Operario % inexistente, inactivo o con cargo inválido', NEW.id_operario;
        END IF;
    END IF;
    -- Un cambio de cargo/activo posterior NO invalida la asignación histórica.
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.fn_validar_fecha_ingreso_orden()
RETURNS trigger LANGUAGE plpgsql SET search_path = pg_catalog, public AS $$
BEGIN
    -- Política histórica conservada: solo INSERT; no se extiende a UPDATE.
    IF NEW.fecha_hora_ingreso < (CURRENT_TIMESTAMP - INTERVAL '1 minute') THEN
        RAISE EXCEPTION 'Ingreso anterior al margen de un minuto en INSERT: %', NEW.fecha_hora_ingreso;
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.fn_recalcular_total_orden()
RETURNS trigger LANGUAGE plpgsql VOLATILE SET search_path = pg_catalog, public AS $$
DECLARE
    ids integer[];
    id_actual integer;
BEGIN
    -- No acceder a NEW en DELETE ni a OLD en INSERT.
    IF TG_OP = 'INSERT' THEN
        ids := ARRAY[NEW.id_orden];
    ELSIF TG_OP = 'DELETE' THEN
        ids := ARRAY[OLD.id_orden];
    ELSE
        ids := ARRAY[OLD.id_orden, NEW.id_orden];
    END IF;
    -- Serializar por padre, orden determinista si se mueve un detalle.
    FOR id_actual IN SELECT DISTINCT x FROM unnest(ids) AS u(x) ORDER BY x LOOP
        PERFORM 1 FROM public.orden_atencion WHERE id_orden = id_actual FOR UPDATE;
    END LOOP;
    -- Comando separado tras adquirir los locks: snapshot fresco en READ COMMITTED.
    -- REPEATABLE READ/SERIALIZABLE pueden exigir reintentar toda la transacción.
    FOR id_actual IN SELECT DISTINCT x FROM unnest(ids) AS u(x) ORDER BY x LOOP
        UPDATE public.orden_atencion o
        SET total = COALESCE((SELECT SUM(d.subtotal) FROM public.detalle_orden d
                              WHERE d.id_orden = id_actual), 0)
        WHERE o.id_orden = id_actual;
    END LOOP;
    -- En cascada de borrado del padre, la actualización afecta cero filas.
    RETURN NULL;
END;
$$;

CREATE OR REPLACE FUNCTION public.fn_validar_comprobante()
RETURNS trigger LANGUAGE plpgsql SET search_path = pg_catalog, public AS $$
DECLARE
    p public.pago%ROWTYPE;
    o public.orden_atencion%ROWTYPE;
    c public.cliente%ROWTYPE;
    suma numeric;
    lineas bigint;
BEGIN
    SELECT * INTO p FROM public.pago WHERE id_pago = NEW.id_pago FOR SHARE;
    IF NOT FOUND OR p.estado_pago IS DISTINCT FROM 'CONFIRMADO' THEN
        RAISE EXCEPTION 'El comprobante requiere un pago confirmado';
    END IF;
    SELECT * INTO o FROM public.orden_atencion WHERE id_orden = p.id_orden FOR SHARE;
    SELECT * INTO c FROM public.cliente WHERE id_cliente = o.id_cliente FOR SHARE;
    SELECT COUNT(*), COALESCE(SUM(subtotal), 0) INTO lineas, suma
    FROM public.detalle_orden WHERE id_orden = o.id_orden;
    IF lineas = 0 OR suma <> p.monto OR NEW.monto_total <> p.monto THEN
        RAISE EXCEPTION 'Detalle, pago y comprobante deben tener el mismo importe completo';
    END IF;
    IF NEW.tipo = 'FACTURA' AND
       (c.tipo_documento IS DISTINCT FROM 'RUC' OR c.nro_documento IS NULL
        OR c.nro_documento !~ '^[0-9]{11}$') THEN
        RAISE EXCEPTION 'FACTURA requiere tipo RUC y once dígitos';
    END IF;
    -- No cambia pago, estado de orden ni datos tributarios.
    RETURN NEW;
END;
$$;

-- Solo reemplazar estos triggers conocidos; preflight detecta otros para revisión.
DROP TRIGGER IF EXISTS trg_orden_valida ON public.orden_atencion;
CREATE TRIGGER trg_orden_valida BEFORE INSERT OR UPDATE ON public.orden_atencion
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_roles_orden();
DROP TRIGGER IF EXISTS trg_orden_validar_ingreso ON public.orden_atencion;
CREATE TRIGGER trg_orden_validar_ingreso BEFORE INSERT ON public.orden_atencion
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_fecha_ingreso_orden();
DROP TRIGGER IF EXISTS trg_detalle_total ON public.detalle_orden;
CREATE TRIGGER trg_detalle_total AFTER INSERT OR UPDATE OR DELETE ON public.detalle_orden
FOR EACH ROW EXECUTE FUNCTION public.fn_recalcular_total_orden();
DROP TRIGGER IF EXISTS trg_comprobante_valida ON public.comprobante;
CREATE TRIGGER trg_comprobante_valida BEFORE INSERT OR UPDATE ON public.comprobante
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_comprobante();

-- No se recalculan importes históricos ni se modifica fecha_hora_entrega.
COMMIT;
