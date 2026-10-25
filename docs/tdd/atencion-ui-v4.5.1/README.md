# V4.5.1 — Presentación del módulo Atención

Implementación del 25/10/2026 (America/Lima, UTC-05:00) en feature/alertas-v4. Rama y árbol limpio verificados antes de editar; baseline.txt contiene el HEAD inicial. No se hicieron commits ni operaciones de integración Git.

## Alcance y archivos

Modificados:

- src/main/java/com/gatrix/sistemaGatrix/controller/AtencionController.java: coordinación de filtros, indicadores, página visible, detalle, selección y adaptación del flujo de entrega a la lista paginada. Se conservan las llamadas y diálogos de Nueva Atención, Editar, Finalizar y Entregar, así como un solo Timeline de urgencias.
- src/main/resources/views/modulos/atencion.fxml: composición basada en la referencia Figma, sin Nueva Cita ni registro duplicado, manteniendo las seis columnas del TableView.
- src/test/java/com/gatrix/sistemaGatrix/controller/EstimacionAtencionFormTest.java: solo el arranque del toolkit se volvió idempotente para coexistir con otra clase JavaFX en el mismo JVM. Se conservan todos sus casos y aserciones.

Nuevos:

- src/main/java/com/gatrix/sistemaGatrix/util/AtencionPresentacion.java: cálculos puros de períodos, filtros, indicadores, porcentajes, ordenación, páginas y selección visible.
- src/main/resources/css/atencion.css: estilos exclusivos del módulo, cargados por una ruta relativa del FXML. Iconos de Ikonli ya existente; ninguna ruta externa ni dependencia nueva.
- src/test/java/com/gatrix/sistemaGatrix/util/AtencionPresentacionTest.java: 28 ejecuciones deterministas.
- src/test/java/com/gatrix/sistemaGatrix/controller/AtencionVistaTest.java: 10 pruebas de integración local FXML/JavaFX con servicios simulados.
- docs/tdd/atencion-ui-v4.5.1/: logs completos, snapshots, diffs, capturas y este documento.

No se modificaron AtencionService ni otros servicios, entidades, repositorios, SQL, Shell, seguridad, módulos ajenos, calculador de estimación o lógica de entrega/urgencia. AGENTS.md fue leído y no modificado.

## Definiciones de filtros e indicadores

Período referido exclusivamente a fechaHoraIngreso, con inicio incluido y fin excluido:

| Período | Actual | Comparación |
|---|---|---|
| Hoy | 00:00 del día hasta 00:00 del siguiente | Día calendario anterior |
| Semana | Lunes 00:00 hasta lunes siguiente | Semana calendario anterior |
| Mes | Primer día 00:00 hasta primer día del siguiente mes | Mes calendario anterior, respetando su longitud |

Se incluyen las órdenes programadas dentro del intervalo, aunque sean posteriores al instante actual. Los períodos son calendarios completos: el actual puede estar en curso y no se recorta el anterior a la misma fracción transcurrida.

Búsqueda preservada por nombre/razón social, documento, teléfono y placa, sin distinguir mayúsculas y con espacios exteriores de la consulta eliminados. Se combina por AND con período, estado e ID de servicio. Una orden coincide si cualquiera de sus detalles contiene ese servicio. Las opciones provienen del catálogo activo más los servicios reales asociados a órdenes cargadas, para permitir filtrar históricos inactivos. Las opciones especiales usan ID/estado nulo, no comparaciones por nombre.

| Tarjeta | Actual y anterior |
|---|---|
| Atenciones del período | Cantidad de órdenes que cumplen todos los filtros |
| Clientes del período | Clientes distintos por ID entre esas órdenes |
| Atenciones en proceso | Órdenes cuyo estado actual es EN_PROCESO |
| Atenciones finalizadas | Órdenes cuyo estado actual es FINALIZADA, PAGADA o ENTREGADA |

