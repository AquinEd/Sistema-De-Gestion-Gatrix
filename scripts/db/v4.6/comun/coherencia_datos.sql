-- Fragmento de solo lectura: falla explícitamente; no repara ni recalcula historia.
DO $datos$
BEGIN
 IF EXISTS(SELECT 1 FROM public.producto GROUP BY lower(btrim(nombre)) HAVING count(*)>1) THEN
  RAISE EXCEPTION 'Productos duplicados normalizados: resolver con autorización, sin borrar movimientos';
 END IF;
 IF EXISTS(SELECT 1 FROM public.orden_atencion o WHERE total IS DISTINCT FROM
    COALESCE((SELECT SUM(d.subtotal) FROM public.detalle_orden d WHERE d.id_orden=o.id_orden),0)) THEN
  RAISE EXCEPTION 'Total de orden no coincide con detalles; revisar precios históricos/pagos, no corregir automáticamente';
 END IF;
 IF EXISTS(SELECT 1 FROM public.detalle_orden WHERE subtotal IS DISTINCT FROM cantidad::numeric*precio_aplicado) THEN
  RAISE EXCEPTION 'Subtotal generado incompatible con cantidad por precio';
 END IF;
 IF EXISTS(SELECT 1 FROM public.orden_atencion WHERE
   (estado IN ('FINALIZADA','PAGADA','ENTREGADA') AND fecha_hora_finalizacion IS NULL)
   OR (estado='ENTREGADA' AND fecha_hora_entrega_real IS NULL)
   OR (estado<>'ENTREGADA' AND fecha_hora_entrega_real IS NOT NULL)
   OR (estado IN ('REGISTRADA','EN_PROCESO') AND fecha_hora_finalizacion IS NOT NULL)) THEN
  RAISE EXCEPTION 'Estado y fechas históricas incompletos/incoherentes; requiere evidencia y decisión explícita';
 END IF;
 IF EXISTS(SELECT 1 FROM public.orden_atencion o WHERE estado IN ('PAGADA','ENTREGADA') AND NOT EXISTS(
   SELECT 1 FROM public.pago p WHERE p.id_orden=o.id_orden AND p.estado_pago='CONFIRMADO' AND p.monto=o.total)) THEN
  RAISE EXCEPTION 'Orden pagada/entregada sin pago completo confirmado';
 END IF;
 IF EXISTS(SELECT 1 FROM public.pago p JOIN public.orden_atencion o USING(id_orden)
   WHERE p.monto<>o.total OR o.fecha_hora_finalizacion IS NULL
    OR (p.estado_pago='CONFIRMADO' AND o.estado NOT IN ('PAGADA','ENTREGADA'))
    OR (p.estado_pago<>'CONFIRMADO' AND o.estado<>'FINALIZADA')
    OR p.fecha_hora<o.fecha_hora_finalizacion) THEN
  RAISE EXCEPTION 'Pago incompatible con importe/estado/finalización; no se cambia automáticamente';
 END IF;
 IF EXISTS(SELECT 1 FROM public.comprobante co JOIN public.pago p USING(id_pago)
   JOIN public.orden_atencion o USING(id_orden) JOIN public.cliente c USING(id_cliente)
   WHERE p.estado_pago<>'CONFIRMADO' OR co.monto_total<>p.monto
    OR co.fecha_emision<p.fecha_hora
    OR (co.tipo='FACTURA' AND (c.tipo_documento<>'RUC' OR c.nro_documento !~ '^[0-9]{11}$'))) THEN
  RAISE EXCEPTION 'Comprobante incompatible con pago/documento/fecha';
 END IF;
END;
$datos$;
