-- SOLO LECTURA. Ejecutar completo únicamente en una copia aislada autorizada.
-- Reemplazar CAMBIAR_BASE_OBJETIVO en una copia local. Identidad distinta: detenerse.
-- No autoriza una retirada: revisar datos, TODOS los objetos y consumidores externos.
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;
SET LOCAL statement_timeout = '60s';
SET LOCAL lock_timeout = '5s';
SET LOCAL search_path = pg_catalog, public;
SET LOCAL row_security = off;

SELECT current_database() AS base_actual, current_user AS usuario,
       inet_server_addr() AS servidor, inet_server_port() AS puerto, version(),
       current_database() = 'CAMBIAR_BASE_OBJETIVO'
         AND 'CAMBIAR_BASE_OBJETIVO' <> 'CAMBIAR_' || 'BASE_OBJETIVO' AS objetivo_configurado;

SELECT n.nspname, c.relname, c.relkind, c.relispartition, c.relrowsecurity,
       c.relforcerowsecurity, pg_get_userbyid(c.relowner) AS propietario,
       a.attnum, a.attname, format_type(a.atttypid, a.atttypmod) AS tipo,
       a.attnotnull, a.attidentity, a.attgenerated,
       pg_get_expr(d.adbin, d.adrelid) AS valor_predeterminado
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
JOIN pg_attribute a ON a.attrelid = c.oid AND a.attnum > 0 AND NOT a.attisdropped
LEFT JOIN pg_attrdef d ON d.adrelid = c.oid AND d.adnum = a.attnum
WHERE c.oid = to_regclass('public.orden_atencion') ORDER BY a.attnum;

SELECT inhrelid::regclass AS descendiente, inhparent::regclass AS padre
FROM pg_inherits WHERE inhrelid = to_regclass('public.orden_atencion')
                   OR inhparent = to_regclass('public.orden_atencion');

-- to_jsonb permite diagnosticar también una base nueva donde la antigua no existe.
-- Si RLS impide una lectura completa, row_security=off hace fallar la consulta.
SELECT count(*) AS ordenes,
       count(to_jsonb(o)->>'fecha_hora_entrega') AS valores_no_nulos,
       min(to_jsonb(o)->>'fecha_hora_entrega') AS primera_antigua,
       max(to_jsonb(o)->>'fecha_hora_entrega') AS ultima_antigua
FROM public.orden_atencion o;

-- Revisar cada valor, sin inferir su significado aunque coincida con otro destino.
SELECT id_orden, estado, fecha_hora_ingreso,
       to_jsonb(o)->>'fecha_hora_entrega' AS antigua,
       to_jsonb(o)->>'fecha_hora_entrega_estimada' AS estimada,
       to_jsonb(o)->>'fecha_hora_finalizacion' AS finalizacion,
       to_jsonb(o)->>'fecha_hora_entrega_real' AS entrega_real
FROM public.orden_atencion o
WHERE to_jsonb(o)->>'fecha_hora_entrega' IS NOT NULL ORDER BY id_orden;

-- Incluye dependencias de columna, de tabla completa y sus dependientes transitivos.
WITH RECURSIVE dependencias(classid, objid, objsubid, deptype) AS (
  SELECT d.classid, d.objid, d.objsubid, d.deptype
  FROM pg_depend d JOIN pg_attribute a ON a.attrelid = d.refobjid
  WHERE d.refclassid = 'pg_class'::regclass
    AND a.attrelid = to_regclass('public.orden_atencion')
    AND a.attname = 'fecha_hora_entrega' AND NOT a.attisdropped
    AND d.refobjsubid IN (0, a.attnum)
  UNION
  SELECT d.classid, d.objid, d.objsubid, d.deptype
  FROM pg_depend d JOIN dependencias p
    ON d.refclassid = p.classid AND d.refobjid = p.objid AND d.refobjsubid = p.objsubid
)
SELECT pg_describe_object(classid, objid, objsubid) AS objeto, deptype
FROM dependencias ORDER BY objeto, deptype;

SELECT conname, contype, convalidated, pg_get_constraintdef(oid, true) AS definicion
FROM pg_constraint WHERE conrelid = to_regclass('public.orden_atencion')
                     OR confrelid = to_regclass('public.orden_atencion') ORDER BY conname;
SELECT indexrelid::regclass AS indice, pg_get_indexdef(indexrelid) AS definicion
FROM pg_index WHERE indrelid = to_regclass('public.orden_atencion');
SELECT tgname, tgenabled, tgisinternal, pg_get_triggerdef(oid, true) AS definicion,
       tgfoid::regprocedure AS funcion
FROM pg_trigger WHERE tgrelid = to_regclass('public.orden_atencion');
SELECT polname, pg_get_expr(polqual, polrelid) AS filtro,
       pg_get_expr(polwithcheck, polrelid) AS comprobacion
FROM pg_policy WHERE polrelid = to_regclass('public.orden_atencion');
SELECT evtname, evtevent, evtenabled, evtfoid::regprocedure AS funcion FROM pg_event_trigger;

-- Inventario completo: pg_depend no registra todos los cuerpos PL/pgSQL/string SQL.
-- Revisar también SQL dinámico/concatenado, rowtypes, extensiones y otras aplicaciones.
SELECT n.nspname, p.proname, p.oid::regprocedure AS firma,
       CASE WHEN p.prokind IN ('f','p') THEN pg_get_functiondef(p.oid) END AS definicion
FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
WHERE n.nspname NOT IN ('pg_catalog','information_schema') AND n.nspname !~ '^pg_toast'
  AND p.prokind IN ('f','p') ORDER BY n.nspname, p.proname, p.oid;
SELECT n.nspname, c.relname, c.relkind, pg_get_viewdef(c.oid, true) AS definicion
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE c.relkind IN ('v','m') AND n.nspname NOT IN ('pg_catalog','information_schema')
ORDER BY n.nspname, c.relname;
SELECT schemaname, tablename, rulename, definition FROM pg_rules
WHERE schemaname NOT IN ('pg_catalog','information_schema') ORDER BY schemaname, tablename, rulename;
COMMIT;