Las cuatro tarjetas cuentan todo el resultado, no solamente la página. No cuentan detalles de servicio como órdenes. Finalizada no significa entregada. Aplicar un filtro de estado puede dejar otras tarjetas en cero, de forma coherente.

Variación = 100 × (actual − anterior) / anterior, redondeada a un decimal con HALF_UP. Denominador cero: Sin comparación, incluso si ambos valores son cero. Se muestran signo y porcentaje real, nunca constantes simuladas. Las tarjetas incorporan un tooltip con el valor anterior y una nota permanente explica la comparación. Se comparan los estados actuales de ambos conjuntos; no se reconstruyen estados históricos.

Ordenación global antes de paginar: fechaHoraIngreso e ID como desempate, ascendente o descendente mediante botón alternable. Los encabezados no ordenan aisladamente la página. Página de cinco órdenes; índice ajustado a límites y una página vacía segura con rango 0 a 0. Al cambiar filtros/orden se vuelve a la primera página. Al actualizar datos se conserva la página si existe. La selección solo se restaura por ID si está en la página visible; si no, se limpian selección, datos del panel y acciones.

## Presentación y recursos

Encabezado con Nueva Atención; barra de búsqueda y filtros reales; cuatro tarjetas; tabla y detalle lateral cuando el viewport disponible es amplio. En tamaño intermedio el detalle pasa debajo. El panel muestra cliente, documento/contactos, vehículo y atributos disponibles, todos los servicios con descripción/cantidad/precio aplicado, observaciones de consulta y las cuatro fechas. No se añaden kilometrajes ni datos inexistentes. Los servicios y el detalle tienen desplazamiento para evitar recortar las acciones.

Editar y Finalizar mantienen las condiciones de habilitación anteriores. Entregar permanece visible y habilitado cuando corresponde a PAGADA sin fecha real previa. Toda autorización definitiva, pago, transición y persistencia siguen en el servicio existente. Si Entregar hace que la orden deje de cumplir el filtro, se retira su selección. No se añaden reglas de negocio al controlador.

Solo se cargan datos al abrir, pulsar actualizar o completar una acción que ya recargaba. Filtros, páginas, indicadores y ticks usan las colecciones en memoria. No se ejecutan las antiguas cuatro consultas de medidores por separado. No se añade paginación SQL.

## Urgencia y ciclo de vida

Se conserva un único Timeline con intervalo de un minuto y una propiedad observable de tiempo compartida por las celdas. El mismo valor actualiza la etiqueta del detalle. No hay relojes por fila/página ni tabla.refresh() en selección o ticks. Se usa el Clock existente para pruebas deterministas, sin modificar su configuración.

Al desconectar la vista de la Scene o al ocultar la ventana se detiene. Al regresar se actualiza el instante y arranca de nuevo; cerrar() ofrece limpieza explícita. No se depende de destrucción automática de beans prototype. Al cambiar de día se reaplican los períodos en memoria, sin consultar PostgreSQL.

Las pruebas de tick invocan el callback real del KeyFrame con un Clock controlado; no esperan un minuto de reloj real. Los tests de ciclo de vida sí ejercitan show/hide y desconexión/reconexión de Scene con una ventana de opacidad cero. La continuidad en una sesión real del Shell queda en el checklist manual.

## Evidencia real TDD y verificación

Las 28 pruebas de lógica se escribieron antes de la implementación. El contrato inicial devolvía resultados vacíos; las firmas/records no contenían las reglas nuevas.

| Log | Fin Maven, Lima | Resultado |
|---|---|---|
| 01-red.log, primer intento | 01:27:05 | 28 ejecuciones: 20 fallos, 5 errores, 3 aprobadas |
| 01-red.log, segunda ejecución | 01:27:27 | 28 ejecuciones: 25 fallos de aserción, 0 errores, 3 aprobadas |
| 02-green.log | 01:28:15 | 28 aprobadas |
| 03-refactor.log | 01:28:47 | 28 aprobadas |
| 04-compilacion.log | 01:32:54 | 112 aprobadas: lógica nueva más regresión sin la clase FXML previa |
| 05-fxml.log | 01:36:18 | 10 ejecuciones: 1 fallo de sincronización de tamaño del fixture |
| 06-fxml-reintento.log | 01:37:00 | 10 aprobadas tras corregir el fixture |
| 07-layout-red.log | 01:38:08 | 10 ejecuciones: 1 fallo que reproduce tarjetas en disposición 3+1 |
| 08-layout-green.log | 01:38:35 | 10 aprobadas tras corregir el redondeo de anchuras |
| 09-regresion-final.log | 01:40:09 | 128 aprobadas, 0 fallos, 0 errores, 0 omitidas |

