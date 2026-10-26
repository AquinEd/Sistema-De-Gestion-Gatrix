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
