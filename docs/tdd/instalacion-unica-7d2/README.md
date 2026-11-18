# 7D.2 — Despliegue académico con dos SQL

## Resultado vigente

Requisitos sustituidos expresamente por el usuario el 18/11/2026, America/Lima.
Rama obligatoria `chore/instalacion-unica-7d2`, HEAD
`a3e1b60f12cca6afda961cd7d6af218a34326439`, sin otra rama, commit ni push.
Se respetaron los cambios de la primera propuesta presentes al comenzar; sus
resultados se conservan como antecedentes, no como instrucciones operativas.

`scripts/` contiene exactamente dos archivos y ningún subdirectorio, oculto o generador:

1. [01_instalacion_desde_cero.sql](../../../scripts/01_instalacion_desde_cero.sql):
   12 tablas vigentes, catálogos, funciones/triggers/índices y admin académico.
2. [02_datos_prueba.sql](../../../scripts/02_datos_prueba.sql): carga opcional de
   datos sintéticos, una sola vez después del primero.

Ambos se ejecutan completos en Query Tool de pgAdmin sin cambiar su contenido.
No hay variables de conexión o autorización ni marcadores por rellenar. Cada uno
tiene BEGIN/COMMIT; no incluye DROP, TRUNCATE, CASCADE, IF NOT EXISTS ni sobrescritura
de objetos. El primer CREATE TABLE falla si ya existe: una instalación anterior
no se repara ni se oculta. No se modificó Java de producción, FXML ni el login.

**No se ejecutó SQL contra ninguna base, ni se conectó la aplicación a PostgreSQL,
ni se borraron/modificaron bases existentes. La aceptación real sigue pendiente.**

## Auditoría y sustitución de dependencias

Se comprobaron rama, HEAD, estado, AGENTS.md, 12 entidades JPA, clave embebida,
SecurityConfig, servicios de Empleados/Atención/Finanzas y las referencias de tests
y herramientas. No existía README principal: se creó [README.md](../../../README.md)
con la sección «Instalación de la base de datos con pgAdmin».

InstalacionUnicaTest leía histórico, V4.6, migración 7B.3 y verificador independiente;
EsquemaFechaEntregaTest leía V4.6 y propuestas 7D.1. Se sustituyeron esas dependencias
por los dos SQL actuales y expectativas de esquema conservadas como hashes en
`src/test/resources/schema/contrato-v46.properties`, no como otro instalador.
El auditor Python de desarrollo ahora revisa solo los dos archivos y el CSV JPA;
no es requisito de instalación, no conecta a PostgreSQL y no genera SQL.

Se retiraron **41 archivos versionados** mediante Git, identificados exactamente
en [archivos-retirados.md](archivos-retirados.md): histórico inicial, duración V4.5,
paquetes V4.6/7B.3/7D.1, migraciones, demos, fragmentos, verificadores, generadores
y el README de scripts. También se eliminó el verificador SQL no versionado de
la primera propuesta. El índice se dejó sin staging después de la retirada.

Los informes V4.6 se preservaron en `antecedentes-v46/` sin copiar sus SQL ni
generadores; sus resultados no se reescribieron. Los README históricos que citan
rutas retiradas tienen aviso y referencias de recuperación `git show a3e1b60:RUTA`.
La [primera propuesta 7D.2](antecedente-inicial.md) permanece marcada como superada.

**Se pierde la ruta automatizada de actualización para bases antiguas.** Los dos
archivos no actualizan instalaciones existentes. El historial Git conserva los
antecedentes; no se documentan como alternativas vigentes. La reconstrucción de
bases del equipo queda para una decisión posterior: no se hizo limpieza de bases.

## Contrato del esquema y comparación final

La [comparación por objeto](comparacion-esquema.md) documenta los 55 contratos
contrastados frente a V4.6: doce cuerpos de tabla, 24 CHECK, once índices, cuatro
funciones y cuatro triggers, además del contraste independiente JPA por reflexión.

Se conservan 79 columnas actuales, tipos/longitudes/precisiones, NOT NULL,
12 PK, diez UNIQUE, doce FK, 24 CHECK y once índices explícitos adicionales a los
de claves. `detalle_orden.subtotal` sigue siendo GENERATED STORED. Se preservan
stock no negativo, cantidad positiva, enums, importes, unicidades de pago y
comprobante y el índice único `lower(btrim(nombre))`.

