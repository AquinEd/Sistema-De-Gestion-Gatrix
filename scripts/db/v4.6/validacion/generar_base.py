"""Genera artefactos SQL de revisión; no importa drivers ni ejecuta SQL.

Lee solo el DDL anterior al primer CREATE FUNCTION del histórico, nunca sus semillas.
No ejecutar sobre una copia personalizada: sobrescribe únicamente los artefactos generados.
"""
from pathlib import Path
import re
import csv

ROOT = Path(__file__).resolve().parents[1]
REPO = ROOT.parents[2]

GUARD = """DO $guard$
DECLARE base_objetivo text := 'CAMBIAR_BASE_OBJETIVO';
BEGIN
    IF base_objetivo = 'CAMBIAR_BASE_OBJETIVO' OR current_database() <> base_objetivo THEN
        RAISE EXCEPTION 'Base incorrecta o sin configurar: %. Revise base_objetivo.', current_database();
    END IF;
END;
$guard$;
"""
HEADER = """-- GATRIX V4.6. Preparado para revisión; NO ejecutado contra PostgreSQL.
-- Cambiar CAMBIAR_BASE_OBJETIVO tras verificar respaldo y conexión.
-- Ejecutar el archivo completo; si falla: ROLLBACK y detener la secuencia.
BEGIN;
SET LOCAL lock_timeout = '10s';
SET LOCAL statement_timeout = '120s';
SET LOCAL search_path = public, pg_catalog;
SET LOCAL TIME ZONE 'America/Lima';
""" + GUARD

def write(name, text):
    (ROOT / name).write_text(text.rstrip() + '\n', encoding='utf-8')

source = (REPO / 'scripts/script-inicial-prueba.sql').read_text(encoding='utf-8')
ddl = source.split('CREATE OR REPLACE FUNCTION', 1)[0].removeprefix('BEGIN;').strip()
ddl = ddl.replace('telefono VARCHAR(15),', 'telefono VARCHAR(15) NOT NULL,')
ddl = ddl.replace('    fecha_hora_entrega TIMESTAMP,', '''    fecha_hora_entrega_estimada TIMESTAMP,
    fecha_hora_finalizacion TIMESTAMP,
    fecha_hora_entrega_real TIMESTAMP,''')
ddl = ddl.replace("    CONSTRAINT ck_orden_fechas CHECK (\n        fecha_hora_entrega IS NULL OR fecha_hora_entrega >= fecha_hora_ingreso\n    )", """    CONSTRAINT ck_orden_estimada_desde_ingreso CHECK (
        fecha_hora_entrega_estimada IS NULL OR fecha_hora_entrega_estimada >= fecha_hora_ingreso),
    CONSTRAINT ck_orden_finalizacion_desde_ingreso CHECK (
        fecha_hora_finalizacion IS NULL OR fecha_hora_finalizacion >= fecha_hora_ingreso),
    CONSTRAINT ck_orden_entrega_real_despues_finalizacion CHECK (
        fecha_hora_entrega_real IS NULL OR (fecha_hora_finalizacion IS NOT NULL
        AND fecha_hora_entrega_real >= fecha_hora_finalizacion))""")
ddl = ddl.replace('    precio_base NUMERIC(10,2) NOT NULL,', '    precio_base NUMERIC(10,2) NOT NULL,\n    duracion_estimada_minutos INTEGER NOT NULL,')
ddl = ddl.replace("('Entrada', 'Salida', 'Ajuste')", "('ENTRADA', 'SALIDA', 'AJUSTE')")
ddl = re.sub(r'CREATE TABLE (\w+)', r'CREATE TABLE public.\1', ddl)
ddl = re.sub(r'REFERENCES (\w+)\s*\(', r'REFERENCES public.\1 (', ddl)
ddl = re.sub(r' ON (\w+)\s*\(', r' ON public.\1 (', ddl)
ddl = ddl.replace('fecha_creacion TIMESTAMP NOT NULL,','fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,')
ddl = ddl.replace('fecha_emision TIMESTAMP NOT NULL,','fecha_emision TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,')
ddl = ddl.replace('fecha_hora TIMESTAMP NOT NULL,','fecha_hora TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,')
ddl = ddl.replace('fecha_hora_ingreso TIMESTAMP NOT NULL,','fecha_hora_ingreso TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,')
ddl = ddl.replace('estado VARCHAR(15) NOT NULL,',"estado VARCHAR(15) NOT NULL DEFAULT 'REGISTRADA',")
ddl = ddl.replace('estado_pago VARCHAR(12) NOT NULL,',"estado_pago VARCHAR(12) NOT NULL DEFAULT 'PENDIENTE',")
ddl = ddl.replace('    total NUMERIC(10,2) NOT NULL,','    total NUMERIC(10,2) NOT NULL DEFAULT 0,')

