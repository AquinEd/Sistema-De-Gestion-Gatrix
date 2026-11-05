-- Fragmento compartido, incluido íntegramente en instalación y migración 03.
-- NO ejecutar aisladamente. No instala un trigger de stock: Java ya lo actualiza.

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

CREATE OR REPLACE FUNCTION public.fn_validar_fecha_ingreso_orden()
RETURNS trigger LANGUAGE plpgsql SET search_path = pg_catalog, public AS $$
BEGIN
    -- Política histórica conservada: solo INSERT; no se extiende a UPDATE.
    IF NEW.fecha_hora_ingreso < (CURRENT_TIMESTAMP - INTERVAL '1 minute') THEN
        RAISE EXCEPTION 'Ingreso anterior al margen de un minuto en INSERT: %', NEW.fecha_hora_ingreso;
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.fn_recalcular_total_orden()
RETURNS trigger LANGUAGE plpgsql VOLATILE SET search_path = pg_catalog, public AS $$
DECLARE
    ids integer[];
    id_actual integer;
BEGIN
    -- No acceder a NEW en DELETE ni a OLD en INSERT.
    IF TG_OP = 'INSERT' THEN
        ids := ARRAY[NEW.id_orden];
    ELSIF TG_OP = 'DELETE' THEN
        ids := ARRAY[OLD.id_orden];
    ELSE
        ids := ARRAY[OLD.id_orden, NEW.id_orden];
    END IF;
    -- Serializar por padre, orden determinista si se mueve un detalle.
    FOR id_actual IN SELECT DISTINCT x FROM unnest(ids) AS u(x) ORDER BY x LOOP
        PERFORM 1 FROM public.orden_atencion WHERE id_orden = id_actual FOR UPDATE;
    END LOOP;
    -- Comando separado tras adquirir los locks: snapshot fresco en READ COMMITTED.
    -- REPEATABLE READ/SERIALIZABLE pueden exigir reintentar toda la transacción.
    FOR id_actual IN SELECT DISTINCT x FROM unnest(ids) AS u(x) ORDER BY x LOOP
        UPDATE public.orden_atencion o
        SET total = COALESCE((SELECT SUM(d.subtotal) FROM public.detalle_orden d
                              WHERE d.id_orden = id_actual), 0)
        WHERE o.id_orden = id_actual;
    END LOOP;
    -- En cascada de borrado del padre, la actualización afecta cero filas.
    RETURN NULL;
END;
$$;

CREATE OR REPLACE FUNCTION public.fn_validar_comprobante()
RETURNS trigger LANGUAGE plpgsql SET search_path = pg_catalog, public AS $$
DECLARE
    p public.pago%ROWTYPE;
    o public.orden_atencion%ROWTYPE;
    c public.cliente%ROWTYPE;
    suma numeric;
    lineas bigint;
BEGIN
    SELECT * INTO p FROM public.pago WHERE id_pago = NEW.id_pago FOR SHARE;
    IF NOT FOUND OR p.estado_pago IS DISTINCT FROM 'CONFIRMADO' THEN
        RAISE EXCEPTION 'El comprobante requiere un pago confirmado';
    END IF;
    SELECT * INTO o FROM public.orden_atencion WHERE id_orden = p.id_orden FOR SHARE;
    SELECT * INTO c FROM public.cliente WHERE id_cliente = o.id_cliente FOR SHARE;
    SELECT COUNT(*), COALESCE(SUM(subtotal), 0) INTO lineas, suma
    FROM public.detalle_orden WHERE id_orden = o.id_orden;
    IF lineas = 0 OR suma <> p.monto OR NEW.monto_total <> p.monto THEN
        RAISE EXCEPTION 'Detalle, pago y comprobante deben tener el mismo importe completo';
    END IF;
    IF NEW.tipo = 'FACTURA' AND
       (c.tipo_documento IS DISTINCT FROM 'RUC' OR c.nro_documento IS NULL
        OR c.nro_documento !~ '^[0-9]{11}$') THEN
        RAISE EXCEPTION 'FACTURA requiere tipo RUC y once dígitos';
    END IF;
    -- No cambia pago, estado de orden ni datos tributarios.
    RETURN NEW;
END;
$$;

-- Solo reemplazar estos triggers conocidos; preflight detecta otros para revisión.
DROP TRIGGER IF EXISTS trg_orden_valida ON public.orden_atencion;
CREATE TRIGGER trg_orden_valida BEFORE INSERT OR UPDATE ON public.orden_atencion
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_roles_orden();
DROP TRIGGER IF EXISTS trg_orden_validar_ingreso ON public.orden_atencion;
CREATE TRIGGER trg_orden_validar_ingreso BEFORE INSERT ON public.orden_atencion
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_fecha_ingreso_orden();
DROP TRIGGER IF EXISTS trg_detalle_total ON public.detalle_orden;
CREATE TRIGGER trg_detalle_total AFTER INSERT OR UPDATE OR DELETE ON public.detalle_orden
FOR EACH ROW EXECUTE FUNCTION public.fn_recalcular_total_orden();
DROP TRIGGER IF EXISTS trg_comprobante_valida ON public.comprobante;
CREATE TRIGGER trg_comprobante_valida BEFORE INSERT OR UPDATE ON public.comprobante
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_comprobante();