Atención mantiene exclusivamente `fecha_hora_ingreso`, `fecha_hora_entrega_estimada`,
`fecha_hora_finalizacion` y `fecha_hora_entrega_real`, TIMESTAMP sin zona, con las
tres relaciones temporales actuales. No se crea `fecha_hora_entrega` antigua.
7B.3 permanece integrado en CREATE TABLE comprobante: `instantanea BYTEA` nullable
sin default ni reconstrucción histórica. La numeración de aplicación BI01/FI01
y número derivado del ID de pago permanece sin cambios.

Único cambio de acción referencial: se retira ON DELETE CASCADE de la FK
detalle→orden para cumplir la prohibición expresa de borrado automático. La FK
permanece con NO ACTION predeterminado; borrar una orden con detalles se rechaza.
No se pierde una restricción: se hace más conservadora la acción de borrado.
AtencionService edita borrando/reponiendo detalles explícitamente y no ofrece
borrado de órdenes. No se añaden triggers que borren registros.

| Función conservada | Trigger conservado | Protección |
|---|---|---|
| fn_validar_roles_orden | trg_orden_valida | Roles/actividad al insertar o reasignar, conserva asignación histórica |
| fn_validar_fecha_ingreso_orden | trg_orden_validar_ingreso | Ingreso en INSERT, margen de un minuto |
| fn_recalcular_total_orden | trg_detalle_total | SUM de detalles tras INSERT/UPDATE/DELETE, bloqueo de padres ordenado |
| fn_validar_comprobante | trg_comprobante_valida | Pago confirmado, detalle/importe completo y FACTURA con RUC válido |

No se elimina ninguna función, trigger, índice o CHECK vigente por reducir líneas.
No se añade trigger de stock: el servicio escribe saldo e historial en su transacción.
Las restricciones del esquema no sustituyen autorización, pagos completos y
transiciones verificadas por los servicios Java.

## Cuenta inicial y catálogos

Primer SQL: empleado sintético `99000000`, ADMINISTRADOR activo, usuario `admin`
activo con contraseña académica **admin1234**. CTE `alta_admin` obtiene el ID por
RETURNING: no asume id_empleado=1. `clave_hash` contiene BCrypt, nunca la contraseña
en texto plano. Los cinco hashes (admin y cuatro cuentas demo) se generaron con
`new SecurityConfig().passwordEncoder()` sin iniciar Spring ni usar un datasource.
JUnit utiliza el mismo PasswordEncoder real y comprueba matches para cada hash
extraído del SQL; también rechaza una contraseña incorrecta para admin.

Catálogos iniciales exactos, sin cambios de precio/duración:

| Servicio | Precio | Minutos |
|---|---:|---:|
| Lavado basico | 20.00 | 30 |
| Lavado completo | 35.00 | 60 |
| Limpieza interior | 30.00 | 45 |
| Encerado | 25.00 | 40 |

Métodos: EFECTIVO, TARJETA, YAPE, PLIN, TRANSFERENCIA. No se insertan clientes,
vehículos, órdenes, pagos, comprobantes, productos ni movimientos en el primero.

**Credenciales exclusivamente académicas. NO desplegar en una red operativa del
negocio con admin1234 ni demo1234.** Empleados → seleccionar empleado → Editar →
contraseña de la cuenta → Guardar permite sustituirla con BCrypt real. Vacío en
edición conserva el hash. No hay cambio obligatorio en el primer login ni una
garantía de seguridad para producción por instalar estos SQL.

## Datos opcionales y conteos esperados

Conteos después de ejecutar cada archivo completo, antes de crear datos por UI:

| Tabla | Base 01 | Añade 02 | Total |
|---|---:|---:|---:|
| cliente | 0 | 5 | 5 |
| vehiculo | 0 | 5 | 5 |
| empleado | 1 | 4 | 5 |
| usuario | 1 | 4 | 5 |
| servicio | 4 | 1 | 5 |
| metodo_pago | 5 | 0 | 5 |
| orden_atencion | 0 | 5 | 5 |
| detalle_orden | 0 | 5 | 5 |
| pago | 0 | 2 | 2 |
| comprobante | 0 | 0 | 0 |
| producto | 0 | 5 | 5 |
| movimiento_inventario | 0 | 5 | 5 |

