# RED · Implementación original

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

| Prueba | Resultado observado |
|---|---|
| ProductoServiceTest | 8 ejecutadas, 2 fallos, 0 errores. editarTrasUnaSalidaConservaElStockVigente esperaba 6 y obtuvo 10. altaConExistenciasRegistraUnaEntradaInicial esperaba una escritura del historial que nunca ocurrió. |
| ProductoStockPostgresIT | 2 ejecutadas, 1 fallo, 0 errores. editarDuranteSalidaEsperaElBloqueoYConservaStockEHistorial esperaba 6 y leyó 10 después del commit de ambas transacciones. |

La prueba de concurrencia abrió dos transacciones y comprobó en pg_blocking_pids que la edición esperaba a la salida. Esperar por el UPDATE de Hibernate no bastaba para conservar el stock porque su valor procedía del formulario antiguo.

AJUSTE como cantidad absoluta y el rollback por fallo de inserción en el historial ya pasaban en esta fase. Se conservaron como pruebas de caracterización. Registros locales: 1b-red.log y 1b-pg-red.log.
