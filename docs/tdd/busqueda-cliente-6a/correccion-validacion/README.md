# Corrección de validación de 6A — 15/11/2026

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

El usuario confirmó que las pruebas funcionales manuales de 6A pasaron y solicitó
corregir exclusivamente el estado visual de Cliente y el mensaje de documento
obligatorio antes del commit/PR. No se hizo commit ni push.

## Inspección y causas

Rama `feature/atencion-busqueda-cliente-6a`, HEAD
`246ec6f33182b44279ac4810f5abf987a72179ca`. El estado inicial conservaba los
cambios de 6A sin commit; no había modificaciones de capturas históricas.
Se revisaron AGENTS.md, controlador/FXML real, FormValidationSession,
FormValidator, ValidationUtils, CSS, listeners y el método compartido por
Buscar cliente/Ctrl+B.

1. **Cliente:** su regla es `ON_BLUR` con `FormValidator.notEmpty()`. Cambiar
   el texto programáticamente o conservar un nombre manual no ejecuta esa regla.
   Por ello persiste `field-error`; al vaciar un nombre recuperado también podía
   persistir `field-valid`. Son clases CSS gestionadas por la sesión; las
   pseudoclases de foco solo complementan su presentación. `validateFields`
   ya retira las clases incompatibles y calcula el estado según el valor actual.
2. **Documento:** el guard de búsqueda agrupaba vacío y formato/tipo incorrecto
   con el mismo mensaje. Además, el predicado de CE acepta espacios por su patrón
   histórico; al validar el control podía quedar verde aunque la búsqueda rechazaba
   esa entrada como ausente. El servicio ya rechaza blancos y no se modifica.

## Cambio mínimo

Solo cambia código productivo en **AtencionFormController.java**:

- Ejecutar `validation.validateFields(cliente)` al completar el cliente encontrado
  y al terminar `desvincularCliente`. Este último punto cubre tanto la invalidación
  documental como un resultado inexistente, incluso si conserva un nombre manual.
- Priorizar el documento vacío/solo espacios antes de comprobar tipo/formato,
  presentando exactamente **«Por favor, ingrese un número de documento de identidad.»**.
  Se conserva el mensaje de formato para documentos no vacíos inválidos.
- Combinar `FormValidator.notEmpty()` con `documentoSegunTipo` en el registro de
  validación de Documento de este formulario. Así el CE en blanco también conserva
  su estado visual de error. No se cambian validadores globales ni reglas del servicio.

No se fuerzan focos, estilos inline ni clases CSS desde el controlador; no se
limpian errores de otros campos. No se agregan listeners. Permanecen la asociación
por ID, los datos manuales, el cierre por sesión, la consulta exacta asíncrona,
las autorizaciones, el guardado y Enter/Escape. FXML y CSS no necesitan cambios.

Prueba nueva: **BusquedaClienteValidacionTest.java**. Reutiliza el fixture de 6A
con FXML, fábrica Spring y CSS reales; servicios de negocio simulados.

## RED–GREEN–REFACTOR

JDK seleccionado en cada proceso Maven:

```powershell
$env:JAVA_HOME='C:/Users/Eduardo/.jdks/temurin-21.0.12.1'
```

| Evidencia | Comando y resultado real |
|---|---|
| `01-red.log` | `./mvnw.cmd test '-Dtest=BusquedaClienteValidacionTest'`: 11 casos, 6 errores de aserción envueltos por FutureTask |
| `02-red-sin-blur.log` | Mismo comando tras aislar el foco inicial de JavaFX: 11 casos, 7 errores; reproduce también nombre válido manual rojo sin coincidencias |
| `03-green.log` | Primer intento con la selección focalizada siguiente: 58 casos, 2 errores y 1 omitido. Las aserciones detectaron CE con espacios visualmente válido; no se considera GREEN |
| `04-green.log` | Misma selección tras combinar notEmpty en Documento: 58 casos, 0 fallos/errores, 1 omitido por requerir JAR |
| `05-refactor.log` | Selección focalizada tras limitar las revalidaciones a las transiciones necesarias y ampliar cambio documental/reaperturas: **60 casos, 0 fallos/errores, 1 omitido por requerir JAR** |
| `06-entorno.log` | `./mvnw.cmd -v`: Maven 3.9.16, Eclipse Temurin 21.0.12.1 |
| `07-compile.log` | `./mvnw.cmd compile`: BUILD SUCCESS |
| `08-package.log` | `./mvnw.cmd package '-DskipTests'`: BUILD SUCCESS; no se arranca la aplicación |
| `09-regresion.log` | Regresión completa sin PostgreSQL, incluyendo recursos JAR: **529 casos, 0 fallos, errores u omisiones; BUILD SUCCESS** |

```powershell
./mvnw.cmd test '-Dtest=BusquedaClienteValidacionTest,BusquedaClienteFormTest,FormValidationSessionListTest,AlmacenFormValidationTest,EstimacionAtencionFormTest'
```

Las pruebas nuevas comprueban el texto, las clases `field-error`/`field-valid` y
el borde CSS calculado (`#d83e45`/`#20a464`). El foco se prepara antes de la búsqueda
para evitar que un blur incidental oculte el defecto; no se altera para validar
el resultado. Se comprueban nombre válido recuperado/manual, nombres vacíos o
con espacios, documento vacío/blanco/inválido por botón y Ctrl+B, cero consultas,
errores ajenos preservados, invalidación de asociación, datos manuales conservados
y tres aperturas con reinstalación de atajos y comprobación de listeners tras cerrar.

## Verificación final

Comando de regresión:

```powershell
./mvnw.cmd test '-Dtest=*,!SistemaGatrixApplicationTests,!ProductoStockPostgresIT' `
  '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' `
  '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
```

Incluye las pruebas anteriores de búsqueda, validación 4A/4B, FormValidationSession,
FXML/CSS reales mediante fábrica Spring, permisos, asociación y atajos Enter/Escape.
Las pruebas de recursos se cargan también desde el JAR recién empaquetado.
Se excluyen expresamente SistemaGatrixApplicationTests.contextLoads y
ProductoStockPostgresIT: no se usa una base de datos real ni se ejecutan migraciones.

Resultado: **529 casos correctos**, sin omisiones dentro de la selección. Incluye
los 13 casos nuevos; las pruebas PostgreSQL indicadas se excluyen por el comando.
Compilación y empaquetado correctos con Java 21. `git diff --check` correcto.

Estado final: misma rama y HEAD, índice vacío, sin commit/push. Se conservan los
cambios previos de 6A. Esta corrección modifica únicamente el controlador,
añade BusquedaClienteValidacionTest y actualiza esta documentación más el enlace
del README padre. FXML, CSS, servicios, entidades, repositorios, SQL, permisos y
guardado no reciben cambios adicionales. Detalle en [resumen histórico: 10-git-final.log](../../cierre-academico-7f3/archivos-retirados.tsv).

La regresión regeneró cuatro capturas de Login; se repusieron únicamente esas
salidas con sus blobs originales de HEAD y se verificaron sus hashes. No quedan
cambios en evidencias históricas. Se mantienen separados los resultados de esta
corrección y los de la implementación inicial de 6A.
