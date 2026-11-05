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