Las cuentas demo.recepcion1/2 y demo.operario1/2 tienen contraseña **demo1234** y
cargos activos apropiados. No se alteran admin, los cuatro servicios iniciales ni
los cinco métodos. Se añade únicamente DEMO Pulido a servicios. Documentos,
nombres y placas se identifican como sintéticos; el RUC solo satisface el formato,
no representa una identidad validada por SUNAT.

Cada producto tiene una ENTRADA de apertura igual al stock (20/8/2/15/4); hay
productos por debajo del mínimo. No se duplica el stock por trigger. Las cinco
órdenes cubren REGISTRADA, EN_PROCESO, FINALIZADA, PAGADA y ENTREGADA, con un detalle
por orden y precios recargados del catálogo. Total de órdenes: 20/35/30/25/40;
dos pagos CONFIRMADO por 25 y 40, suma 65. La FINALIZADA queda sin pago para probar
el cobro normal. Los dos pagos existentes permiten probar emisión de comprobantes.

Las cerradas son ejemplos sintéticos rápidos: ingreso 30 segundos antes del inicio
de transacción, finalización diez segundos antes, pago cinco segundos antes y
entrega en el instante de transacción solo para ENTREGADA. No se afirma duración
real de servicio ni se manipula historia previa. El trigger usa CURRENT_TIMESTAMP
de la misma transacción, por lo que el ingreso cumple el margen de un minuto.
La estimación se calcula con la duración positiva del catálogo y puede ser posterior
a una finalización temprana. REGISTRADA tiene ingreso futuro; estados abiertos no
tienen finalización/entrega/pago.

No se inserta ningún comprobante ni instantánea falsa: generarlos desde Finanzas
mediante Java para probar 7B.3. IDs reales proceden de RETURNING y consultas por
nombres únicos. Los ordinales 1–5 indexan arrays locales, no IDs presupuestos.
La carga usa solo INSERT, sin actualizar filas anteriores ni desactivar triggers.
Una repetición colisiona con UNIQUE de DEMO Pulido y revierte la transacción.

## TDD y regresión sin base de datos

Evidencia nueva separada de los resultados anteriores:
[evidencia-simplificacion.txt](evidencia-simplificacion.txt).

- RED: InstalacionAcademicaTest antes de cambiar SQL, 8 pruebas, 7 fallos,
  0 errores/omisiones; el catálogo ya cumplía. Detecta variables, falta de admin/
  hash/datos, múltiples rutas y verificador adicional.
- GREEN: InstalacionAcademicaTest + InstalacionUnicaTest + EsquemaFechaEntregaTest,
  **16 pruebas aprobadas**, sin fallos/errores/omisiones. Incluye matches real,
  79 columnas JPA, PK/FK/UNIQUE, los 55 contratos V4.6 con deltas explícitos,
  fechas, dos archivos y ausencia de operaciones destructivas.
- REFACTOR: dependencias retiradas, README principal y documentación simplificados,
  informes preservados, comprobación estática de fixtures y regresión amplia.
  Cierre focal: **17 pruebas aprobadas**, sin errores ni omisiones. Regresión amplia:
  **846 pruebas aprobadas**, sin fallos, errores ni omisiones. Comandos/resultados
  finales en la evidencia nueva.

JDK 21.0.12.1 Temurin y Maven Wrapper 3.9.16, offline con dependencias existentes.
Compilación/empaquetado satisfactorios. La regresión selecciona *Test y cuatro
JarIT de Empleados/Pago/Finanzas, con gatrix.testJar y gatrix.resourceJar y Mockito
como agente. Incluye 7B, 7C, Atención, stock con mocks, pagos, empleados, permisos,
Word y carga FXML/CSS/imágenes desde el JAR con fábrica Spring.

Se excluyen SistemaGatrixApplicationTests y las IT PostgreSQL porque requieren
datasource/escrituras. No se usa ninguna base del equipo. Las capturas que genera
la suite se respaldan previamente y se restituyen comprobando SHA-256.

