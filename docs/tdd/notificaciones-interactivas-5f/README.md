# Notificaciones interactivas · Etapa 5F

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Rama `feature/notificaciones-interactivas`. Auditoría inicial sobre `1d3d4a3ffb2a25c37c7f2acdb6e951e8753c1dee`, árbol limpio.

| Elemento | Antes | Después |
|---|---|---|
| Pendientes | Resumen estático y botón Todas | Tarjeta que cuenta y muestra todos los avisos autorizados |
| Inventario | Resumen y filtro separados | Tarjeta que cuenta y muestra productos con stock menor o igual al mínimo, incluidos los agotados |
| Atención | Resumen y filtro separados | Tarjeta que cuenta y muestra órdenes REGISTRADAS desde hoy hasta el séptimo día inclusive, según el Clock |
| Marcar leídas | Botón deshabilitado con tooltip, sin estado de lectura | Retirado. Actualizar vuelve a consultar las condiciones que originan los avisos |
| Línea superior | Borde de 4 px de color #2689d9 en .gx-notification-header | Se retiraron las dos declaraciones locales |
| Abrir aviso | Ruta de módulo sin identificar la fila | Ruta autorizada e ID persistente, selección y desplazamiento |
| Campana de Shell | Acceso sin estado | Punto rojo si el servicio encuentra al menos un aviso permitido |

## Navegación y filtros

La proyección de producto incorpora idProducto. La de orden ya proyectaba idOrden. El diálogo conserva cada ID, vuelve a consultar la autorización y comprueba que la misma condición siga presente al pulsar. Navigator entrega la ruta y el ID a Shell. Shell autoriza el módulo antes de cargarlo con la fábrica Spring y llama a DestinoNotificacion.seleccionarAviso al terminar la inicialización. Instala el contenido y cierra el diálogo solo tras el éxito. Los clics reentrantes y los posteriores al éxito se descartan.

Almacén comprueba stock y existencia sobre las filas recién cargadas. Conserva la búsqueda y los criterios si el producto es visible. Si lo ocultan, limpia los controles de la vista destino y selecciona por índice en la lista ordenada. Atención conserva la página y los filtros si ya muestran la orden. En caso contrario cancela la búsqueda pendiente, muestra Todas, todos los servicios y estados, y escribe «Orden #ID» en el buscador. La consulta usa un parámetro entero de igualdad en página, total e indicadores. Editar el buscador restablece la búsqueda habitual. La selección exige estado y fecha vigentes. Un fallo de localización conserva abierto el diálogo y permite actualizarlo.

## Indicador y ciclo de vida

El servicio recarga los módulos del actor. Usa los agregados existentes de stock y órdenes programadas y termina cuando encuentra el primer resultado positivo. Administrador puede consultar ambos, recepcionista solo Atención y operario solo Almacén. El mismo resumen autorizado alimenta lista y contadores en el diálogo. Un refresco conserva el filtro válido y vuelve a Pendientes si se revocó el permiso de la categoría.

Shell actualiza el indicador al cargar contenido y los módulos lo invalidan al refrescar los datos tras operaciones. La consulta de Shell corre fuera del hilo JavaFX. Se agrupan solicitudes coincidentes y se comprueban la versión de navegación, el actor y las actualizaciones posteriores del diálogo antes de presentar el resultado. Un error oculta el punto y pasa por el tratamiento de autorización o por el registro técnico. El diálogo es prototype, publica el resultado de su propia consulta en la campana y evita otra lectura al abrir o cambiar de tarjeta. No hay temporizador de consulta.

## Verificación

Entorno Windows, Maven Wrapper 3.9.16 y Temurin 21.0.12.1. Los archivos de evidencia contienen extractos de resultados, sin rutas de usuario ni trazas de datos. El primer intento de caracterización sin agente Mockito encontró un fallo de attach en el proceso aislado. Las verificaciones posteriores usan el agente que ya está en el repositorio Maven local.

~~~powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\temurin-21.0.12.1"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$agent = "-DargLine=-javaagent:$env:USERPROFILE\.m2\repository\org\mockito\mockito-core\5.23.0\mockito-core-5.23.0.jar"
./mvnw.cmd -v
./mvnw.cmd -o test $agent '-Dtest=NotificacionesVisibilidadTest#tarjetasDeResumenAplicanElFiltro'
./mvnw.cmd -o compile test $agent '-Dtest=Notificaciones*Test,NavegacionPermisosTest,FinanzasFormRegressionTest,SesionInvalidadaUiTest,CierreVentanasTest,DashboardActividadTest,AccesoServiceTest'
./mvnw.cmd -o test $agent '-Dtest=*Test,!SistemaGatrixApplicationTests'
git diff --check
~~~

