-- Aplicación manual, una sola vez sobre V4.6 verificada.
BEGIN;
SET LOCAL lock_timeout = '10s';
DO $guard$
DECLARE base_objetivo text := 'CAMBIAR_BASE_OBJETIVO';
BEGIN
    IF base_objetivo = 'CAMBIAR_BASE_OBJETIVO' OR current_database() <> base_objetivo THEN
        RAISE EXCEPTION 'Base incorrecta o sin configurar: %. Revise base_objetivo.', current_database();
    END IF;
END;
$guard$;
ALTER TABLE public.comprobante ADD COLUMN instantanea bytea;
COMMIT;
