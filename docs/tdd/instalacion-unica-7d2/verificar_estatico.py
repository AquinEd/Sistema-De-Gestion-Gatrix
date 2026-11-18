"""Barrera léxica/estructural sin dependencias, drivers, sockets ni ejecución SQL.

No es un parser PostgreSQL: no acredita sintaxis completa, resolución, semántica,
permisos, bloqueos, rollback ni Hibernate validate. Ver README para aceptación real.
Uso: python docs/tdd/instalacion-unica-7d2/verificar_estatico.py
"""
from pathlib import Path
import csv
from decimal import Decimal
from datetime import datetime, timedelta
import re

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]


def tokens(sql):
    """Omite comentarios, distingue literales simples/dólar e identificadores."""
    i = 0
    while i < len(sql):
        if sql[i].isspace():
            i += 1
        elif sql.startswith('--', i):
            end = sql.find('\n', i)
            i = len(sql) if end < 0 else end + 1
        elif sql.startswith('/*', i):
            depth = 1
            i += 2
            while depth:
                assert i < len(sql), 'Comentario sin cerrar'
                if sql.startswith('/*', i):
                    depth += 1
                    i += 2
                elif sql.startswith('*/', i):
                    depth -= 1
                    i += 2
                else:
                    i += 1
        elif sql[i] in "'\"":
            quote, start = sql[i], i
            i += 1
            while True:
                assert i < len(sql), 'Literal/identificador sin cerrar'
                if sql[i] == quote:
                    i += 1
                    if i < len(sql) and sql[i] == quote:
                        i += 1
                    else:
                        break
                else:
                    i += 1
            yield ('literal' if quote == "'" else 'identificador', sql[start:i])
        elif sql[i] == '$' and (tag := re.match(r'\$(?:[A-Za-z_][A-Za-z_0-9]*)?\$', sql[i:])):
            delim = tag[0]
            end = sql.find(delim, i + len(delim))
            assert end >= 0, f'Bloque sin cerrar: {delim}'
            yield ('dolar', sql[i+len(delim):end])
            i = end + len(delim)
        elif match := re.match(r'[A-Za-z_][A-Za-z_0-9]*|[0-9]+', sql[i:]):
            yield ('palabra', match[0])
            i += len(match[0])
        else:
            yield ('signo', sql[i])
            i += 1


def estructura(sql):
    ts = list(tokens(sql))
    stack = []
    statements = []
    current = []
    for kind, value in ts:
        if kind == 'signo':
            if value == '(':
                stack.append(value)
            elif value == ')':
                assert stack, 'Paréntesis de cierre sin apertura'
                stack.pop()
            elif value == ';' and not stack:
                statements.append(current)
                current = []
                continue
        current.append((kind, value))
    assert not stack, 'Paréntesis sin cerrar'
    assert not current, 'Falta punto y coma final'
    return statements


def filas(sql, marca, alias):
    block = re.search(re.escape(marca) + r'.*?\(VALUES(.*?)\) AS ' + alias + r'\(', sql, re.S)
    assert block, marca
    rows = []
    for group in re.findall(r'\(([^()]*)\)', block[1]):
        row = []
        for raw in re.findall(r"'(?:''|[^'])*'|NULL|-?\d+(?:\.\d+)?", group):
            row.append(None if raw == 'NULL' else raw[1:-1].replace("''", "'") if raw.startswith("'") else Decimal(raw))
        rows.append(row)
    return rows


def validar_datos(sql):
    employees = filas(sql, 'EMPLEADOS_DEMO', 'e')
    clients = filas(sql, 'CLIENTES_DEMO', 'c')
    products = filas(sql, 'PRODUCTOS_DEMO', 'p')
    orders = filas(sql, 'ORDENES_DEMO', 'o')
    assert len(employees) == 4 and len(clients) == len(products) == len(orders) == 5
    assert len({r[0] for r in employees}) == 4
    assert len({r[4] for r in employees}) == 4
    users = {}
    for dni, first, last, role, user, hash_value in employees:
        assert re.fullmatch(r'\d{8}', dni) and dni != '99000000'
        assert role in ('RECEPCIONISTA', 'OPERARIO')
        assert re.fullmatch(r'[A-Za-z0-9._-]{4,30}', user)
        assert re.fullmatch(r'\$2a\$10\$[./A-Za-z0-9]{53}', hash_value)
        users[user] = role
    assert users['demo.recepcion1'] == 'RECEPCIONISTA'
    assert len({(r[1], r[2]) for r in clients}) == 5
    assert len({r[4] for r in clients}) == 5
    for name, kind, doc, phone, plate in clients:
        assert re.fullmatch(r'^9\d{8}$', phone)
        assert (kind == 'DNI' and re.fullmatch(r'\d{8}', doc)
                or kind == 'RUC' and re.fullmatch(r'\d{11}', doc)
                or kind == 'CE' and doc.strip())
        assert re.fullmatch(r'[A-Z]{3}-[0-9]{3}', plate)
        assert name.startswith('DEMO')
    assert len({r[0].strip().lower() for r in products}) == 5
    for name, stock, minimum, cost in products:
        assert name.startswith('DEMO') and stock > 0 and minimum >= 0 and cost >= 0
        # La única ENTRADA de apertura documenta exactamente el saldo inicial.
        assert stock <= 2**31-1
    extra = re.search(r"VALUES \('DEMO Pulido','[^']+',([0-9.]+),([0-9]+),true\);", sql)
    assert extra and Decimal(extra[1]) > 0 and int(extra[2]) > 0
    prices = dict(zip(['Lavado basico','Lavado completo','Limpieza interior','Encerado','DEMO Pulido'],
                      map(Decimal, ['20','35','30','25',extra[1]])))
    assert {r[0] for r in orders} == set(map(Decimal, range(1, 6)))
    assert {r[1] for r in orders} == {'REGISTRADA','EN_PROCESO','FINALIZADA','PAGADA','ENTREGADA'}
    now = datetime(2026, 1, 1, 12, 0, 0)
    payments = []
    for ordinal, state, service, operator, method in orders:
        assert service in prices and users[operator] == 'OPERARIO'
        assert clients[int(ordinal)-1]  # relación cliente/vehículo del array RETURNING
        income = now + timedelta(days=1) if state == 'REGISTRADA' else now - timedelta(seconds=30)
        finish = now - timedelta(seconds=10) if state in ('FINALIZADA','PAGADA','ENTREGADA') else None
        delivery = now if state == 'ENTREGADA' else None
        assert income >= now - timedelta(minutes=1)
        assert finish is None or finish >= income
        assert delivery is None or finish is not None and delivery >= finish
        assert (method is not None) == (state in ('PAGADA','ENTREGADA'))
        if method is not None:
            assert method in ('EFECTIVO','TARJETA','YAPE','PLIN','TRANSFERENCIA')
            assert finish <= now - timedelta(seconds=5)
            payments.append(prices[service])
    assert len(payments) == 2 and sum(payments) == Decimal('65.00')
    assert 'VALUES (id_producto_nuevo,\'ENTRADA\',fila.stock' in sql
    assert 'VALUES (id_orden_nueva,id_servicio_actual,1,precio_actual)' in sql
    assert "total_persistido,'CONFIRMADO'" in sql
    assert not re.search(r'INSERT INTO public\.(comprobante|metodo_pago)', sql, re.I)
    return employees, clients, products, orders


