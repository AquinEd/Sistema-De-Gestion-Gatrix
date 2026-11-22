# Etapa 6B · Búsqueda de vehículos en el registro de Atención

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

## Correcciones posteriores a la revisión manual

El filtro común de `ValidationUtils.applyNumericMask` usaba el contenido completo de `getControlNewText()` como inserción cuando detectaba letras. JavaFX aplicaba esa inserción sobre el rango original y duplicaba los dígitos que ya estaban fuera del rango. Una vez superado el máximo, incluso borrar un solo carácter podía devolver un resultado demasiado largo y el filtro rechazaba esa edición. La reproducción con FXML real dio el mismo resultado para DNI y RUC, incluido el caso posterior a Ctrl+B.

La corrección filtra el fragmento de `Change.getText()`. Una inserción formada solo por caracteres inválidos se rechaza conservando selección y caret. En pegados mixtos se insertan los dígitos en el rango original y el caret queda al final del fragmento aceptado. El límite se comprueba sobre el resultado. CE mantiene su filtro de 15 caracteres. Teléfono, stock, stock mínimo, cantidad y filtros de stock utilizan la misma corrección.

El selector de vehículos reutiliza la clase CSS `service-list` y los estilos de borde, fondo, espaciado, hover y selección de `forms.css`. Mantiene selección única, confirmación y cancelación. El indicador **Atajo: Ctrl+Shift+P** está debajo de Buscar vehículo y su visibilidad y espacio dependen de la disponibilidad de la búsqueda.

La excepción específica de titularidad permite que AlertManager presente el mismo aviso al buscar y al guardar: «La placa pertenece a un vehículo de otro cliente. Verifique el número de placa ingresado». Ausencia de placa, identidad incompatible y fallo técnico conservan sus tratamientos independientes.

La revisión modificó `ValidationUtils.java`, `AtencionFormController.java`, `AtencionService.java`, `atencion-form.fxml`, `BusquedaVehiculoFormTest.java` y `AtencionClientePersistenciaTest.java`, y añadió `MascaraDocumentoAtencionTest.java`. Los resultados de la revisión se conservan aparte de las ejecuciones originales. [resumen histórico: Evidencia de las correcciones](../cierre-academico-7f3/archivos-retirados.tsv)

Rama `feature/atencion-busqueda-vehiculo-6b`, HEAD inicial `87a9c9eada069aebb9a32057034ddf580f63c717`, árbol inicialmente limpio. JDK Eclipse Temurin 21.0.12.1, Maven Wrapper 3.9.16 y JavaFX 21.0.6.

| Flujo anterior | Riesgo | Componente reutilizado | Flujo de 6B |
|---|---|---|---|
| La búsqueda 6A recuperaba el cliente por tipo y documento. | Vincular una placa después de cambiar el documento. | Cliente recuperado por 6A y versión documental. | El servicio recarga por ID y compara tipo y número antes de consultar vehículos. |
| El formulario solo permitía escribir la placa. | Una placa escrita podía confundirse con una identidad comprobada. | Máscara y validador de placa. | El botón busca una coincidencia exacta. Una placa vacía abre el listado por ID de cliente. |
| El repositorio buscaba por placa sin distinguir mayúsculas. | Elegir una fila incorrecta entre varias. | Relación obligatoria Vehiculo.cliente. | Una consulta limitada al titular, ordenada por placa, alimenta un diálogo de selección explícita. |
| El guardado reutilizaba la fila existente y sobrescribía sus atributos. | Cambiar la ficha maestra desde Atención. | Resolución transaccional de cliente y vehículo. | Comprueba el ID seleccionado, placa y titularidad y reutiliza la fila. El guardado bloquea la fila existente con PESSIMISTIC_READ. |
| Una placa nueva creaba una fila vinculada al cliente. | Carrera entre consulta y alta. | Restricción de placa única en el esquema versionado y transacción de la orden. | La búsqueda es de lectura. El alta manual continúa disponible y el guardado comprueba otra vez la placa. |
| Ctrl+B actuaba sobre Documento y Enter/Escape en el diálogo. | Interferir con esas acciones. | Ciclo de vida prototype y filtros locales JavaFX. | Ctrl+Shift+P se instala solo en Placa, usa la acción del botón e ignora repeticiones. |

