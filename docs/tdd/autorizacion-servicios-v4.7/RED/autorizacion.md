# RED · Servicios antes de la protección

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.
AutorizacionServiciosTest invocó los servicios directamente. Cubrió ausencia de sesión, cuenta eliminada o desactivada, empleado inactivo y cargo vigente incorrecto. La expectativa era una IllegalStateException y cero interacciones con los repositorios de negocio.

De 17 casos, 14 fallaron, 3 pasaron y hubo 0 errores. Entre las aserciones observadas figuró `Expected java.lang.IllegalStateException to be thrown, but nothing was thrown.` Pasaron los tres escenarios de acceso legítimo. El registro temporal con resultado fue `1a-red-agent.log`. El intento anterior sin agente explícito no produjo un resultado de pruebas válido.

Este RED corresponde al defecto de autorización. No se observó un RED funcional para el incidente posterior de Atención.
