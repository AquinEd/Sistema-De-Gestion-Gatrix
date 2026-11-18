-- Gatrix: instalación académica desde cero, una sola vez sobre una base NUEVA y VACÍA.
-- pgAdmin: seleccionar la base, abrir Query Tool y ejecutar TODO el archivo sin editarlo.
-- Si falla, detenerse y usar ROLLBACK en Query Tool antes de investigar; no ejecutar fragmentos.
-- Acceso académico: admin / admin1234. NO desplegar en una red operativa con esta clave conocida.
-- No actualiza instalaciones anteriores ni borra datos. Un objeto ya existente provoca error.
BEGIN;
SET LOCAL search_path = pg_catalog, public;
SET LOCAL TIME ZONE 'America/Lima';

CREATE TABLE public.cliente (
    id_cliente INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre_razon VARCHAR(150) NOT NULL,
    tipo_documento VARCHAR(3) NOT NULL,
    nro_documento VARCHAR(15) NOT NULL,
    telefono VARCHAR(15) NOT NULL,
    correo VARCHAR(100),
    CONSTRAINT uq_cliente_documento UNIQUE (tipo_documento, nro_documento)
);

CREATE TABLE public.vehiculo (
    id_vehiculo INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_cliente INTEGER NOT NULL,
    placa VARCHAR(10) NOT NULL,
    marca VARCHAR(50) NOT NULL,
    modelo VARCHAR(50),
    color VARCHAR(30),
    tipo_vehiculo VARCHAR(30),
    CONSTRAINT uq_vehiculo_placa UNIQUE (placa),
    CONSTRAINT fk_vehiculo_cliente FOREIGN KEY (id_cliente)
        REFERENCES public.cliente (id_cliente)
);

CREATE TABLE public.empleado (
    id_empleado INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dni VARCHAR(8) NOT NULL,
    nombres VARCHAR(80) NOT NULL,
    apellidos VARCHAR(80) NOT NULL,
    cargo VARCHAR(20) NOT NULL,
    activo BOOLEAN NOT NULL,
    CONSTRAINT uq_empleado_dni UNIQUE (dni)
);

CREATE TABLE public.usuario (
    id_usuario INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empleado INTEGER NOT NULL,
    nombre_usuario VARCHAR(30) NOT NULL,
    clave_hash VARCHAR(255) NOT NULL,
    activo BOOLEAN NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ultimo_acceso TIMESTAMP,
    CONSTRAINT uq_usuario_empleado UNIQUE (id_empleado),
    CONSTRAINT uq_usuario_nombre UNIQUE (nombre_usuario),
    CONSTRAINT fk_usuario_empleado FOREIGN KEY (id_empleado)
        REFERENCES public.empleado (id_empleado)
);

CREATE TABLE public.servicio (
    id_servicio INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL,
    descripcion VARCHAR(250),
    precio_base NUMERIC(10,2) NOT NULL,
    duracion_estimada_minutos INTEGER NOT NULL,
    activo BOOLEAN NOT NULL,
    CONSTRAINT uq_servicio_nombre UNIQUE (nombre)
);

CREATE TABLE public.metodo_pago (
    id_metodo INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(20) NOT NULL,
    CONSTRAINT uq_metodo_pago_nombre UNIQUE (nombre)
);

CREATE TABLE public.orden_atencion (
    id_orden INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_cliente INTEGER NOT NULL,
    id_vehiculo INTEGER NOT NULL,
    id_recepcionista INTEGER NOT NULL,
    id_operario INTEGER NOT NULL,
    fecha_hora_ingreso TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_hora_entrega_estimada TIMESTAMP,
    fecha_hora_finalizacion TIMESTAMP,
    fecha_hora_entrega_real TIMESTAMP,
    estado VARCHAR(15) NOT NULL DEFAULT 'REGISTRADA',
    observaciones VARCHAR(250),
    total NUMERIC(10,2) NOT NULL DEFAULT 0,
    CONSTRAINT fk_orden_cliente FOREIGN KEY (id_cliente)
        REFERENCES public.cliente (id_cliente),
    CONSTRAINT fk_orden_vehiculo FOREIGN KEY (id_vehiculo)
        REFERENCES public.vehiculo (id_vehiculo),
    CONSTRAINT fk_orden_recepcionista FOREIGN KEY (id_recepcionista)
        REFERENCES public.empleado (id_empleado),
    CONSTRAINT fk_orden_operario FOREIGN KEY (id_operario)
        REFERENCES public.empleado (id_empleado)
);

