
package com.gatrix.sistemaGatrix.controller.global;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.service.AuthService;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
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

    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtPassword;
    @FXML private TextField txtPasswordVisible;
    @FXML private Label errorUsuario, errorPassword, mensajeExito;
    @FXML private Button btnOjo;
    @FXML private HBox titleBar;

    private boolean visible = false;
    private boolean ingresando = false;

    @FXML
    public void initialize() {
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

        Platform.runLater(() ->
                WindowUtil.makeDraggable(titleBar, Navigator.stage())
        );
    }

    @FXML
    private void ingresar() {
        if (ingresando) {
            return;
        }

        limpiar();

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

        try {
            Usuario usuarioAutenticado =
                    authService.autenticar(usuario, password);

            ingresando = true;
            sesionManager.setUsuarioActual(usuarioAutenticado);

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

            fade.setOnFinished(evento -> pausa.play());

            pausa.setOnFinished(evento ->
                    Navigator.showSplash()
            );

            fade.play();

        } catch (RuntimeException e) {
            ingresando = false;

            errorPassword.setText(e.getMessage());

            Animator.shake(
                    visible ? txtPasswordVisible : txtPassword
            );
        }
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
    private void maximizar() {
        Stage stage = Navigator.stage();
        stage.setMaximized(!stage.isMaximized());
    }

    @FXML
    private void cerrar() {
        Navigator.stage().close();
    }

    private void limpiar() {
        errorUsuario.setText("");
        errorPassword.setText("");
        mensajeExito.setText("");
    }
}
