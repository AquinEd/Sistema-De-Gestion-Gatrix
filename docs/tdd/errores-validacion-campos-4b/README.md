# Etapa 4B — errores debajo de los campos de Almacén

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Fecha: 10/11/2026. Rama: `refactor/errores-validacion-campos`.
HEAD inicial: `64ba40e72a75f46b48bda7dbaef052f541adf4b4`. Worktree inicialmente limpio.

## Matriz antes/después

En 4A, Guardar enviaba el primer error local al pie y a una advertencia de AlmacenAvisos/AlertManager. La validación reactiva solo marcaba el control. En 4B se conserva el texto funcional y se coloca bajo cada campo inválido, sin aviso modal ni copia al pie.

| Campo | Regla vigente (sin cambios) | Mensaje conservado / ubicación nueva |
| --- | --- | --- |
| Producto / nombre | Obligatorio con `strip()`, longitud tras `strip()` hasta 120 | «Completa el nombre y la categoría del producto.» si falta; «El nombre no puede superar 120 caracteres.» si excede. Bajo nombre. |
| Producto / categoría | Selección no blanca, hasta 60 sin normalizar | Mismo mensaje conjunto si falta; «La categoría no puede superar 60 caracteres.» si excede. Bajo categoría. |
| Producto / proveedor | Opcional, hasta 120 tras `strip()` | «El proveedor no puede superar 120 caracteres.» Bajo proveedor. |
| Producto / stock inicial | Entero no negativo dentro de `int`, solo alta | «Stock inicial: ingresa un entero mayor o igual a cero.» Bajo stock. Edición conserva saldo de solo lectura y no lo reenvía. |
| Producto / mínimo | Entero no negativo dentro de `int` | «Stock mínimo: ingresa un entero mayor o igual a cero.» Bajo mínimo. |
| Producto / costo | No negativo, hasta diez enteros y dos decimales; máscara admite coma/punto | «Costo: ingresa un importe válido no negativo.» Bajo costo. |
| Movimiento / tipo | Selección obligatoria | «Selecciona el tipo de movimiento.» Bajo tipo. |
| Movimiento / producto | Selección obligatoria | «Selecciona un producto.» Bajo producto. |
| Movimiento / cantidad | Entero positivo dentro de `int` | «Ingresa una cantidad entera válida.» para formato/rango; «La cantidad debe ser mayor que cero.» para cero. Bajo cantidad. |
| Movimiento / motivo | Opcional, hasta 250 antes de `strip()` | «El motivo no puede superar 250 caracteres.» Bajo motivo. |

**Momento común:** sin errores al abrir ni por precarga programática. La salida de foco revela solo el campo visitado, incluso si se dejó vacío. Guardar valida todos inmediatamente y enfoca el primer inválido. Después de revelar un campo, escribir/seleccionar revalida con los 300 ms de la sesión. No se agregan temporizadores. El mensaje conjunto de obligatorios se mantiene en cada campo afectado; no se repite en el pie o en una alerta.

**Precedencia:** Producto sigue priorizando nombre/categoría ausentes; después mantiene el orden de registro de 4A: nombre, categoría, proveedor, stock, mínimo y costo. Movimiento conserva tipo, producto, cantidad y motivo, aunque cantidad esté en la primera fila visual. Las comprobaciones de duplicados siguen ejecutándose solo al guardar, después de validar los campos y antes de confirmar.

## Cambios y ciclo de vida

