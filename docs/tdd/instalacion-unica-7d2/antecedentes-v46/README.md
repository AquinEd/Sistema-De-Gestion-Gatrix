> EVIDENCIA HISTÓRICA V4.6. Rutas SQL retiradas; recuperables en Git a3e1b60. No seguir como instalación actual.

# PostgreSQL V4.6 — paquete para revisión

> **Ruta histórica conservada desde 7D.2.** Para una instalación nueva usar únicamente
> [01_instalacion_desde_cero.sql](../../../../scripts/01_instalacion_desde_cero.sql), que integra esquema,
> catálogos e instantánea 7B.3 en una transacción. Consultar scripts/README.md (antecedente: `git show a3e1b60:scripts/README.md`)
> y la [aceptación 7D.2](../README.md).
> La secuencia de instalación y las demos descritas debajo se conservan como documentación
> histórica, no como otra ruta operativa actual. La ruta de **migraciones** continúa disponible
> para orígenes compatibles y autorizados. No ejecutar los generadores: sobrescriben estos
> artefactos, aún dependen del histórico y su verificador no cubre el JPA posterior a 7B.3.

Preparado el 26/10/2026 para `integration/modulos-v4`. **No se ejecutó SQL ni se abrió una conexión a PostgreSQL.** Solo se crearon archivos en este directorio y se realizó análisis estático. No se modificaron Java, FXML, CSS, propiedades, scripts históricos ni credenciales. No hay commit ni push.

El paquete contiene dos rutas excluyentes: instalación sobre `public` vacío, o migración de una base que conserve la estructura histórica conocida (posiblemente con las cuatro columnas V4.5 ya añadidas). No es un reparador universal de cualquier esquema.

## Antes de ejecutar cualquier archivo

- Revisar DISCREPANCIAS.md (antecedente: `git show a3e1b60:scripts/db/v4.6/DISCREPANCIAS.md`), MATRIZ_JPA.md (antecedente: `git show a3e1b60:scripts/db/v4.6/MATRIZ_JPA.md`) y el plan de aceptación (antecedente: `git show a3e1b60:scripts/db/v4.6/validacion/PLAN_ACEPTACION.md`).
- Confirmar servidor, puerto, base, usuario y esquema. La base debe existir: este paquete no crea ni elimina bases.
- Cambiar **todas** las apariciones de `CAMBIAR_BASE_OBJETIVO` en una copia local de cada script que se vaya a ejecutar. El marcador hace que los scripts fallen por defecto. Las demos exigen además un nombre terminado en `_pruebas` o `_demo`.
- Usar zona de sesión `America/Lima`, coherente con la aplicación. Las columnas son `timestamp without time zone` (`LocalDateTime`); no se convierten fechas históricas de zona horaria.
- Reservar mantenimiento para migraciones: aplicación cerrada y sin otros escritores. Usar el propietario autorizado de las tablas, no el usuario cotidiano de la aplicación si carece de DDL.
- Obtener respaldo y verificar su lectura/restauración en un entorno autorizado antes de migrar. No guardar el respaldo ni hashes/contactos reales en Git.
- Ejecutar archivos completos. En psql usar `-X -v ON_ERROR_STOP=1`. En pgAdmin abrir cada archivo en Query Tool conectado a la base correcta y ejecutar todo; ante error, `ROLLBACK`, investigar y no continuar.

Los archivos numerados son **SQL autónomo**: no usan `\i`, `\ir`, extensiones ni tablas auxiliares permanentes. `comun/` contiene fuentes reutilizadas para mantener iguales las reglas de instalación/migración; **no ejecutar esos fragmentos directamente**. Los ensambladores Python solo generan archivos y no son necesarios para instalar.

## Instalación V4.6 histórica: orden original conservado