El primer RED usaba orElseThrow en las aserciones de porcentajes, provocando cinco NoSuchElementException porque el contrato vacío devolvía Optional.empty. Antes de implementar se cambió la aserción para comparar Optional directamente y se repitió RED, expresando los mismos casos como fallos de aserción. Se conserva la prueba inicial y ambas salidas. Las tres pruebas inicialmente aprobadas cubrían ausencia de denominador, página vacía y fecha nula; se distinguen de los casos nuevos que fallaron.

GREEN implementó las reglas. REFACTOR reemplazó varios recorridos de métricas por un conteo por período sin alterar resultados ni pruebas. Los snapshots 01-red/, 02-green/ y 03-refactor/ contienen fuentes completas y las mismas pruebas desde el RED corregido. 01-a-02.diff y 02-a-03.diff son diferencias reales mediante git diff --no-index (salida 1 indica diferencias).

Las pruebas FXML se añadieron como verificación de integración de presentación después de conectar la vista; no se presentan como TDD previo de toda la interfaz. Su primer fallo se debía a que el cambio de tamaño nativo aún no había procesado un pulse. El fixture ahora redimensiona explícitamente el root antes del layout; no se atribuye ese fallo a producción. La revisión posterior de capturas sí detectó un fallo visual real de redondeo. Se añadió primero una aserción que lo reprodujo (07), luego se corrigió (08). Se preservan capturas iniciales y finales.

El snapshot 09-final/ contiene las fuentes finales, FXML, CSS y pruebas. integracion.diff registra cambios sobre archivos ya existentes. Los logs contienen stdout/stderr reales completos más encabezados con fecha, comando y código de salida. Invoke-Phase.ps1 muestra solo un resumen. Se ejecutó Maven fuera del sandbox para acceder a Java/dependencias, sin conectar la aplicación a PostgreSQL. Los logs se revisaron y no contienen contraseñas ni cadenas JDBC. SHA256SUMS.txt permite detectar cambios posteriores, pero no constituye un sello de tiempo externo.

