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

DO $$ BEGIN
 IF EXISTS(SELECT 1 FROM public.servicio) OR EXISTS(SELECT 1 FROM public.metodo_pago) THEN
   RAISE EXCEPTION 'Catálogos no vacíos: no se sobrescriben. Revisar instalación.';
 END IF;
END $$;

-- Catálogos sugeridos para instalación NUEVA; nunca actualiza precios/duraciones existentes.
-- Duraciones 30/60/45/40 respaldadas por V4.5; se identifican por nombre, no por ID.
INSERT INTO public.servicio(nombre,descripcion,precio_base,duracion_estimada_minutos,activo) VALUES
('Lavado basico','Lavado exterior del vehiculo',20.00,30,true),
('Lavado completo','Lavado exterior e interior',35.00,60,true),
('Limpieza interior','Limpieza completa del interior',30.00,45,true),
('Encerado','Aplicacion de cera protectora',25.00,40,true);
INSERT INTO public.metodo_pago(nombre) VALUES
('EFECTIVO'),('TARJETA'),('YAPE'),('PLIN'),('TRANSFERENCIA');

COMMIT;