RED observable sobre la vista original: el control de filtro carecía de la tarjeta gráfica. GREEN incluye caracterización de los tres cargos, revocación de sesión y apertura de módulos. Después se ampliaron las pruebas de ID, filtros, avisos resueltos, consultas agregadas, cambio de usuario y disposición con CSS real. Durante el refactor se corrigieron una anotación duplicada y una aserción que buscaba la tabla en el skin antes de crearse. Los PNG de esta carpeta se generaron con repositorios simulados.

La regresión excluye SistemaGatrixApplicationTests.contextLoads y ProductoStockPostgresIT porque requieren una base aislada autorizada. La validación HQL usa metadatos reales sin ejecutar SQL. El tiempo de respuesta de las consultas con datos de producción queda sin medir. El centro de notificaciones mantiene la consulta síncrona de proyecciones al abrir y revalidar. Los cambios externos se reflejan en el siguiente refresco pertinente.

## Revisión manual

Con cada cargo, abrir la campana, recorrer las tarjetas con Tab y Espacio, actualizar, y comprobar el estado vacío y el borde seleccionado. Con un producto agotado u orden programada, pulsar su enlace y comprobar la fila resaltada y su detalle. Para la orden fuera de Hoy verificar el texto «Orden #ID». Resolver la condición por el flujo habitual y volver a abrir Notificaciones. Cerrar sesión y verificar la campana al entrar con otro cargo.

## Resultados y archivos

- RED: 1 prueba, 1 fallo esperado. GREEN: 101 pruebas satisfactorias.
- Refactor focalizado: 50 pruebas satisfactorias; incluye la carga desde JAR. Se creó un JAR temporal con views, css e images y se indicó `-Dgatrix.resourceJar=target/5f-recursos.jar` a la prueba.
- Regresión: 456 casos, 455 satisfactorios y 1 condicionado a la propiedad del JAR. Ese caso pasó en la ejecución focalizada. Sin fallos ni errores en las ejecuciones finales.
- Capturas revisadas: *(capturas retiradas en 7F.3)*.
- Vistas y estilos: notificaciones.fxml, shell.fxml, dialogos-gatrix.css.
- Controladores: NotificacionesController, ShellController, AlmacenController y AtencionController.
- Navegación: Navigator y el nuevo contrato DestinoNotificacion.
- Consultas y presentación: NotificacionesService, ProductoRepository, OrdenAtencionConsultaImpl y AtencionPresentacion.
- Pruebas: NotificacionesVisibilidadTest, NotificacionesServiceTest, NavegacionPermisosTest, AtencionVistaTest, AlmacenUxFiltrosTest, ConsultasCompartidasHqlTest, FinanzasFormRegressionTest y CierreVentanasTest.

## Ajustes visuales posteriores a la revisión manual

Las pruebas manuales de funcionalidad, permisos y navegación contextual fueron confirmadas por el usuario. Esta revisión ajusta exclusivamente la presentación del centro de notificaciones.

El contorno punteado procedía de la regla local .gx-stat-card:focused, que declaraba dashed y sustituía el color seleccionado. Las tarjetas usan ahora borde continuo, con azul #287ac0 para la selección y un halo oscuro continuo para reconocer el foco de teclado. El hover cambia moderadamente el fondo dentro de la paleta azul, ámbar o violeta y conserva el borde seleccionado y la opacidad del texto. No cambia dimensiones.

Actualizar reutiliza secondary-btn de general.css. El FXML previo tenía solo texto, por lo que se incorporó fas-sync-alt de la dependencia Ikonli existente. Su handler permanece conectado a actualizar. Las reglas compartidas se conservan.

Se amplió la regresión visual existente con CSS real para comprobar las tres selecciones, pérdida de foco, halo de foco, hover, cursor HAND, actualización de datos y conservación del filtro. Compilación con Java 21 y 42 pruebas focalizadas satisfactorias. Se revisaron visualmente las capturas nuevas de 900×600 y ventana maximizada. Se usa caracterización y regresión visual.

Capturas de esta revisión: *(capturas retiradas en 7F.3)*.

La regresión final en el escritorio Windows registró 456 casos, 455 satisfactorios y uno omitido por requerir la propiedad del JAR de recursos. Se excluyó el contexto PostgreSQL y la integración PostgreSQL explícita. El primer intento aislado quedó detenido en los diálogos nativos de cierre y se canceló antes de repetir en el escritorio. git diff --check pasó. Evidencias nuevas en 05-visual-focal.log y 06-visual-regresion.log. Se conservaron las capturas históricas de 5B.
