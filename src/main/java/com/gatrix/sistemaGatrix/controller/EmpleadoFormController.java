package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class EmpleadoFormController implements DialogController {

    private final EmpleadoGestionService empleadoGestionService;

    @FXML private Label titulo, error, ayudaCuenta;
    @FXML private TextField dni, nombres, apellidos, nombreUsuario;
    @FXML private PasswordField clave;
    @FXML private ComboBox<Cargo> cargo;
    @FXML private CheckBox activo, asociarCuenta, cuentaActiva;

    private Stage stage;
    private EmpleadoVista editando;
    private Runnable despuesGuardar;

    @FXML public void initialize() {
        cargo.getItems().setAll(Cargo.values());
        cargo.setCellFactory(c -> new ListCell<>() {
            @Override protected void updateItem(Cargo item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : nombreCargo(item));
            }
        });
        cargo.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Cargo item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : nombreCargo(item));
            }
        });
        activo.setSelected(true);
        cuentaActiva.setSelected(true);
        asociarCuenta.selectedProperty().addListener((o, antes, ahora) -> actualizarCuenta());
        actualizarCuenta();
    }

    public void configure(EmpleadoVista empleado, Runnable alGuardar) {
        editando = empleado;
        despuesGuardar = alGuardar;
        titulo.setText(empleado == null ? "Registrar empleado" : "Editar empleado");
        if (empleado != null) {
            dni.setText(empleado.dni());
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
    }

    private void actualizarCuenta() {
        boolean habilitado = asociarCuenta.isSelected();
        nombreUsuario.setDisable(!habilitado);
        clave.setDisable(!habilitado);
        cuentaActiva.setDisable(!habilitado);
        ayudaCuenta.setText(editando != null && editando.tieneCuenta()
                ? "Deja la contraseña vacía para conservar la actual."
                : "Para crear una cuenta, define un usuario y una contraseña de 8 caracteres como mínimo.");
    }

    @FXML private void guardar() {
        error.setText("");
        if (!dni.getText().trim().matches("\\d{8}")
                || nombres.getText().isBlank() || apellidos.getText().isBlank()
                || cargo.getValue() == null) {
            error.setText("Completa un DNI de 8 dígitos, nombres, apellidos y cargo.");
            return;
        }
        if (asociarCuenta.isSelected()) {
            String user = nombreUsuario.getText().trim();
            String password = clave.getText();
            boolean nuevaCuenta = editando == null || !editando.tieneCuenta();
            if (user.length() < 4 || user.length() > 30
                    || !user.matches("[A-Za-z0-9._-]+")) {
                error.setText("El nombre de usuario debe tener entre 4 y 30 caracteres válidos.");
                return;
            }
            if ((nuevaCuenta && (password.isBlank() || password.length() < 8))
                    || (!password.isEmpty() && (password.isBlank() || password.length() < 8))) {
                error.setText("La contraseña debe tener al menos 8 caracteres y no solo espacios.");
                return;
            }
        }
        try {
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
            error.setText(ex.getMessage());
        } catch (Exception ex) {
            error.setText("No se pudo guardar el empleado. Comprueba los datos y vuelve a intentar.");
        }
    }

    @FXML private void cancelar() {
        stage.close();
    }

    @Override public void setDialogStage(Stage stage) {
        this.stage = stage;
    }

    private String nombreCargo(Cargo cargo) {
        return switch (cargo) {
            case ADMINISTRADOR -> "Administrador";
            case RECEPCIONISTA -> "Recepcionista";
            case OPERARIO -> "Operario";
        };
    }
}
