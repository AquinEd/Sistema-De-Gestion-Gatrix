-- Completar mapas con evidencia en una copia LOCAL revisada. No versionar datos personales.
-- No deduce fechas por estado ni usa IDs fijos de catálogo. No modifica estados/pagos/totales.
BEGIN;
SET LOCAL lock_timeout = '10s';
SET LOCAL statement_timeout = '120s';
SET LOCAL search_path = public, pg_catalog;
SET LOCAL TIME ZONE 'America/Lima';
DO $$
DECLARE base_objetivo text := 'CAMBIAR_BASE_OBJETIVO';
BEGIN
 IF base_objetivo='CAMBIAR_BASE_OBJETIVO' OR current_database()<>base_objetivo THEN
  RAISE EXCEPTION 'Configurar y comprobar base_objetivo; actual %',current_database();
 END IF;
END $$;
LOCK TABLE public.servicio,public.cliente,public.orden_atencion IN SHARE ROW EXCLUSIVE MODE;

CREATE TEMP TABLE mapa_duracion (
 id_servicio integer PRIMARY KEY, nombre_esperado text NOT NULL,
 minutos integer NOT NULL CHECK(minutos>0), evidencia text NOT NULL CHECK(btrim(evidencia)<>'')
) ON COMMIT DROP;
CREATE TEMP TABLE mapa_telefono (
 id_cliente integer PRIMARY KEY, documento_esperado text NOT NULL,
 telefono varchar(15) NOT NULL CHECK(telefono ~ '^9[0-9]{8}$'),
 evidencia text NOT NULL CHECK(btrim(evidencia)<>'')
) ON COMMIT DROP;
CREATE TEMP TABLE mapa_fechas (
 id_orden integer PRIMARY KEY, estado_esperado text NOT NULL, ingreso_esperado timestamp NOT NULL,
 antigua_esperada timestamp, estimada timestamp, finalizacion timestamp, entrega_real timestamp,
 evidencia text NOT NULL CHECK(btrim(evidencia)<>''),
 CHECK(estimada IS NULL OR estimada>=ingreso_esperado),
 CHECK(finalizacion IS NULL OR finalizacion>=ingreso_esperado),
 CHECK(entrega_real IS NULL OR (finalizacion IS NOT NULL AND entrega_real>=finalizacion))
) ON COMMIT DROP;

-- INSERT INTO mapa_duracion VALUES (...); -- Solo duraciones faltantes, cotejar id + nombre.
-- INSERT INTO mapa_telefono VALUES (...); -- Solo teléfonos NULL, con contacto verificado.
-- INSERT INTO mapa_fechas VALUES (...);   -- Solo fechas faltantes; nunca inventar evidencia.
-- Un teléfono no nulo inválido exige una corrección individual autorizada fuera de este paquete.
-- Para copiar la fecha antigua, escribirla explícitamente en el campo de destino con su evidencia.

DO $$
BEGIN
 IF EXISTS(SELECT 1 FROM mapa_duracion m LEFT JOIN public.servicio s USING(id_servicio)
   WHERE s.id_servicio IS NULL OR s.nombre<>m.nombre_esperado
      OR (s.duracion_estimada_minutos IS NOT NULL AND s.duracion_estimada_minutos<>m.minutos)) THEN
  RAISE EXCEPTION 'Mapa de duración no coincide o intentaría sobrescribir una duración';
 END IF;
 IF EXISTS(SELECT 1 FROM mapa_telefono m LEFT JOIN public.cliente c USING(id_cliente)
   WHERE c.id_cliente IS NULL OR c.nro_documento<>m.documento_esperado
      OR (c.telefono IS NOT NULL AND c.telefono<>m.telefono)) THEN
  RAISE EXCEPTION 'Mapa de teléfono no coincide o intentaría sobrescribir un teléfono';
 END IF;
 IF EXISTS(SELECT 1 FROM mapa_fechas m LEFT JOIN public.orden_atencion o USING(id_orden)
   WHERE o.id_orden IS NULL OR o.estado<>m.estado_esperado OR o.fecha_hora_ingreso<>m.ingreso_esperado
    OR (to_jsonb(o)->>'fecha_hora_entrega')::timestamp IS DISTINCT FROM m.antigua_esperada
    OR (m.estimada IS NOT NULL AND o.fecha_hora_entrega_estimada IS NOT NULL AND m.estimada<>o.fecha_hora_entrega_estimada)
    OR (m.finalizacion IS NOT NULL AND o.fecha_hora_finalizacion IS NOT NULL AND m.finalizacion<>o.fecha_hora_finalizacion)
    OR (m.entrega_real IS NOT NULL AND o.fecha_hora_entrega_real IS NOT NULL AND m.entrega_real<>o.fecha_hora_entrega_real)) THEN
  RAISE EXCEPTION 'Mapa de fechas no coincide con la orden original o intentaría sobrescribir fechas';
 END IF;
END $$;

-- El paso 01 instala la función de roles corregida antes de estos UPDATE.
UPDATE public.servicio s SET duracion_estimada_minutos=m.minutos
FROM mapa_duracion m WHERE s.id_servicio=m.id_servicio AND s.duracion_estimada_minutos IS NULL;
UPDATE public.cliente c SET telefono=m.telefono
FROM mapa_telefono m WHERE c.id_cliente=m.id_cliente AND c.telefono IS NULL;
UPDATE public.orden_atencion o SET
 fecha_hora_entrega_estimada=COALESCE(o.fecha_hora_entrega_estimada,m.estimada),
 fecha_hora_finalizacion=COALESCE(o.fecha_hora_finalizacion,m.finalizacion),
 fecha_hora_entrega_real=COALESCE(o.fecha_hora_entrega_real,m.entrega_real)
FROM mapa_fechas m WHERE o.id_orden=m.id_orden;

-- No confirmar un paso 02 parcialmente completo.
DO $$ BEGIN
 IF EXISTS(SELECT 1 FROM public.servicio WHERE duracion_estimada_minutos IS NULL OR duracion_estimada_minutos<=0) THEN
  RAISE EXCEPTION 'Faltan duraciones positivas revisadas; toda esta transacción se revierte';
 END IF;
 IF EXISTS(SELECT 1 FROM public.cliente WHERE telefono IS NULL OR telefono !~ '^9[0-9]{8}$') THEN
  RAISE EXCEPTION 'Faltan teléfonos obligatorios válidos; no se generan números ficticios';
 END IF;
 IF EXISTS(SELECT 1 FROM public.orden_atencion WHERE
    (estado IN ('FINALIZADA','PAGADA','ENTREGADA') AND fecha_hora_finalizacion IS NULL)
    OR (estado='ENTREGADA' AND fecha_hora_entrega_real IS NULL)) THEN
  RAISE EXCEPTION 'Historia incompleta: completar mapa con evidencia, no deducir fechas ni cambiar estados';
 END IF;
END $$;
COMMIT;