verificar_estatico.py es solo herramienta de desarrollo sin drivers/dependencias
adicionales. Comprueba estructura léxica, conteos, CSV y simula reglas sobre las
tuplas reales de fixtures; rechaza documentos/roles/stock/estado mutados. No es un
parser PostgreSQL ni demuestra instalación, constraints, resolución SQL, ejecución
de triggers, bloqueos o rollback. No hay tercer SQL ni verificador de tablas que
deba ejecutar el compañero/docente. No se instalaron herramientas adicionales.

## Aceptación manual en pgAdmin — preparada, no ejecutada

El tutorial operativo está en el [README principal](../../../README.md#instalación-de-la-base-de-datos-con-pgadmin).
Sin psql, sin edición de IP/puerto/autorización dentro de SQL:

1. Abrir pgAdmin y crear una base NUEVA y vacía, por ejemplo gatrix_demo, en un
   servidor permitido. No limpiar, renombrar ni modificar bases de prueba existentes.
2. Seleccionar esa base → Query Tool → abrir 01 → ejecutar TODO. Exigir finalización
   sin errores y transacción confirmada; no ejecutar selecciones ni completar a mano.
3. Refrescar public/Tables: doce tablas. Revisar con View/Edit Data los cuatro
   servicios, cinco métodos, empleado/admin activos y tablas operativas vacías.
   En Properties/Columns comprobar las cuatro fechas y bytea nullable; no debe
   existir la columna antigua. Revisar constraints, índices, funciones y triggers
   desde las propiedades del esquema, sin un archivo SQL adicional.
4. Configurar Spring Boot por archivo application-dev.properties local ignorado
   por Git (copiado de .example) o variables de entorno, según el tutorial. Usuario
   de PostgreSQL y usuario admin de Gatrix son distintos. Mantener ddl-auto=validate.
   No guardar contraseñas reales en .example, SQL, logs o Git.
5. Arrancar Gatrix con JDK 21 y Wrapper, comprobar Hibernate validate y login
   admin/admin1234. Cambiar contraseña desde Empleados si se desea continuar con
   una clave privada; no se exige cambiarla para un ensayo académico desechable.
6. Opcionalmente ejecutar TODO 02 una sola vez antes de introducir datos propios.
   Refrescar y cotejar conteos de la tabla anterior. Login de recepción permite
   Dashboard/Atención/Finanzas y operario Dashboard/Almacén; admin todos los módulos.
7. Cobrar la FINALIZADA por 30, finalizar la EN_PROCESO, revisar la programada,
   entregar la PAGADA una sola vez. Comprobar las cuatro fechas y rechazo de
   entrega sin pago/finalización. Probar entradas, salidas, ajuste y edición de
   catálogo conservando stock; comprobar historial y duplicados normalizados.
8. Desde Finanzas emitir BOLETA/FACTURA de pagos de prueba (FACTURA solo con RUC
   de once dígitos). Comprobar que comprobante pasa de vacío a una fila por emisión
   con instantánea no nula y reexportación fiel. No sembrar cabeceras sin histórico.
9. En ese mismo entorno desechable, tras registrar conteos/valores, una segunda
   ejecución completa de 01 debe fallar por tabla existente y 02 por UNIQUE.
   Si Query Tool queda en transacción abortada, ROLLBACK; verificar que los datos
   anteriores permanecen y que no se confirmó una instalación parcial.
10. Registrar versiones, HEAD, pasos, resultados e identidad de la base de ensayo
    sin credenciales. Locks/concurrencia, rollback real y rechazo de restricciones
    requieren ensayos PostgreSQL autorizados; no están acreditados por los tests locales.

## Estado de entrega

Los dos SQL y los tests quedan preparados para revisión manual. No hubo cambios
en entidades/servicios/controladores de producción ni configuración privada.
El detalle de archivos retirados y sus consumidores está en archivos-retirados.md;
la comparación de estructuras en comparacion-esquema.md y los comandos/resultados
reales en evidencia-simplificacion.txt. Misma rama y HEAD, sin staging, commit ni push.