CREATE TABLE public.detalle_orden (
    id_orden INTEGER NOT NULL,
    id_servicio INTEGER NOT NULL,
    cantidad SMALLINT NOT NULL,
    precio_aplicado NUMERIC(10,2) NOT NULL,
    subtotal NUMERIC(12,2)
        GENERATED ALWAYS AS
        ((cantidad::NUMERIC * precio_aplicado)::NUMERIC(12,2))
        STORED,
    CONSTRAINT pk_detalle_orden PRIMARY KEY (id_orden, id_servicio),
    CONSTRAINT fk_detalle_orden_orden FOREIGN KEY (id_orden)
        REFERENCES public.orden_atencion (id_orden),
    CONSTRAINT fk_detalle_orden_servicio FOREIGN KEY (id_servicio)
        REFERENCES public.servicio (id_servicio)
);

CREATE TABLE public.pago (
    id_pago INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_orden INTEGER NOT NULL,
    id_metodo INTEGER NOT NULL,
    fecha_hora TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    monto NUMERIC(10,2) NOT NULL,
    estado_pago VARCHAR(12) NOT NULL DEFAULT 'PENDIENTE',
    nro_operacion VARCHAR(30),
    CONSTRAINT uq_pago_orden UNIQUE (id_orden),
    CONSTRAINT fk_pago_orden FOREIGN KEY (id_orden)
        REFERENCES public.orden_atencion (id_orden),
    CONSTRAINT fk_pago_metodo FOREIGN KEY (id_metodo)
        REFERENCES public.metodo_pago (id_metodo)
);

CREATE TABLE public.comprobante (
    id_comprobante INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_pago INTEGER NOT NULL,
    tipo VARCHAR(7) NOT NULL,
    serie VARCHAR(4) NOT NULL,
    numero INTEGER NOT NULL,
    fecha_emision TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    monto_total NUMERIC(10,2) NOT NULL,
    instantanea BYTEA,
    CONSTRAINT uq_comprobante_pago UNIQUE (id_pago),
    CONSTRAINT uq_comprobante_numero UNIQUE (tipo, serie, numero),
    CONSTRAINT fk_comprobante_pago FOREIGN KEY (id_pago)
        REFERENCES public.pago (id_pago)
);

CREATE TABLE public.producto (
    id_producto INTEGER GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(120) NOT NULL,
    categoria VARCHAR(60) NOT NULL,
    stock INTEGER NOT NULL DEFAULT 0,
    minimo INTEGER NOT NULL DEFAULT 0,
    costo NUMERIC(12,2) NOT NULL DEFAULT 0,
    proveedor VARCHAR(120)
);

