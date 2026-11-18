> ANTECEDENTE HISTÓRICO de la primera propuesta 7D.2, sustituida por el despliegue académico.
> No es una ruta operativa vigente. Se conservan resultados y decisiones anteriores; consultar README.md actual.

# Matriz presentada antes de editar — 18/11/2026

La matriz de objetos se entregó en el chat antes de crear las pruebas o el instalador.
Esta versión la preserva y amplía con el contrato de 79 columnas en
[contrato-columnas.csv](contrato-columnas.csv). Se revisaron las 12 entidades reales,
DetalleOrdenId, sus enums y las relaciones. No se consultó una base desplegada.

| Objeto | Entidad/funcionalidad | Definición V4.6 | Diferencia 7B.3 o posterior | Definición canónica | Verificación |
|---|---|---|---|---|---|
| cliente | Cliente, Atención | PK integer identity ALWAYS; UQ documento compuesto; teléfono obligatorio; CHECK documento/teléfono | Validaciones de guardado Java 7C.4; sin nueva columna | Mismos seis campos, tipos y reglas | Anotaciones JPA, CSV, columnas/claves/CHECK del verificador |
| vehiculo | Vehiculo, órdenes | PK identity ALWAYS; FK cliente; UQ placa; índice cliente | Sin delta SQL | Mismos siete campos y relaciones | JPA, CSV, FK/UQ e índice |
| empleado | Empleado, actor y asignaciones | PK identity ALWAYS; DNI único; cargo y activo obligatorios | Máscaras/validación 7C.1 y 7C.4; sin delta SQL | Mismos seis campos y CHECK; cero semillas de personas | JPA, enums, claves/CHECK |
| usuario | Usuario, login | PK identity ALWAYS; FK/UQ empleado, UQ nombre; hash varchar(255); fechas | Sin delta SQL | Mismos siete campos y default de creación; cero cuentas | JPA, tipos, claves/defaults |
| servicio | Servicio, estimaciones | PK identity ALWAYS; nombre único; numeric(10,2); duración integer positiva | Sin delta SQL | Mismos seis campos y cuatro filas iniciales | JPA, CHECK y datos exactos de catálogo |
| metodo_pago | MetodoPago, Finanzas | PK identity ALWAYS; nombre único varchar(20) | Sin delta SQL | Mismos dos campos y cinco métodos | JPA, UQ y nombres |
| orden_atencion | OrdenAtencion | PK identity ALWAYS; cuatro FK; ingreso obligatorio; tres fechas nullable; estado varchar(15); total numeric(10,2); tres CHECK temporales | 7D.1 prepara retirada condicional de antigua solo en bases existentes | Mismos doce campos; TIMESTAMP sin zona; no existe fecha_hora_entrega ni ck_orden_fechas | JPA refleja exactamente cuatro LocalDateTime, CSV y metadatos; 7D.1 |
| detalle_orden | DetalleOrden + DetalleOrdenId | PK orden/servicio; dos FK; cantidad smallint; precio numeric(10,2); subtotal numeric(12,2) GENERATED STORED | Sin delta SQL | Mismos cinco campos; ON DELETE CASCADE únicamente al detalle de una orden borrada | JPA/MapsId, expresión, PK/FK y acción de borrado |
| pago | Pago | PK identity ALWAYS; FK/UQ orden; FK método; monto positivo; tres estados | 7C.3 es ciclo de vida UI | Mismos siete campos; pago completo sigue en servicio | JPA, claves/CHECK y regresión de pago |
| comprobante | Comprobante, histórico y Word | PK identity ALWAYS; FK/UQ pago; UQ tipo/serie/número; número e importe positivos | 7B.3 agrega byte[] con columnDefinition bytea, updatable=false y callback para emisiones nuevas | Ocho campos: instantanea BYTEA nullable, sin default; ninguna reconstrucción ni ALTER posterior | JPA, CSV, columna nullable/default vacío, regresión 7B.3 |
| producto | Producto, stock | PK identity BY DEFAULT; stock/mínimo integer >=0; costo numeric(12,2)>=0; índice único normalizado | Bloqueo del servicio y límites de guardado posteriores | Mismos siete campos; índice lower(btrim(nombre)); sin productos demo | JPA, CHECK/índice y pruebas de stock con mocks |
| movimiento_inventario | MovimientoInventario | PK identity BY DEFAULT; FK producto; cantidad integer positiva; tipo uppercase; índice producto | Sin delta SQL | Mismos seis campos; sin trigger de stock adicional | JPA, enum/CHECK/FK e índice |
| Índices de consulta | Repositorios | Diez simples + uno único normalizado | Sin delta | Conservar once explícitos, aparte de índices de PK/UQ | Nombre, tabla, expresión, btree, unicidad, disponibilidad y ausencia de filtro |
| fn_validar_roles_orden / trg_orden_valida | Asignación en Atención | INSERT valida empleados activos; UPDATE solo las asignaciones cambiadas | Preserva asignación histórica | Cuerpo/eventos iguales, creación nueva sin OR REPLACE | Comparación estática con V4.6; prosrc, atributos y evento en verificador |
| fn_validar_fecha_ingreso_orden / trg_orden_validar_ingreso | Fecha de ingreso | INSERT, margen de un minuto | Sin delta | Misma política | Cuerpo y trigger BEFORE INSERT ROW |
| fn_recalcular_total_orden / trg_detalle_total | Totales | INSERT/UPDATE/DELETE; locks de ambos padres ordenados y SUM tras adquirirlos | Sin delta | Cuerpo idéntico | prosrc, evento AFTER ROW; concurrencia real pendiente |
| fn_validar_comprobante / trg_comprobante_valida | Finanzas | Pago confirmado, detalle no vacío e importes completos; FACTURA exige RUC válido | Instantánea nueva se controla también en callback JPA; SQL permite legados NULL | Cuerpo idéntico; no crea secuencia MAX+1 ni tablas SUNAT | prosrc, evento BEFORE INSERT/UPDATE y regresión |
| Guardas y transacción | Instalación | Base configurada y public vacío | Consolidación 7D.2 | Base/IP/puerto/usuario/autorización; public existente vacío; sin esquemas extra, extensiones extra o event triggers activos; BEGIN/COMMIT únicos | Barreras estáticas; rechazo/rollback real pendiente |

