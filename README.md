# Sistema de Gestión Interna Gatrix Carwash

Aplicación de escritorio con JavaFX, Java 21 y Spring Boot 4.1.1 para Atención,
Almacén, Finanzas y gestión de empleados. Los comprobantes Word son de control
interno; no constituyen emisión electrónica ante SUNAT.

Usa Spring Data JPA/Hibernate y JDBC directo a PostgreSQL, JavaFX Controls/FXML
21.0.6, Spring Security Crypto (BCrypt) y Apache POI OOXML 5.4.1. Spring administra
los servicios de esta aplicación de escritorio; no existe una API HTTP.

Los módulos son Dashboard, Atención, Clientes y vehículos (consulta), Mis
Atenciones (operario), Almacén, Finanzas y Empleados/usuarios. Consulta la
[matriz de permisos](docs/seguridad/permisos.md) para las operaciones por cargo.

Finanzas permite exportar ingresos confirmados a PDF o Excel mediante
**Reportes de ingresos PDF / Excel**: diario, semanal (lunes a domingo), mensual
o rango inclusivo. El reporte usa la fecha del pago y todos los métodos, con zona
de negocio America/Lima; sus filtros se eligen en el diálogo de reporte.
Empleados conserva **Exportar** para CSV y añade **Excel XLSX** con la misma lista
filtrada y columnas, disponible para administrador vigente. La generación PDF/XLSX
se realiza en segundo plano. Consulta el [informe de 8.1](docs/tdd/reportes-exportaciones-8-1/README.md)
para pruebas, licencias y aceptación manual pendiente.

## Instalación de la base de datos con pgAdmin

Requisitos: Java 21 (JDK para compilar), PostgreSQL (validado con 18.3 en 7F.1), pgAdmin y
acceso a un servidor donde puedas crear una base de datos nueva. El proyecto
incluye Maven Wrapper. No hace falta psql ni editar el contenido de los SQL.

1. Abre pgAdmin y conéctate a tu servidor PostgreSQL.
2. En **Databases → Create → Database**, crea una base vacía, por ejemplo
   `gatrix_demo`, con tu usuario PostgreSQL como propietario. No uses ni limpies
   una base existente del equipo.
3. Selecciona **esa base**, abre **Query Tool** y carga
   [01_instalacion_desde_cero.sql](scripts/01_instalacion_desde_cero.sql).
4. Ejecuta **todo el archivo**, sin seleccionar fragmentos ni cambiar variables.
   Debe terminar sin errores y confirmar la transacción. Si falla, detente; usa
   `ROLLBACK;` en Query Tool si quedó una transacción abortada. No continúes con
   fragmentos para intentar completar la instalación.
5. Actualiza **Schemas → public → Tables**. Deben aparecer 12 tablas. Con **View/Edit
   Data → All Rows**, comprueba cuatro servicios, cinco métodos de pago y un
   empleado/usuario administrador activo. `comprobante` debe estar vacía.
6. Configura la conexión de Gatrix como se explica debajo y arranca la aplicación.
   Inicia sesión con **admin / admin1234**.
7. Opcionalmente, antes de introducir datos propios, vuelve a Query Tool de la misma
   base y ejecuta completo [02_datos_prueba.sql](scripts/02_datos_prueba.sql).
   Está pensado para **una sola ejecución** tras el primer archivo. Agrega datos
   sintéticos y cuatro cuentas de prueba; no modifica los catálogos iniciales.
8. Prueba los módulos. Las cuentas `demo.recepcion1`, `demo.recepcion2`,
   `demo.operario1` y `demo.operario2` usan **demo1234**. Desde Finanzas puedes cobrar
   la orden FINALIZADA y generar comprobantes de los pagos confirmados. El segundo
   SQL no inserta comprobantes: su instantánea 7B.3 se genera desde Java.