Comando RED/GREEN/REFACTOR de lógica:

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=AtencionPresentacionTest' test
```

Regresión conjunta final:

```powershell
./mvnw.cmd -B '-Dstyle.color=never' '-Dtest=AtencionPresentacionTest,AtencionVistaTest,EstimacionAtencionFormTest,EstimacionAtencionCalculatorTest,EstimacionAtencionServiceTest,EntregarOrdenTest,ClockConfigTest,EntregaUrgenciaCalculatorTest,AlertMessagesTest,FormValidationSessionListTest' test
```

Para reproducir el primer ciclo, usar una copia aislada del HEAD de baseline.txt, copiar el helper y test del snapshot correspondiente y ejecutar el comando de lógica. Para la integración final, usar las fuentes finales en sus rutas indicadas. No sobrescribir los logs históricos al repetir las pruebas.

## Cobertura de las 128 ejecuciones

- AtencionPresentacionTest: 28. Límites inclusivo/exclusivo, semana lunes/domingo, cambio de año, mes bisiesto, citas futuras del período, cuatro campos de búsqueda, combinación de filtros, cinco estados, servicio en órdenes múltiples, orden estable/entrada sin mutación, clientes únicos, conteo de finalizadas, comparación filtrada, porcentajes positivos/negativos/cero, denominador cero, páginas vacías/incompletas/fuera de rango y selección visible.
- AtencionVistaTest: 10. Paginación limpia acciones y detalle; filtros sin llamadas a servicios; catálogo histórico; recarga vacía; entrega con salida del filtro; cancelación de entrega; urgencia compartida entre celdas/detalle/páginas/filtros; parada/reinicio del Timeline; cambio de día sin consultas; layout de dos tamaños con capturas.
- Regresión V4.3–V4.5: 90 ejecuciones existentes, conservadas. EstimacionAtencionFormTest solo adapta el bootstrap de JavaFX para que admita toolkit ya iniciado; no cambian sus aserciones.

No se ejecutó SistemaGatrixApplicationTests.contextLoads(), que requiere la configuración PostgreSQL. No se verificaron transacciones/rollback/concurrencia reales ni se probó la aplicación completa contra una base. Los servicios de negocio de las pruebas FXML son mocks.

## Capturas y revisión visual efectuada

visuals/atencion-1440.png y visuals/atencion-960.png son capturas del FXML real renderizado con datos sintéticos de prueba, sin Shell, no maquetas ni capturas de la base del usuario. Se inspeccionaron ambas imágenes: cuatro tarjetas alineadas, tabla de seis columnas legible, fila seleccionada azul, layout lateral a 1440 y apilado a 960. La revisión inicial y la prueba de layout dieron lugar a la corrección de anchuras. visuals/inicial/ conserva el resultado 3+1 previo.

Las dimensiones corresponden al viewport aislado del módulo (alto 900), no al tamaño de toda la ventana del Shell. Esta revisión automatizada no equivale a validación manual completa: quedan por comprobar maximizar/restaurar en la aplicación, interacción prolongada, contraste con datos extensos y navegación real.

## Pasos de validación manual pendientes

1. Iniciar la aplicación con su configuración local autorizada. Abrir Atención en el Shell; comparar ventana restaurada y maximizada. Comprobar cuatro tarjetas, legibilidad, desplazamiento y acceso a las acciones; el panel se apila en espacios intermedios.
2. Probar Hoy/Semana/Mes sobre fecha de ingreso, incluidos límites y citas futuras. Combinar nombre/documento/teléfono/placa, cada estado y servicios múltiples; comprobar que todos se aplican a la vez.
3. Comparar valores y variaciones con datos conocidos del período anterior. Probar denominador cero. Recordar que son estados actuales y períodos calendario completos, no estadísticas históricas de transición.
4. Crear más de cinco órdenes, alternar orden, avanzar páginas y reducir resultados. Comprobar que una selección excluida no deja detalle ni botones activos.
5. Seleccionar órdenes con varios servicios, datos largos, observaciones vacías, estimación nula y distintas fechas; recorrer los scrolls del detalle y de servicios sin perder las acciones.
6. Mantener visible una estimación que cruce el umbral de 30 minutos y el vencimiento. Comprobar actualización al siguiente tick, sin salto de scroll/selección. Salir de Atención, regresar y cerrar/ocultar la ventana; confirmar parada/reanudación en la sesión real.
7. Nueva Atención y edición: verificar que sigue operativa la estimación automática/manual V4.5. Finalizar una orden abierta, pagar en Finanzas y Entregar una PAGADA. Comprobar persistencia de estados/fechas y rechazo de duplicados desde el servicio. Repetir con filtro de estado para comprobar que desaparezca la selección cuando corresponda.
8. Revisar Almacén, Finanzas y demás módulos para confirmar aislamiento de estilos; no se modificó su código. No se integraron ramas de compañeros.

## Corrección posterior: refresco e iconos

La corrección puntual posterior reproduce y resuelve la desincronización entre value y SelectionModel del filtro de servicios, sustituye los FontIcon de Atención por PNG locales y reformatea atencion.css. La regresión ampliada pasa 132 pruebas. Se conserva toda la evidencia inicial de 128 pruebas; los artefactos nuevos están separados en [correccion-refresco-iconos/README.md](correccion-refresco-iconos/README.md).