tables = re.findall(r'CREATE TABLE public\.(\w+)\s*\((.*?)\n\);', ddl, re.S)
columns = []
for table, body in tables:
    for match in re.finditer(r'^    (\w+) (INTEGER|SMALLINT|TIMESTAMP|BOOLEAN|VARCHAR\(\d+\)|NUMERIC\(\d+,\d+\))([^\n]*)', body, re.M):
        col, typ, suffix = match.groups()
        pgtype = typ.lower().replace('varchar', 'character varying').replace('timestamp', 'timestamp without time zone')
        columns.append((table, col, pgtype, 'NOT NULL' in suffix or 'PRIMARY KEY' in suffix))
with (ROOT / 'validacion/contrato_columnas.csv').open('w', encoding='utf-8', newline='') as file:
    writer = csv.writer(file); writer.writerow(['tabla','columna','tipo_pg','obligatoria'])
    writer.writerows(columns)

# Controles adicionales respaldados por Java o la decisión explícita del usuario.
checks = {
    'servicio': [('duracion', 'duracion_estimada_minutos > 0'), ('precio','precio_base >= 0')],
    'cliente': [('telefono', "telefono ~ '^9[0-9]{8}$'"),
                ('documento', "(tipo_documento='DNI' AND nro_documento ~ '^[0-9]{8}$') OR (tipo_documento='RUC' AND nro_documento ~ '^[0-9]{11}$') OR (tipo_documento='CE' AND btrim(nro_documento)<>'')")],
    'empleado': [('dni',"dni ~ '^[0-9]{8}$'"),('cargo',"cargo IN ('ADMINISTRADOR','RECEPCIONISTA','OPERARIO')")],
    'usuario': [('nombre',"char_length(nombre_usuario) BETWEEN 4 AND 30 AND nombre_usuario ~ '^[A-Za-z0-9._-]+$'")],
    'orden_atencion': [('estado',"estado IN ('REGISTRADA','EN_PROCESO','FINALIZADA','PAGADA','ENTREGADA')"),
       ('total','total >= 0'), ('estimada','fecha_hora_entrega_estimada IS NULL OR fecha_hora_entrega_estimada >= fecha_hora_ingreso'),
       ('finalizacion','fecha_hora_finalizacion IS NULL OR fecha_hora_finalizacion >= fecha_hora_ingreso'),
       ('entrega','fecha_hora_entrega_real IS NULL OR (fecha_hora_finalizacion IS NOT NULL AND fecha_hora_entrega_real >= fecha_hora_finalizacion)')],
    'detalle_orden': [('precio', 'precio_aplicado >= 0'),('cantidad','cantidad > 0')],
    'pago': [('monto','monto > 0'),('estado',"estado_pago IN ('PENDIENTE','CONFIRMADO','ANULADO')")],
    'comprobante': [('importe', 'monto_total > 0'), ('numero', 'numero > 0'), ('tipo',"tipo IN ('BOLETA','FACTURA')")],
    'producto': [('stock','stock >= 0'),('minimo','minimo >= 0'),('costo','costo >= 0')],
    'movimiento_inventario': [('cantidad','cantidad > 0'),('tipo',"tipo IN ('ENTRADA','SALIDA','AJUSTE')")],
}
extra = ''.join(f'ALTER TABLE public.{table} ADD CONSTRAINT ck_v46_{table}_{name} CHECK ({expression});\n'
                for table, rules in checks.items() for name, expression in rules)
write('comun/restricciones_adicionales.sql', '-- Fragmento: incluido en instalación y migración 03.\n'+extra)
empty = """DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
               WHERE n.nspname='public' AND c.relkind IN ('r','p','v','m','S','f'))
       OR EXISTS(SELECT 1 FROM pg_proc WHERE pronamespace='public'::regnamespace) THEN
        RAISE EXCEPTION 'Instalación nueva exige public vacío. Use migraciones; no se borra nada.';
    END IF;
END;
$$;
"""
functions = (ROOT / 'comun/funciones_triggers.sql').read_text(encoding='utf-8')
# Sustituir CHECK históricos solo en el DDL NUEVO, sin tocar el archivo histórico.
while match := re.search(r'(?:CONSTRAINT\s+\w+\s+)?CHECK\s*\(', ddl):
    pos = match.end(); depth = 1
    while depth:
        depth += (ddl[pos] == '(') - (ddl[pos] == ')'); pos += 1
    start = match.start()
    if ddl[start:match.end()].startswith('CONSTRAINT'):
        # Quitar también la coma que separaba la restricción de tabla.
        prefix = ddl[:start].rstrip()
        if prefix.endswith(','): prefix = prefix[:-1]
        ddl = prefix + ddl[pos:]
    else:
        ddl = ddl[:start].rstrip() + ddl[pos:]
ddl = re.sub(r',\s*\n\);', '\n);', ddl)
write('01_creacion_desde_cero.sql', HEADER + empty + '\n'+ddl+'\n\n'+extra+"""
CREATE UNIQUE INDEX uq_producto_nombre_normalizado ON public.producto (lower(btrim(nombre)));
"""+functions+'\nCOMMIT;')

