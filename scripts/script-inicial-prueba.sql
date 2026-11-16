BEGIN;

CREATE TABLE cliente (
    id_cliente INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre_razon VARCHAR(150) NOT NULL,
    tipo_documento VARCHAR(3) NOT NULL,
    nro_documento VARCHAR(15) NOT NULL,
    telefono VARCHAR(15),
    correo VARCHAR(100),
    CONSTRAINT uq_cliente_documento UNIQUE (tipo_documento, nro_documento),
    CONSTRAINT ck_cliente_tipo_documento CHECK (tipo_documento IN ('DNI', 'RUC', 'CE')),
    CONSTRAINT ck_cliente_documento_formato CHECK (
        (tipo_documento = 'DNI' AND nro_documento ~ '^[0-9]{8}$')
        OR
        (tipo_documento = 'RUC' AND nro_documento ~ '^[0-9]{11}$')
        OR
        (tipo_documento = 'CE')
    )
);

CREATE TABLE vehiculo (
    id_vehiculo INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_cliente INTEGER NOT NULL,
    placa VARCHAR(10) NOT NULL,
    marca VARCHAR(50) NOT NULL,
    modelo VARCHAR(50),
    color VARCHAR(30),
    tipo_vehiculo VARCHAR(30),
    CONSTRAINT uq_vehiculo_placa UNIQUE (placa),
    CONSTRAINT fk_vehiculo_cliente FOREIGN KEY (id_cliente)
        REFERENCES cliente (id_cliente)
);

CREATE TABLE empleado (
    id_empleado INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dni VARCHAR(8) NOT NULL,
    nombres VARCHAR(80) NOT NULL,
    apellidos VARCHAR(80) NOT NULL,
    cargo VARCHAR(20) NOT NULL,
    activo BOOLEAN NOT NULL,
    CONSTRAINT uq_empleado_dni UNIQUE (dni),
    CONSTRAINT ck_empleado_dni CHECK (dni ~ '^[0-9]{8}$'),
    CONSTRAINT ck_empleado_cargo CHECK (
        cargo IN ('RECEPCIONISTA', 'OPERARIO', 'ADMINISTRADOR')
    )
);

CREATE TABLE usuario (
    id_usuario INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empleado INTEGER NOT NULL,
    nombre_usuario VARCHAR(30) NOT NULL,
    clave_hash VARCHAR(255) NOT NULL,
    activo BOOLEAN NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL,
    ultimo_acceso TIMESTAMP,
    CONSTRAINT uq_usuario_empleado UNIQUE (id_empleado),
    CONSTRAINT uq_usuario_nombre UNIQUE (nombre_usuario),
    CONSTRAINT fk_usuario_empleado FOREIGN KEY (id_empleado)
        REFERENCES empleado (id_empleado),
    CONSTRAINT ck_usuario_nombre_longitud CHECK (char_length(nombre_usuario) >= 4)
);

CREATE TABLE servicio (
    id_servicio INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL,
    descripcion VARCHAR(250),
    precio_base NUMERIC(10,2) NOT NULL,
    activo BOOLEAN NOT NULL,
    CONSTRAINT uq_servicio_nombre UNIQUE (nombre),
    CONSTRAINT ck_servicio_precio CHECK (precio_base >= 0)
);

CREATE TABLE metodo_pago (
    id_metodo INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(20) NOT NULL,
    CONSTRAINT uq_metodo_pago_nombre UNIQUE (nombre)
);

