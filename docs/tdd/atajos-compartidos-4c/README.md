# Etapa 4C — atajos compartidos

> Limpieza documental 7F.3: se retiraron las capturas, logs crudos y copias
> redundantes de evidencia. Los resultados de este informe son históricos; no
> representan nuevas ejecuciones. Véase el [inventario con resultados resumidos](../cierre-academico-7f3/archivos-retirados.tsv).
> Los nombres de archivos retirados que aparecen en el relato identifican el
> registro original; no son archivos distribuidos ni requisitos de reproducción.

Revisión del 10/11/2026. Rama `refactor/atajos-compartidos`, HEAD inicial
`f4d09c0bd001d9f8bc1a5b25e9d479b0d9dd625a`. Worktree principal limpio antes de editar.
No se modifican reglas de negocio, FXML, CSS, persistencia ni validaciones de 4A/4B.

## Auditoría

Búsqueda en Java y FXML: `setOnKey*`, `addEventHandler`, `addEventFilter`,
`KeyEvent`, `KeyCode`, `KeyCombination`, `getAccelerators`, `onKey*`,
`defaultButton`, `cancelButton`, `mnemonic` y usos de `ShortcutUtils`.
No hay aceleradores ni combinaciones de comandos adicionales registradas por la aplicación.
`AutorizacionUi.setEventDispatcher` protege errores de eventos; no es un atajo.

La tabla describe el registro y la liberación **anteriores** al cambio.

| Módulo/ventana | Tecla | Acción | Responsable | Ámbito | Registro actual | Conflicto/riesgo | Liberación al cerrar | Recomendación |
|---|---|---|---|---|---|---|---|---|
| Atención, formulario | Enter | `guardar()` salvo TextArea | AtencionFormController | Formulario, Scene de su Stage | ShortcutUtils, handler KEY_PRESSED en burbujeo | Reinstalación deja callback anterior; cambio de Scene deja registro obsoleto | WINDOW_HIDDEN retira de la Scene actual, que puede ser otra | Registro reemplazable, seguimiento de Scene y cierre explícito |
| Atención, formulario | Escape | `cancelar()` | AtencionFormController | Mismo diálogo | Mismo handler | Mismos riesgos; no hay otro comando Escape propio | Igual que Enter | Compartir el registro del diálogo |
| API sin consumidores | Enter | Runnable, salvo TextArea | ShortcutUtils.onEnter | Scene | Handler anónimo | Sin referencia para retirar; instalaciones acumulables | Ninguna explícita | Devolver Registro y retirarlo al ocultar/desconectar |
| Observaciones de Atención y otras áreas de texto | Enter | Salto de línea | Skin JavaFX; Atención excluye TextArea | Control | Comportamiento nativo | No tratarlo como guardar | Ciclo del control | Conservar |
| Campos de texto y ComboBox editable | Texto; Ctrl+C/V/X/A/Z | Escritura y edición | Skins JavaFX | Control | Comportamiento nativo | Un filtro global podría interferir; no existe aquí | Ciclo del control | No instalar filtros globales |
| Formularios y vistas | Tab / Shift+Tab | Recorrido del foco | JavaFX | Ventana y controles | Navegación nativa | No hay interceptación propia | JavaFX | Conservar |
| ComboBox, DatePicker, ListView y tablas | Flechas, Enter, Escape según skin | Selección, compromiso o cierre del popup | JavaFX | Control/popup | Comportamiento nativo | Enter/Escape consumidos por el control no deben llegar al comando del diálogo | JavaFX | Conservar handler en burbujeo |
| Botones de todos los FXML, incluido Login | Space con foco | Acción del botón | Controlador de cada vista | Control | onAction y skin; sin defaultButton/cancelButton declarados | No equivale a un atajo de formulario | JavaFX | No añadir Enter/Escape a otros formularios |
| Alertas y confirmaciones | Teclas nativas del diálogo | Botón o cancelación según ButtonData | JavaFX / AlertManager | Alerta modal | Alert y botones nativos | No instalar comandos de la ventana propietaria en la alerta | JavaFX | Sin cambios; fuera de 4C |

