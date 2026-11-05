# REFACTOR · Protocolo compartido y regresión

ProductoService.bloquearProducto centraliza la consulta con bloqueo que usan edición y movimientos. guardarMovimiento reúne la construcción y persistencia de la fila de historial, tanto para movimientos explícitos como para la apertura.

| Ejecución | Pruebas | Fallos | Errores | Omitidas |
|---|---:|---:|---:|---:|
| ProductoServiceTest (mocks) | 8 | 0 | 0 | 0 |
| ProductoStockPostgresIT (PostgreSQL aislado) | 2 | 0 | 0 | 0 |
| Preparación del esquema sintético con contextLoads | 1 | 0 | 0 | 0 |
| Suite Maven por defecto con validación del esquema, incluido contextLoads | 189 | 0 | 0 | 0 |

La IT se ejecutó por separado. Las ocho pruebas unitarias están incluidas en las 189 de la suite. Registros locales: 1b-refactor.log, 1b-pg-refactor.log, 1b-schema.log y 1b-suite.log. Se conservan aquí únicamente los resultados depurados.
