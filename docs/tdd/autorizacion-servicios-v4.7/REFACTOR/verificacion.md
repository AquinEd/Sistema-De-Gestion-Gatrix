# REFACTOR · Matriz común y diagnóstico de Atención
AccesoService.Modulo centralizó la matriz para la navegación y los servicios. Tras el refactor pasaron 17 de 17 pruebas focalizadas y 183 de 183 en la suite ampliada. El primer intento de esa suite tuvo un error de acceso al renombrar un DOCX temporal. La repetición fuera del sandbox pasó.

## Tabla vacía reportada
En AtencionController.actualizar(), listarOrdenes() comprueba el actor y después ejecuta OrdenAtencionRepository.findAllConDetalle(). La consulta obtiene órdenes sin predicado temporal. Se actualizan datos y catálogo y luego aplicarFiltros() llama a AtencionPresentacion.evaluar(). El período se compara con fechaHoraIngreso usando inicio inclusivo y fin exclusivo. mostrarPagina() asigna las filas visibles a la tabla. El bloque finally libera el indicador de carga. Una excepción de autorización se propaga, sin sustituirse por una lista vacía. ShellController.showContent() propaga los errores de carga del FXML.

Frente a la base anterior a 1A, listarOrdenes() añade el control de acceso. El controlador, la presentación, el repositorio y la semántica de los períodos conservan la misma implementación.

El 5 de noviembre de 2026 la consulta agregada autorizada en la base configurada encontró cargo ADMINISTRADOR, cuenta activa y empleado activo. Había 15 órdenes en total, 0 ingresadas ese día, 0 en la semana calendario desde el lunes y 0 en el mes calendario. Estos conteos explican el resultado observado en los tres filtros. La consulta no leyó las filas de clientes ni inspeccionó el proceso JavaFX de la sesión original.

## Prueba de caracterización
AutorizacionServiciosTest.ordenRecuperadaLlegaALaTablaEnLosTresPeriodos carga el FXML en el hilo JavaFX y usa AtencionService, ServicioService, SesionManager y AccesoService reales con repositorios simulados. Para ADMINISTRADOR y RECEPCIONISTA verifica primero que el servicio devuelve una orden conocida. Después selecciona Hoy, Semana y Mes, refresca y verifica la identidad de la orden en TableView con un reloj fijo en su fecha de ingreso.

Ambos casos pasaron en la primera ejecución sobre el código reportado. Se conservaron los controles de autorización y los filtros. No hubo corrección productiva ni ciclo RED–GREEN adicional para Atención.

| Ejecución posterior | Ejecutadas | Fallos | Errores | Omitidas |
|---|---:|---:|---:|---:|
| Autorización y Atención focalizadas | 19 | 0 | 0 | 0 |
| Suite aislada, primer intento | 185 | 0 | 1 | 0 |
| Suite aislada repetida fuera del sandbox | 185 | 0 | 0 | 0 |

El error intermedio fue AccessDenied en ComprobanteWordExporterTest al renombrar un archivo temporal. La suite incluye AtencionPresentacionTest y AtencionVistaTest, que cubren límites de períodos, filtros combinados, selección, paginación, detalles y urgencia.