CREATE TABLE orden_atencion (
    id_orden INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_cliente INTEGER NOT NULL,
    id_vehiculo INTEGER NOT NULL,
    id_recepcionista INTEGER NOT NULL,
    id_operario INTEGER NOT NULL,
    fecha_hora_ingreso TIMESTAMP NOT NULL,
    fecha_hora_entrega TIMESTAMP,
    estado VARCHAR(15) NOT NULL,
    observaciones VARCHAR(250),
    total NUMERIC(10,2) NOT NULL,
    CONSTRAINT fk_orden_cliente FOREIGN KEY (id_cliente)
        REFERENCES cliente (id_cliente),
    CONSTRAINT fk_orden_vehiculo FOREIGN KEY (id_vehiculo)
        REFERENCES vehiculo (id_vehiculo),
    CONSTRAINT fk_orden_recepcionista FOREIGN KEY (id_recepcionista)
        REFERENCES empleado (id_empleado),
    CONSTRAINT fk_orden_operario FOREIGN KEY (id_operario)
        REFERENCES empleado (id_empleado),
    CONSTRAINT ck_orden_estado CHECK (
        estado IN ('REGISTRADA', 'EN_PROCESO', 'FINALIZADA', 'PAGADA', 'ENTREGADA')
    ),
    CONSTRAINT ck_orden_total CHECK (total >= 0),
    CONSTRAINT ck_orden_fechas CHECK (
        fecha_hora_entrega IS NULL OR fecha_hora_entrega >= fecha_hora_ingreso
    )
);

CREATE TABLE detalle_orden (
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
        REFERENCES orden_atencion (id_orden)
        ON DELETE CASCADE,
    CONSTRAINT fk_detalle_orden_servicio FOREIGN KEY (id_servicio)
        REFERENCES servicio (id_servicio),
    CONSTRAINT ck_detalle_cantidad CHECK (cantidad > 0)
);

CREATE TABLE pago (
    id_pago INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_orden INTEGER NOT NULL,
    id_metodo INTEGER NOT NULL,
    fecha_hora TIMESTAMP NOT NULL,
    monto NUMERIC(10,2) NOT NULL,
    estado_pago VARCHAR(12) NOT NULL,
    nro_operacion VARCHAR(30),
    CONSTRAINT uq_pago_orden UNIQUE (id_orden),
    CONSTRAINT fk_pago_orden FOREIGN KEY (id_orden)
        REFERENCES orden_atencion (id_orden),
    CONSTRAINT fk_pago_metodo FOREIGN KEY (id_metodo)
        REFERENCES metodo_pago (id_metodo),
    CONSTRAINT ck_pago_monto CHECK (monto > 0),
    CONSTRAINT ck_pago_estado CHECK (
        estado_pago IN ('PENDIENTE', 'CONFIRMADO', 'ANULADO')
    )
);

CREATE TABLE comprobante (
    id_comprobante INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_pago INTEGER NOT NULL,
    tipo VARCHAR(7) NOT NULL,
    serie VARCHAR(4) NOT NULL,
    numero INTEGER NOT NULL,
    fecha_emision TIMESTAMP NOT NULL,
    monto_total NUMERIC(10,2) NOT NULL,
    instantanea BYTEA,
    CONSTRAINT uq_comprobante_pago UNIQUE (id_pago),
    CONSTRAINT uq_comprobante_numero UNIQUE (tipo, serie, numero),
    CONSTRAINT fk_comprobante_pago FOREIGN KEY (id_pago)
        REFERENCES pago (id_pago),
    CONSTRAINT ck_comprobante_tipo CHECK (tipo IN ('BOLETA', 'FACTURA'))
);

CREATE TABLE producto (
    id_producto INTEGER GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(120) NOT NULL,
    categoria VARCHAR(60) NOT NULL,
    stock INTEGER NOT NULL DEFAULT 0 CHECK (stock >= 0),
    minimo INTEGER NOT NULL DEFAULT 0 CHECK (minimo >= 0),
    costo NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (costo >= 0),
    proveedor VARCHAR(120)
);