**Estas contraseñas conocidas son exclusivamente para pruebas y demostración.
NO desplegar Gatrix en una red operativa del negocio con admin1234 ni demo1234.**
Con una sesión de administrador, abre **Empleados**, selecciona la cuenta, pulsa
**Editar**, introduce una nueva contraseña en la sección de cuenta y guarda.
Dejar ese campo vacío conserva la anterior. Cierra sesión y comprueba el acceso
con la nueva contraseña. El sistema no obliga a cambiarla en el primer login;
esta instalación académica no se presenta como segura para producción.

Los dos archivos instalan desde cero y cargan ejemplos; **no actualizan bases
existentes**. Se retiraron las migraciones automatizadas del árbol actual. Si hay
tablas previas, el instalador falla sin sobrescribirlas. No borres las bases de
prueba existentes para ensayar; crea otra base vacía. Los antecedentes SQL se
conservan en el historial Git y sus informes en `docs/tdd`.

### Configurar la conexión de Gatrix

La conexión de Spring Boot se configura aparte; no cambies los SQL para indicar
servidor, usuario o contraseña. El usuario `admin` del login **no es** el usuario
de PostgreSQL.

Copia [application-dev.properties.example](src/main/resources/application-dev.properties.example)
a `src/main/resources/application-dev.properties` en tu equipo. Rellena allí tu
host, puerto, base y credenciales PostgreSQL:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/gatrix_demo
spring.datasource.username=TU_USUARIO_POSTGRESQL
spring.datasource.password=TU_CLAVE_LOCAL
```

Ese archivo local está ignorado por Git. No publiques contraseñas reales ni las
copies al archivo `.example`. La alternativa son las variables `DB_URL`,
`DB_USERNAME` y `DB_PASSWORD` cuando no exista una configuración local que las
reemplace. Mantén `spring.jpa.hibernate.ddl-auto=validate`; no uses `update`,
`create` ni `create-drop` para intentar reparar el esquema.

Desde la raíz, con JDK 21:

```powershell
./mvnw.cmd -v
./mvnw.cmd spring-boot:run
```

El arranque debe superar Hibernate validate y mostrar Login. Ante un error,
comprueba la conexión y el resultado completo del primer SQL; no ejecutes una
limpieza automática ni cambies a otra base del equipo para sortearlo.

El JAR excluye `application-dev.properties` del equipo que lo compila. Para
ejecutarlo en otro equipo, proporciona `DB_URL`, `DB_USERNAME` y `DB_PASSWORD`
en su entorno, o una configuración externa de Spring Boot. El archivo local
del código fuente sigue disponible para `spring-boot:run`.

La distribución desactiva SQL, parámetros y niveles DEBUG/TRACE por defecto y
usa una consola con diagnóstico sanitizado. Conserva esos valores al configurar
el destino; consulta la [política de errores y registros 7F.2](docs/tdd/errores-registros-7f2/README.md).

La instalación real y la regresión PostgreSQL en clústeres locales efímeros se
registran en el [informe 7F.1](docs/tdd/regresion-integral-7f1/README.md).
La aceptación manual en pgAdmin y en el equipo de destino sigue pendiente.
Los antecedentes de contratos y datos están en el [informe 7D.2](docs/tdd/instalacion-unica-7d2/README.md).

## Compilar y distribuir el JAR

Desde el repositorio, con JDK 21 y las dependencias Maven disponibles:

```powershell
./mvnw.cmd compile
./mvnw.cmd package '-DskipTests'
```

Copia `target/sistemaGatrix-0.0.1-SNAPSHOT.jar` a una carpeta independiente.
En el equipo de destino se necesitan Java 21 compatible con Windows y PostgreSQL
accesible, con una base nueva ya instalada mediante SQL 01. No se necesita el
repositorio ni Maven para ejecutar el JAR. SQL 02 es opcional. Ejemplo PowerShell
desde la carpeta de distribución (sustituye los valores en tu entorno):

```powershell
$env:DB_URL='jdbc:postgresql://localhost:5432/gatrix_demo'
$env:DB_USERNAME='TU_USUARIO_POSTGRESQL'
$env:DB_PASSWORD='TU_CLAVE_LOCAL'
java -version
java -jar sistemaGatrix-0.0.1-SNAPSHOT.jar
```

Como alternativa, crea `application.properties` **junto al JAR**, con las tres
propiedades `spring.datasource.*` del ejemplo de conexión anterior. Es una
configuración externa privada del destino; no la incluyas en Git. Conserva
`spring.jpa.hibernate.ddl-auto=validate`: Hibernate comprueba el esquema y no lo
instala ni actualiza. Los FXML, CSS, imágenes y el generador Word viajan dentro
del JAR; el DOCX se genera con POI, sin plantilla externa ni Microsoft Word para
generarlo. La revisión visual del documento en Word queda a cargo del evaluador.

La salida normal cierra el contexto Spring y las conexiones. Si hay una escritura
en curso, espera su resultado antes de salir. La distribución es un JAR: **no
incluye instalador EXE/MSI ni runtime Java**. La prueba en otro Windows y el
arranque completo desde carpeta independiente quedan sujetos al estado del
[informe 7F.3](docs/tdd/cierre-academico-7f3/README.md).

## Configuración segura y demostración SQL opcional

Por defecto permanecen desactivados `spring.jpa.show-sql`,
`spring.jpa.properties.hibernate.show_sql` y
`spring.jpa.properties.hibernate.format_sql`; los parámetros bind/extract están
en OFF. El manejo seguro de errores de 7F.2 se conserva.

Solo para una demostración local con datos sintéticos, desde el repositorio:

```powershell
java -jar target/sistemaGatrix-0.0.1-SNAPSHOT.jar --spring.jpa.show-sql=true --spring.jpa.properties.hibernate.format_sql=true
```

Si la propiedad explícita `hibernate.show_sql=false` prevalece, añade
`--spring.jpa.properties.hibernate.show_sql=true` al mismo comando. Desde la
carpeta de distribución utiliza el nombre del JAR sin `target/`. Estos argumentos
afectan únicamente a esa ejecución. No actives TRACE de parámetros ni registres
contraseñas o SQL detallado con datos reales; vuelve a iniciar sin los argumentos
para mantener la configuración segura.

## Pruebas y documentación técnica

```powershell
./mvnw.cmd -v
./mvnw.cmd test '-Dtest=*Test,!SistemaGatrixApplicationTests'
./mvnw.cmd package '-DskipTests'
./mvnw.cmd test '-Dtest=*Test,!SistemaGatrixApplicationTests,*JarIT' '-Dgatrix.testJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar' '-Dgatrix.resourceJar=target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
```

La selección sin datasource incluye pruebas JavaFX y necesita escritorio gráfico.
`./mvnw.cmd test` por defecto incluye `contextLoads` y requiere un datasource de
pruebas aislado. Las `*PostgresIT` se activan explícitamente con las guardas
documentadas en [7F.1](docs/tdd/regresion-integral-7f1/README.md); no se ejecutan
contra bases habituales. Surefire no selecciona automáticamente las `*IT`.
Puede añadirse `-o` si las dependencias ya están en la caché local de Maven.

- [Arquitectura MVC y ciclo de vida](docs/arquitectura/mvc/README.md).
- [Seguridad y permisos](docs/seguridad/permisos.md).
- [Índice de informes TDD y cierre 7F.3](docs/tdd/cierre-academico-7f3/README.md).
- [Deudas, riesgos y límites conocidos](docs/DEUDAS-TECNICAS.md).
- [Política de errores y logging 7F.2](docs/tdd/errores-registros-7f2/README.md).

Quedan límites de concurrencia entre editores de catálogo, listas completas de
pagos/productos, operaciones JavaFX sin medir, recuperación de escrituras
inciertas y filtros históricos de Atención. 7E.3 se cerró sin caché por falta de
beneficio medido. Las aceptaciones humanas pendientes se detallan en 7F.3.
