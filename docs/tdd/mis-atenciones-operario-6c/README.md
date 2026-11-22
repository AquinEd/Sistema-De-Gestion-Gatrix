# Mis atenciones del operario · Etapa 6C

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

La rama de trabajo es `feature/operario-mis-atenciones-6c`. El árbol inicial estaba limpio en `40556f5c4f2a4c0c2c8b920ba60c15fa6b256c6b`. La etapa incorpora un módulo independiente para el operario y conserva los permisos del módulo Atención. [Matriz de autorización](matriz-autorizacion.md)

## Auditoría de asignación y estados

OrdenAtencion tiene una FK obligatoria id_operario hacia un único Empleado. El recepcionista es otra relación. La identidad de sesión se resuelve por idUsuario contra UsuarioRepository.findActualConEmpleado. La coincidencia de nombres carece de significado para el ámbito de consulta. La consulta histórica findPorEmpleadoConCliente incluye al recepcionista y recupera el cliente, por lo que resulta inadecuada para esta vista.

Una orden nace REGISTRADA si su ingreso es futuro y EN_PROCESO en otro caso. Puede finalizarse desde cualquiera de esos estados una vez alcanzado el ingreso. El método existente usa el Clock inyectado, registra fechaHoraFinalizacion y guarda FINALIZADA. Su único efecto persistente es la escritura de la orden. El pago completo confirmado lleva a PAGADA. La entrega posterior exige pago completo, finalización y ausencia de entrega previa y registra ENTREGADA.

El flujo general de edición y finalización usaba findById sin bloqueo. Ahora ambas operaciones adquieren el bloqueo de escritura de la fila antes de validar el estado. La finalización por operario adquiere el mismo tipo de bloqueo con un predicado adicional por empleado. Así, la edición y la reasignación realizadas por la aplicación participan en el mismo protocolo. La comparación del trabajo detecta cambios operativos desde la selección. Los campos administrativos ajenos a la proyección quedan fuera de esa comparación.

## Lectura y presentación

El repositorio agrupa los nombres de los servicios dentro de la consulta. La lista proyecta orden, ingreso, placa, resumen de servicios y estado. El detalle revalida la asignación e incluye entrega estimada y finalización real. El DTO contiene solo esos siete campos. Se excluyen cliente, documento, teléfono, correo, notas libres, responsable histórico, precios, total y datos de pago. El estado PAGADA se presenta como estado de la orden.

La página muestra hasta diez órdenes y recupera una fila adicional para habilitar Siguiente. Buscar admite número de orden, placa y nombre de servicio, con 350 ms de debounce. Período usa los intervalos de Atención, incluido el rango personalizado con fin inclusivo. Los filtros de período y estado se aplican en la base. Las cabeceras de orden, ingreso, placa y estado ordenan el conjunto antes del límite. El desempate es el ID de orden. Limpiar vuelve a Hoy y a la primera página y conserva el orden de las cabeceras.

El FXML usa la misma secuencia de hojas de estilo de 5G.4 y sus clases fin-filter-card, fin-search, fin-field, fin-clear-btn y fin-refresh-btn. Tabla, selección, detalle, estados, paginación y acción usan las clases de Atención. El nuevo acceso usa nav-btn y nav-active en la Shell existente. El ancho disponible determina si el detalle queda al lado o debajo de la tabla. *(captura de evidencia retirada en 7F.3)* · *(captura de evidencia retirada en 7F.3)* · *(captura de evidencia retirada en 7F.3)* · *(captura de evidencia retirada en 7F.3)*

Las consultas y la escritura ocurren fuera del hilo JavaFX. Cambiar de selección borra el detalle anterior. La revisión de consulta, la versión de navegación y la identidad de sesión descartan resultados tardíos. El controlador prototype detiene el debounce al desacoplar la escena. La confirmación usa AlertManager e identifica la orden. La operación deshabilita la acción hasta completar la transacción. El refresco conserva la selección por ID solo si la orden sigue en la página.

## Verificación y límites

Las pruebas usan datos sintéticos. La prueba de Hibernate compila HQL contra los mapeos reales y el dialecto PostgreSQL e inspecciona el SQL antes de ejecutar JDBC. Los conflictos de asignación y estado se simulan con repositorios. Queda pendiente medir el plan de ejecución con datos representativos y probar dos transacciones PostgreSQL en una base aislada autorizada. No se ejecutaron migraciones. [resumen histórico: Comandos y resultados](../cierre-academico-7f3/archivos-retirados.tsv)

## Archivos de implementación y pruebas

| Área | Archivos |
|---|---|
| Navegación y seguridad | shell.fxml, ShellController.java, AccesoService.java, SesionManager.java |
| Vista y presentación | mis-atenciones.fxml, MisAtencionesController.java, AtencionController.java y AtencionPresentacion.java comparten el formateo de estados |
| Persistencia y dominio | TrabajosAsignadosRepository.java, OrdenAtencionRepository.java, TrabajoAsignado.java, MisAtencionesService.java, AtencionService.java |
| Verificación nueva o ampliada | MisAtencionesTest.java, TrabajoAsignadoConsultaTest.java, NavegacionPermisosTest.java, AccesoServiceTest.java |
| Caracterizaciones adaptadas al bloqueo | FinalizarOrdenTest.java, AtencionEdicionTest.java, AtencionOperarioHistoricoTest.java, EstimacionAtencionServiceTest.java |
