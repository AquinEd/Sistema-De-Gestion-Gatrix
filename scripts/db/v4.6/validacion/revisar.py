"""Análisis ESTÁTICO; no usa drivers, clientes SQL, sockets ni conexiones.

Uso: python scripts/db/v4.6/validacion/revisar.py
Dependencia de desarrollo: pglast 8.7, instalada aparte en target/sql-audit-tools.
"""
from pathlib import Path
import sys
import re
import csv

ROOT=Path(__file__).resolve().parents[1]
REPO=ROOT.parents[2]
sys.path.insert(0,str(REPO/'target/sql-audit-tools'))
import pglast
from pglast.stream import RawStream

sql_count=blocks=statements=0
for file in sorted(ROOT.rglob('*.sql')):
    sql=file.read_text(encoding='utf-8')
    tree=pglast.parse_sql(sql)
    sql_count+=1; statements+=len(tree)
    for raw in tree:
        if type(raw.stmt).__name__ in ('DoStmt','CreateFunctionStmt'):
            pglast.parse_plpgsql(RawStream()(raw.stmt)); blocks+=1
    assert not re.search(r'\b(DISABLE\s+TRIGGER|session_replication_role|TRUNCATE|DROP\s+TABLE|CREATE\s+DATABASE)\b',sql,re.I),file
    assert not re.search(r'\$2[aby]\$\d\d\$[./A-Za-z0-9]{53}',sql),f'Hash fijo inesperado: {file}'
    if file.parent==ROOT or file.parent.name=='migraciones':
        assert 'BEGIN' in sql and sql.rstrip().endswith('COMMIT;'),file
        if file.name!='00_diagnostico_previo.sql': assert 'CAMBIAR_BASE_OBJETIVO' in sql,file
    if file.name in ('00_diagnostico_previo.sql','00_preflight.sql','06_verificacion_postinstalacion.sql','04_verificacion_final.sql'):
        assert 'BEGIN READ ONLY;' in sql,file
        assert not re.search(r'(?im)^\s*(INSERT INTO|UPDATE public\.|DELETE FROM|ALTER TABLE|CREATE (TABLE|UNIQUE INDEX)|DROP )',sql),file

# Correspondencia independiente de anotaciones: ninguna tabla/columna JPA queda fuera del contrato.
with (ROOT/'validacion/contrato_columnas.csv').open(encoding='utf-8') as f:
    rows=list(csv.DictReader(f))
contract={(r['tabla'],r['columna']):r for r in rows}
entities=0; mapped=set()
def snake(name):return re.sub(r'(?<!^)(?=[A-Z])','_',name).lower()
for file in (REPO/'src/main/java/com/gatrix/sistemaGatrix/model/entity').glob('*.java'):
    java=file.read_text(encoding='utf-8')
    table=re.search(r'@Table\(\s*name\s*=\s*"([^"]+)"',java)
    if not table:continue
    entities+=1
    # La clave embebida de detalle se incluye a través de sus @JoinColumn/@MapsId.
    for m in re.finditer(r'@(Column|JoinColumn)\s*\((.*?)\)\s*(?:private\s+)(\w+)\s+(\w+)\s*;',java,re.S):
        kind,args,typ,field=m.groups(); name=re.search(r'name\s*=\s*"([^"]+)"',args)
        name=name[1] if name else snake(field)
        key=(table[1],name); assert key in contract,(file.name,name)
        mapped.add(key); actual=contract[key]
        if kind=='JoinColumn':expected='integer'
        elif typ in ('Integer','Short','Boolean','LocalDateTime'):
            expected={'Integer':'integer','Short':'smallint','Boolean':'boolean','LocalDateTime':'timestamp without time zone'}[typ]
        elif typ=='BigDecimal':
            precision=re.search(r'precision\s*=\s*(\d+)',args); scale=re.search(r'scale\s*=\s*(\d+)',args)
            expected=f'numeric({precision[1]},{scale[1]})'
        else:
            length=re.search(r'length\s*=\s*(\d+)',args)
            expected=f'character varying({length[1] if length else 255})'
        assert actual['tipo_pg']==expected,(key,actual['tipo_pg'],expected)
        if 'nullable = false' in args:assert actual['obligatoria']=='True',key
assert entities==12,entities
assert len(mapped)==len(contract),(len(mapped),len(contract),set(contract)-mapped)

# Comprobar cobertura determinista de perfiles sin ejecutar los bloques SQL.
for profile,clients,orders,products in [('PEQUENA',12,20,9),('MEDIANA',120,300,45),('GRANDE',1000,5000,240)]:
    states={}; payments={}; receipts={}
    for i in range(1,orders+1):
        state=['REGISTRADA','EN_PROCESO','FINALIZADA','PAGADA','ENTREGADA'][(i-1)%5]
        states[state]=states.get(state,0)+1
        if state in ('PAGADA','ENTREGADA') or state=='FINALIZADA' and i%2==0:
            pay='PENDIENTE' if state=='FINALIZADA' else 'CONFIRMADO'; payments[pay]=payments.get(pay,0)+1
        if state in ('PAGADA','ENTREGADA'):
            client=1+(i-1)%clients;receipt='FACTURA' if client%3==0 else 'BOLETA'
            receipts[receipt]=receipts.get(receipt,0)+1
    assert len(states)==5 and len(payments)==2 and len(receipts)==2
    assert len({'D'+chr(65+((i-1)//26000)%26)+chr(65+((i-1)//1000)%26)+'-'+str((i-1)%1000).zfill(3) for i in range(1,clients+1)})==clients
    print(profile, 'clientes/vehículos',clients,'órdenes',orders,'productos',products,'pagos',payments,'comprobantes',receipts)
print(f'OK: pglast {pglast.__version__}; {sql_count} SQL, {statements} sentencias, {blocks} bloques PL/pgSQL analizados.')
print(f'OK: {entities} entidades, {len(mapped)} columnas mapeadas, tipos y obligatoriedad contrastados.')
print('LÍMITE: no ejecuta SQL; no prueba resolución real de objetos, triggers, locks, permisos, rollback ni Hibernate.')
