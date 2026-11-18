# Rutas SQL y estado de instalación — 7D.1

Los scripts se entregan para revisión manual. Su presencia no acredita que estén
instalados en ninguna base. No ejecutar SQL sin identificar el entorno, respaldar,
ensayar la restauración y obtener autorización expresa.

La ruta documentada para una **base nueva** es
[V4.6](db/v4.6/README.md): diagnóstico, `01_creacion_desde_cero.sql`,
catálogos y verificación. Ese DDL ya crea las cuatro fechas vigentes de Atención
y no crea `fecha_hora_entrega`. Falta `comprobante.instantanea` en ese DDL:
después se requiere la [adición 7B.3](db/7b3/01_instantanea_comprobante.sql),
una sola vez y previa comprobación de ausencia. La consolidación en un solo
instalador actualizado pertenece a 7D.2. No se ejecutó esta secuencia.

`script-inicial-prueba.sql` es un antecedente histórico con esquema, datos y
actualizaciones mezclados. Aunque recibió la columna de 7B.3, **no es un
instalador compatible con el modelo actual completo**: conserva la fecha antigua,
carece de las tres nuevas y de la duración del catálogo, entre otras diferencias
registradas en [DISCREPANCIAS.md](db/v4.6/DISCREPANCIAS.md). No usarlo para una
instalación nueva. Se conserva sin cambios porque el generador V4.6 aún lee su DDL
y porque documenta el origen de bases antiguas; no reinterpretar sus semillas.

Para una **base existente**, seguir la [ruta de migración V4.6](db/v4.6/migraciones/README.md)
cuando corresponda a su estructura y la adición 7B.3 cuando falte `instantanea`.
La [retirada 7D.1](../docs/tdd/esquema-fecha-entrega-7d1/README.md) es posterior,
opcional y condicionada: el preflight es solo lectura; la propuesta de retirada
rechaza cualquier valor antiguo no nulo o dependencia. No ejecutar el instalador
nuevo sobre una base existente ni usar los históricos como rollback.

El [inventario de 7D.1](../docs/tdd/esquema-fecha-entrega-7d1/inventario-scripts.md)
enumera todos los archivos, sus consumidores y la propuesta concreta para 7D.2.
No se elimina ni se regenera ningún script en 7D.1.
