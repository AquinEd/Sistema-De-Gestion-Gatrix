"""Ensambla SQL autónomo para pgAdmin/psql. Solo lee/escribe archivos, no ejecuta SQL."""
import sys
sys.dont_write_bytecode = True
import generar_base as base
import re

R=base.ROOT
def read(p): return (R/p).read_text(encoding='utf-8')
def write(p,s): base.write(p,s)

# Matriz de claves derivada del DDL, comprobada contra catálogos por columna, no por nombre.
keys=[]
for t,b in base.tables:
    inline=re.search(r'(\w+) INTEGER GENERATED [^\n]* PRIMARY KEY', b)
    pk=inline[1] if inline else re.search(r'PRIMARY KEY \(([^)]+)\)',b)[1]
    keys.append((t,'p',pk.replace(' ',''),'',''))
    for cols in re.findall(r'UNIQUE \(([^)]+)\)',b): keys.append((t,'u',cols.replace(' ',''),'',''))
    for cols,target,targetcols in re.findall(r'FOREIGN KEY \(([^)]+)\)\s+REFERENCES public\.(\w+) \(([^)]+)\)',b):
        keys.append((t,'f',cols.replace(' ',''),target,targetcols.replace(' ','')))
    if t=='movimiento_inventario':keys.append((t,'f','id_producto','producto','id_producto'))
values=',\n'.join("('"+"','".join(k)+"')" for k in keys)
keycontract="""DO $keys$
DECLARE r record;
BEGIN
 FOR r IN SELECT * FROM (VALUES
VALUES_HERE
 ) AS esperado(tabla,tipo,columnas,referencia,referidas) LOOP
  IF NOT EXISTS(SELECT 1 FROM pg_constraint c
    WHERE c.conrelid=to_regclass('public.'||r.tabla) AND c.contype::text=r.tipo AND c.convalidated
    AND (SELECT string_agg(a.attname,',' ORDER BY u.n)
      FROM unnest(c.conkey) WITH ORDINALITY u(num,n) JOIN pg_attribute a
      ON a.attrelid=c.conrelid AND a.attnum=u.num)=r.columnas
    AND (r.tipo<>'f' OR (c.confrelid=to_regclass('public.'||r.referencia)
     AND (SELECT string_agg(a.attname,',' ORDER BY u.n)
       FROM unnest(c.confkey) WITH ORDINALITY u(num,n) JOIN pg_attribute a
       ON a.attrelid=c.confrelid AND a.attnum=u.num)=r.referidas))) THEN
    RAISE EXCEPTION 'Falta clave validada tipo % en %(%), referencia %(%). Requiere adaptación revisada.',
      r.tipo,r.tabla,r.columnas,r.referencia,r.referidas;
  END IF;
  IF r.tipo='p' AND position(',' IN r.columnas)=0
     AND pg_get_serial_sequence(format('public.%I',r.tabla),r.columnas) IS NULL THEN
   RAISE EXCEPTION 'Falta generación identity/serial de %.%; no se ajustan secuencias automáticamente',r.tabla,r.columnas;
  END IF;
 END LOOP;
END;
$keys$;
""".replace('VALUES_HERE',values)
write('comun/contrato_claves.sql',keycontract)
index_values=',\n'.join(f"('{n}','{t}','{c.strip()}')" for n,t,c in
    re.findall(r'CREATE INDEX (\w+) ON public\.(\w+) \(([^)]+)\)',base.ddl))
indexes="""DO $indexes$
DECLARE r record; idx regclass;
BEGIN
 FOR r IN SELECT * FROM (VALUES
INDEX_VALUES
 ) AS esperado(nombre,tabla,columna) LOOP
  idx:=to_regclass('public.'||r.nombre);
  IF idx IS NULL THEN
   EXECUTE format('CREATE INDEX %I ON public.%I (%I)',r.nombre,r.tabla,r.columna);
  ELSIF NOT EXISTS(SELECT 1 FROM pg_index i JOIN pg_class c ON c.oid=i.indexrelid
   JOIN pg_am a ON a.oid=c.relam WHERE i.indexrelid=idx AND i.indrelid=to_regclass('public.'||r.tabla)
    AND i.indisvalid AND i.indisready AND i.indpred IS NULL AND a.amname='btree'
    AND i.indnkeyatts=1 AND i.indnatts=1 AND pg_get_indexdef(idx,1,true)=r.columna) THEN
   RAISE EXCEPTION 'Índice % existe con otra definición; revisión necesaria',r.nombre;
  END IF;
 END LOOP;
END;
$indexes$;
""".replace('INDEX_VALUES',index_values)
write('comun/indices_consulta.sql',indexes)
indexes_readonly=indexes.replace("EXECUTE format('CREATE INDEX %I ON public.%I (%I)',r.nombre,r.tabla,r.columna);",
                                "RAISE EXCEPTION 'Falta índice de consulta %',r.nombre;")