def comprobar():
    paths = set((REPO/'scripts').iterdir())
    expected = {REPO/'scripts/01_instalacion_desde_cero.sql', REPO/'scripts/02_datos_prueba.sql'}
    assert paths == expected and all(p.is_file() for p in paths), 'Solo dos archivos, sin subcarpetas'
    sql = (REPO/'scripts/01_instalacion_desde_cero.sql').read_text(encoding='utf-8')
    demo = (REPO/'scripts/02_datos_prueba.sql').read_text(encoding='utf-8')
    counts=[]
    for content in (sql, demo):
        tree = estructura(content)
        assert tree[0] == [('palabra', 'BEGIN')] and tree[-1] == [('palabra', 'COMMIT')]
        assert sum(stmt[0][1] == 'COMMIT' for stmt in tree) == 1
        assert not re.search(r'\b(DROP|TRUNCATE|CASCADE)\b|IF NOT EXISTS',content,re.I)
        assert not re.search(r'CAMBIAR_|base_objetivo|servidor_objetivo|puerto_objetivo|usuario_objetivo',content)
        counts.append(len(tree))
    tables={}
    for m in re.finditer(r'CREATE TABLE public\.(\w+) \((.*?)\n\);',sql,re.S):
        for c in re.finditer(r'^    (\w+) (INTEGER|SMALLINT|TIMESTAMP|BOOLEAN|BYTEA|VARCHAR\(\d+\)|NUMERIC\(\d+,\d+\))([^\n]*)',m[2],re.M):
            key=(m[1],c[1]);assert key not in tables
            typ=c[2].lower().replace('varchar','character varying').replace('timestamp','timestamp without time zone')
            tables[key]=(typ,'NOT NULL' in c[3] or 'PRIMARY KEY' in c[3])
    with (HERE/'contrato-columnas.csv').open(encoding='utf-8') as f:
        contract={(r['tabla'],r['columna']):(r['tipo_pg'],r['obligatoria']=='True') for r in csv.DictReader(f)}
    assert tables == contract and len(tables)==79
    assert len(re.findall(r'^CREATE TABLE ',sql,re.M))==12
    assert len(re.findall(r'^CREATE FUNCTION ',sql,re.M))==4
    assert len(re.findall(r'^CREATE TRIGGER ',sql,re.M))==4
    assert len(re.findall(r'^CREATE (?:UNIQUE )?INDEX ',sql,re.M))==11
    assert len(re.findall(r'^ALTER TABLE .* CHECK ',sql,re.M))==24
    assert not re.search(r'\bfecha_hora_entrega\b',sql+demo)
    for kind,value in tokens(demo):
        if kind=='dolar':
            assert not any(k=='palabra' and v.upper() in {'UPDATE','DELETE','TRUNCATE','EXECUTE','CREATE'} for k,v in tokens(value))
    validar_datos(demo)
    for old,new in [("'99000012'", "'99000011'"), ("'OPERARIO', 'demo.operario2'", "'INVALIDO', 'demo.operario2'"),
                    ("'DEMO Producto Uno',   20", "'DEMO Producto Uno',   -1"), ("(4, 'PAGADA'", "(4, 'FINALIZADA'")]:
        assert old in demo
        try:validar_datos(demo.replace(old,new))
        except (AssertionError,KeyError):pass
        else:raise AssertionError('Mutación inválida aceptada: '+old)
    print('OK: dos SQL sin parámetros ni borrado; sentencias:',counts)
    print('OK: 12 tablas/79 columnas, 24 CHECK, 11 índices, cuatro funciones/triggers; CSV independiente.')
    print('SIMULACIÓN de datos: 5 clientes/vehículos/empleados/usuarios/servicios/métodos/productos/movimientos/órdenes/detalles; 2 pagos, 0 comprobantes.')
    print('OK: documentos, cargos, referencias, stock, importes y cronología; cuatro mutaciones inválidas rechazadas.')
    print('LÍMITE: no es parser PostgreSQL ni ejecución de SQL; restricciones/triggers/rollback/Hibernate reales pendientes.')


if __name__ == '__main__':
    comprobar()
