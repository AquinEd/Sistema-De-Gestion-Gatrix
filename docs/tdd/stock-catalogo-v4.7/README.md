# Etapa 1B · Stock e historial al editar el catálogo

El formulario de edición retenía la fila de la tabla y enviaba a guardar todos sus valores. El servicio pasaba esa entidad desconectada a saveAndFlush. Hibernate podía esperar por un movimiento concurrente y después persistir el stock que el usuario había visto al abrir el formulario.

La edición ahora envía el identificador y los campos de catálogo. El servicio carga la fila con el mismo PESSIMISTIC_WRITE de registrarMovimiento, conserva su stock y actualiza nombre, categoría, mínimo, costo y proveedor. El campo de stock es de solo lectura al editar. Al crear, un saldo positivo genera una ENTRADA de apertura en la misma transacción. Un saldo inicial cero no genera movimiento. ENTRADA suma, SALIDA resta y AJUSTE fija la cantidad absoluta positiva. Todos los casos de escritura requieren acceso a Almacén.

[RED](RED/resultados.md) · [GREEN](GREEN/resultados.md) · [REFACTOR y regresión](REFACTOR/resultados.md)

## Comandos de verificación

Se usaron Java 21, Maven Wrapper offline y el agente Mockito disponible en la caché local. En cada fase se ejecutaron los dos primeros comandos de pruebas. El último corresponde a la suite de regresión final.

```powershell
$agente = "-DargLine=-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
./mvnw.cmd -o test $agente '-Dtest=ProductoServiceTest'
./mvnw.cmd -o test $agente '-Dtest=ProductoStockPostgresIT'
./mvnw.cmd -o -f target/1b-suite/pom.xml test $agente
```

## Entorno PostgreSQL

La IT es optativa y se ejecuta explícitamente. Requiere GATRIX_STOCK_IT=aislado y GATRIX_STOCK_IT_PASSWORD en el entorno, un servidor de pruebas en loopback, puerto 55471, base stock_1b_it y rol inventario_it. Usa dos tablas sintéticas alineadas con los mapeos de Producto y MovimientoInventario, con claves de identidad, referencia al producto y motivo de hasta 250 caracteres. La prueba crea productos propios por ejecución. Se usaron repositorios, interceptor transaccional y PostgreSQL 18 reales. Solo la autorización se sustituyó por un doble en esta IT.

La suite se ejecutó sobre una copia de POM y fuentes en target/1b-suite sin propiedades locales de desarrollo, para aislar las capturas JavaFX. Se configuraron DB_URL, DB_USERNAME y DB_PASSWORD para una segunda base temporal, stock_1b_suite, con el perfil stock-it. En esta base vacía se ejecutó primero el comando de la suite con '-Dtest=SistemaGatrixApplicationTests' y SPRING_JPA_HIBERNATE_DDL_AUTO=create para preparar el esquema desde JPA. Se usó validate para la suite final. Ambas bases pertenecían al clúster de esta prueba. El servidor quedó detenido.

## Límites

La prueba concurrente cubre una salida que toma la fila antes que la edición. El rollback se comprueba provocando un fallo real al guardar el historial. Las restricciones o índices específicos de una instalación desplegada, la conciliación de saldos históricos y dos ediciones simultáneas del propio catálogo quedan fuera de esta verificación. La suite no sustituye una comprobación manual del diálogo de Almacén.
