-- Fragmento: cada perfil incluye este bloque, con sus parámetros y transacción.
DO $demo$
DECLARE
 cfg record;
 i integer; j integer; k integer; cli integer; veh integer; emp integer;
 recep integer; oper integer; orden integer; pago_id integer; prod integer;
 clientes integer[] := '{}'; vehiculos integer[] := '{}'; catalogo integer[]; metodos integer[];
 inicio timestamp; fin timestamp; cobro timestamp; objetivo_estado text; monto numeric;
 duracion integer; stock_final integer; hash_actual text; documento_tipo text;
BEGIN
 SELECT * INTO STRICT cfg FROM parametros_demo;
 IF current_database()<>cfg.base_objetivo OR cfg.base_objetivo !~ '(_pruebas|_demo)$' THEN
  RAISE EXCEPTION 'DEMO solo en base objetivo terminada en _pruebas o _demo';
 END IF;
 IF cfg.hash_admin !~ '^\$2[aby]\$(10|11|12|13|14)\$[./A-Za-z0-9]{53}$'
 OR cfg.hash_recepcion !~ '^\$2[aby]\$(10|11|12|13|14)\$[./A-Za-z0-9]{53}$'
 OR cfg.hash_operario !~ '^\$2[aby]\$(10|11|12|13|14)\$[./A-Za-z0-9]{53}$' THEN
  RAISE EXCEPTION 'Configurar tres hashes BCrypt nuevos de credenciales DEMO, sin texto plano ni hashes reales';
 END IF;
 IF EXISTS(SELECT 1 FROM public.cliente) OR EXISTS(SELECT 1 FROM public.empleado)
 OR EXISTS(SELECT 1 FROM public.usuario) OR EXISTS(SELECT 1 FROM public.vehiculo)
 OR EXISTS(SELECT 1 FROM public.orden_atencion) OR EXISTS(SELECT 1 FROM public.detalle_orden)
 OR EXISTS(SELECT 1 FROM public.pago) OR EXISTS(SELECT 1 FROM public.comprobante)
 OR EXISTS(SELECT 1 FROM public.producto) OR EXISTS(SELECT 1 FROM public.movimiento_inventario) THEN
  RAISE EXCEPTION 'Perfil independiente: exige tablas operativas vacías; no borra ni mezcla datos';
 END IF;
 SELECT array_agg(id_servicio ORDER BY nombre) INTO catalogo FROM public.servicio
 WHERE nombre IN ('Lavado basico','Lavado completo','Limpieza interior','Encerado')
 AND activo AND duracion_estimada_minutos>0;
 SELECT array_agg(id_metodo ORDER BY nombre) INTO metodos FROM public.metodo_pago;
 IF cardinality(catalogo) IS DISTINCT FROM 4 OR COALESCE(cardinality(metodos),0)=0 THEN
  RAISE EXCEPTION 'Cargar 02_datos_catalogos antes del perfil';
 END IF;

 FOR i IN 1..3 LOOP
  INSERT INTO public.empleado(dni,nombres,apellidos,cargo,activo)
  VALUES(lpad(i::text,8,'0'),'DEMO',CASE i WHEN 1 THEN 'Administrador' WHEN 2 THEN 'Recepcionista' ELSE 'Operario' END,
   CASE i WHEN 1 THEN 'ADMINISTRADOR' WHEN 2 THEN 'RECEPCIONISTA' ELSE 'OPERARIO' END,true)
  RETURNING id_empleado INTO emp;
  IF i=2 THEN recep:=emp; ELSIF i=3 THEN oper:=emp; END IF;
  hash_actual:=CASE i WHEN 1 THEN cfg.hash_admin WHEN 2 THEN cfg.hash_recepcion ELSE cfg.hash_operario END;
  INSERT INTO public.usuario(id_empleado,nombre_usuario,clave_hash,activo,fecha_creacion)
  VALUES(emp,CASE i WHEN 1 THEN 'demo.admin' WHEN 2 THEN 'demo.recepcion' ELSE 'demo.operario' END,
         hash_actual,true,localtimestamp);
 END LOOP;

 FOR i IN 1..cfg.clientes LOOP
  documento_tipo := CASE WHEN i%3=0 THEN 'RUC' WHEN i%3=1 THEN 'DNI' ELSE 'CE' END;
  INSERT INTO public.cliente(nombre_razon,tipo_documento,nro_documento,telefono,correo)
  VALUES('[DEMO V4.6 '||cfg.perfil||'] Cliente '||i,documento_tipo,
    CASE documento_tipo WHEN 'RUC' THEN '20'||lpad(i::text,9,'0')
      WHEN 'DNI' THEN lpad((10000+i)::text,8,'0') ELSE 'DEMO'||i END,
    '9'||lpad(i::text,8,'0'),'demo.'||i||'@example.invalid') RETURNING id_cliente INTO cli;
  clientes:=array_append(clientes,cli);
  INSERT INTO public.vehiculo(id_cliente,placa,marca,modelo,color,tipo_vehiculo)
  VALUES(cli,'D'||chr(65+((i-1)/26000)%26)||chr(65+((i-1)/1000)%26)||'-'||lpad(((i-1)%1000)::text,3,'0'),
    'DEMO','Modelo '||(i%4),'Color DEMO','SEDAN') RETURNING id_vehiculo INTO veh;
  vehiculos:=array_append(vehiculos,veh);
 END LOOP;

 FOR i IN 1..cfg.ordenes LOOP
  k:=1+(i-1)%cfg.clientes;
  objetivo_estado:=(ARRAY['REGISTRADA','EN_PROCESO','FINALIZADA','PAGADA','ENTREGADA'])[1+(i-1)%5];
  inicio:=CASE objetivo_estado
    WHEN 'REGISTRADA' THEN localtimestamp + make_interval(days=>1+i%7)
    WHEN 'EN_PROCESO' THEN localtimestamp - make_interval(mins=>10+i%90)
    ELSE localtimestamp - make_interval(days=>((i/5)*17)%cfg.dias, hours=>3+i%5) END;
  -- El trigger exige INSERT con fecha actual. Todas las asignaciones se validan.
  INSERT INTO public.orden_atencion(id_cliente,id_vehiculo,id_recepcionista,id_operario,
     fecha_hora_ingreso,estado,observaciones,total)
  VALUES(clientes[k],vehiculos[k],recep,oper,localtimestamp,'REGISTRADA',
     '[DEMO V4.6 '||cfg.perfil||'] Orden '||i,0) RETURNING id_orden INTO orden;
  FOR j IN 0..(1+i%2) LOOP
   INSERT INTO public.detalle_orden(id_orden,id_servicio,cantidad,precio_aplicado)
   SELECT orden,id_servicio,1,precio_base FROM public.servicio
   WHERE id_servicio=catalogo[1+(i+j)%4];
  END LOOP;
  SELECT sum(s.duracion_estimada_minutos) INTO duracion FROM public.detalle_orden d
   JOIN public.servicio s USING(id_servicio) WHERE d.id_orden=orden;
  fin:=CASE WHEN objetivo_estado IN ('FINALIZADA','PAGADA','ENTREGADA') THEN inicio+interval '2 hours' END;
  -- Historia sintética explícita en UPDATE, permitido por la política INSERT-only existente.
  UPDATE public.orden_atencion SET fecha_hora_ingreso=inicio,
    fecha_hora_entrega_estimada=inicio+make_interval(mins=>duracion),fecha_hora_finalizacion=fin,
    estado=CASE WHEN fin IS NULL THEN objetivo_estado ELSE 'FINALIZADA' END WHERE id_orden=orden;
  SELECT total INTO monto FROM public.orden_atencion WHERE id_orden=orden;
  IF objetivo_estado IN ('PAGADA','ENTREGADA') OR (objetivo_estado='FINALIZADA' AND i%2=0) THEN
   cobro:=fin+interval '10 minutes';
   INSERT INTO public.pago(id_orden,id_metodo,fecha_hora,monto,estado_pago,nro_operacion)
   VALUES(orden,metodos[1+i%cardinality(metodos)],cobro,monto,
     CASE WHEN objetivo_estado='FINALIZADA' THEN 'PENDIENTE' ELSE 'CONFIRMADO' END,'DEMO-'||i)
   RETURNING id_pago INTO pago_id;
   IF objetivo_estado IN ('PAGADA','ENTREGADA') THEN
    UPDATE public.orden_atencion SET estado=objetivo_estado,
      fecha_hora_entrega_real=CASE WHEN objetivo_estado='ENTREGADA' THEN cobro+interval '10 minutes' END
    WHERE id_orden=orden;
    SELECT tipo_documento INTO documento_tipo FROM public.cliente WHERE id_cliente=clientes[k];
    INSERT INTO public.comprobante(id_pago,tipo,serie,numero,fecha_emision,monto_total)
    VALUES(pago_id,CASE WHEN documento_tipo='RUC' THEN 'FACTURA' ELSE 'BOLETA' END,
      CASE WHEN documento_tipo='RUC' THEN 'FI01' ELSE 'BI01' END,pago_id,cobro,monto);
   END IF;
  END IF;
 END LOOP;

 FOR i IN 1..cfg.productos LOOP
  stock_final := CASE i%3 WHEN 0 THEN 0 WHEN 1 THEN 3 ELSE 20 END;
  INSERT INTO public.producto(nombre,categoria,stock,minimo,costo,proveedor)
  VALUES('[DEMO V4.6 '||cfg.perfil||'] Producto '||i,'DEMO Categoria '||(i%4),0,5,
         10+i%30,'DEMO Proveedor') RETURNING id_producto INTO prod;
  INSERT INTO public.movimiento_inventario(id_producto,tipo,cantidad,motivo,fecha_hora) VALUES
   (prod,'ENTRADA',30,'DEMO Apertura desde cero',localtimestamp-interval '4 days'),
   (prod,'SALIDA',5,'DEMO Consumo',localtimestamp-interval '3 days'),
   (prod,'AJUSTE',greatest(stock_final,1),'DEMO Conteo físico absoluto',localtimestamp-interval '2 days');
  IF stock_final=0 THEN
   INSERT INTO public.movimiento_inventario(id_producto,tipo,cantidad,motivo,fecha_hora)
   VALUES(prod,'SALIDA',1,'DEMO Consumo final',localtimestamp-interval '1 day');
  END IF;
  -- Igual que ProductoService: stock y movimiento son escritos por el mismo flujo.
  UPDATE public.producto SET stock=stock_final WHERE id_producto=prod;
 END LOOP;
END;
$demo$;
