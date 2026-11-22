# REFACTOR · Protocolo compartido y regresión

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

ProductoService.bloquearProducto centraliza la consulta con bloqueo que usan edición y movimientos. guardarMovimiento reúne la construcción y persistencia de la fila de historial, tanto para movimientos explícitos como para la apertura.

| Ejecución | Pruebas | Fallos | Errores | Omitidas |
|---|---:|---:|---:|---:|
| ProductoServiceTest (mocks) | 8 | 0 | 0 | 0 |
| ProductoStockPostgresIT (PostgreSQL aislado) | 2 | 0 | 0 | 0 |
| Preparación del esquema sintético con contextLoads | 1 | 0 | 0 | 0 |
| Suite Maven por defecto con validación del esquema, incluido contextLoads | 189 | 0 | 0 | 0 |

La IT se ejecutó por separado. Las ocho pruebas unitarias están incluidas en las 189 de la suite. Registros locales: 1b-refactor.log, 1b-pg-refactor.log, 1b-schema.log y 1b-suite.log. Se conservan aquí únicamente los resultados depurados.
