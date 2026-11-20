package com.gatrix.sistemaGatrix.controller.formularios;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario;
import com.gatrix.sistemaGatrix.util.dialog.GuardadoFormulario;
import lombok.extern.slf4j.Slf4j;
import static com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario.texto;
import java.util.Arrays;
import java.util.stream.Collectors;

import com.gatrix.sistemaGatrix.atencion.calculation.EstimacionAtencionCalculator;
import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import com.gatrix.sistemaGatrix.util.shortcuts.ShortcutUtils;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import com.gatrix.sistemaGatrix.util.validation.FormValidator;
import com.gatrix.sistemaGatrix.util.validation.ValidationUtils;
import com.gatrix.sistemaGatrix.util.validation.LimitesDatos;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi;

import com.gatrix.sistemaGatrix.security.AccesoService;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.model.service.AtencionService.FichaVehiculo;
import javafx.fxml.FXML;
import javafx.concurrent.Task;
import javafx.event.EventHandler;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.WindowEvent;
import javafx.scene.control.*;
import javafx.scene.control.SelectionMode;
import javafx.stage.Stage;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.dao.DataIntegrityViolationException;
import lombok.RequiredArgsConstructor;

import java.net.URL;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.BooleanSupplier;

@Slf4j
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class AtencionFormController implements DialogController {
    private final AccesoService accesoService;
    private final ServicioService servicioService;
    private final EmpleadoService empleadoService;
    private final AtencionService atencionService;
    private final FormValidationSessionFactory validationFactory;
    private final AlertManager alertManager;
    private final Clock clock;
    private FormValidationSession validation;

    @FXML private Label titulo, error;
    @FXML private TextField cliente, telefono, documento, placa, vehiculo, hora, correo;
    @FXML private TextField modelo, color, tipoVehiculo, horaEntrega;
    @FXML private ComboBox<TipoDocumento> tipoDocumento;
    @FXML private ComboBox<Empleado> operario;
    @FXML private DatePicker fechaEntrega;
    @FXML private ListView<Servicio> servicios;
    @FXML private TextArea observaciones;
    @FXML private CheckBox ajusteManual;
    @FXML private Button btnGuardar, btnBuscarCliente;
    @FXML private Label estadoCliente;

    private Stage stage;
    private boolean guardando, registrado, incierto;
    private ShortcutUtils.Registro atajos;
    private OrdenAtencion editando;
    private Runnable onSaved;
    private boolean cargandoFormulario;
    private boolean estimacionModificada;
    private Cliente clienteRecuperado;
    @FXML private Button btnBuscarVehiculo;
    private FichaVehiculo seleccionado;
    private Task<List<FichaVehiculo>> consultaVehiculo;
    private long versionPlaca;
    private boolean teclaPlaca;
    private final EventHandler<KeyEvent> atajoPlaca = e -> {
        if (e.getCode() == KeyCode.P && e.isControlDown() && e.isShiftDown() && !e.isAltDown()
                && !e.isMetaDown() && placa.isFocused() && stage != null && stage.isShowing()) {
            e.consume();
            if (!teclaPlaca) {
                teclaPlaca = true;
                buscarVehiculo();
            }
        }
    };
    private final EventHandler<KeyEvent> soltarPlaca = e -> {
        if (e.getCode() == KeyCode.P) teclaPlaca = false;
    };
    private Task<Optional<Cliente>> busquedaCliente;
    private long versionDocumento;
    private TipoDocumento ultimoTipo;
    private String ultimoDocumento = "";
    private boolean cerrado, teclaBusquedaPulsada;
    private final EventHandler<KeyEvent> buscarConTeclado = evento -> {
        if (evento.getCode() == KeyCode.B && evento.isControlDown()
                && !evento.isAltDown() && !evento.isMetaDown() && !evento.isShiftDown()
                && documento.isFocused() && !cerrado && !ordenCerrada() && stage != null && stage.isShowing()) {
            evento.consume();
            if (!teclaBusquedaPulsada) {
                teclaBusquedaPulsada = true;
                buscarCliente();
            }
        }
    };
    private final EventHandler<KeyEvent> liberarTeclaBusqueda = evento -> {
        if (evento.getCode() == KeyCode.B || evento.getCode() == KeyCode.CONTROL) teclaBusquedaPulsada = false;
    };
    private final EventHandler<WindowEvent> cerrarFormulario = evento -> {
        cerrado = true;
        onSaved = null;
        if (consultaVehiculo != null) consultaVehiculo.cancel(true);
        quitarAtajoPlaca();
        versionDocumento++;
        if (busquedaCliente != null) busquedaCliente.cancel(true);
        documento.removeEventFilter(KeyEvent.KEY_PRESSED, buscarConTeclado);
        documento.removeEventFilter(KeyEvent.KEY_RELEASED, liberarTeclaBusqueda);
        validation.close();
        if (atajos != null) atajos.close();
    };

    @FXML public void initialize() {
        validation = validationFactory.create();
        try {
            tipoDocumento.getItems().setAll(TipoDocumento.values());
            servicios.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            cargarServicios();
            cargarOperarios();
            setupValidation();
            setupEstimacion();
            validation.observe(placa.textProperty(), (obs, anterior, nueva) -> {
                versionPlaca++;
                if (seleccionado != null && !seleccionado.placa().equalsIgnoreCase(nueva)) desvincularVehiculo(false);
            });
            validation.observe(placa.focusedProperty(), (obs, anterior, foco) -> {
                if (!foco) teclaPlaca = false;
            });
            estadoCliente.visibleProperty().bind(estadoCliente.textProperty().isNotEmpty());
            estadoCliente.managedProperty().bind(estadoCliente.visibleProperty());
            validation.observe(documento.textProperty(), (obs, anterior, nuevo) -> identidadDocumentoCambiada());
            validation.observe(tipoDocumento.valueProperty(), (obs, anterior, nuevo) -> identidadDocumentoCambiada());
            validation.observe(documento.focusedProperty(), (obs, anterior, nuevo) -> {
                if (!nuevo) teclaBusquedaPulsada = false;
            });
        } catch (RuntimeException e) {
            validation.close();
            throw e;
        }
    }

    private void identidadDocumentoCambiada() {
        String numero = documento.getText().trim();
        TipoDocumento tipo = tipoDocumento.getValue();
        if (tipo == ultimoTipo && numero.equals(ultimoDocumento)) return;
        ultimoTipo = tipo;
        ultimoDocumento = numero;
        versionDocumento++;
        if (clienteRecuperado != null) {
            desvincularCliente();
            estadoCliente.setText("Documento cambiado: revisa los datos del cliente o busca nuevamente.");
        }
    }

    private void desvincularCliente() {
        desvincularVehiculo(true);
        if (clienteRecuperado != null) {
            limpiarSiRecuperado(cliente, clienteRecuperado.getNombreRazon());
            limpiarSiRecuperado(telefono, clienteRecuperado.getTelefono());
            limpiarSiRecuperado(correo, clienteRecuperado.getCorreo());
        }
        clienteRecuperado = null;
        camposClienteEditables(true);
        validation.validateFields(cliente);
    }

    private void limpiarSiRecuperado(TextField campo, String recuperado) {
        if (campo.getText().equals(valor(recuperado))) campo.clear();
    }

    private void desvincularVehiculo(boolean limpiarPlaca) {
        FichaVehiculo ficha = seleccionado;
        seleccionado = null;
        if (ficha == null) return;
        if (limpiarPlaca && placa.getText().equalsIgnoreCase(ficha.placa())) placa.clear();
        limpiarSiRecuperado(vehiculo, ficha.marca());
        limpiarSiRecuperado(modelo, ficha.modelo());
        limpiarSiRecuperado(color, ficha.color());
        limpiarSiRecuperado(tipoVehiculo, ficha.tipo());
        camposVehiculoEditables(true);
        validation.validateFields(placa, vehiculo, modelo, color, tipoVehiculo);
    }

    private void camposVehiculoEditables(boolean editable) {
        for (TextField campo : List.of(vehiculo, modelo, color, tipoVehiculo)) campo.setEditable(editable);
    }

    @FXML private void buscarVehiculo() {
        if (cerrado || editando != null || consultaVehiculo != null || busquedaCliente != null) return;
        String exacta = placa.getText().trim();
        if (!exacta.isEmpty() && !ValidationUtils.isValidPlaca(exacta)) {
            validation.validateFields(placa);
            alertManager.advertencia(stage, "Revisa la placa", "Ingresa una placa con formato ABC-123.");
            return;
        }
        Cliente titular = clienteRecuperado;
        if (titular == null || titular.getIdCliente() == null) {
            alertManager.informacion(stage, "Identifica al cliente", "Busca primero al cliente por documento o continúa con el registro manual.");
            return;
        }
        TipoDocumento tipo = tipoDocumento.getValue();
        String numero = documento.getText().trim();
        long version = versionDocumento, revision = versionPlaca;
        BooleanSupplier vigente = () -> respuestaVigente(version) && revision == versionPlaca && titular == clienteRecuperado;
        var tarea = new Task<List<FichaVehiculo>>() {
            @Override protected List<FichaVehiculo> call() {
                var resultado = atencionService.consultarVehiculos(titular.getIdCliente(), tipo, numero, exacta);
                accesoService.verificarAccesoModulo("/views/modulos/atencion.fxml");
                return resultado;
            }
        };
        consultaVehiculo = tarea;
        btnBuscarVehiculo.setDisable(true);
        tarea.setOnSucceeded(e -> {
            try {
                presentarVehiculos(tarea.getValue(), exacta, vigente);
            } finally { terminarConsultaVehiculo(); }
        });
        tarea.setOnFailed(e -> {
            try {
                Throwable fallo = tarea.getException();
                if (cerrado || !vigente.getAsBoolean() || Navigator.tratarAutorizacion(fallo)) return;
                desvincularVehiculo(false);
                if (fallo instanceof AtencionService.VehiculoDeOtroClienteException)
                    alertManager.advertencia(stage, "Revisa la asociación", ErroresSeguros.mensaje(fallo, "Revisa los datos ingresados e inténtalo nuevamente."));
                else if (fallo instanceof IllegalArgumentException)
                    alertManager.advertencia(stage, "Revisa la asociación", "No se puede vincular la placa al cliente actual. Verifica el documento y la placa.");
                else {
                    ErroresSeguros.registrar("consultar-vehiculos", fallo);
                    alertManager.error(stage, "No se pudo buscar el vehículo", ErroresSeguros.mensaje(fallo,
                            "Error al consultar los vehículos. Intenta nuevamente."));
                }
            } finally { terminarConsultaVehiculo(); }
        });
        tarea.setOnCancelled(e -> terminarConsultaVehiculo());
        Thread.ofVirtual().name("buscar-vehiculo-atencion").start(tarea);
    }

    private void presentarVehiculos(List<FichaVehiculo> opciones, String exacta, BooleanSupplier vigente) {
        if (!vigente.getAsBoolean()) return;
        if (opciones.isEmpty()) {
            desvincularVehiculo(false);
            alertManager.informacion(stage, "Vehículo no encontrado", exacta.isEmpty()
                    ? "El cliente no tiene vehículos. Puedes registrar uno nuevo."
                    : "No existe esa placa. Puedes registrar el vehículo manualmente.");
            return;
        }
        var ficha = exacta.isEmpty() ? elegirVehiculo(opciones).orElse(null) : opciones.getFirst();
        if (ficha == null || !vigente.getAsBoolean()) return;
        if (!ValidationUtils.isValidPlaca(ficha.placa())) {
            alertManager.advertencia(stage, "Revisa la placa", "La placa registrada es incompatible con el formato del formulario.");
            return;
        }
        boolean reemplaza = diferenteNoVacio(vehiculo, ficha.marca()) || diferenteNoVacio(modelo, ficha.modelo())
                || diferenteNoVacio(color, ficha.color()) || diferenteNoVacio(tipoVehiculo, ficha.tipo());
        if (reemplaza && !alertManager.confirmar(stage, "Reemplazar datos del vehículo",
                "¿Deseas reemplazar los datos escritos por los del vehículo seleccionado?")) return;
        if (!vigente.getAsBoolean()) return;
        placa.setText(ficha.placa());
        vehiculo.setText(valor(ficha.marca()));
        boolean cargandoAntes = cargandoFormulario;
        cargandoFormulario = true;
        try {
            modelo.setText(valor(ficha.modelo()));
            tipoVehiculo.setText(valor(ficha.tipo()));
        } finally {
            cargandoFormulario = cargandoAntes;
        }
        color.setText(valor(ficha.color()));
        seleccionado = ficha;
        camposVehiculoEditables(false);
        validation.validateFields(placa, vehiculo, modelo, color, tipoVehiculo);
    }

    private Optional<FichaVehiculo> elegirVehiculo(List<FichaVehiculo> opciones) {
        var dialogo = new Dialog<FichaVehiculo>();
        dialogo.initOwner(stage);
        dialogo.setTitle("Seleccionar vehículo");
        dialogo.setHeaderText("Elige un vehículo del cliente");
        var lista = new ListView<FichaVehiculo>();
        lista.getStyleClass().add("service-list");
        lista.getItems().setAll(opciones);
        lista.setAccessibleText("Vehículos del cliente");
        lista.setPrefHeight(160);
        lista.setCursor(Cursor.HAND);
        var panel = dialogo.getDialogPane();

        URL css = getClass().getResource("/css/alerts.css");
        if (css != null) panel.getStylesheets().add(css.toExternalForm());
        panel.getStyleClass().add("gatrix-alert");
        panel.setContent(lista);
        panel.setPrefWidth(500);
        var elegir = new ButtonType("Seleccionar", ButtonBar.ButtonData.OK_DONE);
        panel.getButtonTypes().addAll(elegir, ButtonType.CANCEL);
        for (ButtonType bt : panel.getButtonTypes()) {
            Node nodo = panel.lookupButton(bt);
            if (nodo != null) {
                nodo.getStyleClass().add("gatrix-alert-button");
                if (bt.getButtonData().isDefaultButton() || bt.getButtonData() == ButtonBar.ButtonData.YES) {
                    nodo.getStyleClass().add("gatrix-alert-button-primary");
                }
            }
        }
        panel.lookupButton(elegir).disableProperty().bind(lista.getSelectionModel().selectedItemProperty().isNull());
        dialogo.setResultConverter(b -> b == elegir ? lista.getSelectionModel().getSelectedItem() : null);
        return dialogo.showAndWait();
    }

    private void terminarConsultaVehiculo() {
        consultaVehiculo = null;
        btnBuscarVehiculo.setDisable(cerrado || editando != null);
    }

    private void camposClienteEditables(boolean editable) {
        cliente.setEditable(editable);
        telefono.setEditable(editable);
        correo.setEditable(editable);
    }

    @FXML private void buscarCliente() {
        if (cerrado || ordenCerrada() || busquedaCliente != null) return;
        TipoDocumento tipo = tipoDocumento.getValue();
        String numero = documento.getText().trim();
        if (numero.isBlank()) {
            validation.validateFields(documento);
            alertManager.advertencia(stage, "Revisa el documento", "Por favor, ingrese un número de documento de identidad.");
            return;
        }
        if (tipo == null || !ValidationUtils.isValidDocumento(tipo.name(), numero)) {
            validation.validateFields(tipoDocumento, documento);
            alertManager.advertencia(stage, "Revisa el documento", "El documento no corresponde al tipo seleccionado.");
            return;
        }
        long version = versionDocumento;
        var tarea = new Task<Optional<Cliente>>() {
            @Override protected Optional<Cliente> call() {
                Optional<Cliente> resultado = atencionService.buscarCliente(tipo, numero);
                // También revalidar al terminar; ambas comprobaciones ocurren fuera del hilo FX.
                accesoService.verificarAccesoModulo("/views/modulos/atencion.fxml");
                return resultado;
            }
        };
        busquedaCliente = tarea;
        btnBuscarCliente.setDisable(true);
        estadoCliente.setText("Buscando cliente…");
        tarea.setOnSucceeded(evento -> {
            try {
                if (!respuestaVigente(version)) return;
                Optional<Cliente> resultado = tarea.getValue();
                if (resultado.isEmpty()) {
                    desvincularCliente();
                    estadoCliente.setText("Cliente nuevo: completa sus datos.");
                    alertManager.informacion(stage, "Cliente no encontrado",
                            "No existe un cliente con ese documento. Puedes continuar registrando sus datos.");
                    return;
                }
                Cliente encontrado = resultado.orElseThrow();
                boolean reemplaza = diferenteNoVacio(cliente, encontrado.getNombreRazon())
                        || diferenteNoVacio(telefono, encontrado.getTelefono())
                        || diferenteNoVacio(correo, encontrado.getCorreo());
                if (reemplaza && !alertManager.confirmar(stage, "Reemplazar datos del cliente",
                        "Se reemplazarán el nombre, teléfono y correo escritos por los del cliente encontrado. ¿Deseas continuar?")) {
                    estadoCliente.setText(clienteRecuperado == null ? "Búsqueda cancelada: se conservaron tus datos."
                            : "Cliente existente · datos de solo lectura.");
                    return;
                }
                if (!respuestaVigente(version)) return; // Las alertas abren un bucle de eventos anidado.
                cliente.setText(valor(encontrado.getNombreRazon()));
                telefono.setText(valor(encontrado.getTelefono()));
                correo.setText(valor(encontrado.getCorreo()));
                if (clienteRecuperado != null && !Objects.equals(clienteRecuperado.getIdCliente(), encontrado.getIdCliente()))
                    desvincularVehiculo(true);
                clienteRecuperado = encontrado;
                camposClienteEditables(false);
                validation.validateFields(cliente);
                estadoCliente.setText("Cliente existente · datos de solo lectura.");
            } catch (RuntimeException e) {
                errorBusqueda(e);
            } finally { terminarBusqueda(tarea); }
        });
        tarea.setOnFailed(evento -> {
            try {
                if (!cerrado && (respuestaVigente(version) || AutorizacionUi.esAutorizacion(tarea.getException())))
                    errorBusqueda(tarea.getException());
            }
            finally { terminarBusqueda(tarea); }
        });
        tarea.setOnCancelled(evento -> terminarBusqueda(tarea));
        Thread.ofVirtual().name("buscar-cliente-atencion").start(tarea);
    }

    private boolean respuestaVigente(long version) {
        return !cerrado && version == versionDocumento;
    }

    private boolean diferenteNoVacio(TextField campo, String texto) {
        return !campo.getText().isEmpty() && !campo.getText().equals(valor(texto));
    }

    private void errorBusqueda(Throwable e) {
        if (Navigator.tratarAutorizacion(e)) return;
        ErroresSeguros.registrar("buscar-cliente", e);
        estadoCliente.setText("No se pudo consultar el cliente. Intenta nuevamente.");
        alertManager.error(stage, "No se pudo buscar el cliente", ErroresSeguros.mensaje(e,
                "Ocurrió un error al consultar el cliente. Intenta nuevamente."));
    }

    private void terminarBusqueda(Task<?> tarea) {
        if (busquedaCliente == tarea) {
            busquedaCliente = null;
            btnBuscarCliente.setDisable(cerrado || ordenCerrada());
            if (estadoCliente.getText().equals("Buscando cliente…"))
                estadoCliente.setText("Documento cambiado: busca nuevamente.");
        }
    }

    private void cargarServicios() {
        try {
            List<Servicio> listaServicios = servicioService.listarServiciosActivos();
            servicios.getItems().setAll(listaServicios);

            servicios.setCellFactory(param -> new ListCell<>() {
                @Override
                protected void updateItem(Servicio item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(
                            empty || item == null
                                    ? ""
                                    : item.getNombre() + " — S/ " + item.getPrecioBase() + " · " + item.getDuracionEstimadaMinutos() + " min"
                    );
                }
            });
        } catch (Exception e) {
            if (AutorizacionUi.esAutorizacion(e)) throw new IllegalStateException("Carga de formulario cancelada", e);
            ErroresSeguros.registrar("catalogo-servicios-formulario", e);
            error.setText("No se pudieron cargar los servicios.");
        }
    }

    private void cargarOperarios() {
        try {
            operario.getItems().setAll(empleadoService.listarOperariosActivos());
            configurarCeldaOperario(operario);
        } catch (Exception e) {
            if (AutorizacionUi.esAutorizacion(e)) throw new IllegalStateException("Carga de formulario cancelada", e);
            ErroresSeguros.registrar("catalogo-operarios-formulario", e);
            error.setText("No se pudieron cargar los operarios.");
        }
    }

    private void setupValidation() {
        ValidationUtils.applyPlacaMask(placa, validation);
        ValidationUtils.applyTelefonoMask(telefono);
        ValidationUtils.applyLengthLimit(modelo, 50, () -> cargandoFormulario);
        ValidationUtils.applyLengthLimit(tipoVehiculo, 30, () -> cargandoFormulario);

        validation.observe(tipoDocumento.valueProperty(), (obs, old, nuevo) -> {
            actualizarMascaraDocumento(nuevo);
            validation.validateFields(documento);
        });

        fechaEntrega.setEditable(false);
        fechaEntrega.setPromptText("Seleccionar fecha");

        validation.validateOnBlur(cliente, "Cliente", FormValidator.notEmpty(), "Debes ingresar el nombre del cliente.");
        validation.validateOnBlur(tipoDocumento, "Tipo de documento", FormValidator.selected(), "Selecciona un tipo de documento.");
        validation.validateOnBlur(placa, "Placa", campo -> ValidationUtils.isValidPlaca(campo.getText()),
                "Ingresa la placa con formato ABC-123.");
        validation.validateOnBlur(vehiculo, "Marca", FormValidator.contieneLetra(), "Debe contener al menos una letra.");
        validation.validateOnBlur(operario, "Operario", FormValidator.selected(), "Selecciona un operario.");
        validation.validateOnBlur(servicios, "Servicios", lv ->
                !lv.getSelectionModel().getSelectedItems().isEmpty()
                        && lv.getSelectionModel().getSelectedItems().stream().allMatch(s ->
                        s.getDuracionEstimadaMinutos() != null && s.getDuracionEstimadaMinutos() > 0),
                "Selecciona servicios con duración positiva en minutos.");

        validation.validateOnInput(documento, "Nro. Documento",
                FormValidator.notEmpty().and(FormValidator.documentoSegunTipo(tipoDocumento)),
                "El documento no corresponde al tipo seleccionado.");
        validation.validateOnInput(telefono, "Teléfono", FormValidator.telefono(), "Ingresa un teléfono válido.");

        validation.validateOptional(correo, "Correo", FormValidator.email(), "Introduce un correo con formato válido (ejemplo@dominio.com).");
        validation.validateOptional(modelo, "Modelo", c -> true);
        validation.validateOptional(color, "Color", FormValidator.contieneLetra(), "Debe contener al menos una letra.");
        validation.validateOptional(tipoVehiculo, "Tipo de vehículo", c -> true);
        validation.validateOptional(observaciones, "Observaciones", c -> true);

        validation.validateOnSubmit(hora, "Fecha/Hora Ingreso", tf -> {
            if (tf.getText().isBlank()) return false;
            try {
                LocalDateTime.parse(tf.getText().trim(), ValidationUtils.FECHA_HORA_FORMATTER);
                return true;
            } catch (DateTimeParseException e) {
                return false;
            }
        }, "Formato esperado: dd/MM/yyyy HH:mm.");

        validation.validateOnInput(horaEntrega, "Hora de entrega", tf -> {
                    String texto = tf.getText().trim();
                    if (texto.isBlank()) {return fechaEntrega.getValue() == null;}
                    if (fechaEntrega.getValue() == null) {return false;}
                    try {
                        LocalTime.parse(texto, ValidationUtils.HORA_FORMATTER);
                        return true;
                    } catch (DateTimeParseException e) {
                        return false;
                    }
                }, "Ingresa una hora HH:mm y selecciona también la fecha."
        );

        validation.validateOnSubmit(fechaEntrega, "Fecha/Hora Entrega", dp -> {
            if (modoEstimacionActual() == ModoEstimacion.CONSERVAR) {
                LocalDateTime original = editando.getFechaHoraEntregaEstimada();
                try {
                    return original == null || !original.isBefore(obtenerFechaHora());
                } catch (RuntimeException e) {
                    return false;
                }
            }
            if (dp.getValue() == null || horaEntrega.getText().isBlank()) return false;
            try {
                LocalDateTime ingreso = obtenerFechaHora();
                LocalTime horaSeleccionada = LocalTime.parse(
                        horaEntrega.getText().trim(), ValidationUtils.HORA_FORMATTER);
                LocalDateTime entrega = LocalDateTime.of(dp.getValue(), horaSeleccionada);
                return !entrega.isBefore(ingreso);
            } catch (RuntimeException e) {
                return false;
            }
        }, "Fecha y hora deben estar completas, ser válidas y no preceder al ingreso.");

        BooleanSupplier entregaSinCompletar = () ->
                fechaEntrega.getValue() == null
                        && horaEntrega.getText().isBlank();
        validation.neutralWhenValid(fechaEntrega, entregaSinCompletar);
        validation.neutralWhenValid(horaEntrega, entregaSinCompletar);

        validation.observe(fechaEntrega.valueProperty(), (obs, oldV, newV) ->
                validation.validateFields(fechaEntrega, horaEntrega));
        validation.observe(horaEntrega.textProperty(), (obs, oldV, newV) ->
                validation.validateFields(fechaEntrega));
        validation.observe(hora.textProperty(), (obs, oldV, newV) ->
                validation.validateFields(fechaEntrega));
    }

    private void setupEstimacion() {
        validation.observeList(servicios.getSelectionModel().getSelectedItems(), change -> actualizarEstimacion());
        validation.observe(hora.textProperty(), (obs, anterior, nueva) -> actualizarEstimacion());
        validation.observe(ajusteManual.selectedProperty(), (obs, anterior, manual) -> {
            if (cargandoFormulario) return;
            estimacionModificada = true;
            actualizarModoEstimacion();
        });
        validation.observe(fechaEntrega.valueProperty(), (obs, anterior, nueva) -> marcarAjusteManual());
        validation.observe(horaEntrega.textProperty(), (obs, anterior, nueva) -> marcarAjusteManual());
    }

    private void marcarAjusteManual() {
        if (!cargandoFormulario && ajusteManual.isSelected()) estimacionModificada = true;
    }

    private ModoEstimacion modoEstimacionActual() {
        if (!ajusteManual.isSelected()) return ModoEstimacion.AUTOMATICA;
        return editando != null && !estimacionModificada ? ModoEstimacion.CONSERVAR : ModoEstimacion.MANUAL;
    }

    private boolean ordenCerrada() {
        return editando != null && editando.getEstado() != EstadoOrden.REGISTRADA
                && editando.getEstado() != EstadoOrden.EN_PROCESO;
    }

    private void actualizarModoEstimacion() {
        boolean cerrada = ordenCerrada();
        btnGuardar.setDisable(cerrada);
        servicios.setDisable(cerrada);
        hora.setDisable(cerrada);
        hora.setEditable(!cerrada);
        ajusteManual.setDisable(cerrada);
        fechaEntrega.setDisable(cerrada || !ajusteManual.isSelected());
        horaEntrega.setDisable(cerrada || !ajusteManual.isSelected());
        actualizarEstimacion();
    }

    private void actualizarEstimacion() {
        if (cargandoFormulario || ordenCerrada() || ajusteManual.isSelected()) return;
        if (servicios.getSelectionModel().getSelectedItems().isEmpty() || hora.getText().isBlank()) {
            cargarFechaHoraEntrega(null);
            return;
        }
        try {
            cargarFechaHoraEntrega(EstimacionAtencionCalculator.calcular(obtenerFechaHora(),
                    servicios.getSelectionModel().getSelectedItems().stream()
                            .map(Servicio::getDuracionEstimadaMinutos).toList()));
        } catch (IllegalArgumentException e) {
            cargarFechaHoraEntrega(null);
        }
    }

    private void actualizarMascaraDocumento(TipoDocumento tipo) {
        if (tipo == null) return;

        documento.clear();

        switch (tipo) {
            case DNI -> ValidationUtils.applyDniMask(documento);
            case RUC -> ValidationUtils.applyRucMask(documento);
            case CE -> ValidationUtils.applyCeMask(documento);
        }
    }

    private void configurarCeldaOperario(ComboBox<Empleado> comboBox) {
        comboBox.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(Empleado item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : nombreEmpleado(item));
            }
        });

        comboBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Empleado item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : nombreEmpleado(item));
            }
        });
    }

    public void configure(OrdenAtencion editando,Runnable onSaved){
        versionDocumento++;
        clienteRecuperado = null;
        desvincularVehiculo(true);
        camposClienteEditables(true);
        estadoCliente.setText("");
        cargandoFormulario = true;
        this.editando = editando;
        this.onSaved = onSaved;
        ajusteManual.setSelected(editando != null);
        servicios.getSelectionModel().clearSelection();

        titulo.setText(
                editando != null
                        ? "Editar atención"
                        : "Nueva atención"
        );

        if (editando != null) {
            cliente.setText(editando.getCliente().getNombreRazon());
            telefono.setText(valor(editando.getCliente().getTelefono()));
            correo.setText(valor(editando.getCliente().getCorreo()));
            tipoDocumento.setValue(editando.getCliente().getTipoDocumento());
            documento.setText(editando.getCliente().getNroDocumento());
            placa.setText(editando.getVehiculo().getPlaca());
            vehiculo.setText(editando.getVehiculo().getMarca());
            modelo.setText(valor(editando.getVehiculo().getModelo()));
            color.setText(valor(editando.getVehiculo().getColor()));
            tipoVehiculo.setText(valor(editando.getVehiculo().getTipoVehiculo()));
            seleccionarOperarioHistorico(editando.getOperario());
            hora.setText(editando.getFechaHoraIngreso().format(ValidationUtils.FECHA_HORA_FORMATTER));
            cargarFechaHoraEntrega(editando.getFechaHoraEntregaEstimada());
            observaciones.setText(valor(editando.getObservaciones()));
            seleccionarServicios(editando.getDetalles());
        } else {
            hora.setText(LocalDateTime.now(clock).plusMinutes(10).format(ValidationUtils.FECHA_HORA_FORMATTER));
            cargarFechaHoraEntrega(null);
        }
        cargandoFormulario = false;
        estimacionModificada = false;
        actualizarModoEstimacion();
        btnBuscarCliente.setDisable(ordenCerrada() || busquedaCliente != null);
        btnBuscarVehiculo.setDisable(editando != null || consultaVehiculo != null);
    }

    /**
     * Conserva en la lista al operario originalmente asignado a la orden,
     * aunque ahora tenga otro cargo o haya sido desactivado.
     * Los operarios disponibles para asignaciones nuevas siguen viniendo
     * de listarOperariosActivos().
     */
    private void seleccionarOperarioHistorico(Empleado asignado) {
        if (asignado == null || asignado.getIdEmpleado() == null) {
            operario.getSelectionModel().clearSelection();
            return;
        }

        Empleado encontrado = operario.getItems().stream()
                .filter(e -> Objects.equals(e.getIdEmpleado(), asignado.getIdEmpleado()))
                .findFirst()
                .orElse(null);

        if (encontrado == null) {
            operario.getItems().add(0, asignado);
            encontrado = asignado;
        }

        operario.getSelectionModel().select(encontrado);
    }

    private void cargarFechaHoraEntrega(LocalDateTime entregaEstimada) {
        fechaEntrega.setValue(entregaEstimada == null ? null : entregaEstimada.toLocalDate());
        horaEntrega.setText(entregaEstimada == null ? "" : entregaEstimada.format(ValidationUtils.HORA_FORMATTER));
    }

    @FXML private void guardar() {
        if (stage == null || incierto || guardando || registrado) return;
        guardando = true;
        try { guardarCambios(); }
        finally { guardando = false; btnGuardar.setDisable(incierto || ordenCerrada()); }
    }

    private void guardarCambios() {
        if (ordenCerrada() || cerrado || busquedaCliente != null || consultaVehiculo != null) return;
        error.setText("");

        // Los formatos opcionales conservan sus advertencias; exceder una columna sí bloquea.
        try {
            LimitesDatos.longitud(cliente.getText(), 150, "El nombre del cliente");
            LimitesDatos.longitud(vehiculo.getText(), 50, "La marca del vehículo");
            LimitesDatos.longitud(correo.getText(), 100, "El correo");
            LimitesDatos.longitud(modelo.getText(), 50, "El modelo");
            LimitesDatos.longitud(color.getText(), 30, "El color");
            LimitesDatos.longitud(tipoVehiculo.getText(), 30, "El tipo de vehículo");
            LimitesDatos.longitud(observaciones.getText(), 250, "Las observaciones");
        } catch (IllegalArgumentException e) {
            mostrarError(ErroresSeguros.escritura(e, "el guardado de la atención"));
            return;
        }

        FormValidator.ValidationResult result = validation.validateAll();
        if (!result.isValid()) {
            result.showErrors();
            alertManager.erroresValidacion(stage, result);
            return;
        }

        if (!alertManager.confirmarAdvertencias(stage, result)) {
            return;
        }

        try {
            GuardadoFormulario.exigirSinTransaccion();
            accesoService.verificarAccesoModulo("/views/modulos/atencion.fxml");
            List<Servicio> serviciosSeleccionados = new ArrayList<>(
                    servicios.getSelectionModel().getSelectedItems()
            );

            LocalDateTime fechaHora = obtenerFechaHora();

            LocalDateTime fechaHoraEntregaEstimada = modoEstimacionActual() == ModoEstimacion.CONSERVAR
                    ? editando.getFechaHoraEntregaEstimada()
                    : LocalDateTime.of(fechaEntrega.getValue(),
                            LocalTime.parse(horaEntrega.getText().trim(), ValidationUtils.HORA_FORMATTER));

            if (seleccionado != null && clienteRecuperado != null) {
                atencionService.guardarOrden(editando, cliente.getText().trim(), tipoDocumento.getValue(),
                        documento.getText().trim(), telefono.getText().trim(), texto(correo).trim(),
                        placa.getText().trim(), vehiculo.getText().trim(), texto(modelo).trim(),
                        texto(color).trim(), texto(tipoVehiculo).trim(), fechaHora,
                        fechaHoraEntregaEstimada, operario.getValue(), serviciosSeleccionados,
                        texto(observaciones).trim(), modoEstimacionActual(), clienteRecuperado.getIdCliente(), seleccionado.id());
            } else if (clienteRecuperado != null) {
                atencionService.guardarOrden(editando, cliente.getText().trim(), tipoDocumento.getValue(),
                        documento.getText().trim(), telefono.getText().trim(), texto(correo).trim(),
                        placa.getText().trim(), vehiculo.getText().trim(), texto(modelo).trim(),
                        texto(color).trim(), texto(tipoVehiculo).trim(), fechaHora,
                        fechaHoraEntregaEstimada, operario.getValue(), serviciosSeleccionados,
                        texto(observaciones).trim(), modoEstimacionActual(), clienteRecuperado.getIdCliente());
            } else atencionService.guardarOrden(
                    editando,
                    cliente.getText().trim(),
                    tipoDocumento.getValue(),
                    documento.getText().trim(),
                    telefono.getText().trim(),
                    texto(correo).trim(),
                    placa.getText().trim(),
                    vehiculo.getText().trim(),
                    texto(modelo).trim(),
                    texto(color).trim(),
                    texto(tipoVehiculo).trim(),
                    fechaHora,
                    fechaHoraEntregaEstimada,
                    operario.getValue(),
                    serviciosSeleccionados,
                    texto(observaciones).trim(),
                    modoEstimacionActual()
            );

        } catch (IllegalArgumentException | IllegalStateException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            incierto = !ErroresSeguros.rechazoConfirmado(e);
            if (incierto) ErroresSeguros.registrar("guardar-atencion", e);
            mostrarError(ErroresSeguros.escritura(e, "el guardado de la atención"));
            return;
        } catch (DataIntegrityViolationException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("guardar-atencion", e);
            incierto = !ErroresSeguros.rechazoConfirmado(e);
            mostrarError(ErroresSeguros.escritura(e, "el guardado de la atención"));
            return;
        } catch (Exception e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("Resultado de guardar atención no confirmado", e);
            incierto = !ErroresSeguros.rechazoConfirmado(e);
            mostrarError(ErroresSeguros.escritura(e, "el guardado de la atención"),
                    incierto ? "Guardado sin confirmar" : "Revisa los datos de la atención");
            return;
        }
        registrado = true;
        DescarteFormulario.marcarGuardado(stage);
        try {
            if (onSaved != null) onSaved.run();
        } catch (RuntimeException e) {
            if (!Navigator.tratarAutorizacion(e)) {
                ErroresSeguros.registrar("Atención registrada; fallo al actualizar Atención", e);
                alertManager.advertencia(stage, "Atención guardada",
                        "La atención se registró, pero no se pudo actualizar Atención. Usa Refrescar para volver a cargarla.");
            }
        } finally {
            if (stage != null) stage.close();
        }
    }

    private LocalDateTime obtenerFechaHora() {
        if (hora.getText().isBlank()) {
            throw new IllegalArgumentException("Completa la fecha y hora de ingreso.");
        }
        if (editando != null && hora.getText().trim().equals(
                editando.getFechaHoraIngreso().format(ValidationUtils.FECHA_HORA_FORMATTER))) {
            return editando.getFechaHoraIngreso();
        }

        try {
            return LocalDateTime.parse(hora.getText().trim(), ValidationUtils.FECHA_HORA_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Usa el formato de fecha dd/MM/yyyy HH:mm.");
        }
    }

    private void seleccionarServicios(List<DetalleOrden> detalles) {
        if (detalles == null) {
            return;
        }

        for (var detalle : detalles) {
            for (Servicio item : servicios.getItems()) {
                if (item.getIdServicio().equals(detalle.getServicio().getIdServicio())) {
                    servicios.getSelectionModel().select(item);
                    break;
                }
            }
        }
    }

    private String nombreEmpleado(Empleado empleado) {
        String nombre = empleado.getNombres() + " " + empleado.getApellidos();
        if (editando != null && editando.getOperario() != null
                && Objects.equals(empleado.getIdEmpleado(), editando.getOperario().getIdEmpleado())
                && (empleado.getCargo() != Cargo.OPERARIO
                || !Boolean.TRUE.equals(empleado.getActivo()))) {
            return nombre + " (asignado originalmente)";
        }
        return nombre;
    }

    private String valor(String texto) {
        return texto == null ? "" : texto;
    }

    private void mostrarError(String mensaje) {
        mostrarError(mensaje, "No se pudo guardar la atención");
    }

    private void mostrarError(String mensaje, String tituloAlerta) {
        String texto = mensaje == null || mensaje.isBlank()
                ? "Revisa los datos ingresados." : mensaje;
        error.setText(texto);
        Animator.shake(error);
        alertManager.error(stage, tituloAlerta, texto);
    }

    @FXML private void cancelar(){
        if (stage != null) DescarteFormulario.solicitar(stage);
    }

    private void quitarAtajoPlaca() {
        placa.removeEventFilter(KeyEvent.KEY_PRESSED, atajoPlaca);
        placa.removeEventFilter(KeyEvent.KEY_RELEASED, soltarPlaca);
        teclaPlaca = false;
    }

    public void setDialogStage(Stage s){
        quitarAtajoPlaca();
        placa.addEventFilter(KeyEvent.KEY_PRESSED, atajoPlaca);
        placa.addEventFilter(KeyEvent.KEY_RELEASED, soltarPlaca);
        if (atajos != null) atajos.close();
        if (stage != null) stage.removeEventHandler(WindowEvent.WINDOW_HIDDEN, cerrarFormulario);
        documento.removeEventFilter(KeyEvent.KEY_PRESSED, buscarConTeclado);
        documento.removeEventFilter(KeyEvent.KEY_RELEASED, liberarTeclaBusqueda);
        this.stage = s;
        DescarteFormulario.instalar(s, this::estadoEditable, alertManager::confirmar);
        cerrado = false;
        teclaBusquedaPulsada = false;
        documento.addEventFilter(KeyEvent.KEY_PRESSED, buscarConTeclado);
        documento.addEventFilter(KeyEvent.KEY_RELEASED, liberarTeclaBusqueda);
        s.addEventHandler(WindowEvent.WINDOW_HIDDEN, cerrarFormulario);
        atajos = ShortcutUtils.configurarAtajosDialogo(s, this::guardar, this::cancelar);
    }

    private List<?> estadoEditable() {
        boolean manual = ajusteManual.isSelected();
        return Arrays.asList(texto(cliente), texto(telefono), texto(documento), tipoDocumento.getValue(),
                texto(correo), texto(placa), texto(vehiculo), texto(modelo), texto(color), texto(tipoVehiculo),
                clienteRecuperado == null ? null : clienteRecuperado.getIdCliente(), seleccionado == null ? null : seleccionado.id(),
                operario.getValue() == null ? null : operario.getValue().getIdEmpleado(), texto(hora),
                servicios.getSelectionModel().getSelectedItems().stream().map(Servicio::getIdServicio).collect(Collectors.toSet()),
                manual, manual ? fechaEntrega.getValue() : null, manual ? texto(horaEntrega) : null,
                texto(observaciones));
    }
}
