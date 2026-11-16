# 7A.4 · Edición obsoleta del catálogo

Dos operadores pueden guardar en orden, ambos con éxito, y perder el cambio del primero. Basta con que el segundo conserve abierta una lectura anterior. Esto afecta incluso a campos que el segundo operador nunca tocó, incluido el costo y el mínimo usado para alertas. Es un riesgo de integridad de catálogo ya identificado. La salida de inventario y el historial siguen una ruta distinta.

## Matriz de edición

Ejemplo con lecturas anteriores al cambio de catálogo y a una salida. La última columna identifica la cobertura previa a 7A.4.

| Campo | Lectura inicial | Envío de B | Recarga bloqueada | Resultado | Riesgo | Cobertura previa |
|---|---|---|---|---|---|---|
| ID | 1 | 1 | 1 | Selecciona la fila | Sin reasignación | Servicio y formulario |
| Nombre | Shampoo | Shampoo | Gel | Shampoo, con trim | Revierte el nombre | Edición simple y duplicados |
| Categoría | Limpieza | Limpieza | Insumos | Limpieza, con trim | Revierte la categoría | Validación de formulario |
| Mínimo | 5 | 7 | 5 | 7 | También reemplazaría un mínimo cambiado por A | Límites numéricos |
| Costo | 12 | 12 | 15 | 12 | Revierte el costo | Límites numéricos |
| Proveedor | Vacío | null | Norte | null | Puede borrar una asignación posterior | Validación de longitud |
| Stock | 10 | null en UI | 6 | 6 | Se conserva incluso si otro llamador envía 10 | Servicio, formulario e IT de 1B |

## Ruta y selección

Al inicializar Almacén, `actualizar()` sustituye los elementos de la lista por el resultado de `listarProductos()`. Al refrescar recuerda el ID seleccionado, limpia la selección y busca su instancia nueva entre las filas que cumplen los filtros. Cambiar de selección cambia la fila que leerá `editar()`. Una nueva apertura del módulo carga el catálogo y usa un controlador prototype.

`editar()` pasa directamente el producto seleccionado a `ProductoFormController.configure` a través de DialogManager. Cada formulario tiene controles propios. La carga de categorías consulta el catálogo, pero los valores de edición proceden del objeto de la tabla, que puede ser anterior incluso a la apertura. El formulario copia sus valores a controles y conserva el ID. Después de confirmar, consulta duplicados excluyendo ese ID y construye otro Producto con los valores de los controles. El callback actualiza Almacén después del éxito. Ninguna de estas consultas actualiza los controles de una edición abierta. La prueba JavaFX del escenario D reproduce precisamente la consulta de duplicados con un nombre más reciente para el mismo ID.

## Escrituras y caracterizaciones

Existe una sola firma, `ProductoService.guardarProducto(Producto)`. El ID distingue alta y edición. Tras autorización y validaciones, la edición usa `findByIdParaMovimiento` con PESSIMISTIC_WRITE dentro de la transacción, asigna los cinco atributos del catálogo y llama a `saveAndFlush`. La entidad y el mensaje carecen de versión, timestamp de producto, valores originales y lista de campos editados. La fecha del movimiento pertenece al historial. La serialización de escrituras deja abierta la ventana entre leer en pantalla y empezar a guardar.

| Escenario | Evidencia y resultado |
|---|---|
| A · Salida durante la edición | `editarTrasUnaSalidaConservaElStockVigente` ejecuta una SALIDA de 4 sobre 10 y luego envía 10 en un formulario antiguo. El objeto guardado conserva 6 y se registra un movimiento. La edición carece de operaciones de borrado de historial. La UI envía stock nulo. |
| B · Mismo campo | Dos copias independientes leen Shampoo. El servicio guarda Gel y después Cera sobre la misma fila devuelta por el mock. Ambos guardados llegan a flush y queda Cera sin aviso. |
| C · Campos distintos | A guarda Gel, Insumos, costo 10 y proveedor Norte. B cambia solo el mínimo a 7. El segundo guardado restituye Shampoo, Limpieza, costo 12 y proveedor nulo. |
| D · Formulario abierto | Con FXML y servicio simulado, el usuario cambia solo el mínimo. La consulta devuelve Gel para el ID abierto como Champú. La UI envía Champú y el mínimo editado. Las pruebas previas cubren refresco, filtros, selección y aislamiento de aperturas. |

`registrarMovimiento` bloquea por el mismo ID, calcula el saldo desde la fila y escribe producto e historial en la misma transacción. ENTRADA controla el desbordamiento, SALIDA exige saldo y AJUSTE fija una cantidad positiva. El alta con saldo positivo genera su entrada inicial. Los dobles permiten observar decisiones y llamadas al repositorio. El bloqueo físico, los commits y el rollback requieren una base real.

## Ejecuciones de 7A.4

Rama `test/catalogo-edicion-obsoleta-7a4`, HEAD inicial `1e7e69b2e36664a3870f37672a1b3adb06600a5b`, worktree inicialmente limpio. Maven Wrapper 3.9.16 y Eclipse Adoptium 21.0.12.1 verificados con `./mvnw.cmd -v`. Las selecciones se solapan.