structure=read('migraciones/01_migracion_estructura.sql')
write('migraciones/01_migracion_estructura.sql',structure.replace('-- Solo aditivo.',keycontract+read('comun/preflight_objetos.sql')+'-- Solo aditivo.'))
write('migraciones/00_preflight.sql','-- SOLO LECTURA. Ejecutar además 00_diagnostico_previo.sql y guardar resultados.\nBEGIN READ ONLY;\n'
    +base.GUARD+read('comun/contrato_estructura_antigua.sql')+keycontract+read('comun/preflight_objetos.sql')+"""
SELECT id_cliente FROM public.cliente WHERE telefono IS NULL OR telefono !~ '^9[0-9]{8}$';
SELECT id_orden,estado,fecha_hora_ingreso,
 to_jsonb(o)->>'fecha_hora_entrega' antigua,
 to_jsonb(o)->>'fecha_hora_finalizacion' finalizacion,
 to_jsonb(o)->>'fecha_hora_entrega_real' entrega_real
FROM public.orden_atencion o WHERE estado IN ('FINALIZADA','PAGADA','ENTREGADA');
-- Comparar definiciones completas de funciones, triggers y restricciones con diagnóstico.
COMMIT;
""")
# Repetir controles dentro de la transacción, no depender de un preflight de ayer.
migration=base.HEADER+read('comun/contrato_estructura.sql')+keycontract+read('comun/preflight_objetos.sql')+"""
-- Ventana de mantenimiento: detener escrituras de la aplicación durante TODOS los pasos.
LOCK TABLE public.cliente,public.vehiculo,public.empleado,public.usuario,public.servicio,
 public.metodo_pago,public.orden_atencion,public.detalle_orden,public.pago,public.comprobante,
 public.producto,public.movimiento_inventario IN ACCESS EXCLUSIVE MODE;
-- Solo reemplazar checks de tipo conocidos. No borrar checks desconocidos por conkey a ciegas.
DO $$
DECLARE r record; tipo_att smallint;
BEGIN
 SELECT attnum INTO tipo_att FROM pg_attribute WHERE attrelid='public.movimiento_inventario'::regclass AND attname='tipo';
 FOR r IN SELECT conname FROM pg_constraint WHERE conrelid='public.movimiento_inventario'::regclass
  AND contype='c' AND tipo_att=ANY(conkey) LOOP
  IF r.conname NOT IN ('movimiento_inventario_tipo_check','ck_movimiento_inventario_tipo') THEN
   RAISE EXCEPTION 'CHECK de movimientos no previsto: %. Revisar antes de sustituir.',r.conname;
  END IF;
  EXECUTE format('ALTER TABLE public.movimiento_inventario DROP CONSTRAINT %I',r.conname);
 END LOOP;
END $$;
UPDATE public.movimiento_inventario SET tipo=upper(tipo) WHERE tipo IN ('Entrada','Salida','Ajuste');
"""+read('comun/coherencia_datos.sql')+read('comun/retirar_check_antiguo.sql')+read('comun/not_null.sql')+read('comun/restricciones_adicionales.sql')+read('comun/indice_producto.sql')+indexes+read('comun/funciones_triggers.sql')+"""
-- No se recalculan importes históricos ni se modifica fecha_hora_entrega.
COMMIT;
"""
write('migraciones/03_funciones_triggers_indices.sql',migration)

# Verificación read-only: ni siquiera crea un índice faltante.
index_check=read('comun/indice_producto.sql').replace(
 'CREATE UNIQUE INDEX uq_producto_nombre_normalizado ON public.producto(lower(btrim(nombre)));',
 "RAISE EXCEPTION 'Falta uq_producto_nombre_normalizado';")