Los TextFormatter de ValidationUtils son máscaras, y los listeners de texto,
valor y foco son validación/estado. No se migran a la utilidad de comandos.
La selección múltiple de servicios con Ctrl+clic es una interacción del ListView.

## Alcance y ciclo de vida

Se selecciona **solo AtencionFormController**: único consumidor activo, con riesgos
reproducibles en la utilidad compartida. No se crean atajos en otros formularios.

`configurarAtajosDialogo` y `onEnter` devuelven `ShortcutUtils.Registro`, un
AutoCloseable cuyo `close()` no lanza excepciones comprobadas y es idempotente.
El registro por Stage sigue los cambios de Scene, retira el handler de la anterior
y se cierra en WINDOW_HIDDEN. La instalación antes de asignar Scene está soportada.
Los registros de Scene también se retiran al ocultar su ventana o desconectarse de ella.
Después de ocultar, una reapertura requiere instalar un registro nuevo.

Hay un registro de diálogo por Stage y uno de comandos compartidos por Scene;
reinstalar sustituye el anterior. Los dos métodos comparten Enter: el último
registro sustituye al anterior, sin duplicar acciones. No había coexistencia de
ambas APIs en producción. Cerrar un registro antiguo no elimina uno nuevo.
Solo se retiran handlers y listeners propios; no se toca getAccelerators ni
handlers ajenos. Eventos consumidos, ventanas ocultas y targets desconectados
no disparan acciones. Se conservan las teclas y el tratamiento previo de sus
modificadores; no se introducen combinaciones nuevas.

Atención conserva la referencia y la cierra antes de asociarse otra vez a un
Stage. Su sesión de validación sigue cerrándose en WINDOW_HIDDEN sin cambios.
Los callbacks siguen siendo guardar/cancelar: mantienen validaciones,
advertencias, autorización y tratamiento diferenciado de errores.

DialogManager conserva ventanas WINDOW_MODAL, fábrica Spring y protección de
sesión. No se modifica. Las pruebas cargan el FXML con Spring, verifican tres
aperturas con instancias prototype distintas y ausencia de acciones tras cerrar.
También se prueban cinco reaperturas del mismo Stage con reinstalación.

En código son prototype Login, Shell, Atención, Finanzas, Empleados,
AtencionForm, EmpleadoForm, ProductoForm, MovimientoInventario y BoletaInterna.
Los restantes controladores son singleton; no reciben atajos nuevos ni cambios
de scope. PagoFormController conserva su deuda de estado mutable singleton.

## Evidencia y límites

Comandos y resultados reales depurados: [resumen histórico: ejecuciones.log](../cierre-academico-7f3/archivos-retirados.tsv).
Cinco caracterizaciones pasan con la implementación original. Dos pruebas RED
reproducen registros obsoletos (no averías de entorno). Las pruebas posteriores
cubren cierre idempotente, Scene tardía o sustituida, edición, foco, modales,
reaperturas, callbacks de guardado y delegación de autorización.
Son eventos sintéticos sobre Scene, controles y Stage JavaFX reales, con skins;
no se simulan pulsaciones físicas del sistema operativo ni lectores de pantalla.
Los servicios de datos son mocks; no se inicia la aplicación contra una base real.

## Pendientes

- Mantener una revisión manual de foco, popups y teclado con la aplicación real.
- Ctrl+B de clientes y búsqueda de vehículos pertenecen a 6A/6B. No se implementan
  ni se reservan combinaciones; revisar su futura convivencia con controles editables.
- No se modifica PagoFormController, AlertManager ni finalización de 4D.
- Permanecen los pendientes de negocio documentados en AGENTS.md.

Cambios preparados para revisión manual, sin commit ni push.
