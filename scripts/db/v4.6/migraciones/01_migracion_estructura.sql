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
-- Solo aditivo. Conserva fecha_hora_entrega, sus datos y restricciones/dependencias.
ALTER TABLE public.orden_atencion
 ADD COLUMN IF NOT EXISTS fecha_hora_entrega_estimada timestamp,
 ADD COLUMN IF NOT EXISTS fecha_hora_finalizacion timestamp,
 ADD COLUMN IF NOT EXISTS fecha_hora_entrega_real timestamp;
ALTER TABLE public.servicio ADD COLUMN IF NOT EXISTS duracion_estimada_minutos integer;
-- No poner DEFAULT inventado: el paso 02 requiere duraciones revisadas.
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


-- Roles corregidos antes de los UPDATE de fechas del paso 02.
COMMIT;
