# GREEN · Comprobación al entrar al servicio
Se añadió la verificación del actor vigente antes de operar en Atención, Finanzas, Comprobantes, Almacén y catálogos. El ingreso diario siguió accesible desde Dashboard. La validación histórica de la orden siguió siendo independiente del actor que la modifica.

Con el mismo comando focalizado, 17 pruebas pasaron, con 0 fallos, 0 errores y 0 omitidas. Las pruebas de denegación verificaron que los repositorios de negocio simulados no recibieran llamadas. El registro temporal fue `1a-green.log`.
