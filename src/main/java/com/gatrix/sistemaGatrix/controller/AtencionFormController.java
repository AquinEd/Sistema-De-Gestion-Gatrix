package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.DetalleOrden;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.entity.Servicio;
import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;
import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.model.service.EmpleadoService;
import com.gatrix.sistemaGatrix.model.service.ServicioService;
import com.gatrix.sistemaGatrix.util.Animator;
import com.gatrix.sistemaGatrix.util.FormValidator;
import com.gatrix.sistemaGatrix.util.ShortcutUtils;
import com.gatrix.sistemaGatrix.util.ValidationUtils;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AtencionFormController implements DialogController {
    private final ServicioService servicioService;
    private final EmpleadoService empleadoService;
    private final AtencionService atencionService;

    @FXML private Label titulo, error;
    @FXML private TextField cliente, telefono, documento, placa, vehiculo, hora, correo;
    @FXML private TextField modelo, color, tipoVehiculo, horaEntrega;
    @FXML private ComboBox<TipoDocumento> tipoDocumento;
    @FXML private ComboBox<Empleado> operario;
    @FXML private DatePicker fechaEntrega;
    @FXML private ListView<Servicio> servicios;
    @FXML private TextArea observaciones;

    private Stage stage;
    private OrdenAtencion editando;
    private Runnable onSaved;

    @FXML public void initialize() {
        tipoDocumento.getItems().setAll(TipoDocumento.values());
        servicios.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        servicios.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(Servicio item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText("");
                } else {
                    setText(item.getNombre() + "  ·  S/ " + item.getPrecioBase());
                }
            }
        });
        cargarServicios();
        cargarOperarios();
        setupValidation();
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
                                    : item.getNombre() + "  ·  S/ " + item.getPrecioBase()
                    );
                }
            });
        } catch (Exception e) {
            error.setText("No se pudieron cargar los servicios.");
        }
    }

    private void cargarOperarios() {
        try {
            operario.getItems().setAll(empleadoService.listarOperariosActivos());
            configurarCeldaOperario(operario);
        } catch (Exception e) {
            error.setText("No se pudieron cargar los operarios.");
        }
    }

    private void setupValidation() {
        ValidationUtils.applyPlacaMask(placa);
        ValidationUtils.applyTelefonoMask(telefono);

        tipoDocumento.valueProperty().addListener((obs, old, nuevo) -> {
            actualizarMascaraDocumento(nuevo);
            FormValidator.validateFields(documento);
        });

        fechaEntrega.setEditable(false);
        fechaEntrega.setPromptText("Seleccionar fecha");

        FormValidator.validateOnInput(horaEntrega, "Hora de entrega", tf -> {
            if (tf.getText().isBlank()) return true;
            try {
                LocalTime.parse(tf.getText().trim(), ValidationUtils.HORA_FORMATTER);
                return true;
            } catch (DateTimeParseException e) {
                return false;
            }
        });

        FormValidator.validateOnBlur(cliente, "Cliente", FormValidator.notEmpty());
        FormValidator.validateOnBlur(tipoDocumento, "Tipo de documento", FormValidator.selected());
        FormValidator.validateOnBlur(placa, "Placa", FormValidator.notEmpty());
        FormValidator.validateOnBlur(vehiculo, "Marca", FormValidator.notEmpty());
        FormValidator.validateOnBlur(operario, "Operario", FormValidator.selected());
        FormValidator.validateOnBlur(servicios, "Servicios", FormValidator.selectionNotEmpty());

        FormValidator.validateOnBlur(fechaEntrega, "Fecha de entrega", dp -> dp.getValue() != null);
        FormValidator.validateOnBlur(horaEntrega, "Hora de entrega", FormValidator.notEmpty());

        FormValidator.validateOnInput(documento, "Nro. Documento",
                FormValidator.documentoSegunTipo(tipoDocumento));
        FormValidator.validateOnInput(telefono, "Teléfono", FormValidator.telefono());

        FormValidator.validateOptional(correo, "Correo", FormValidator.email());
        FormValidator.validateOptional(modelo, "Modelo", c -> true);
        FormValidator.validateOptional(color, "Color", c -> true);
        FormValidator.validateOptional(tipoVehiculo, "Tipo de vehículo", c -> true);
        FormValidator.validateOptional(observaciones, "Observaciones", c -> true);

        FormValidator.validateOnSubmit(hora, "Fecha/Hora Ingreso", tf -> {
            if (tf.getText().isBlank()) return true;
            try {
                LocalDateTime.parse(tf.getText().trim(), ValidationUtils.FECHA_HORA_FORMATTER);
                return true;
            } catch (DateTimeParseException e) {
                return false;
            }
        });

        FormValidator.validateOnSubmit(fechaEntrega, "Fecha/Hora Entrega", dp -> {
            if (dp.getValue() == null || horaEntrega.getText().isBlank()) return true;
            try {
                LocalDateTime ingreso = obtenerFechaHora();
                LocalDateTime entrega = LocalDateTime.of(dp.getValue(), LocalTime.parse(horaEntrega.getText().trim(), ValidationUtils.HORA_FORMATTER));
                return !entrega.isBefore(ingreso);
            } catch (DateTimeParseException e) {
                return false;
            }
        });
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
        this.editando = editando;
        this.onSaved = onSaved;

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
            operario.setValue(editando.getOperario());
            hora.setText(editando.getFechaHoraIngreso().format(ValidationUtils.FECHA_HORA_FORMATTER));
            if (editando.getFechaHoraEntrega() != null) {
                fechaEntrega.setValue(editando.getFechaHoraEntrega().toLocalDate());
                horaEntrega.setText(editando.getFechaHoraEntrega().format(ValidationUtils.HORA_FORMATTER));
            }
            observaciones.setText(valor(editando.getObservaciones()));
            seleccionarServicios(editando.getDetalles());
        } else {
            hora.setText(LocalDateTime.now().plusMinutes(10).format(ValidationUtils.FECHA_HORA_FORMATTER));
        }
    }

    @FXML private void guardar(){
        error.setText("");

        FormValidator.ValidationResult result = FormValidator.validateAll();
        if (!result.isValid()) {
            System.out.println("=== ERRORES DE VALIDACIÓN ===");

            for (FormValidator.FieldError e : result.getErrors()) {
                System.out.println(
                        "Campo: " + e.fieldName()
                                + " | Mensaje: " + e.message()
                                + " | Control: " + e.control()
                );
            }

            result.showErrors();
            error.setText("Corrige los campos marcados en rojo antes de guardar.");
            Animator.shake(error);
            return;
        }
        if (!result.isValid()) {
            result.showErrors();
            error.setText("Corrige los campos marcados en rojo antes de guardar.");
            Animator.shake(error);
            return;
        }

        if (result.hasWarnings()) {
            for (FormValidator.FieldError w : result.getWarnings()) {
                mostrarError(w.fieldName() + " " + w.message());
            }
        }

        try {
            List<Servicio> serviciosSeleccionados = new ArrayList<>(
                    servicios.getSelectionModel().getSelectedItems()
            );

            LocalDateTime fechaHora = obtenerFechaHora();

            LocalDateTime fechaHoraEntrega = null;
            if (fechaEntrega.getValue() != null && !horaEntrega.getText().isBlank()) {
                try {
                    LocalTime horaEntregaParsed = LocalTime.parse(horaEntrega.getText().trim(), ValidationUtils.HORA_FORMATTER);
                    fechaHoraEntrega = LocalDateTime.of(fechaEntrega.getValue(), horaEntregaParsed);
                } catch (DateTimeParseException e) {
                    fechaHoraEntrega = null;
                }
            }

            atencionService.guardarOrden(
                    editando,
                    cliente.getText().trim(),
                    tipoDocumento.getValue(),
                    documento.getText().trim(),
                    telefono.getText().trim(),
                    correo.getText().trim(),
                    placa.getText().trim(),
                    vehiculo.getText().trim(),
                    modelo.getText().trim(),
                    color.getText().trim(),
                    tipoVehiculo.getText().trim(),
                    fechaHora,
                    fechaHoraEntrega,
                    operario.getValue(),
                    serviciosSeleccionados,
                    observaciones.getText().trim()
            );

            if (onSaved != null) {
                onSaved.run();
            }

            stage.close();
        } catch (IllegalArgumentException | IllegalStateException e) {
            mostrarError(e.getMessage());
        } catch (DataIntegrityViolationException e) {
            String mensajeRaiz = extraerMensajeBaseDeDatos(e);
            mostrarError(mensajeRaiz);
        } catch (Exception e) {
            mostrarError("No se pudo guardar la atención. Revisa los datos ingresados.");
        }
    }

    private String extraerMensajeBaseDeDatos(Exception e) {
        Throwable causa = e.getCause();
        while (causa != null) {
            String mensaje = causa.getMessage();
            if (mensaje != null && mensaje.contains("ERROR:")) {
                int indice = mensaje.indexOf("ERROR:");
                return mensaje.substring(indice + 6).trim().split("\n")[0];
            }
            causa = causa.getCause();
        }
        return "Error de integridad en la base de datos.";
    }

    private LocalDateTime obtenerFechaHora() {
        if (hora.getText().isBlank()) {
            return LocalDateTime.now().plusMinutes(10);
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
        return empleado.getNombres() + " " + empleado.getApellidos();
    }

    private String valor(String texto) {
        return texto == null ? "" : texto;
    }

    private void mostrarError(String mensaje) {
        error.setText(mensaje == null || mensaje.isBlank() ? "Revisa los datos ingresados." : mensaje);
        Animator.shake(error);
    }

    @FXML private void cancelar(){
        stage.close();
    }

    public void setDialogStage(Stage s){
        this.stage = s;
        ShortcutUtils.configurarAtajosDialogo(s, this::guardar, this::cancelar);
    }
}