## Formulario y persistencia

El botón **Buscar vehículo** usa el estilo secundario de 6A. Con placa vacía, el diálogo muestra placa, marca, modelo y color disponibles. Seleccionar permanece deshabilitado hasta elegir una fila, incluso con un único vehículo. El selector devuelve exclusivamente la ficha elegida al confirmar. La cancelación conserva los campos y su identidad anterior.

El formato de la máscara es `ABC-123`. Las consultas admiten minúsculas y extremos en blanco y reconocen la representación histórica compacta `ABC123`. El guardado reutiliza la representación persistida. Si ambas variantes representan filas diferentes, se rechaza la asociación. Las placas históricas que la máscara no puede representar requieren revisión de catálogo. El SQL V4.6 declara unicidad sobre la columna de placa y una clave foránea al cliente. La ejecución local con mocks no verifica las restricciones de una instalación concreta.

La búsqueda se ejecuta fuera del hilo JavaFX. Cada resultado conserva la revisión de la placa, la del documento y el cliente que originó la consulta. Al completar el vehículo, se revalidan sus controles. La marca y los atributos recuperados pasan a solo lectura. Cambiar de documento o placa libera la selección. Los campos manuales diferentes requieren confirmación antes de sobrescribirse. El cierre cancela la tarea, elimina filtros de teclado y cierra la sesión de validación.

El servicio exige permiso de Atención y el flujo de sesión inválida delega en Navigator. Una placa ajena produce un aviso sin identificar al titular. El fallo técnico presenta otro mensaje y registra la clase de excepción. La búsqueda no escribe. Al guardar se comprueban las dos identidades dentro de la transacción de la orden. Los registros nuevos de cliente y vehículo mantienen el flujo manual. 6C conserva como pendiente la vista del operario y 6D la gestión de fichas maestras.

## Revisión manual

1. Abrir Nueva atención con un administrador o recepcionista. Recuperar un cliente por documento. Dejar Placa vacía y pulsar **Buscar vehículo**. Cancelar y comprobar los valores originales.
2. Repetir, elegir la segunda fila y confirmar. Comprobar los datos de vehículo, el cliente, los servicios y la fecha. Cambiar el documento y recuperar otro cliente. Intentar buscar la placa anterior.
3. Probar una placa válida inexistente y registrar un vehículo nuevo en una base de pruebas autorizada. Probar Ctrl+Shift+P con el foco en Placa y Ctrl+B en Documento. Cerrar y volver a abrir el formulario.
4. Revisar los avisos de datos diferentes, placa inválida, lista vacía y conflicto de titularidad. Comprobar que una placa recuperada conserva su ficha maestra después de guardar.

## Archivos y evidencia

Producción: `AtencionFormController.java`, `atencion-form.fxml`, `AtencionService.java` y `VehiculoRepository.java`. Pruebas: `AtencionClientePersistenciaTest.java` y `BusquedaVehiculoFormTest.java`. El formulario utiliza el CSS existente.

[resumen histórico: RED del guardado original](../cierre-academico-7f3/archivos-retirados.tsv) · [resumen histórico: GREEN y pruebas focalizadas](../cierre-academico-7f3/archivos-retirados.tsv) · [resumen histórico: Verificación después del refactor](../cierre-academico-7f3/archivos-retirados.tsv).

Las pruebas del formulario usan FXML real, controllerFactory de Spring, controles JavaFX y servicios simulados. Las pruebas de persistencia usan repositorios simulados. Las pruebas con contexto y datasource real y la integración de bloqueo de stock requieren una base PostgreSQL aislada autorizada.
