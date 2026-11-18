-- PROPUESTA DESTRUCTIVA PARA REVISION MANUAL. NO EJECUTADA.
-- Requiere preflight, respaldo restaurado y autorización expresa sobre la base elegida.
-- Solo admite columna antigua completamente NULL, sin dependencias ni RLS/herencia.
-- No retira automáticamente ni siquiera el CHECK histórico reconocido.
-- Ejecutar completo con ON_ERROR_STOP; ante error: ROLLBACK y detenerse.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '60s';
SET LOCAL search_path = pg_catalog, public;
SET LOCAL row_security = off;

DO $retirada$
DECLARE
    base_objetivo text := 'CAMBIAR_BASE_OBJETIVO';
    respaldo_restaurado text := 'CONFIRMAR_RESPALDO_RESTAURADO';
    dependencias_revisadas text := 'CONFIRMAR_REVISION_DEPENDENCIAS';
    tabla oid;
    antigua smallint;
    r record;
    filas_antes bigint;
    valores_no_nulos bigint;
    columnas_antes jsonb;
    columnas_despues jsonb;
BEGIN
    IF base_objetivo IS NULL OR base_objetivo = 'CAMBIAR_' || 'BASE_OBJETIVO'
       OR current_database() <> base_objetivo THEN
        RAISE EXCEPTION 'Base objetivo incorrecta o sin configurar: %', current_database();
    END IF;
    -- Sustituir los dos valores por referencias de evidencia revisadas, fuera de Git.
    -- Rellenar marcadores no sustituye la aprobación expresa del operador.
    IF respaldo_restaurado IS NULL OR dependencias_revisadas IS NULL
       OR respaldo_restaurado = 'CONFIRMAR_' || 'RESPALDO_RESTAURADO'
       OR length(btrim(respaldo_restaurado)) < 12
       OR dependencias_revisadas = 'CONFIRMAR_' || 'REVISION_DEPENDENCIAS'
       OR length(btrim(dependencias_revisadas)) < 12 THEN
        RAISE EXCEPTION 'Falta evidencia de restauración y revisión de dependencias/consumidores externos';
    END IF;

    tabla := to_regclass('public.orden_atencion');
    IF tabla IS NULL THEN RAISE EXCEPTION 'Falta public.orden_atencion'; END IF;
    LOCK TABLE public.orden_atencion IN ACCESS EXCLUSIVE MODE;
    IF to_regclass('public.orden_atencion') IS DISTINCT FROM tabla THEN
        RAISE EXCEPTION 'Cambió la identidad de la tabla al adquirir el bloqueo';
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class WHERE oid = tabla AND
               (relkind <> 'r' OR relispartition OR relrowsecurity OR relforcerowsecurity))
       OR EXISTS (SELECT 1 FROM pg_inherits WHERE inhrelid = tabla OR inhparent = tabla) THEN
        RAISE EXCEPTION 'Tabla no ordinaria, con RLS o con herencia/particiones: revisión específica';
    END IF;
    IF EXISTS (SELECT 1 FROM pg_event_trigger WHERE evtenabled <> 'D') THEN
        RAISE EXCEPTION 'Hay event triggers activos: revisión específica antes de cualquier DDL';
    END IF;

    -- Tipo, nulabilidad e identidad exactos de las columnas relevantes.
    FOR r IN SELECT * FROM (VALUES
       ('id_orden','integer',true),
       ('fecha_hora_ingreso','timestamp without time zone',true),
       ('fecha_hora_entrega_estimada','timestamp without time zone',false),
       ('fecha_hora_finalizacion','timestamp without time zone',false),
       ('fecha_hora_entrega_real','timestamp without time zone',false),
       ('fecha_hora_entrega','timestamp without time zone',false)
    ) AS contrato(nombre,tipo,obligatoria) LOOP
        IF NOT EXISTS (SELECT 1 FROM pg_attribute a WHERE a.attrelid = tabla
            AND a.attname = r.nombre AND NOT a.attisdropped AND a.attnum > 0
            AND format_type(a.atttypid,a.atttypmod) = r.tipo AND a.attnotnull = r.obligatoria
            AND a.attgenerated = '' AND (r.nombre = 'id_orden' OR a.attidentity = '')) THEN
            RAISE EXCEPTION 'Estructura no reconocida en columna %', r.nombre;
        END IF;
    END LOOP;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint c JOIN pg_attribute a
        ON a.attrelid = c.conrelid AND a.attname = 'id_orden'
        WHERE c.conrelid = tabla AND c.contype = 'p' AND c.conkey = ARRAY[a.attnum]) THEN
        RAISE EXCEPTION 'Se esperaba clave primaria simple id_orden';
    END IF;
    SELECT attnum INTO STRICT antigua FROM pg_attribute
    WHERE attrelid = tabla AND attname = 'fecha_hora_entrega' AND NOT attisdropped;

    -- Rechazar TODAS las dependencias, incluidas AUTO/INTERNAL: RESTRICT por sí solo
    -- puede eliminar índices y restricciones locales automáticamente.
    IF EXISTS (SELECT 1 FROM pg_depend WHERE refclassid = 'pg_class'::regclass
               AND refobjid = tabla AND refobjsubid = antigua) THEN
        RAISE EXCEPTION 'La columna tiene dependencias (CHECK/índices/vistas/default/etc.); revisar preflight';
    END IF;
    -- Defensa adicional para cuerpos textuales no registrados en pg_depend.
    IF EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
        WHERE n.nspname NOT IN ('pg_catalog','information_schema') AND n.nspname !~ '^pg_toast'
        AND CASE WHEN p.prokind IN ('f','p') THEN pg_get_functiondef(p.oid)
            ELSE '' END ~* '\m(fecha_hora_entrega|fechaHoraEntrega)\M') THEN
        RAISE EXCEPTION 'Rutina con referencia textual a la fecha antigua: requiere revisión';
    END IF;

    SELECT count(*), count(fecha_hora_entrega) INTO filas_antes, valores_no_nulos
    FROM public.orden_atencion;
    RAISE NOTICE 'Órdenes: %, valores antiguos no nulos: %', filas_antes, valores_no_nulos;
    IF EXISTS (SELECT 1 FROM public.orden_atencion WHERE fecha_hora_entrega IS NOT NULL) THEN
        RAISE EXCEPTION 'Hay valores históricos no nulos: prohibido retirar sin revisión individual; este script no los borra';
    END IF;
    SELECT jsonb_agg(jsonb_build_array(attnum,attname,atttypid,atttypmod,attnotnull,
                                     attidentity,attgenerated) ORDER BY attnum)
    INTO columnas_antes FROM pg_attribute
    WHERE attrelid = tabla AND attnum > 0 AND NOT attisdropped AND attnum <> antigua;

    ALTER TABLE public.orden_atencion DROP COLUMN fecha_hora_entrega RESTRICT;

    IF EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid = tabla
               AND attname = 'fecha_hora_entrega' AND NOT attisdropped) THEN
        RAISE EXCEPTION 'La columna antigua sigue presente';
    END IF;
    SELECT jsonb_agg(jsonb_build_array(attnum,attname,atttypid,atttypmod,attnotnull,
                                     attidentity,attgenerated) ORDER BY attnum)
    INTO columnas_despues FROM pg_attribute
    WHERE attrelid = tabla AND attnum > 0 AND NOT attisdropped;
    IF columnas_despues IS DISTINCT FROM columnas_antes
       OR (SELECT count(*) FROM public.orden_atencion) <> filas_antes THEN
        RAISE EXCEPTION 'Cambió otra columna o el número de órdenes: se revierte la transacción';
    END IF;
    RAISE NOTICE 'Retirada verificada en transacción; se conservan otras columnas y % órdenes', filas_antes;
END;
$retirada$;
COMMIT;
