# Etapa 8.1 — Máscaras y exportaciones

Fecha de ejecución: 22/11/2026, America/Lima. Evidencia original de 8.1 y revisión
adicional en la sección «8.1D — Correcciones de aceptación manual». La apertura
real en Excel y la aclaración del propietario sobre su PDF se registran allí;
no constituyen aceptación manual global ni aceptación de instalación con pgAdmin.

## 1. Estado inicial

- Worktree: C:/Users/Eduardo/GitHub-Proyectos/sistemaGatrix.
- Rama obligatoria: feat/reportes-exportaciones-8-1; no se creó ni cambió de rama.
- HEAD inicial: 18109e4affdd3030a4406f09ed63507381764da3.
- Estado inicial limpio; otros worktrees inspeccionados, sin modificarlos.
- Se leyeron AGENTS, README, POM, los cinco documentos de diseño 8.0 y los
  contratos actuales de pagos, Word, empleados, permisos, validación y concurrencia.
- Maven Wrapper 3.9.16 con Eclipse Temurin 21.0.12.1. JAVA_HOME se establece
  explícitamente en los comandos reproducibles.

## 2. Alcance implementado

**8.1A / T15 / C07.** Rechazo completo de entradas inválidas en stock, mínimo,
cantidad de movimiento y extremos de stock. Se caracterizan selección, cursor,
edición intermedia, borrado, vacío, límites y decimales en los controles FXML reales.
Las máscaras de documentos y los validadores de servicio permanecen intactos.

**8.1B / NF-04 / C05.** Finanzas incorpora un diálogo independiente para reportes
diarios, semanales, mensuales y personalizados en PDF/XLSX. Solo consulta pagos
CONFIRMADO por fecha de pago. No emite comprobantes ni modifica datos de negocio.

**8.1C / MF-02 / C08.** Empleados añade Excel XLSX con los registros filtrados,
en el mismo orden y con las ocho columnas del CSV. CSV conserva su método,
serializador, botón y pruebas anteriores. La nueva ruta XLSX exige administrador
vigente y la identidad asociada a la lista presentada.

Sin esquema nuevo, SQL modificado, caché añadida ni cierre de caja persistente.

## 3. Decisiones funcionales y temporales

- Zona explícita America/Lima; semana lunes a domingo.
- Diario usa una fecha de referencia; semanal y mensual aceptan una fecha dentro
  de la semana/mes. Personalizado exige ambas fechas en orden.
- La selección incluye ambos días; consulta interna [inicio, fin exclusivo), con
  medianoche del día posterior como límite superior.
- Se rechazan fechas incompletas, rango invertido y LocalDate.MAX como fin.
- El reporte incluye todos los métodos de pago. No hereda búsqueda, método ni
  estado de la tabla de Finanzas: el diálogo lo explica.
- Moneda PEN, presentación S/ y dos decimales; aritmética BigDecimal.
- Se verificó Pago.fechaHora LocalDateTime y SQL TIMESTAMP sin zona. El dato
  histórico se consulta como hora local persistida, sin conversión retrospectiva.
- ReporteIngresosService y la UI obtienen el tiempo con Clock.withZone(Lima).
  PagoService recibe el Clock existente y fija la fecha de nuevos cobros en Lima,
  antes de persistir. Su agregado de hoy usa el mismo reloj/zona. No cambian
  autorización, importes, estados, emisión Word ni requisitos de cobro/entrega.
- Los históricos escritos desde JVM con otra zona siguen requiriendo diagnóstico
  específico si existieran: no se presume su zona original ni se corrigen solos.

## 4. Matriz T15

Las rutas Java son relativas a src/main/java/com/gatrix/sistemaGatrix; FXML a
src/main/resources/views. AN81 = AlmacenFormValidationTest;
AU81 = AlmacenUxFiltrosTest. Ambos aplican MascarasNumericas81 a cada control real.

| Campo | Clase / FXML | Regla | Prueba ejecutada | Resultado / decisión |
|---|---|---|---|---|
| Stock inicial | controller.formularios.ProductoFormController / formularios/producto-form.fxml#stock | 0..10 dígitos ASCII; int >=0 al guardar | AN81 cantidadesRechazanPegadoAmbiguoSinCambiarSeleccion; caracterizacion81EdicionCompletaEnCadaCampoNumerico | RED observable con -5; se usa applyIntegerMask. Letras, signos, espacios y separadores rechazan toda la edición |
| Mínimo | misma clase/FXML #minimo | Igual a stock; no modifica saldo al editar | Mismos casos aplicados por separado; edicionNoReenviaStockYRechazaDuplicados | Corregido; reglas de servicio conservadas |
| Movimiento | controller.formularios.MovimientoInventarioController / formularios/movimiento-inventario.fxml#cantidad | 10 dígitos; int >0; SALIDA y overflow controlados por servicio | Mismos casos AN81; movimientoConservaMensajesYRangos; ProductoServiceTest | Corregido pegado ambiguo; no se migra a decimal |
| Costo | ProductoFormController / producto-form.fxml#costo | Hasta 10 enteros y 2 decimales; punto/coma decimal, sin miles | AN81 caracterizacion81EdicionCompletaEnCadaCampoNumerico y casos previos de guardado | Caracterización GREEN; formatter conservado |
| Stock desde | controller.modulos.FiltrosAlmacenController / modulos/filtros-almacen.fxml#stockDesde | Entero >=0; vacío abierto | AU81 caracterizacion81DeAmbosExtremosEnterosYDecimales; rangosAbiertosInvalidosOverflowYMascarasNoConsultan | Se adopta el rechazo completo, sin consultas adicionales |
| Stock hasta | misma clase/FXML #stockHasta | Igual; extremo >= desde | Mismos casos aplicados separadamente | Corregido, vacío y rango preservados |
| Costo desde | misma clase/FXML #costoDesde | Decimal no negativo; vacío abierto | AU81 caracterizacion81DeAmbosExtremosEnterosYDecimales | GREEN, sin corrección |
| Costo hasta | misma clase/FXML #costoHasta | Igual; extremo >= desde | Mismos casos aplicados separadamente | GREEN, sin corrección |
| DNI empleado | EmpleadoFormController / formularios/empleado-form.fxml#dni | 8 ASCII, rechazo completo | EmpleadoMascarasTest y EmpleadoMascarasJarIT | Sin cambios; ceros y selección protegidos |
| DNI/RUC/teléfono cliente | AtencionFormController, ValidationUtils / formularios/atencion-form.fxml | Contrato previo de documentos/teléfono | MascaraDocumentoAtencionTest y regresión general | Sin defecto nuevo demostrado; no se alteran |
| Precio/cantidad de servicios | Servicio, DetalleOrden, AtencionService | Catálogo BigDecimal; cantidad 1, sin control editable de precio/cantidad | LimitesGuardadoServiceTest y regresión de Atención | No procede añadir máscara |
| Importe de pago | PagoFormController / formularios/pago-form.fxml#monto | Solo lectura; monto persistido de la orden | PagoServiceCaracterizacionTest; PagoCicloVidaTest | Sin máscara nueva, sin reparsear texto monetario |
| Número de operación | PagoFormController / pago-form.fxml#nroOperacion | Texto opcional, no cantidad numérica | FinanzasFormRegressionTest; pruebas de documentos 8.1 | No se restringe a dígitos; XLSX lo escribe como STRING |