1. `00_diagnostico_previo.sql`: catálogo y datos existentes, solo lectura. También sirve con tablas ausentes.
2. `01_creacion_desde_cero.sql`: 12 tablas, 78 columnas JPA, PK/FK/UNIQUE/CHECK, índices y cuatro triggers en una transacción. Si `public` contiene tablas, vistas, secuencias o foreign tables, falla sin borrar nada.
3. `02_datos_catalogos.sql`: cuatro servicios (30/60/45/40 minutos) y cinco métodos de pago. Exige ambos catálogos vacíos; no altera un catálogo ya administrado.
4. Opcional, **solo uno**: `03_demo_pequena.sql`, `04_demo_mediana.sql` o `05_demo_grande.sql`. Configurar base y los tres hashes DEMO. Cada perfil exige las tablas operativas vacías y obtiene todas las PK mediante `RETURNING` o consultas por nombre; no presupone que las secuencias empiecen en 1.
5. `06_verificacion_postinstalacion.sql`: solo lectura; comprobar excepciones y revisar definiciones mostradas.
6. Ejecutar la aceptación funcional en una base de pruebas autorizada y después comprobar Hibernate `validate` como se explica abajo.

Ejemplo de invocación por el operador (no ejecutada por el agente):

```powershell
psql -X -v ON_ERROR_STOP=1 -d BASE_ELEGIDA -f scripts/db/v4.6/00_diagnostico_previo.sql
psql -X -v ON_ERROR_STOP=1 -d BASE_ELEGIDA -f scripts/db/v4.6/01_creacion_desde_cero.sql
psql -X -v ON_ERROR_STOP=1 -d BASE_ELEGIDA -f scripts/db/v4.6/02_datos_catalogos.sql
# Elegir un solo perfil y personalizar sus hashes antes de ejecutarlo.
psql -X -v ON_ERROR_STOP=1 -d BASE_ELEGIDA -f scripts/db/v4.6/03_demo_pequena.sql
psql -X -v ON_ERROR_STOP=1 -d BASE_ELEGIDA -f scripts/db/v4.6/06_verificacion_postinstalacion.sql
```

## Migración

No ejecutar `01_creacion_desde_cero.sql` ni las demos sobre una base existente. Seguir migraciones/README.md (antecedente: `git show a3e1b60:scripts/db/v4.6/migraciones/README.md`): diagnóstico → preflight → estructura → mapas de datos revisados → funciones/restricciones/índices → verificación. No hay reparación automática de duplicados, totales o pagos ni reinterpretación automática de la fecha antigua.

## Perfiles DEMO independientes

Todos crean tres empleados/usuarios: administrador, recepcionista y operario. Incluyen los cinco estados de orden, dos o tres servicios distintos por orden con cantidad 1, productos normales/bajos/agotados, entradas/salidas/ajustes absolutos, BOLETA y FACTURA sobre pagos confirmados. Las fechas cerradas cubren hoy y semanas/meses anteriores; las registradas son futuras; las de proceso tienen ingreso reciente.

| Perfil | Clientes y vehículos | Órdenes | Productos | Pagos confirmados / pendientes | BOLETA / FACTURA |
| --- | ---: | ---: | ---: | ---: | ---: |
| Pequeño | 12 / 12 | 20 | 9 | 8 / 2 | 6 / 2 |
| Mediano | 120 / 120 | 300 | 45 | 120 / 30 | 80 / 40 |
| Grande | 1.000 / 1.000 | 5.000 | 240 | 2.000 / 500 | 1.335 / 665 |

Estas cantidades se comprobaron por simulación local de los bucles, **no ejecutando los INSERT**. Los identificadores/documentos/teléfonos son sintéticos; las etiquetas contienen DEMO y los correos usan `example.invalid`. No representan personas ni RUC validados por SUNAT.

Los pagos PENDIENTE son fixtures de consulta/filtros: no representan abonos parciales. La aplicación actual no ofrece confirmar un pago pendiente y, por la unicidad por orden, no permite registrar otro encima. Otras órdenes FINALIZADA quedan sin pago para probar el flujo normal de Finanzas.

### Cuentas DEMO

No hay claves en texto plano, hashes fijos ni copia del hash del administrador real. Sustituir los tres marcadores BCrypt por hashes **recién generados de claves exclusivamente DEMO**; usuarios: `demo.admin`, `demo.recepcion`, `demo.operario`. No publicar la copia personalizada del script.

Una opción fuera de SQL es Python con `bcrypt` instalado en el entorno elegido por el operador:

```python
import bcrypt, getpass
clave = getpass.getpass("Clave exclusivamente DEMO (mínimo 8 caracteres): ")
assert len(clave) >= 8 and clave.strip()
assert len(clave.encode("utf-8")) <= 72
print(bcrypt.hashpw(clave.encode("utf-8"), bcrypt.gensalt(rounds=12)).decode())
```

