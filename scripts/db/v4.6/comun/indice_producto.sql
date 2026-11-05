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