En enteros se ensayan escritura carácter a carácter, inserción de fragmento,
reemplazo seleccionado, cursor intermedio, Backspace/Delete, borrado total, cero,
2147483647, exceso de longitud y -5 / +5 / 1,5 / 1.5 / espacios / a12b.
Diez dígitos no garantizan representabilidad int: 2147483648 se sigue rechazando
al validar/guardar, como en las pruebas anteriores.

En decimales se ensayan 12,50, selección y cursor, borrado, 9999999999.99,
tercer decimal, dos separadores, texto mixto, espacios, signos, .5, ,5 y 1.
Los borradores vacío o separador aislado se conservan durante edición;
no se confunden con un valor de dominio válido. LimitesDatos sigue rechazando
escala y precisión no representables sin redondeo.

## 5. Servicio, consulta e instantánea

- PeriodoReporte convierte fechas inclusivas a LocalDateTime semiabiertos.
- PagoRepository.consultarIngresos usa una proyección constructora IngresoReporte:
  ID de pago/orden, fecha, método, monto y referencia de operación. Une solo
  metodoPago (N:1), sin detalle_orden, cliente ni servicios; orden estable fecha/ID.
- ReporteIngresosService es una consulta readOnly: verifica FINANZAS antes de
  acceder a pagos y construye ReporteIngresos con List.copyOf.
- ReporteIngresos contiene metadatos, pagos escalares y las únicas reglas de suma
  y desglose BigDecimal. No salen entidades lazy ni se usa SUM(DISTINCT monto).
- ReporteExportacionService exige ausencia de transacción exterior. La lectura
  termina antes de generar el archivo; revalida identidad, permisos y vigencia de
  la vista antes de publicarlo. No contiene métodos de escritura de negocio.
- EmpleadoGestionService.exportarXlsx aplica el mismo control de identidad y
  administrador antes de generar y antes de publicar, sin consultar filas ocultas.

## 6. Documentos y publicación

**XLSX financiero.** Hoja Ingresos: título, período, generación, cantidad, total
(B6), desglose por método y detalle Pago/Orden/Fecha/Método/Importe/Operación;
total al pie recibido del mismo DTO. Fechas son celdas numéricas con formato
dd/mm/yyyy hh:mm; importes son NUMERIC con formato S/ y dos decimales. No hay
fórmulas de datos de usuario. Si un total supera 15 cifras de céntimos o no
conserva los céntimos al convertirlo a double, Excel se rechaza con error seguro:
no se publica un total alterado. Encabezados, anchos y autofiltro. Desde 8.1D,
el resumen financiero se desplaza con el resto de la hoja, sin inmovilización.

**PDF.** A4, GATRIX/Gatrix Carwash, período, generación Lima, moneda, resumen,
desglose y tabla de detalle; encabezado de detalle repetido y número de página.
Caso sin ingresos con mensaje explícito. Prueba de 180 pagos: siete páginas.
Se carga Liberation Sans del JAR de PDFBox y se incorpora por subconjunto.
Acentos, ñ, operaciones y S/ se verifican por extracción y render. Caracteres sin
glifo en esa fuente se representan con ?; no se promete cobertura universal de
escrituras o emoji.

**XLSX empleados.** Una hoja; exactamente Código, DNI, Nombres, Apellidos, Cargo,
Estado, Usuario y Estado cuenta, en ese orden. Identificadores y todos los textos
son STRING, incluidos valores vacíos y textos que comienzan =, +, - o @. Sin
fórmulas, hashes, contraseñas ni ultimoAcceso. Orden de entrada igual al CSV,
independiente de la ordenación visual de una página de TableView.

Verificación de archivos reales: POI reabre y comprueba literalmente 00123456,
=1+1, +1, -1, @SUM(1), vacíos y Unicode, además de CellType.STRING.
La inspección directa del OOXML confirma celdas tipo s, sharedStrings con los
literales y ausencia de fórmulas. El render del runtime de hojas importado
coercionó cadenas numéricas/vacías en la previsualización de Empleados; ese
preview no se usa como evidencia de fidelidad de identificadores. La apertura
en Excel/LibreOffice real permanece en el checklist manual. Los previews del
XLSX financiero, el PDF y el diálogo sí se revisaron visualmente.

