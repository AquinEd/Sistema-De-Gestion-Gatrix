# sistemaGatrix

Aplicación de escritorio con JavaFX, Java 21 y Spring Boot 4.1.1 para Atención,
Almacén, Finanzas y gestión de empleados. Los comprobantes Word son de control
interno; no constituyen emisión electrónica ante SUNAT.

## Instalación de la base de datos con pgAdmin

Requisitos: JDK 21, PostgreSQL (ensayo previsto con la versión 18), pgAdmin y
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