notnull_rows=',\n'.join(f"('{t}','{c}')" for t,c,_,required in base.columns if required)
checks_rows=',\n'.join(f"('{t}','ck_v46_{t}_{name}')" for t,rules in base.checks.items() for name,_ in rules)
verify='-- SOLO LECTURA. Compatible con instalación nueva o migración completada.\nBEGIN READ ONLY;\n'+base.GUARD+read('comun/contrato_estructura.sql')+keycontract+read('comun/coherencia_datos.sql')+index_check+indexes_readonly+"""
DO $verify$
DECLARE r record; hallados integer;
BEGIN
 FOR r IN SELECT * FROM (VALUES
NOTNULL_ROWS
 ) AS e(tabla,columna) LOOP
  IF NOT EXISTS(SELECT 1 FROM pg_attribute WHERE attrelid=to_regclass('public.'||r.tabla)
    AND attname=r.columna AND attnotnull) THEN
   RAISE EXCEPTION 'Falta NOT NULL %.%',r.tabla,r.columna;
  END IF;
 END LOOP;
 FOR r IN SELECT * FROM (VALUES
CHECK_ROWS
 ) AS e(tabla,nombre) LOOP
  IF NOT EXISTS(SELECT 1 FROM pg_constraint WHERE conrelid=to_regclass('public.'||r.tabla)
    AND conname=r.nombre AND contype='c' AND convalidated) THEN
   RAISE EXCEPTION 'Falta CHECK validado %.%',r.tabla,r.nombre;
  END IF;
 END LOOP;
 SELECT count(*) INTO hallados FROM pg_trigger WHERE NOT tgisinternal AND tgenabled='O'
  AND ((tgrelid='public.orden_atencion'::regclass AND tgname IN ('trg_orden_valida','trg_orden_validar_ingreso'))
   OR (tgrelid='public.detalle_orden'::regclass AND tgname='trg_detalle_total')
   OR (tgrelid='public.comprobante'::regclass AND tgname='trg_comprobante_valida'));
 IF hallados<>4 THEN RAISE EXCEPTION 'Faltan triggers activos: esperados 4, encontrados %',hallados; END IF;
END;
$verify$;
-- Comparar DEFINICIONES, no solo nombres. Esta salida es parte de la aceptación manual.
SELECT conrelid::regclass,conname,pg_get_constraintdef(oid) FROM pg_constraint
 WHERE connamespace='public'::regnamespace ORDER BY 1,2;
SELECT tgrelid::regclass,tgname,pg_get_triggerdef(oid) FROM pg_trigger
 WHERE NOT tgisinternal AND tgrelid IN ('public.orden_atencion'::regclass,'public.detalle_orden'::regclass,'public.comprobante'::regclass);
SELECT pg_get_functiondef(p.oid) FROM pg_proc p WHERE p.pronamespace='public'::regnamespace
 AND p.proname IN ('fn_validar_roles_orden','fn_validar_fecha_ingreso_orden','fn_recalcular_total_orden','fn_validar_comprobante');
SELECT table_name,column_name,identity_generation,column_default,generation_expression
FROM information_schema.columns WHERE table_schema='public' AND (is_identity='YES' OR is_generated='ALWAYS');
SELECT estado,count(*) FROM public.orden_atencion GROUP BY estado;
SELECT estado_pago,count(*) FROM public.pago GROUP BY estado_pago;
SELECT tipo,count(*) FROM public.comprobante GROUP BY tipo;
COMMIT;
""".replace('NOTNULL_ROWS',notnull_rows).replace('CHECK_ROWS',checks_rows)
write('06_verificacion_postinstalacion.sql',verify)
write('migraciones/04_verificacion_final.sql',verify)

for filename,profile,clients,orders,products,days in [
 ('03_demo_pequena.sql','PEQUENA',12,20,9,90),
 ('04_demo_mediana.sql','MEDIANA',120,300,45,60),
 ('05_demo_grande.sql','GRANDE',1000,5000,240,180)]:
    text=base.HEADER+"""
-- Elegir SOLO UN perfil sobre la instalación nueva. No depende del valor de las secuencias.
SET LOCAL statement_timeout = '10min';
LOCK TABLE public.cliente,public.vehiculo,public.empleado,public.usuario,public.orden_atencion,
 public.detalle_orden,public.pago,public.comprobante,public.producto,public.movimiento_inventario
 IN SHARE ROW EXCLUSIVE MODE;
CREATE TEMP TABLE parametros_demo(
 base_objetivo text,perfil text,clientes integer,ordenes integer,productos integer,dias integer,
 hash_admin text,hash_recepcion text,hash_operario text
) ON COMMIT DROP;
"""+f"""INSERT INTO parametros_demo VALUES(
 'CAMBIAR_BASE_OBJETIVO','{profile}',{clients},{orders},{products},{days},
 'REEMPLAZAR_BCRYPT_DEMO_ADMIN','REEMPLAZAR_BCRYPT_DEMO_RECEPCION','REEMPLAZAR_BCRYPT_DEMO_OPERARIO');
"""+read('comun/demo_cuerpo.sql')+read('comun/coherencia_datos.sql')+"""
-- Stock reconstruido desde el último AJUSTE absoluto (no se suma como entrada).
DO $$ BEGIN
 IF EXISTS(SELECT 1 FROM public.producto p LEFT JOIN LATERAL (
   SELECT m.id_movimiento,m.cantidad FROM public.movimiento_inventario m
   WHERE m.id_producto=p.id_producto AND m.tipo='AJUSTE' ORDER BY m.id_movimiento DESC LIMIT 1
 ) a ON true WHERE p.stock <> COALESCE(a.cantidad,0) + COALESCE((
   SELECT sum(CASE m.tipo WHEN 'ENTRADA' THEN m.cantidad ELSE -m.cantidad END)
   FROM public.movimiento_inventario m WHERE m.id_producto=p.id_producto
   AND m.id_movimiento>COALESCE(a.id_movimiento,0)),0)) THEN
  RAISE EXCEPTION 'Stock DEMO no coincide con movimientos';
 END IF;
END $$;
SELECT estado,count(*) FROM public.orden_atencion GROUP BY estado;
SELECT estado_pago,count(*) FROM public.pago GROUP BY estado_pago;
SELECT tipo,count(*) FROM public.comprobante GROUP BY tipo;
COMMIT;
"""
    write(filename,text)
print('Ensamblados preflight, migraciones, verificaciones y tres demos; no se ejecutó SQL.')