**Publicación.** PublicadorArchivo es una utilidad concreta para estos documentos:
temporal en la carpeta elegida, cierre del generador y revalidación antes de
publicar. Un nombre nuevo se publica mediante enlace duro, que falla si apareció
otro archivo; ATOMIC_MOVE sin REPLACE_EXISTING no garantizaría esa exclusividad.
Reemplazar exige confirmación explícita de UI y usa ATOMIC_MOVE. No hay fallback
de copia parcial. Se limpian temporales ante fallo y se rechazan directorios o
enlaces simbólicos como destino. Cancelar el selector no genera ni consulta.
El flujo Word original no se modificó.

Los mensajes de error no muestran rutas ni mensajes técnicos. FxRequest registra
diagnóstico sanitizado. No hay reintento automático de archivos. Un sistema de
archivos sin enlaces duros o sin reemplazo atómico producirá un fallo seguro;
probar la carpeta de distribución real antes de aceptarlo.

**Licencias.** Selección verificada en fuentes primarias:
[PDFBox 3.0.8 y Java mínimo](https://pdfbox.apache.org/download.html),
[dependencias](https://pdfbox.apache.org/3.0/dependencies.html),
[Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0).
No se incorpora iText. Se conservaron los LICENSE/NOTICE originales de PDFBox,
FontBox y POI en sus JAR. Liberation Fonts usa SIL OFL 1.1; su copyright y licencia
completa están en META-INF/LICENSE del PDFBox distribuido. AVISOS-REPORTES.txt
describe esos recursos dentro del JAR. No hay fuente privada o comercial.

## 7. Relación con cierre de caja 8.6

Los exportadores reciben un ReporteIngresos independiente de JPA y no ejecutan
consultas ni recalculan pagos de una orden. Una futura lectura autorizada del
snapshot histórico de un cierre podrá construir este modelo con los importes y
métodos conservados de ese cierre, sin consultar el catálogo vigente para cambiar
su contenido. Generación y publicación quedan después de esa lectura/commit.
No se añadió cierre persistente, lock de día, anulación o confirmación de caja.
El diálogo anterior Cerrar Caja conserva su comportamiento previo.

## 8. Evidencia TDD real

Las salidas extensas, XML Surefire, documentos y renders están en target/8-1
o target/surefire-reports. No se incorporan logs ni capturas a docs.

| Paso | Ejecución observada |
|---|---|
| Línea base con código original | 174 casos, 0 fallos, 0 errores, 1 omisión |
| RED T15 contra implementación original | AlmacenFormValidationTest#cantidadesRechazanPegadoAmbiguoSinCambiarSeleccion: 1 caso, 1 fallo, 0 errores, 0 omisiones; reemplazar selección de 1234 con -5 produjo 154 |
| GREEN máscaras y contrato de reporte | 23 casos, 0 fallos, 0 errores, 1 omisión |
| Archivos y contrato financiero | 27 casos, 0 fallos, 0 errores, 1 omisión |
| Servicios de exportación, archivos y reporte | 12 casos, 0 fallos, 0 errores, 0 omisiones |
| Primera regresión sin datasource | 926 casos, 0 fallos, 0 errores, 10 omisiones |
| Focal ampliada y revisión de paginación | 57 casos, 0 fallos, 0 errores, 3 omisiones |
| PostgreSQL real 8.1 | 4 casos, 0 fallos, 0 errores, 0 omisiones |

Se escribieron primero los contratos ReporteIngresosTest, ReportesArchivosTest y
Exportaciones81ServiceTest. Las primeras compilaciones de los contratos nuevos
no pudieron resolver APIs todavía inexistentes; se registran como contrato nuevo
pendiente de implementación, **no como fallos de producto ni como pruebas
ejecutadas**. El RED funcional demostrado es T15. No se inventa un RED para los
decimales, el CSV ni comportamientos de documentos que pasaron caracterización.

REFACTOR focal: utilidad de publicación y estilos compartidos entre los nuevos
documentos; pequeña corrección visual del separador de filas y control de salto
de cabecera PDF, seguida por la focal ampliada. No se refactorizó emisión Word.

Incidencias de entorno separadas: Mockito self-attach agotó el tiempo en el
primer intento JavaFX; se interrumpió esa ejecución y se repitió con agente al
inicio. Maven requirió acceso a su caché para descargar PDFBox. La primera
conexión local al clúster nuevo falló bajo sandbox; el arnés lo apagó sin instalar
el esquema. La repetición autorizada superó la prueba. Ninguno cuenta como RED.

## 9. Reproducción y resultados finales

Desde la raíz, con escritorio gráfico y dependencias Maven resueltas:

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
./mvnw.cmd -v
./mvnw.cmd test '-Dtest=AlmacenFormValidationTest,AlmacenUxFiltrosTest,ReporteIngresosTest,ReportesArchivosTest,Exportaciones81ServiceTest,Reportes81UiTest,ReportesPermisos81Test' '-DargLine=-javaagent:C:/Users/Eduardo/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar'
./mvnw.cmd package '-DskipTests'
./mvnw.cmd test '-Dtest=*Test,!SistemaGatrixApplicationTests,*JarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-DargLine=-javaagent:C:/Users/Eduardo/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar' '-Dsurefire.forkedProcessTimeoutInSeconds=420'
./docs/tdd/reportes-exportaciones-8-1/Invoke-ReportesPostgres.ps1
git diff --check
```

El agente Mockito es una opción de esta ejecución, no una dependencia ni ruta
privada incrustada en la aplicación. Adaptar JDK/caché a otro equipo.
SistemaGatrixApplicationTests no se ejecuta contra la configuración dev: el
contexto completo se verificó mediante la IT protegida con validate.

Resultado final del 22/11/2026, después de corregir los dos instrumentos descritos:

| Comprobación final | Casos | Fallos | Errores | Omisiones |
|---|---:|---:|---:|---:|
| Regresión sin datasource + recursos/JarIT | 947 | 0 | 0 | 0 |
| PostgreSQL real protegido (ejecución independiente) | 4 | 0 | 0 | 0 |

La ejecución final de Maven terminó BUILD SUCCESS en 3:21 min.
Compilación y package -DskipTests: BUILD SUCCESS con JDK 21. El JAR
target/sistemaGatrix-0.0.1-SNAPSHOT.jar incluye las vistas, exportadores,
PDFBox/FontBox/pdfbox-io 3.0.8, fuente Liberation y avisos originales, y excluye
application-dev.properties. Se comprobó el ZIP anidado, no solo los nombres
de dependencias del POM. FXML real usa fábrica Spring, incluyendo el nuevo diálogo
desde el JAR. El control visual de 900x600 mide el layout sin confundirlo con
la sombra decorativa. No fue necesario cambiar el FXML por esa medición.

Se revisaron PDF de cero y 180 pagos, con texto extraíble y render de primera/última
página, XLSX financieros importados/reabiertos y XLSX de Empleados reabierto por
POI e inspeccionado en OOXML. Los ejemplos regenerables y la captura de UI están
exclusivamente en target/8-1/documentos. No se suman ejecuciones intermedias,
repeticiones ni resultados históricos para construir los totales finales.

El primer recorrido con JAR ejecutó 947 casos: 1 fallo, 0 errores, 0 omisiones.
La prueba nueva esperaba AVISOS-REPORTES.txt dentro de BOOT-INF/classes/META-INF;
Spring Boot lo conserva correctamente en META-INF de la raíz. Se inspeccionó
el ZIP real y se corrigió únicamente esa expectativa de la prueba. No era un
archivo faltante ni un defecto de distribución. El intento se conserva como
regresion-final-jar-intento1.log; no se presenta como RED de producto.

El segundo recorrido también ejecutó 947 casos con 1 fallo, 0 errores y
0 omisiones: una nueva comprobación visual midió boundsInLocal, que incluye
la sombra CSS, hasta y=606 en una escena de 600. La captura mostró los controles
y botones íntegros. Se corrigió el instrumento para medir layoutBounds;
no se modificó FXML ni se clasifica la sombra como defecto funcional.
La focal de diagnóstico red-layout.log (1 caso, 1 fallo) conserva la medición
inicial; regresion-final-jar-intento2.log conserva el recorrido.

## 10. PostgreSQL protegido

Invoke-ReportesPostgres.ps1 es un arnés nuevo de 8.1. No invoca ni modifica
Invoke-Regresion.ps1 de 7F.1 y no omite ninguna guarda de ese arnés.

Exige rama exacta, puerto 55581 libre, ruta aleatoria NUEVA bajo target y usuario
reportes_81. Escucha solo en 127.0.0.1. Comprueba host, puerto, base, usuario y
data_directory antes de CREATE DATABASE, antes de COMMENT y antes del SQL 01
completo sobre public vacío. El SQL 02 no se ejecuta. La IT comprueba además la
ruta real dentro de target, prefijo del directorio y marcador aleatorio de la
base ANTES de entregar el datasource a Hibernate. Usa perfil propio, validate
y credenciales sintéticas locales; no lee DB_URL ni application-dev.properties.

Los fixtures tienen siete pagos, con estados y horas de borde; cada orden tiene
dos detalles para detectar multiplicación y dos pagos tienen igual monto para
detectar un SUM(DISTINCT) incorrecto. Las órdenes son de 2020 y sus pagos de
2026/2027, verificando que manda el cobro. La IT también verifica ausencia de
cambios en pagos/comprobantes tras fallo de archivo.

El arnés detiene exclusivamente el data_directory de su propia invocación y
conserva los archivos regenerables en target. No borra bases ni directorios,
no reutiliza clústeres anteriores y no se conecta a bases habituales.

## 11. Permisos y JavaFX

FINANZAS conserva administrador/recepcionista; operario denegado. Empleados XLSX
exige administrador. AccesoService continúa recargando usuario/empleado activos;
no se cachean cargos. Pruebas con mocks de repositorio, matriz de cargos real,
usuario revocado en PostgreSQL y sesión cambiada durante generación.

ReporteIngresosController es prototype; el diálogo usa DialogManager y fábrica
Spring. Generación y publicación ocurren fuera de FX mediante FxRequest.read,
con prevención de doble envío. El cierre marca AtomicBoolean de vigencia y
descarta callbacks; el servicio comprueba esa vigencia antes de publicar.
Empleados captura la identidad junto con la carga de lista; cambiar sesión no
autoriza exportar una lista previa. Ninguna lambda de trabajo accede a controles.
Los callbacks de otra identidad se descartan según FxRequest. Los errores de
autorización se delegan primero a Navigator.tratarAutorizacion.

## 12. Riesgos y aceptación manual pendiente

- Exportadores en memoria: sin streaming ni límite paginado de filas; evaluar
  volúmenes históricos grandes antes de 8.6.
- Los nuevos XLSX rechazan totales fuera de la precisión segura de Excel.
- PDFs cubren la tipografía incorporada; glifos no disponibles se muestran como ?.
- Sistemas de archivos sin enlace duro/reemplazo atómico fallan de forma segura;
  verificar almacenamiento de red, carpeta sin permisos y visor Excel abierto
  en el equipo de destino. El bloqueo NOSHARE_DELETE sí se probó en Windows.
- CSV original conserva su flujo previo; no se afirma que esta etapa añadiera
  reautorización o ejecución asíncrona a esa ruta.
- No se corrige automáticamente la zona de timestamps históricos.
- Sin prueba de rendimiento a gran escala ni aceptación en otro Windows.

Checklist humano:

- [ ] Probar teclado y pegado desde Excel en todos los campos de la matriz.
- [ ] Comparar diario, semana, mes y rango con pagos sintéticos conocidos.
- [ ] Abrir PDF y XLSX en los lectores reales; revisar siete páginas, acentos,
  formatos de fecha, filtros y total general/desglose/detalle.
- [ ] Comparar CSV y XLSX de Empleados con filtros y varias páginas, incluyendo DNI 00.
- [ ] Cancelar selector y reemplazo; probar destino inaccesible y archivo abierto.
- [ ] Cerrar/navegar o cambiar sesión durante generación; comprobar ausencia de
  mensajes/datos de la sesión anterior y de publicación pendiente.
- [ ] Repetir por administrador, recepcionista y operario, incluyendo revocación.
- [ ] Aceptar instalación nueva con pgAdmin y distribución en equipo de destino.

## 13. Estado Git y archivos de revisión

No se ejecutó commit ni push. Cambios sin staging sobre la rama obligatoria.
El inventario completo se obtiene con git status --short y git diff --stat;
los archivos nuevos deben incluirse al revisar porque diff no los enumera.

Java productivo: controladores de Producto/Movimiento/FiltrosAlmacén,
Empleados/Finanzas, nuevo ReporteIngresosController, PagoRepository,
PagoService, EmpleadoGestionService, ReporteIngresosService,
ReporteExportacionService, PeriodoReporte, IngresoReporte, ReporteIngresos,
ReporteIngresosPdfExporter, ReporteIngresosXlsxExporter, EmpleadosXlsx,
PublicadorArchivo, EstilosXlsx, ValidationUtils y FxExecutor.
FXML: empleados.fxml, finanzas.fxml y nuevo reporte-ingresos.fxml.
POM: PDFBox 3.0.8. Recurso de avisos: META-INF/gatrix/AVISOS-REPORTES.txt.
README principal actualizado por las nuevas acciones visibles.

Pruebas nuevas: ReporteIngresosTest, ReportesArchivosTest,
Exportaciones81ServiceTest, ReportesPermisos81Test, Reportes81UiTest,
Reportes81JarIT, ReportesIngresosPostgresIT y helper MascarasNumericas81.
Ampliadas: AlmacenFormValidationTest, AlmacenUxFiltrosTest,
PagoServiceCaracterizacionTest y constructor de EntregarOrdenTest.
Instrumento nuevo: Invoke-ReportesPostgres.ps1.

Los dos SQL académicos, el arnés 7F.1, CSV y exportación Word deben conservar
huella idéntica a HEAD. La comprobación final de huellas y diff se registra debajo.

Comprobación ejecutada: git diff --check devolvió 0; los 23 archivos nuevos
se comprobaron además por espacios finales y salto final, con 0 incidencias.
Verificar-Documentacion.ps1: 83 Markdown, 457 enlaces locales, 1 ancla,
0 fallos, 0 capturas y 0 logs en docs. git diff --exit-code HEAD sobre SQL 01/02,
arnés 7F.1, EmpleadosCsv, ComprobanteWordExporter y ComprobanteExportacionService:
sin diferencias.

Huellas actuales y HEAD coincidentes:

- SQL 01: 498a7d3ede0c65f31c3d84641c746963ee348dcd.
- SQL 02: 4675eb17d7bb0e6b44a8bf23c4063dadaa60d985.

Inventario de entrega: 41 archivos con cambios sin staging (21 Java productivos,
12 archivos de pruebas/helper, 3 FXML, POM, README principal, recurso de avisos y
2 archivos de documentación/instrumentación). HEAD se mantiene en
18109e4affdd3030a4406f09ed63507381764da3.

## 8.1D — Correcciones de aceptación manual

Ejecución del 22/11/2026. Los resultados de las secciones anteriores pertenecen
a 8.1; esta sección distingue las comprobaciones nuevas y las pendientes.
Se conservó la rama feat/reportes-exportaciones-8-1 y HEAD
18109e4affdd3030a4406f09ed63507381764da3. El worktree inicial de esta subfase
ya tenía los cambios de 8.1 y ajustes del propietario; no estaba limpio.
Se guardaron inventario, diff y huellas iniciales en target/8-1d.

### Diagnóstico de los registros aparentemente omitidos

No se reprodujo pérdida de registros. Se siguió la cadena PagoRepository →
ReporteIngresosService → ReporteIngresos → exportadores → documentos reabiertos,
incluyendo apertura real de los archivos facilitados por el propietario.

- Los PDF/XLSX gatrix-ingresos-2026-10-28 de Descargas indican el período
  **28/10/2026–22/11/2026**, 15 pagos, IDs 16–30 y S/ 610.00. El PDF tiene una
  página, con esos quince pagos. El XLSX contiene los mismos registros en una
  sola hoja, sin filas ocultas ni área de impresión que recorte el detalle.
- El XLSX anterior inmovilizaba quince filas; eso reducía el espacio de lectura,
  pero no eliminaba pagos. Se abrió en Microsoft Excel 2016 y el PDF en Brave.
- El propietario confirmó después que había confundido el rango con los IDs;
  su nuevo PDF **11/10/2026–22/11/2026** sí presenta la paginación correcta.
  Se encontró también ese PDF en Descargas (gatrix-ingresos-2026-10-11.pdf)
  y se comprobó su contenido: dos páginas numeradas, IDs 1–16 en la primera
  y 17–30 en la segunda, sin repeticiones, con total S/ 1,260.00. Coincide
  con el XLSX generado a continuación desde la aplicación.
- Se repitió expresamente ese rango **desde el diálogo de la aplicación Gatrix
  que el propietario dejó abierta**, eligiendo Personalizado y XLSX. La aplicación
  mostró «Reporte guardado correctamente». El archivo generado es
  target/8-1d/manual-sistema/ingresos-30-sistema.xlsx.
- Se abrió ese archivo en Microsoft Excel: resumen 30 pagos, S/ 1,260.00,
  primera fila de detalle con ID 1 y última con ID 30. Al navegar al final se
  observaron los pagos 8–30 y el total de la fila 46; el resumen se desplazó
  normalmente. La inspección OOXML verificó IDs 1–30, una aparición por ID,
  treinta filas consecutivas 16–45, una hoja, ninguna fila oculta, ningún
  Freeze Pane y ninguna área de impresión restrictiva. La apertura no requirió
  reparación del libro. No se guardaron cambios desde Excel.
- Reconciliación de ese documento: Efectivo 5 / S/ 265.00; Plin 10 / S/ 375.00;
  Tarjeta 8 / S/ 355.00; Transferencia 4 / S/ 150.00; Yape 3 / S/ 115.00.
  La suma de los treinta importes, del desglose y del total es S/ 1,260.00.

No se cambiaron consulta, sumas, DTO ni exportador PDF para corregir un defecto
no demostrado. No se consultó directamente la base habitual: la única consulta
con datos del propietario fue la exportación de lectura solicitada desde la UI.
Las demás comprobaciones SQL se realizaron con el arnés aislado.

### Cambios productivos focales

**XLSX financiero.** Se retiró createFreezePane. Se conserva el diseño: título,
período, generación, resumen, desglose, encabezado y todos los pagos verticalmente
en la misma hoja. No se creó Excel Table: el desplazamiento normal solicitado
queda resuelto sin incorporar comportamiento de encabezado dependiente del visor.
El encabezado existe en su fila, sin prometer que sea sticky durante scroll.
Autofiltro, tipos NUMERIC de importes, precisión protegida y orden siguen iguales.
EmpleadosXlsx no se modificó y conserva Freeze Pane de una sola fila; sus textos
e identificadores siguen siendo STRING. CSV conserva su código y protección.

**Fechas.** La causa reproducida era usar solo DatePicker.getValue() mientras el
editor contenía un borrador distinto o inválido; además el converter habitual
podía normalizar 31/02/2026 a 28/02/2026 al confirmar. Ahora se valida y utiliza
el texto editable completo dd/MM/aaaa con ResolverStyle.STRICT. Los valores
seleccionados en calendario sincronizan ese texto. Un converter conserva el
borrador inválido al perder foco, incluso sin selección anterior, y permite
corregirlo o borrarlo después. No hay normalización silenciosa de fechas imposibles.

Una FormValidationSession por apertura muestra borde rojo y mensaje específico
bajo cada campo, con debounce de entrada de 300 ms. Falta de inicio/fin indica
obligatoriedad; formato, texto arbitrario, incompleto o imposible indican fecha
válida y formato dd/MM/aaaa. El rango invertido tiene mensaje propio y bloquea
la exportación, sin pintar en rojo dos fechas individualmente válidas. Al corregir
se limpian estilos y mensajes. Diario/Semanal/Mensual ignoran el campo fin;
Personalizado lo exige. Cambiar modalidad conserva valores/borradores. Validación
inválida no abre selector, llama al servicio ni genera un archivo. Se revalida
antes de exportar y se usa el período escrito aunque no se haya pulsado Enter.
La sesión de validación y el temporizador se liberan al descartar la vista.
Se mantienen America/Lima, lunes y límites semiabiertos inclusivos para el usuario.

**Diálogos.** DialogManager dimensionaba la escena con el ancho/alto del owner
(mínimos 900×600); las tarjetas VBox sin máximo de alto se estiraban dentro del
StackPane. Se añadió una política optativa dialog-size-content a Pago, Cierre
de caja y Reportes. Sus tarjetas limitan el alto al preferido y declaran ancho
propio; DialogManager calcula tamaño por contenido tras CSS, lo limita al área
visual de la pantalla y lo centra respecto al propietario sin salir de ella.
Se conserva propietario, WINDOW_MODAL, StageStyle.TRANSPARENT, no redimensionable,
animación, autorización, cierre y descarte. Se reserva espacio para mensajes
de fechas, evitando saltos y recortes al validarlas. No se implementó cierre real.
La inspección visual adicional detectó elipsis en los dos textos explicativos
del reporte tras compactarlo: se conservó su alto preferido al envolver texto.
Una aserción de alto suficiente para cada Label visible con wrapText reprodujo
dos fallos de los seis casos y después pasó tras el cambio focal del FXML.

También se comprobó el color efectivo del DatePicker, no solo la presencia de
field-error. La regla posterior .date-picker del CSS general prevalecía sobre
el color de error: ocho casos reprodujeron borde gris pese a tener la clase.
forms.css añade una regla más específica limitada a dialog-size-content para
el borde inválido normal/enfocado. Las pruebas verifican el Paint rojo real
después de applyCss y su limpieza al corregir, además del mensaje cercano.

Inventario estático adicional: Filtros, Empleado, Movimiento y Producto comparten
tarjeta sin máximo de alto preferido; Atención limita el alto, e Historial,
Notificaciones y Boleta tienen tamaños o scroll propios. Su comportamiento
dinámico completo no se declara corregido: queda identificado como D17 en
[DEUDAS-TECNICAS](../../DEUDAS-TECNICAS.md). La política anterior se conserva en
esos formularios para no extender esta subfase a un rediseño general.

### TDD y caracterización ejecutados ahora

| Ejecución / evidencia bajo target/8-1d | Casos | Fallos | Errores | Omisiones | Interpretación |
|---|---:|---:|---:|---:|---|
| baseline.log | 177 | 0 | 4 | 1 | Instrumento CSV buscaba el antiguo texto exacto «Exportar», cambiado por el propietario a «Exportar a CSV»; no es defecto de exportación |
| caracterizacion-archivos-antes.log | 8 | 1 | 0 | 0 | Siete escenarios de contenido completos sobre código anterior; solo falla el nuevo contrato UX sin congelación |
| red-fechas.log | 11 | 11 | 0 | 0 | RED real: editor inválido usa valor anterior, normalización y falta de error específico |
| red-dialogos.log | 6 | 6 | 0 | 0 | RED real: estiramiento/tamaño heredado en los tres diálogos, owner normal/maximizado |
| green-fechas-final.log | 11 | 0 | 0 | 0 | GREEN de los once casos RED de fechas; después se añadió el caso de exportación sin Enter |
| focal-completa.log | 136 | 0 | 0 | 1 | Contratos nuevos y regresión relacionada; JarIT sin propiedad de JAR en esa focal |
| red-textos-layout.log | 6 | 2 | 0 | 0 | Elipsis al compactar el diálogo de Reportes |
| green-textos-layout.log | 18 | 0 | 0 | 0 | Diálogos y fechas tras preservar alto de textos explicativos |
| red-borde-fecha.log | 8 | 8 | 0 | 0 | CSS normal ocultaba el borde rojo efectivo del DatePicker |
| green-visual-final.log | 18 | 0 | 0 | 0 | Fechas y dimensiones con texto completo y borde rojo efectivo |
| postgres.log | 5 | 0 | 0 | 0 | PostgreSQL protegido, incluida nueva caracterización de treinta pagos |

No se fabrica RED de pérdida de pagos: los siete casos de integridad ya pasaban
antes de editar los exportadores. Retirar Freeze Panes es un ajuste UX solicitado.
El selector del test CSV se adaptó al rótulo actual conservando sus cuatro casos
y aceptando también el texto anterior; no se cambió el botón del propietario ni
el flujo CSV. Los intentos intermedios de fechas detectaron y corrigieron el
descarte de texto de la skin JavaFX y la recuperación que impedía borrar después.
Se conservan los logs de diagnóstico sin contarlos como casos finales adicionales.
El primer intento de comprobación CSS (green-borde-fecha.log: 18 casos,
0 fallos, 1 error, 0 omisiones) instalaba la skin después de editar un campo
vacío, restaurando su selección inicial antes de pulsar el botón. Se corrigió
la fixture para abrir el Stage e instalar la skin antes de introducir texto,
igual que en la interacción real. No se atribuye ese orden artificial a un
defecto productivo ni se relaja la aserción de ausencia de selector/servicio.

Pruebas nuevas: ReportesIntegridad81DTest (8), ReportesFechas81DTest (12) y
DialogosDimensiones81DTest (6): **26 casos**. ReportesIngresosPostgresIT incorpora
**1 caso** a los cuatro existentes. No se elimina ninguna prueba anterior.
La fixture Reportes81UiTest registra la factoría de validación y su sesión prototype.

- Integridad: 0, 1, 15, 16, 30, 31 y 180 pagos, identificadores reconocibles,
  todos ordenados y únicos en DTO/PDF/XLSX; cantidades, suma BigDecimal y métodos;
  todas las páginas PDF numeradas y renderizadas para 0/30/180; XLSX reabierto
  por POI en una hoja, sin filas ocultas ni recorte de impresión. Se conserva
  el encabezado y el tipo NUMERIC de cada importe.
- JavaFX/FXML real: texto, formato, fechas imposibles/incompletas/vacías, cada
  campo por separado, rango invertido/válido, corrección, cambios de las cuatro
  modalidades, pérdida de foco y exportación del editor sin Enter; comprobación
  de estilos/mensajes y ausencia de llamadas al servicio/selector ante error.
- Dimensiones: tres diálogos × owner normal/maximizado; tamaño preferido,
  contenido, centrado y límites relativos a Screen, sin resolución fija;
  modalidad, propietario y estilo conservados. Capturas regenerables de los
  seis layouts y dos estados de validación en target/8-1d/visual.
- SQL: treinta pagos sintéticos de cinco métodos, mismo importe exacto que DTO,
  PDF y XLSX, todos sus IDs/operaciones completos; rango amplio devuelve 30 y
  restringido 15, sin alterar datos por exportar. Los cuatro casos previos cubren
  estados excluidos, bordes temporales, detalle de orden múltiple, autorización
  y fallo de publicación sin cambios financieros.

El arnés 8.1 se ejecutó sin modificaciones y creó un clúster exclusivo nuevo
bajo target, puerto 55581; verificó identidad y terminó deteniéndolo. Se mantiene
Hibernate validate. No se borraron ni modificaron bases existentes, ni se alteró
el arnés 7F.1 o los SQL 01/02. La lectura UI expresamente solicitada es distinta
de esas pruebas de integración aisladas.

### Regresión final y revisión

Comandos reproducibles de esta subfase (además del empaquetado y regresión general
de la sección 9), desde la raíz y con JAVA_HOME/agente Mockito allí indicados:

```powershell
./mvnw.cmd test '-Dtest=ReportesIntegridad81DTest,ReportesFechas81DTest,DialogosDimensiones81DTest,Reportes81UiTest,ReportesArchivosTest,Exportaciones81ServiceTest,ReportesPermisos81Test,EmpleadosCsvExportacionTest' '-DargLine=-javaagent:C:/Users/Eduardo/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar'
./docs/tdd/reportes-exportaciones-8-1/Invoke-ReportesPostgres.ps1
./docs/tdd/cierre-academico-7f3/Verificar-Documentacion.ps1
git diff --check
```

Resultados finales nuevos, tras los ajustes visuales y con JAR reempaquetado:

| Comprobación | Casos | Fallos | Errores | Omisiones |
|---|---:|---:|---:|---:|
| Regresión sin datasource + JAR (regresion-final.log, 18:44:52) | 973 | 0 | 0 | 0 |
| PostgreSQL protegido, ejecución independiente (postgres.log) | 5 | 0 | 0 | 0 |

Compilación y package con JDK 21: BUILD SUCCESS (package-final.log).
Regresión final: BUILD SUCCESS, 2:41 min. Una primera ejecución integral anterior
al ajuste de textos/CSS también pasó 973/0/0/0; se conserva como
regresion-antes-ajuste-textos.log y no se suma a los resultados finales.
No se suman focales, intentos RED/GREEN ni los 947/4 históricos.
La suite final incluye las comprobaciones de permisos/sesión, FxRequest/FxExecutor,
publicación segura/cancelación/bloqueo, Empleados CSV/XLSX, pagos, Finanzas,
comprobantes Word y recursos/FXML desde el JAR.

Se revisaron visualmente los seis layouts de los tres diálogos, la fecha
imposible (borde rojo real/mensaje/botón deshabilitado) y el rango invertido
(mensaje de relación, sin bordes rojos individuales). PDF final sintético de
30 pagos: dos páginas; de 180: siete. El fixture usa IDs 1001 en adelante y
operaciones PAGO-QA reconocibles: el extractor verifica ambos identificadores,
su unicidad y su orden en todas las páginas. El conteo de páginas depende del
alto real del contenido, no de un límite artificial de quince pagos.
Los PDF se reabren y todas las páginas se renderizan con PDFBox. Las capturas
de fechas y los renders de los documentos se conservan en target, no en docs.
Los tres FXML y forms.css dentro del JAR coinciden byte a byte con las fuentes
actuales; se verificó fuente incorporada, avisos/licencias y exclusión de la
configuración privada. Los dos archivos originales de Descargas conservaron
sus SHA-256 tras abrirlos en sus visores.

Cambios propios de 8.1D: ReporteIngresosController, ReporteIngresosXlsxExporter,
DialogManager; reporte-ingresos.fxml, pago-form.fxml, cierre-caja.fxml y forms.css; tres
tests nuevos, fixtures Reportes81UiTest y EmpleadosCsvExportacionTest, extensión
de ReportesIngresosPostgresIT, este informe y D17. No se cambió el POM en 8.1D.
Exportador PDF, consulta, servicios/DTO financieros, PagoService, permisos,
publicador, exportador Word y código/FXML de Empleados se conservan respecto
a la instantánea inicial de esta subfase. Los cambios previos de 8.1 siguen
presentes en Git y no deben confundirse con nuevas modificaciones de 8.1D.

### Aceptación manual restante

- [x] Abrir los archivos originales y distinguir quince pagos reales de pérdida.
- [x] Exportar desde Gatrix 11/10/2026–22/11/2026; abrir en Excel y verificar 30,
  IDs 1–30, total/desglose S/ 1,260.00 y desplazamiento sin congelación.
- [x] Registrar confirmación del propietario de su PDF de treinta pagos paginado.
- [ ] Con el build actualizado, recorrer fechas erróneas/corrección con teclado
  y calendario y los tres diálogos normal/maximizado en el escalado del equipo.
- [ ] Repetir dimensiones en otras resoluciones/DPI, incluyendo errores visibles.
- [ ] Revisar manualmente CSV/XLSX Empleados, Word y cancelación/archivo bloqueado,
  sesión cambiada y permisos por cargo en el equipo de destino.
- [ ] Revisar PDF sintético de 180 pagos en visor real y XLSX en LibreOffice;
  no se atribuye a Microsoft Excel la aceptación de otros clientes.

Sin commit, push ni cambios de rama. La evidencia técnica prepara la revisión;
el cierre funcional corresponde a la aceptación del propietario.

Estado final verificado: quince archivos cambiados en 8.1D (tres Java productivos,
tres FXML, un CSS, seis archivos de pruebas y dos documentos). El worktree
acumulado de 8.1/8.1D contiene cincuenta archivos cambiados/nuevos, sin staging;
ningún archivo de la instantánea inicial fue eliminado. HEAD permanece en
18109e4affdd3030a4406f09ed63507381764da3. El inventario exclusivo de esta subfase
se conserva en target/8-1d/archivos-cambiados-subfase.txt, calculado comparando
SHA-256 con el inicio, sin atribuirnos cambios previos del propietario.

git diff --check: salida 0; revisión adicional de espacios finales y salto de
línea en los quince archivos: cero incidencias. Comprobación documental:
83 Markdown, 459 enlaces locales, 1 ancla, cero fallos, cero capturas y cero logs
en docs. SQL 01/02, arnés 7F.1, CSV y Word permanecen idénticos a HEAD;
los demás archivos protegidos de 8.1 conservan sus huellas iniciales de 8.1D.
Puerto aislado 55581 sin listener después de terminar el arnés.