CREATE TABLE public.movimiento_inventario (
    id_movimiento INTEGER GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    id_producto INTEGER NOT NULL REFERENCES public.producto (id_producto),
    tipo VARCHAR(12) NOT NULL,
    cantidad INTEGER NOT NULL,
    motivo VARCHAR(250),
    fecha_hora TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_movimiento_producto ON public.movimiento_inventario (id_producto);


CREATE INDEX ix_vehiculo_cliente ON public.vehiculo (id_cliente);
CREATE INDEX ix_orden_cliente ON public.orden_atencion (id_cliente);
CREATE INDEX ix_orden_vehiculo ON public.orden_atencion (id_vehiculo);
CREATE INDEX ix_orden_recepcion ON public.orden_atencion (id_recepcionista);
CREATE INDEX ix_orden_operario ON public.orden_atencion (id_operario);
CREATE INDEX ix_orden_fecha ON public.orden_atencion (fecha_hora_ingreso);
CREATE INDEX ix_detalle_servicio ON public.detalle_orden (id_servicio);
CREATE INDEX ix_pago_metodo ON public.pago (id_metodo);
CREATE INDEX ix_pago_fecha ON public.pago (fecha_hora);

ALTER TABLE public.servicio ADD CONSTRAINT ck_v46_servicio_duracion CHECK (duracion_estimada_minutos > 0);
ALTER TABLE public.servicio ADD CONSTRAINT ck_v46_servicio_precio CHECK (precio_base >= 0);
ALTER TABLE public.cliente ADD CONSTRAINT ck_v46_cliente_telefono CHECK (telefono ~ '^9[0-9]{8}$');
ALTER TABLE public.cliente ADD CONSTRAINT ck_v46_cliente_documento CHECK ((tipo_documento='DNI' AND nro_documento ~ '^[0-9]{8}$') OR (tipo_documento='RUC' AND nro_documento ~ '^[0-9]{11}$') OR (tipo_documento='CE' AND btrim(nro_documento)<>''));
ALTER TABLE public.empleado ADD CONSTRAINT ck_v46_empleado_dni CHECK (dni ~ '^[0-9]{8}$');
ALTER TABLE public.empleado ADD CONSTRAINT ck_v46_empleado_cargo CHECK (cargo IN ('ADMINISTRADOR','RECEPCIONISTA','OPERARIO'));
ALTER TABLE public.usuario ADD CONSTRAINT ck_v46_usuario_nombre CHECK (char_length(nombre_usuario) BETWEEN 4 AND 30 AND nombre_usuario ~ '^[A-Za-z0-9._-]+$');
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_estado CHECK (estado IN ('REGISTRADA','EN_PROCESO','FINALIZADA','PAGADA','ENTREGADA'));
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_total CHECK (total >= 0);
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_estimada CHECK (fecha_hora_entrega_estimada IS NULL OR fecha_hora_entrega_estimada >= fecha_hora_ingreso);
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_finalizacion CHECK (fecha_hora_finalizacion IS NULL OR fecha_hora_finalizacion >= fecha_hora_ingreso);
ALTER TABLE public.orden_atencion ADD CONSTRAINT ck_v46_orden_atencion_entrega CHECK (fecha_hora_entrega_real IS NULL OR (fecha_hora_finalizacion IS NOT NULL AND fecha_hora_entrega_real >= fecha_hora_finalizacion));
ALTER TABLE public.detalle_orden ADD CONSTRAINT ck_v46_detalle_orden_precio CHECK (precio_aplicado >= 0);
ALTER TABLE public.detalle_orden ADD CONSTRAINT ck_v46_detalle_orden_cantidad CHECK (cantidad > 0);
ALTER TABLE public.pago ADD CONSTRAINT ck_v46_pago_monto CHECK (monto > 0);
ALTER TABLE public.pago ADD CONSTRAINT ck_v46_pago_estado CHECK (estado_pago IN ('PENDIENTE','CONFIRMADO','ANULADO'));
ALTER TABLE public.comprobante ADD CONSTRAINT ck_v46_comprobante_importe CHECK (monto_total > 0);
ALTER TABLE public.comprobante ADD CONSTRAINT ck_v46_comprobante_numero CHECK (numero > 0);
ALTER TABLE public.comprobante ADD CONSTRAINT ck_v46_comprobante_tipo CHECK (tipo IN ('BOLETA','FACTURA'));
ALTER TABLE public.producto ADD CONSTRAINT ck_v46_producto_stock CHECK (stock >= 0);
ALTER TABLE public.producto ADD CONSTRAINT ck_v46_producto_minimo CHECK (minimo >= 0);
ALTER TABLE public.producto ADD CONSTRAINT ck_v46_producto_costo CHECK (costo >= 0);
ALTER TABLE public.movimiento_inventario ADD CONSTRAINT ck_v46_movimiento_inventario_cantidad CHECK (cantidad > 0);
ALTER TABLE public.movimiento_inventario ADD CONSTRAINT ck_v46_movimiento_inventario_tipo CHECK (tipo IN ('ENTRADA','SALIDA','AJUSTE'));

CREATE UNIQUE INDEX uq_producto_nombre_normalizado ON public.producto (lower(btrim(nombre)));
-- Lógica vigente V4.6 conservada para las instalaciones nuevas.
-- NO ejecutar aisladamente. No instala un trigger de stock: Java ya lo actualiza.

CREATE FUNCTION public.fn_validar_roles_orden()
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

CREATE FUNCTION public.fn_validar_fecha_ingreso_orden()
RETURNS trigger LANGUAGE plpgsql SET search_path = pg_catalog, public AS $$
BEGIN
    -- Política histórica conservada: solo INSERT; no se extiende a UPDATE.
    IF NEW.fecha_hora_ingreso < (CURRENT_TIMESTAMP - INTERVAL '1 minute') THEN
        RAISE EXCEPTION 'Ingreso anterior al margen de un minuto en INSERT: %', NEW.fecha_hora_ingreso;
    END IF;
    RETURN NEW;
END;
$$;

CREATE FUNCTION public.fn_recalcular_total_orden()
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
    -- La FK impide borrar una orden mientras conserve detalles.
    RETURN NULL;
END;
$$;

CREATE FUNCTION public.fn_validar_comprobante()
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

-- Triggers nuevos; nunca se sustituyen objetos de una instalación previa.
CREATE TRIGGER trg_orden_valida BEFORE INSERT OR UPDATE ON public.orden_atencion
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_roles_orden();
CREATE TRIGGER trg_orden_validar_ingreso BEFORE INSERT ON public.orden_atencion
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_fecha_ingreso_orden();
CREATE TRIGGER trg_detalle_total AFTER INSERT OR UPDATE OR DELETE ON public.detalle_orden
FOR EACH ROW EXECUTE FUNCTION public.fn_recalcular_total_orden();
CREATE TRIGGER trg_comprobante_valida BEFORE INSERT OR UPDATE ON public.comprobante
FOR EACH ROW EXECUTE FUNCTION public.fn_validar_comprobante();

-- Catálogos iniciales de operación. No contienen personas, cuentas ni datos demo.
-- Duraciones 30/60/45/40 respaldadas por V4.5; se identifican por nombre, no por ID.
INSERT INTO public.servicio(nombre,descripcion,precio_base,duracion_estimada_minutos,activo) VALUES
('Lavado basico','Lavado exterior del vehiculo',20.00,30,true),
('Lavado completo','Lavado exterior e interior',35.00,60,true),
('Limpieza interior','Limpieza completa del interior',30.00,45,true),
('Encerado','Aplicacion de cera protectora',25.00,40,true);
INSERT INTO public.metodo_pago(nombre) VALUES
('EFECTIVO'),('TARJETA'),('YAPE'),('PLIN'),('TRANSFERENCIA');

-- Única cuenta inicial. DNI sintético de ocho dígitos; FK obtenida de RETURNING.
-- Hash generado con SecurityConfig.passwordEncoder() y verificado con matches en JUnit.
WITH alta_admin AS (
    INSERT INTO public.empleado(dni, nombres, apellidos, cargo, activo)
    VALUES ('99000000', 'Administrador', 'Academico', 'ADMINISTRADOR', true)
    RETURNING id_empleado
)
INSERT INTO public.usuario(id_empleado, nombre_usuario, clave_hash, activo)
SELECT id_empleado, 'admin', '$2a$10$k7rlUhTbq3WQe/MElfd8Q.lFM/WAX4fbQEgXLIrBebA7Wk/yrIJPK', true FROM alta_admin;

COMMIT;
