# GREEN · Edición sobre la fila vigente

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Se separó el objeto enviado por el formulario de la fila seleccionada en TableView. El servicio copió únicamente los campos de catálogo tras adquirir el bloqueo. Se registró la ENTRADA de apertura cuando el producto nuevo tenía existencias.

- ProductoServiceTest: 8 de 8 pasaron con repositorios simulados.
- ProductoStockPostgresIT: 2 de 2 pasaron. La edición esperó, conservó el nombre nuevo y el stock 6 con una única SALIDA de 4. Tras un fallo del historial al ajustar otro producto, una lectura posterior recuperó stock 10 y cero movimientos.
- Registros locales: 1b-green.log y 1b-pg-green.log.