CREATE TABLE movimiento_inventario (
    id_movimiento INTEGER GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    id_producto INTEGER NOT NULL REFERENCES producto(id_producto),
    tipo VARCHAR(12) NOT NULL CHECK (tipo IN ('Entrada', 'Salida', 'Ajuste')),
    cantidad INTEGER NOT NULL CHECK (cantidad > 0),
    motivo VARCHAR(250),
    fecha_hora TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_movimiento_producto ON movimiento_inventario(id_producto);


CREATE INDEX ix_vehiculo_cliente ON vehiculo (id_cliente);
CREATE INDEX ix_orden_cliente ON orden_atencion (id_cliente);
CREATE INDEX ix_orden_vehiculo ON orden_atencion (id_vehiculo);
CREATE INDEX ix_orden_recepcion ON orden_atencion (id_recepcionista);
CREATE INDEX ix_orden_operario ON orden_atencion (id_operario);
CREATE INDEX ix_orden_fecha ON orden_atencion (fecha_hora_ingreso);
CREATE INDEX ix_detalle_servicio ON detalle_orden (id_servicio);
CREATE INDEX ix_pago_metodo ON pago (id_metodo);
CREATE INDEX ix_pago_fecha ON pago (fecha_hora);

CREATE OR REPLACE FUNCTION fn_recalcular_total_orden()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_id_orden INTEGER;
BEGIN
    v_id_orden := COALESCE(NEW.id_orden, OLD.id_orden);

    UPDATE orden_atencion
    SET total = COALESCE(
        (
            SELECT SUM(d.subtotal)
            FROM detalle_orden d
            WHERE d.id_orden = v_id_orden
        ),
        0
    )
    WHERE id_orden = v_id_orden;

    IF TG_OP = 'UPDATE'
       AND OLD.id_orden IS DISTINCT FROM NEW.id_orden THEN

        UPDATE orden_atencion
        SET total = COALESCE(
            (
                SELECT SUM(d.subtotal)
                FROM detalle_orden d
                WHERE d.id_orden = OLD.id_orden
            ),
            0
        )
        WHERE id_orden = OLD.id_orden;
    END IF;

    RETURN NULL;
END;
$$;

CREATE TRIGGER trg_detalle_total
AFTER INSERT OR UPDATE OR DELETE
ON detalle_orden
FOR EACH ROW
EXECUTE FUNCTION fn_recalcular_total_orden();

CREATE OR REPLACE FUNCTION fn_validar_comprobante()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_tipo_documento VARCHAR(3);
BEGIN
    IF NEW.tipo = 'FACTURA' THEN
        SELECT c.tipo_documento
        INTO v_tipo_documento
        FROM cliente c
        JOIN orden_atencion oa
            ON oa.id_cliente = c.id_cliente
        JOIN pago p
            ON p.id_orden = oa.id_orden
        WHERE p.id_pago = NEW.id_pago;

        IF v_tipo_documento IS DISTINCT FROM 'RUC' THEN
            RAISE EXCEPTION
                'Solo se puede emitir FACTURA cuando el cliente tiene RUC.';
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_comprobante_valida
BEFORE INSERT OR UPDATE
ON comprobante
FOR EACH ROW
EXECUTE FUNCTION fn_validar_comprobante();

CREATE OR REPLACE FUNCTION fn_validar_roles_orden()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_cargo_recepcionista VARCHAR(20);
    v_cargo_operario VARCHAR(20);
BEGIN
    SELECT cargo
    INTO v_cargo_recepcionista
    FROM empleado
    WHERE id_empleado = NEW.id_recepcionista;

    IF v_cargo_recepcionista IS DISTINCT FROM 'RECEPCIONISTA' 
       AND v_cargo_recepcionista IS DISTINCT FROM 'ADMINISTRADOR' THEN
        RAISE EXCEPTION
            'El empleado % debe tener cargo RECEPCIONISTA o ADMINISTRADOR para registrar una atención.',
            NEW.id_recepcionista;
    END IF;
    SELECT cargo
    INTO v_cargo_operario
    FROM empleado
    WHERE id_empleado = NEW.id_operario;

    IF v_cargo_operario IS DISTINCT FROM 'OPERARIO' THEN
        RAISE EXCEPTION
            'El empleado % debe tener cargo OPERARIO.',
            NEW.id_operario;
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_orden_valida
BEFORE INSERT OR UPDATE
ON orden_atencion
FOR EACH ROW
EXECUTE FUNCTION fn_validar_roles_orden();

COMMIT;

CREATE OR REPLACE FUNCTION fn_validar_fecha_ingreso_orden()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.fecha_hora_ingreso < (NOW() - INTERVAL '1 minute') THEN
        RAISE EXCEPTION 
            'No se puede registrar una orden de atención con una fecha y hora pasada (Proporcionado: %, Actual: %).', 
            NEW.fecha_hora_ingreso, NOW();
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_orden_validar_ingreso ON orden_atencion;
CREATE TRIGGER trg_orden_validar_ingreso
BEFORE INSERT
ON orden_atencion
FOR EACH ROW
EXECUTE FUNCTION fn_validar_fecha_ingreso_orden();

-----(INSERTS)-----

INSERT INTO empleado (dni, nombres, apellidos, cargo, activo)
VALUES ('12345678', 'Carlos', 'Gomez', 'ADMINISTRADOR', TRUE);

INSERT INTO usuario (id_empleado, nombre_usuario, clave_hash, activo, fecha_creacion)
VALUES (
    1, 
    'admin', 
    '$2a$10$n4W2gdeZeO/mNb6UgPePbuJdqBciRwhoU/zQZCgjMc8tiAzNfx4f.',
    TRUE, 
    NOW()
);

BEGIN;

-- =========================================================
-- EMPLEADOS
-- =========================================================

INSERT INTO empleado (
    dni,
    nombres,
    apellidos,
    cargo,
    activo
)
VALUES
    ('87654321', 'Ana', 'Torres', 'RECEPCIONISTA', TRUE),
    ('45678912', 'Luis', 'Quispe', 'OPERARIO', TRUE),
    ('56789123', 'Maria', 'Rojas', 'OPERARIO', TRUE)
ON CONFLICT (dni)
DO UPDATE SET
    nombres = EXCLUDED.nombres,
    apellidos = EXCLUDED.apellidos,
    cargo = EXCLUDED.cargo,
    activo = EXCLUDED.activo;


-- =========================================================
-- USUARIO RECEPCIONISTA
-- Usa la misma contraseña del usuario admin
-- =========================================================

INSERT INTO usuario (
    id_empleado,
    nombre_usuario,
    clave_hash,
    activo,
    fecha_creacion
)
SELECT
    e.id_empleado,
    'recepcion',
    a.clave_hash,
    TRUE,
    NOW()
FROM empleado e
JOIN usuario a
    ON a.nombre_usuario = 'admin'
WHERE e.dni = '87654321'
AND NOT EXISTS (
    SELECT 1
    FROM usuario u
    WHERE u.nombre_usuario = 'recepcion'
       OR u.id_empleado = e.id_empleado
);


-- =========================================================
-- SERVICIOS
-- =========================================================

INSERT INTO servicio (
    nombre,
    descripcion,
    precio_base,
    activo
)
VALUES
    (
        'Lavado basico',
        'Lavado exterior del vehiculo',
        20.00,
        TRUE
    ),
    (
        'Lavado completo',
        'Lavado exterior e interior',
        35.00,
        TRUE
    ),
    (
        'Limpieza interior',
        'Limpieza completa del interior',
        30.00,
        TRUE
    ),
    (
        'Encerado',
        'Aplicacion de cera protectora',
        25.00,
        TRUE
    )
ON CONFLICT (nombre)
DO UPDATE SET
    descripcion = EXCLUDED.descripcion,
    precio_base = EXCLUDED.precio_base,
    activo = EXCLUDED.activo;


-- =========================================================
-- MÉTODOS DE PAGO
-- =========================================================

INSERT INTO metodo_pago (nombre)
VALUES
    ('EFECTIVO'),
    ('TARJETA'),
    ('YAPE'),
    ('PLIN'),
    ('TRANSFERENCIA')
ON CONFLICT (nombre)
DO NOTHING;


-- =========================================================
-- PRODUCTOS
-- No existe UNIQUE(nombre), por eso usamos NOT EXISTS
-- =========================================================

INSERT INTO producto (
    nombre,
    categoria,
    stock,
    minimo,
    costo,
    proveedor
)
SELECT
    'Shampoo automotriz',
    'Limpieza',
    10,
    3,
    25.50,
    'Proveedor Gatrix'
WHERE NOT EXISTS (
    SELECT 1
    FROM producto
    WHERE nombre = 'Shampoo automotriz'
);

INSERT INTO producto (
    nombre,
    categoria,
    stock,
    minimo,
    costo,
    proveedor
)
SELECT
    'Cera liquida',
    'Acabado',
    4,
    2,
    35.00,
    'Proveedor Gatrix'
WHERE NOT EXISTS (
    SELECT 1
    FROM producto
    WHERE nombre = 'Cera liquida'
);

INSERT INTO producto (
    nombre,
    categoria,
    stock,
    minimo,
    costo,
    proveedor
)
SELECT
    'Pano microfibra',
    'Accesorios',
    2,
    5,
    8.50,
    'Proveedor Gatrix'
WHERE NOT EXISTS (
    SELECT 1
    FROM producto
    WHERE nombre = 'Pano microfibra'
);


-- =========================================================
-- CLIENTES DE PRUEBA
-- =========================================================

INSERT INTO cliente (
    nombre_razon,
    tipo_documento,
    nro_documento,
    telefono,
    correo
)
VALUES (
    'Ana Mendoza',
    'DNI',
    '70112233',
    '987654321',
    'ana.prueba@gatrix.test'
)
ON CONFLICT (tipo_documento, nro_documento)
DO UPDATE SET
    nombre_razon = EXCLUDED.nombre_razon,
    telefono = EXCLUDED.telefono,
    correo = EXCLUDED.correo;


INSERT INTO cliente (
    nombre_razon,
    tipo_documento,
    nro_documento,
    telefono,
    correo
)
VALUES (
    'Jose Ramos',
    'DNI',
    '71223344',
    '986543210',
    'jose.prueba@gatrix.test'
)
ON CONFLICT (tipo_documento, nro_documento)
DO UPDATE SET
    nombre_razon = EXCLUDED.nombre_razon,
    telefono = EXCLUDED.telefono,
    correo = EXCLUDED.correo;


-- =========================================================
-- VEHÍCULOS
-- =========================================================

INSERT INTO vehiculo (
    id_cliente,
    placa,
    marca,
    modelo,
    color,
    tipo_vehiculo
)
SELECT
    c.id_cliente,
    'TST-101',
    'Toyota',
    'Corolla',
    'Blanco',
    'SEDAN'
FROM cliente c
WHERE c.tipo_documento = 'DNI'
  AND c.nro_documento = '70112233'
ON CONFLICT (placa)
DO UPDATE SET
    id_cliente = EXCLUDED.id_cliente,
    marca = EXCLUDED.marca,
    modelo = EXCLUDED.modelo,
    color = EXCLUDED.color,
    tipo_vehiculo = EXCLUDED.tipo_vehiculo;


INSERT INTO vehiculo (
    id_cliente,
    placa,
    marca,
    modelo,
    color,
    tipo_vehiculo
)
SELECT
    c.id_cliente,
    'TST-202',
    'Hyundai',
    'Accent',
    'Negro',
    'SEDAN'
FROM cliente c
WHERE c.tipo_documento = 'DNI'
  AND c.nro_documento = '71223344'
ON CONFLICT (placa)
DO UPDATE SET
    id_cliente = EXCLUDED.id_cliente,
    marca = EXCLUDED.marca,
    modelo = EXCLUDED.modelo,
    color = EXCLUDED.color,
    tipo_vehiculo = EXCLUDED.tipo_vehiculo;


-- =========================================================
-- ORDEN FINALIZADA SIN PAGO
-- Sirve para probar Finanzas -> Registrar pago
-- =========================================================

INSERT INTO orden_atencion (
    id_cliente,
    id_vehiculo,
    id_recepcionista,
    id_operario,
    fecha_hora_ingreso,
    fecha_hora_entrega,
    estado,
    observaciones,
    total
)
SELECT
    c.id_cliente,
    v.id_vehiculo,
    r.id_empleado,
    o.id_empleado,
    NOW() - INTERVAL '2 hours',
    NOW() - INTERVAL '30 minutes',
    'FINALIZADA',
    '[PRUEBA_V3_FINANZAS]',
    0
FROM cliente c
JOIN vehiculo v
    ON v.id_cliente = c.id_cliente
JOIN empleado r
    ON r.dni = '87654321'
JOIN empleado o
    ON o.dni = '45678912'
WHERE c.nro_documento = '70112233'
AND NOT EXISTS (
    SELECT 1
    FROM orden_atencion
    WHERE observaciones = '[PRUEBA_V3_FINANZAS]'
);


-- Dos servicios para la misma OrdenAtencion

WITH orden_prueba AS (
    SELECT id_orden
    FROM orden_atencion
    WHERE observaciones = '[PRUEBA_V3_FINANZAS]'
    ORDER BY id_orden DESC
    LIMIT 1
)
INSERT INTO detalle_orden (
    id_orden,
    id_servicio,
    cantidad,
    precio_aplicado
)
SELECT
    o.id_orden,
    s.id_servicio,
    1,
    s.precio_base
FROM orden_prueba o
JOIN servicio s
    ON s.nombre IN ('Lavado completo', 'Encerado')
ON CONFLICT (id_orden, id_servicio)
DO NOTHING;


-- =========================================================
-- ORDEN EN PROCESO
-- Sirve para probar Atención -> Finalizar servicio
-- =========================================================

INSERT INTO orden_atencion (
    id_cliente,
    id_vehiculo,
    id_recepcionista,
    id_operario,
    fecha_hora_ingreso,
    fecha_hora_entrega,
    estado,
    observaciones,
    total
)
SELECT
    c.id_cliente,
    v.id_vehiculo,
    r.id_empleado,
    o.id_empleado,
    NOW() - INTERVAL '20 minutes',
    NULL,
    'EN_PROCESO',
    '[PRUEBA_V3_ATENCION]',
    0
FROM cliente c
JOIN vehiculo v
    ON v.id_cliente = c.id_cliente
JOIN empleado r
    ON r.dni = '87654321'
JOIN empleado o
    ON o.dni = '56789123'
WHERE c.nro_documento = '71223344'
AND NOT EXISTS (
    SELECT 1
    FROM orden_atencion
    WHERE observaciones = '[PRUEBA_V3_ATENCION]'
);


WITH orden_prueba AS (
    SELECT id_orden
    FROM orden_atencion
    WHERE observaciones = '[PRUEBA_V3_ATENCION]'
    ORDER BY id_orden DESC
    LIMIT 1
)
INSERT INTO detalle_orden (
    id_orden,
    id_servicio,
    cantidad,
    precio_aplicado
)
SELECT
    o.id_orden,
    s.id_servicio,
    1,
    s.precio_base
FROM orden_prueba o
JOIN servicio s
    ON s.nombre IN ('Lavado basico', 'Limpieza interior')
ON CONFLICT (id_orden, id_servicio)
DO NOTHING;


COMMIT;

BEGIN;

ALTER TABLE movimiento_inventario
DROP CONSTRAINT IF EXISTS movimiento_inventario_tipo_check;

UPDATE movimiento_inventario
SET tipo = UPPER(tipo)
WHERE tipo IN (
    'Entrada',
    'Salida',
    'Ajuste',
    'ENTRADA',
    'SALIDA',
    'AJUSTE'
);

ALTER TABLE movimiento_inventario
ADD CONSTRAINT ck_movimiento_inventario_tipo
CHECK (
    tipo IN (
        'ENTRADA',
        'SALIDA',
        'AJUSTE'
    )
);

COMMIT;