```powershell
$env:JAVA_HOME="$HOME/.jdks/temurin-21.0.12.1"
$env:MAVEN_USER_HOME="$HOME/.m2"
$agente="-DargLine=-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar"
$foco='ProductoServiceTest,AlmacenFormValidationTest,AlmacenUxFiltrosTest'
$jar='target/sistemaGatrix-0.0.1-SNAPSHOT.jar'
./mvnw.cmd -o compile package $agente "-Dtest=$foco"
./mvnw.cmd -o test $agente '-Dtest=*Test,!SistemaGatrixApplicationTests' "-Dgatrix.resourceJar=$jar" "-Dgatrix.testJar=$jar"
./mvnw.cmd -o test $agente "-Dtest=$foco" "-Dgatrix.resourceJar=$jar"
git diff --check
```

| Ejecución | Resultado observado |
|---|---|
| Compilación, foco inicial y empaquetado | BUILD SUCCESS. 48 aprobadas y una omitida, condicionada a la ruta del JAR. |
| Regresión sin datasource, con el JAR | 589 aprobadas, cero fallidas, errores u omitidas. |
| Foco final tras separar B y C en dos métodos e incluir D en JavaFX | 50 aprobadas, cero fallidas, errores u omitidas. Incluye 18 de ProductoServiceTest, 17 de formularios y 15 de filtros y recursos. |

Las pruebas caracterizan el comportamiento existente. Se excluyó el contexto con datasource y no se ejecutó ninguna IT PostgreSQL en 7A.4. Las cuatro capturas históricas regeneradas por la regresión se restauraron.

## Integración pendiente

[1B](../stock-catalogo-v4.7/README.md) conserva evidencia histórica. [7A.1](../postgresql-concurrencia-inventario-7a1/README.md) preparó la cobertura de inventario. [7A.2](../atencion-concurrencia-finalizacion-7a2/README.md) y [7A.3](../rollback-integridad-transaccional-7a3/README.md) separan regresión local y verificación transaccional pendiente.

ProductoStockPostgresIT ya incluye edición frente a salida con espera observada, saldo final 6 y una salida de 4. Para catálogo se propone ampliar esa clase con dos casos. Usar su activación explícita GATRIX_STOCK_IT=aislado, secreto dedicado y comprobaciones de URL, base y rol antes del INSERT sintético. Abrir dos lecturas independientes del mismo ID en contextos de persistencia separados y cerrarlos antes de editar. Guardar A por el servicio en una transacción y esperar su commit. Guardar B en otra, conservando su lectura anterior. El orden secuencial reproduce la obsolescencia sin hilos ni temporizadores. Leer por JDBC tras ambos commits y comprobar los cinco atributos, saldo e historial. Hoy se espera éxito de B y pérdida del valor de A en B y C. Con detección futura, exigir rechazo y conservación íntegra de A. Limpiar únicamente las filas del ID sintético en el entorno autorizado. Estos dos casos quedan diseñados para una ejecución posterior.

## Alternativas y decisión posterior al ciclo académico

| Alternativa | Ventaja | Límite y cambio requerido |
|---|---|---|
| Mantener el bloqueo | Conserva la coordinación entre saldo y catálogo | Permite reproducir B y C. Prolongar la transacción durante la interacción humana retendría conexión y bloqueo. |
| @Version de fila | Hibernate puede detectar escrituras sobre versiones incompatibles | Requiere migrar PostgreSQL, por ejemplo agregando una columna bigint con inicialización consistente de todas las filas y restricción NOT NULL, y desplegar el mapeo coordinadamente. Transportar en un DTO la versión leída al abrir, cotejarla con la recargada dentro de la transacción y tratar también el fallo optimista al flush o commit. Un movimiento también incrementaría la versión de Producto y podría invalidar una edición exclusivamente de catálogo. Revisar las pruebas de saldo, rollback, formularios y las tablas sintéticas. |
| Comparar originales de catálogo bajo el bloqueo existente | Detecta si el catálogo vigente difiere del observado, incluidas ediciones del mismo campo, y permite movimientos de stock intermedios | Requiere DTO con instantánea inmutable original y propuesta, convenciones para nulos y normalización, y comparación numérica del costo. Un cambio seguido de una reversión exacta es indistinguible de ausencia de cambio. |
| Enviar solo campos modificados | Permite combinar cambios disjuntos | Requiere originales o seguimiento fiable de cambios y una representación explícita para borrar proveedor. Para evitar pérdida en el mismo campo hay que cotejar su original bajo bloqueo. |

Se recomienda comparar los cinco valores originales de catálogo bajo el bloqueo existente antes de aplicar la propuesta. Si hay discrepancia, abortar la transacción, conservar el borrador en JavaFX y mostrar «Otro usuario modificó este producto. Revisa los valores actuales antes de guardar». Recargar por ID con autorización vigente, mostrar diferencias y permitir reaplicar y confirmar los cambios sobre la lectura nueva. Aplicar el mismo flujo si se adopta @Version. Verificar con dos transacciones que un rechazo conserva la fila y con un movimiento intermedio que el saldo y el historial siguen vigentes.

**Deuda técnica única propuesta para reemplazar el pendiente existente de Almacén.** Detectar ediciones obsoletas de los cinco atributos del catálogo al guardar, ofrecer revisión y recarga en JavaFX y verificar con PostgreSQL aislado los casos de mismo campo, campos distintos y movimiento intermedio.