## Diferencias reales y límites

El histórico tiene 12 tablas pero no equivale a V4.6: conserva fecha antigua y su
CHECK, teléfono nullable, no tiene duración ni las tres fechas nuevas; sus
movimientos usan inicialmente Entrada/Salida/Ajuste y mezcla modificaciones/semillas.
Sí recibió instantanea en 7B.3. Sus triggers originales difieren en roles, locks,
importe/RUC y manejo de detalle. No se toma como base del instalador nuevo.

V4.6 tiene 78 columnas correctas para su etapa. El delta de columnas a la versión
actual es exactamente instantanea, por lo que el canónico tiene 79. Se conservan
literalmente sus definiciones de columnas (salvo la nueva), 24 CHECK, once índices,
cuerpos de cuatro funciones y eventos de cuatro triggers. Se integran las nueve
filas de catálogo de su archivo 02; se retiran del **archivo nuevo** los DROP TRIGGER
y OR REPLACE porque la guarda exige que ningún objeto previo exista.

La numeración vigente sigue en ComprobanteService: BI01/FI01 y número igual al ID
de pago; ambas unicidades siguen en SQL. No se inventa una secuencia tributaria.
La autorización del actor sigue en AccesoService/servicios; el trigger valida la
asignación, no sustituye la autorización. No se añaden transiciones de estado SQL.

El CSV fue preparado a partir del contrato revisado V4.6 más el delta 7B.3 y se
contrasta independientemente con las anotaciones Java por reflexión. No demuestra
equivalencia semántica PostgreSQL: la aceptación requiere ejecutar y comparar
metadatos, expresiones, comportamiento e Hibernate validate en una base autorizada.
