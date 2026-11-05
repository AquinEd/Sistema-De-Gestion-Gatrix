# RED · Servicios antes de la protección
AutorizacionServiciosTest invocó los servicios directamente. Cubrió ausencia de sesión, cuenta eliminada o desactivada, empleado inactivo y cargo vigente incorrecto. La expectativa era una IllegalStateException y cero interacciones con los repositorios de negocio.

De 17 casos, 14 fallaron, 3 pasaron y hubo 0 errores. Entre las aserciones observadas figuró `Expected java.lang.IllegalStateException to be thrown, but nothing was thrown.` Pasaron los tres escenarios de acceso legítimo. El registro temporal con resultado fue `1a-red-agent.log`. El intento anterior sin agente explícito no produjo un resultado de pruebas válido.

Este RED corresponde al defecto de autorización. No se observó un RED funcional para el incidente posterior de Atención.