# El preflight es deliberadamente estricto: no adapta tipos desconocidos a ciegas.
values = ',\n'.join(f"        ('{t}', '{c}', '{p}')" for t,c,p,_ in columns)
contract = """DO $contract$
DECLARE r record; tipo_actual text;
BEGIN
    FOR r IN SELECT * FROM (VALUES
VALUES_HERE
    ) AS esperado(tabla, columna, tipo) LOOP
        SELECT format_type(a.atttypid,a.atttypmod) INTO tipo_actual
        FROM pg_attribute a WHERE a.attrelid=to_regclass('public.'||r.tabla)
          AND a.attname=r.columna AND NOT a.attisdropped;
        IF tipo_actual IS NULL THEN
            IF MISSING_ALLOWED THEN CONTINUE; END IF;
            RAISE EXCEPTION 'Falta %.%; esquema no soportado, requiere análisis específico',r.tabla,r.columna;
        END IF;
        IF tipo_actual <> r.tipo THEN
            RAISE EXCEPTION 'Tipo no compatible en %.%: %, esperado %',r.tabla,r.columna,tipo_actual,r.tipo;
        END IF;
    END LOOP;
    IF NOT EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid=to_regclass('public.detalle_orden')
                   AND attname='subtotal' AND attgenerated='s') THEN
        RAISE EXCEPTION 'detalle_orden.subtotal debe ser GENERATED STORED; no se reemplaza automáticamente';
    END IF;
END;
$contract$;
""".replace('VALUES_HERE',values)
missing = "(r.tabla='servicio' AND r.columna='duracion_estimada_minutos') OR (r.tabla='orden_atencion' AND r.columna IN ('fecha_hora_entrega_estimada','fecha_hora_finalizacion','fecha_hora_entrega_real'))"
write('comun/contrato_estructura.sql', contract.replace('MISSING_ALLOWED','false'))
write('comun/contrato_estructura_antigua.sql', contract.replace('MISSING_ALLOWED',missing))
notnull = '\n'.join(f'ALTER TABLE public.{t} ALTER COLUMN {c} SET NOT NULL;' for t,c,_,required in columns if required)
write('comun/not_null.sql','-- Fragmento: falla sin inventar valores si todavía existen NULL.\n'+notnull)

catalogs = """
-- Catálogos sugeridos para instalación NUEVA; nunca actualiza precios/duraciones existentes.
-- Duraciones 30/60/45/40 respaldadas por V4.5; se identifican por nombre, no por ID.
INSERT INTO public.servicio(nombre,descripcion,precio_base,duracion_estimada_minutos,activo) VALUES
('Lavado basico','Lavado exterior del vehiculo',20.00,30,true),
('Lavado completo','Lavado exterior e interior',35.00,60,true),
('Limpieza interior','Limpieza completa del interior',30.00,45,true),
('Encerado','Aplicacion de cera protectora',25.00,40,true);
INSERT INTO public.metodo_pago(nombre) VALUES
('EFECTIVO'),('TARJETA'),('YAPE'),('PLIN'),('TRANSFERENCIA');
"""
write('02_datos_catalogos.sql', HEADER+"""
DO $$ BEGIN
 IF EXISTS(SELECT 1 FROM public.servicio) OR EXISTS(SELECT 1 FROM public.metodo_pago) THEN
   RAISE EXCEPTION 'Catálogos no vacíos: no se sobrescriben. Revisar instalación.';
 END IF;
END $$;
"""+catalogs+'\nCOMMIT;')
write('migraciones/01_migracion_estructura.sql', HEADER+contract.replace('MISSING_ALLOWED',missing)+"""
-- Solo aditivo. Conserva fecha_hora_entrega, sus datos y restricciones/dependencias.
ALTER TABLE public.orden_atencion
 ADD COLUMN IF NOT EXISTS fecha_hora_entrega_estimada timestamp,
 ADD COLUMN IF NOT EXISTS fecha_hora_finalizacion timestamp,
 ADD COLUMN IF NOT EXISTS fecha_hora_entrega_real timestamp;
ALTER TABLE public.servicio ADD COLUMN IF NOT EXISTS duracion_estimada_minutos integer;
-- No poner DEFAULT inventado: el paso 02 requiere duraciones revisadas.
""" + functions[functions.index('CREATE OR REPLACE FUNCTION public.fn_validar_roles_orden()'):functions.index('CREATE OR REPLACE FUNCTION public.fn_validar_fecha_ingreso_orden()')]
      + '\n-- Roles corregidos antes de los UPDATE de fechas del paso 02.\nCOMMIT;')

if __name__ == '__main__':
    print(f'Generados DDL y contratos: {len(tables)} tablas, {len(columns)} columnas. No se ejecutó SQL.')