- Solo se modifican los dos controladores/FXML, `FormValidationSession`, `forms.css` y su prueba JavaFX. Servicios, máscaras, entidades, SQL, permisos, confirmaciones, callbacks y atajos permanecen iguales.
- `showMessageBelow` es una opción de presentación de la sesión: asocia control, Label y proveedor del texto. Las reglas de 4A no se sustituyen. Los formularios que no la usan conservan su comportamiento anterior. La pérdida de foco usa `observe`, y la escritura reutiliza el PauseTransition existente.
- Los FXML agrupan cada control y su etiqueta en un VBox; reservan 32 px para hasta dos líneas. `labelFor` vincula el texto con el control. `forms.css` añade el estilo textual y limita los ajustes de borde/altura/padding a la clase raíz `contextual-validation` de estos dos formularios. Se ajustan separaciones para caber con márgenes en 900 × 600.
- Se conserva el controlador prototype y una sesión por carga FXML. `clearStyles()` también oculta y vacía los mensajes asociados, reinicia su revelado y detiene sus timers pendientes. `close()` retira los listeners de foco/input y libera las referencias. Guardar, cancelar y `WINDOW_HIDDEN` limpian mensajes y estilos; reapertura carga controles nuevos.
- `ProductoFormController.mostrarError()` queda reservado para duplicados y excepciones generales del servicio/persistencia. Movimiento conserva su manejo general equivalente: stock insuficiente continúa siendo un rechazo del servicio, sin atribuirlo artificialmente a cantidad. Se mantienen los avisos nativos y el pie general existentes. Navigator conserva el tratamiento de autorización. Al iniciar un nuevo intento se limpia el mensaje general anterior.

## Pruebas y evidencia

Se usa caracterización/regresión visual: no se corrige un defecto funcional de dominio ni se cambian entradas aceptadas. No se declara un RED contra 4A. La prueba de distribución detectó un desplazamiento de 1 px introducido por el borde; se corrigió igualando su grosor neutro/validado y se volvió a ejecutar. Un fallo de preparación de Scene (raíz ya asociada) se corrigió en el fixture y no se contabiliza como RED del producto.

Los casos existentes de límites, máscaras, duplicados, edición sin stock, cancelación y guardado válido se conservan, adaptando las aserciones a las etiquetas. Se agregan cinco regresiones: apertura/precarga sin errores prematuros; todos los mensajes y foco al guardar; pérdida de foco/corrección reactiva; rechazo de negocio/fallo técnico general; distribución estable con CSS real y ventana transparente mínima. Se amplía la prueba de tres aperturas por formulario para verificar también mensajes y timers tras cerrar.

FXML real mediante `AnnotationConfigApplicationContext` limitado y `FXMLLoader.setControllerFactory(context::getBean)`, con servicio/avisos simulados. No es contexto completo ni persistencia real. Las capturas de QA se regeneran en `target/producto-form-4b.png` y `target/movimiento-inventario-4b.png`; se inspeccionaron visualmente y no se versionan.

Comandos/resultados depurados en [resumen histórico: ejecuciones.log](../cierre-academico-7f3/archivos-retirados.tsv). JDK efectivo: Temurin **21.0.12.1**; Maven Wrapper **3.9.16**; JavaFX **21.0.6**. El intento inicial aislado quedó bloqueado en el attach local de Mockito; tras identificar los procesos de esta tarea se detuvieron y las pruebas se ejecutaron fuera del aislamiento. No se considera fallo funcional ni RED.

| Verificación final | Resultado |
| --- | --- |
| Compilación Java 21 | BUILD SUCCESS |
| Focalizadas: formularios, ProductoService, sesión y carga FXML | 35/35; cero fallos, errores u omitidos |
| Regresión sin datasource | 297/297; cero fallos, errores u omitidos dentro de la selección |
| `git diff --check` | Sin incidencias |

## Límites y revisión manual

No se usó PostgreSQL, datasource ni migraciones. Se excluyen `SistemaGatrixApplicationTests` y `ProductoStockPostgresIT`, que requieren una base aislada autorizada. Las máscaras conservan su contrato y su pendiente de pegado parcial de 4A. Los demás pendientes de 4A/4C/4D/4E y Pago quedan fuera del alcance.

Revisar manualmente alta/edición de Producto, selectores con teclado, mensajes largos, corrección tras blur/Guardar y cancelación/reapertura con la escala de pantalla habitual. La comprobación automática de distribución cubre 900 × 600 con CSS real; no acredita todas las escalas o configuraciones de accesibilidad del sistema.

Cambios preparados para revisión, sin commit ni push.
