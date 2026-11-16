package com.gatrix.sistemaGatrix.controller.formularios;

import com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario;
import static com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario.texto;
import java.util.Arrays;
import java.util.List;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import com.gatrix.sistemaGatrix.util.validation.FormValidator;
import com.gatrix.sistemaGatrix.util.validation.ValidationUtils;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class EmpleadoFormController implements DialogController {

    private final EmpleadoGestionService empleadoGestionService;
    private final FormValidationSessionFactory validationFactory;
    private final AlertManager alertManager;

    @FXML private Label titulo, error, ayudaCuenta;
    @FXML private TextField dni, nombres, apellidos, nombreUsuario;
    @FXML private PasswordField clave;
    @FXML private ComboBox<Cargo> cargo;
    @FXML private CheckBox activo, asociarCuenta, cuentaActiva;

    private FormValidationSession validation;
    private Stage stage;
    private EmpleadoVista editando;
    private Runnable despuesGuardar;
    private boolean cargandoDni;

    @FXML
    public void initialize() {
        validation = validationFactory.create();
        dni.setTextFormatter(new TextFormatter<String>(change -> {
            if (cargandoDni || !change.isContentChange()) return change;
            // Un dato histórico inválido se muestra intacto y puede borrarse para corregirlo.
            if (change.getText().isEmpty()) return change;
            return change.getControlNewText().matches("[0-9]{0,8}") ? change : null;
        }));

        cargo.getItems().setAll(Cargo.values());
        cargo.setCellFactory(c -> new ListCell<>() {
            @Override
            protected void updateItem(Cargo item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : nombreCargo(item));
            }
        });
        cargo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Cargo item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : nombreCargo(item));
            }
        });

        activo.setSelected(true);
        cuentaActiva.setSelected(true);
        validation.observe(asociarCuenta.selectedProperty(), (o, antes, ahora) -> actualizarCuenta());

        configurarValidacion();
        actualizarCuenta();
    }

    private void configurarValidacion() {
        // Todas estas comprobaciones son locales: no llaman repositorios ni servicios.
        validation.validateOnBlur(dni, "DNI",
                campo -> ValidationUtils.isValidDni(campo.getText()),
                "Ingresa exactamente 8 dígitos.");
        validation.validateOnBlur(nombres, "Nombres",
                campo -> ValidationUtils.notEmpty(campo.getText())
                        && campo.getText().trim().length() <= 80,
                "Ingresa nombres de hasta 80 caracteres.");
        validation.validateOnBlur(apellidos, "Apellidos",
                campo -> ValidationUtils.notEmpty(campo.getText())
                        && campo.getText().trim().length() <= 80,
                "Ingresa apellidos de hasta 80 caracteres.");
        validation.validateOnSubmit(cargo, "Cargo", FormValidator.selected(),
                "Selecciona el cargo del empleado.");

        validation.validateOnSubmit(nombreUsuario, "Nombre de usuario",
                campo -> !asociarCuenta.isSelected() || (
                        campo.getText().trim().length() >= 4
                                && campo.getText().trim().length() <= 30
                                && campo.getText().trim().matches("[A-Za-z0-9._-]+")),
                "Debe tener entre 4 y 30 caracteres y solo letras, números, punto, guion o guion bajo.");

        validation.validateOnSubmit(clave, "Contraseña",
                campo -> {
                    if (!asociarCuenta.isSelected()) {
                        return true;
                    }
                    String texto = campo.getText() == null ? "" : campo.getText();
                    boolean cuentaNueva = editando == null || !editando.tieneCuenta();
                    // Campo vacío en una cuenta existente = conservar la contraseña anterior.
                    boolean valida = !texto.isBlank() && texto.length() >= 8;
                    return cuentaNueva ? valida : texto.isEmpty() || valida;
                },
                "La clave necesita 8 caracteres y no puede contener solo espacios; en edición déjala vacía para conservarla.");

        validation.neutralWhenValid(nombreUsuario, () -> !asociarCuenta.isSelected());
        validation.neutralWhenValid(clave,
                () -> !asociarCuenta.isSelected() ||
                        (editando != null && editando.tieneCuenta() && clave.getText().isEmpty()));
    }

    public void configure(EmpleadoVista empleado, Runnable alGuardar) {
        editando = empleado;
        despuesGuardar = alGuardar;
        titulo.setText(empleado == null ? "Registrar empleado" : "Editar empleado");
        if (empleado != null) {
            cargandoDni = true;
            try {
                dni.setText(empleado.dni());
            } finally {
                cargandoDni = false;
            }
            nombres.setText(empleado.nombres());
            apellidos.setText(empleado.apellidos());
            cargo.setValue(empleado.cargo());
            activo.setSelected(empleado.activo());
            asociarCuenta.setSelected(empleado.tieneCuenta());
            asociarCuenta.setDisable(empleado.tieneCuenta());
            nombreUsuario.setText(empleado.nombreUsuario() == null ? "" : empleado.nombreUsuario());
            cuentaActiva.setSelected(empleado.usuarioActivo());
        }
        actualizarCuenta();
        validation.clearStyles();
    }

    private void actualizarCuenta() {
        boolean habilitado = asociarCuenta.isSelected();
        nombreUsuario.setDisable(!habilitado);
        clave.setDisable(!habilitado);
        cuentaActiva.setDisable(!habilitado);
        ayudaCuenta.setText(editando != null && editando.tieneCuenta()
                ? "Deja la contraseña vacía para conservar la actual."
                : "Para crear una cuenta, define un usuario y una contraseña de 8 caracteres como mínimo.");
        if (validation != null) {
            validation.clearStyles();
        }
    }

    @FXML
    private void guardar() {
        error.setText("");

        FormValidator.ValidationResult resultado = validation.validateAll();
        if (!resultado.isValid()) {
            resultado.showErrors();
            error.setText("Revisa los campos señalados.");
            alertManager.advertencia(stage, "Datos del empleado",
                    String.join("\n", resultado.getErrorMessages()));
            return;
        }

        try {
            // El servicio mantiene las validaciones de negocio y permisos.
            empleadoGestionService.guardarEmpleado(
                    editando == null ? null : editando.idEmpleado(),
                    dni.getText(), nombres.getText(), apellidos.getText(), cargo.getValue(),
                    activo.isSelected(), asociarCuenta.isSelected(), nombreUsuario.getText(),
                    clave.getText(), cuentaActiva.isSelected()
            );
            if (despuesGuardar != null) {
                despuesGuardar.run();
            }
            stage.close();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            if (Navigator.tratarAutorizacion(ex)) return;
            error.setText(ex.getMessage());
            alertManager.advertencia(stage, "No se pudo guardar el empleado", ex.getMessage());
        } catch (Exception ex) {
            if (Navigator.tratarAutorizacion(ex)) return;
            error.setText("No se pudo guardar el empleado.");
            alertManager.error(stage, "Error al guardar",
                    "No se pudo guardar el empleado. Comprueba los datos y vuelve a intentar.");
        }
    }

    @FXML
    private void cancelar() {
        DescarteFormulario.solicitar(stage);
    }

    @Override
    public void setDialogStage(Stage stage) {
        this.stage = stage;
        DescarteFormulario.instalar(stage, this::estadoEditable, alertManager::confirmar);
        stage.addEventHandler(WindowEvent.WINDOW_HIDDEN, evento -> validation.close());
    }

    private String nombreCargo(Cargo cargo) {
        return switch (cargo) {
            case ADMINISTRADOR -> "Administrador";
            case RECEPCIONISTA -> "Recepcionista";
            case OPERARIO -> "Operario";
        };
    }

    private List<?> estadoEditable() {
        return Arrays.asList(texto(dni), texto(nombres), texto(apellidos), cargo.getValue(),
                activo.isSelected(), asociarCuenta.isSelected(), texto(nombreUsuario),
                clave.getLength() > 0, cuentaActiva.isSelected());
    }
}