Repetir para cada cuenta. El bloque no se ejecutó. El script SQL verifica formato BCrypt; eso no demuestra la calidad de la clave que originó el hash. No se instala pgcrypto ni se envían contraseñas en texto plano a PostgreSQL.

### Carga histórica sin desactivar triggers

Cada orden DEMO se inserta con ingreso actual y empleados activos válidos; se insertan detalles y se deja actuar al trigger de totales. Dentro de **la misma transacción**, un UPDATE establece la historia sintética y las fechas estimada/finalización/entrega. Esto utiliza la política existente de `fn_validar_fecha_ingreso_orden()` que opera solo en INSERT. No hay `DISABLE TRIGGER`, cambio de `session_replication_role` ni excepción persistente por una etiqueta DEMO.

No es una migración de historia real: fuera de las demos, las fechas necesitan evidencia. Si el esquema desplegado tiene una regla adicional sobre UPDATE, la carga debe fallar y revisarse, no eludirla.

## Reglas preservadas y límites

- AUTOMATICA suma duraciones en Java; MANUAL y CONSERVAR siguen siendo decisiones del formulario/servicio, no columnas ni triggers de recálculo de fechas.
- No se inventan fechas de finalización ni entrega al cobrar; las cuatro fechas mantienen significados diferentes.
- El trigger de roles valida cargos **y actividad** en INSERT y solo las asignaciones modificadas en UPDATE. No invalida empleados históricos por cambiar posteriormente de cargo o actividad.
- El trigger de total suma subtotales tras INSERT/UPDATE/DELETE, contempla cambio de orden y borrado del último detalle. Bloquea los padres en orden ascendente antes de calcular; no cambia precios ni fechas. Concurrencia real/deadlocks/reintentos quedan por probar.
- El stock lo actualiza ProductoService y las demos de forma explícita en su transacción. No se agrega un trigger que duplique movimientos. AJUSTE fija un saldo absoluto positivo; para stock cero las demos usan SALIDA.
- El comprobante es interno: conserva BOLETA/FACTURA, unicidad por pago y por `(tipo,serie,numero)`. Verifica pago confirmado, importe completo/detalles y RUC de once dígitos para FACTURA. No implementa facturación electrónica ni crea tablas futuras SUNAT.
- No se convierte la base en una máquina de estados nueva: transiciones y autorización siguen en servicios; las consultas de verificación detectan incoherencias históricas sin repararlas.
- **Teléfono obligatorio:** decisión del usuario y JPA. El formulario actual ya lo rechaza mediante validateOnInput + validateAll; AtencionService todavía admite omitirlo y puede producir NULL desde otras llamadas. Corregir el servicio y mantener la regresión del formulario en otro commit. SQL no elimina esa contradicción en la capa de negocio.

## Comprobar Hibernate validate

Tras aplicar y verificar en una base autorizada, configurar sus variables `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` por el mecanismo local existente, sin versionarlas. Mantener `spring.jpa.hibernate.ddl-auto=validate`. Ejecutar por decisión del operador:

```powershell
./mvnw.cmd test '-Dtest=SistemaGatrixApplicationTests'
```

Esto **conecta a la base** y por eso no se ejecutó en esta tarea. Un arranque correcto verifica lo que Hibernate comprueba del mapeo; no demuestra todas las reglas CHECK, triggers, índices por expresión, datos históricos ni concurrencia. Completar las consultas y pruebas del plan.

## Validación efectuada

validacion/RESULTADO.md (antecedente: `git show a3e1b60:scripts/db/v4.6/validacion/RESULTADO.md`) registra análisis SQL/PLpgSQL con pglast y comparación independiente de anotaciones JPA. No sustituye una ejecución PostgreSQL. Los generadores sobrescriben artefactos: no ejecutarlos sobre copias personalizadas con base, mapas o hashes ya rellenados.

Referencias técnicas primarias: [CREATE INDEX](https://www.postgresql.org/docs/current/sql-createindex.html) explica que `IF NOT EXISTS` no garantiza la definición del índice existente; [CREATE TRIGGER](https://www.postgresql.org/docs/current/sql-createtrigger.html) y [comportamiento de triggers](https://www.postgresql.org/docs/current/trigger-definition.html) describen eventos y visibilidad. Estas referencias orientaron la revisión; no prueban el despliegue de este paquete.
