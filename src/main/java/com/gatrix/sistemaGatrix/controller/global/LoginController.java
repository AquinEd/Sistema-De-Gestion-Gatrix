
package com.gatrix.sistemaGatrix.controller.global;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.service.AuthService;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.security.CredencialesInvalidasException;
import com.gatrix.sistemaGatrix.security.CuentaDeshabilitadaException;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.concurrent.Service;
import javafx.concurrent.Task;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.net.URL;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class LoginController {

    private final AuthService authService;
    private final SesionManager sesionManager;
    private final AlertManager alertManager;

    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtPassword;
    @FXML private TextField txtPasswordVisible;
    @FXML private Label errorUsuario, errorPassword, mensajeExito;
    @FXML private Button btnOjo;
    @FXML private Button btnIngresar;
    @FXML private HBox titleBar;

    private boolean visible = false;
    private boolean ingresando = false;
    private boolean descartado;
    private Service<Usuario> autenticacion;
    private SequentialTransition transicion;

    @FXML
    public void initialize() {
        WindowUtil.onDiscard(titleBar, this::dispose);
        txtPasswordVisible.textProperty()
                .bindBidirectional(txtPassword.textProperty());

        txtPasswordVisible.setVisible(false);
        txtPasswordVisible.setManaged(false);

        txtPassword.setVisible(true);
        txtPassword.setManaged(true);

        txtUsuario.textProperty().addListener(
                (observable, anterior, nuevo) -> limpiar()
        );

        txtPassword.textProperty().addListener(
                (observable, anterior, nuevo) -> limpiar()
        );

        Platform.runLater(() -> {
            if (!descartado) WindowUtil.makeDraggable(titleBar, Navigator.stage());
        });
    }

    @FXML
    private void ingresar() {
        if (ingresando || descartado) {
            return;
        }

        limpiar();
        if (Navigator.hayEscriturasPendientes()) {
            errorUsuario.setText("Espera la confirmación de la operación pendiente antes de iniciar otra sesión.");
            return;
        }

        String usuario = txtUsuario.getText().trim();
        String password = txtPassword.getText();

        boolean ok = true;

        if (usuario.isBlank()) {
            errorUsuario.setText("Completa este campo.");
            ok = false;
        }

        if (password.isEmpty()) {
            errorPassword.setText("Completa este campo.");
            ok = false;
        }

        if (!ok) {
            if (usuario.isBlank()) {
                Animator.shake(txtUsuario);
            }

            if (password.isEmpty()) {
                Animator.shake(
                        visible ? txtPasswordVisible : txtPassword
                );
            }

            return;
        }

        ingresando = true;
        bloquearEntrada(true);
        // Service utiliza el executor daemon de JavaFX. Cancelar descarta cualquier resultado tardío.
        autenticacion = new Service<>() {
            @Override protected Task<Usuario> createTask() {
                return new Task<>() {
                    @Override protected Usuario call() { return authService.autenticar(usuario, password); }
                };
            }
        };
        autenticacion.setOnSucceeded(e -> {
            if (descartado) return;
            sesionManager.setUsuarioActual(autenticacion.getValue());

            mensajeExito.setText("Acceso concedido");
            mensajeExito.setOpacity(0);

            FadeTransition fade = new FadeTransition(
                    Duration.millis(220),
                    mensajeExito
            );

            fade.setToValue(1);

            PauseTransition pausa = new PauseTransition(
                    Duration.millis(650)
            );

            transicion = new SequentialTransition(fade, pausa);
            transicion.setOnFinished(evento -> {
                if (!descartado && Navigator.stage().isShowing()) Navigator.showSplash();
            });
            transicion.play();
        });
        autenticacion.setOnFailed(e -> {
            if (descartado) return;
            ingresando = false;
            bloquearEntrada(false);
            mostrarRechazo(autenticacion.getException());
        });
        autenticacion.start();
    }

    private void mostrarRechazo(Throwable error) {
        if (error instanceof CuentaDeshabilitadaException) {
            alertManager.advertencia(Navigator.stage(), "Cuenta deshabilitada",
                    "Tu cuenta se encuentra deshabilitada. Comunícate con el administrador del sistema.");
        } else if (error instanceof CredencialesInvalidasException) {
            String mensaje = "Usuario o contraseña incorrectos. Inténtalo de nuevo.";
            errorUsuario.setText(mensaje);
            errorPassword.setText(mensaje);
            Animator.shake(txtUsuario);
            Animator.shake(visible ? txtPasswordVisible : txtPassword);
        } else {
            ErroresSeguros.registrar("iniciar-sesion", error);
            alertManager.error(Navigator.stage(), "No se pudo iniciar sesión",
                    ErroresSeguros.mensaje(error, "No se pudo completar el inicio de sesión. Inténtalo de nuevo."));
        }
    }

    private void bloquearEntrada(boolean bloquear) {
        btnIngresar.setDisable(bloquear);
        txtUsuario.setDisable(bloquear);
        txtPassword.setDisable(bloquear);
        txtPasswordVisible.setDisable(bloquear);
        btnOjo.setDisable(bloquear);
    }

    private void dispose() {
        descartado = true;
        if (autenticacion != null) {
            autenticacion.setOnSucceeded(null);
            autenticacion.setOnFailed(null);
            autenticacion.cancel();
        }
        if (transicion != null) { transicion.stop(); transicion.setOnFinished(null); }
        Animator.stopShake(txtUsuario);
        Animator.stopShake(txtPassword);
        Animator.stopShake(txtPasswordVisible);
        txtPasswordVisible.textProperty().unbindBidirectional(txtPassword.textProperty());
        txtPassword.clear(); txtPasswordVisible.clear();
    }

    @FXML
    private void togglePassword() {
        visible = !visible;

        txtPasswordVisible.setManaged(visible);
        txtPasswordVisible.setVisible(visible);

        txtPassword.setManaged(!visible);
        txtPassword.setVisible(!visible);

        String rutaIcono = visible
                ? "/images/icons/gatrix/eye-open-gray.png"
                : "/images/icons/gatrix/eye-closed-gray.png";

        URL recurso = getClass().getResource(rutaIcono);

        if (recurso != null) {
            ImageView icono = new ImageView(
                    new Image(recurso.toExternalForm())
            );

            icono.setFitWidth(20);
            icono.setFitHeight(20);
            icono.setPreserveRatio(true);

            btnOjo.setGraphic(icono);
        }

        (visible ? txtPasswordVisible : txtPassword).requestFocus();
    }

    @FXML
    private void minimizar() {
        Navigator.stage().setIconified(true);
    }

    @FXML
    private void cerrar() {
        Navigator.solicitarSalida();
    }

    private void limpiar() {
        errorUsuario.setText("");
        errorPassword.setText("");
        mensajeExito.setText("");
    }
}
