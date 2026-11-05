-- ============================================================
-- sistemaGatrix - Migración V4.5
-- Duración estimada de los servicios
--
-- Ejecutar en PostgreSQL sobre la BD de desarrollo.
-- No elimina columnas ni modifica precios, órdenes o pagos.
-- ============================================================

BEGIN;

-- 1. Incorporar la nueva columna.
ALTER TABLE servicio
    ADD COLUMN IF NOT EXISTS duracion_estimada_minutos INTEGER;

-- 2. Asignar duraciones iniciales a los servicios existentes.
--    Solo rellena valores nulos para no sobrescribir ajustes previos.
UPDATE servicio
SET duracion_estimada_minutos = CASE id_servicio
    WHEN 1 THEN 30
    WHEN 2 THEN 60
    WHEN 3 THEN 45
    WHEN 4 THEN 40
END
WHERE id_servicio IN (1, 2, 3, 4)
  AND duracion_estimada_minutos IS NULL;

-- 3. Comprobar que TODOS los servicios tengan duración válida.
--    Si alguno no cumple, se cancela la transacción.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM servicio
        WHERE duracion_estimada_minutos IS NULL
           OR duracion_estimada_minutos <= 0
    ) THEN
        RAISE EXCEPTION
            'Migración V4.5 cancelada: existen servicios sin duración válida';
    END IF;
END $$;

-- 4. Exigir duración obligatoria.
ALTER TABLE servicio
    ALTER COLUMN duracion_estimada_minutos SET NOT NULL;

-- 5. Impedir duraciones cero o negativas.
ALTER TABLE servicio
    DROP CONSTRAINT IF EXISTS ck_servicio_duracion_positiva;

ALTER TABLE servicio
    ADD CONSTRAINT ck_servicio_duracion_positiva
    CHECK (duracion_estimada_minutos > 0);

COMMIT;

-- 6. Verificación posterior.
SELECT
    id_servicio,
    nombre,
    precio_base,
    duracion_estimada_minutos,
    activo
FROM servicio
ORDER BY id_servicio;