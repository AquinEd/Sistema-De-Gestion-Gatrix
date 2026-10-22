package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.service.AuthService;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.Animator;
import com.gatrix.sistemaGatrix.util.Navigator;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import javafx.animation.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
public class LoginController {

    private final AuthService authService;
    private final SesionManager sesionManager;

    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtPassword;
    @FXML private TextField txtPasswordVisible;
    @FXML private Label errorUsuario,errorPassword,mensajeExito;
    @FXML private Button btnOjo;
    @FXML private HBox titleBar;

    private boolean visible = false;

    @FXML public void initialize(){
        txtPasswordVisible.textProperty().bindBidirectional(txtPassword.textProperty());

        txtUsuario.textProperty().addListener((
                o,a,b) -> limpiar());
        txtPassword.textProperty().addListener((
                o,a,b) -> limpiar());

        javafx.application.Platform.runLater(() -> WindowUtil.makeDraggable(titleBar, Navigator.stage()));
    }

    @FXML private void ingresar(){
        limpiar();

        String usuario = txtUsuario.getText().trim();
        String password = txtPassword.getText().trim();

        boolean ok = true;

        if (usuario.isBlank()) {
            errorUsuario.setText("Completa este campo.");
            ok=false;
        }

        if (password.isBlank()) {
            errorPassword.setText("Completa este campo.");
            ok=false;
        }

        if (!ok) {
            if (usuario.isBlank()) {
                Animator.shake(txtUsuario);
            }
            if (password.isBlank()) {
                Animator.shake(visible ? txtPasswordVisible : txtPassword);
            }
            return;
        }

        try {
            Usuario usuarioAutenticado = authService.autenticar(usuario, password);
            sesionManager.setUsuarioActual(usuarioAutenticado);

            mensajeExito.setText("Acceso concedido");
            mensajeExito.setOpacity(0);

            FadeTransition f = new FadeTransition(Duration.millis(220), mensajeExito);
            f.setToValue(1);
            PauseTransition wait = new PauseTransition(Duration.millis(650));

            f.setOnFinished(e -> wait.play());
            wait.setOnFinished(e -> Navigator.showSplash());

            f.play();

        } catch (RuntimeException e) {
            errorPassword.setText(e.getMessage());
            Animator.shake(visible ? txtPasswordVisible : txtPassword);
        }
    }

    @FXML private void togglePassword(){
        visible = !visible;
        txtPasswordVisible.setManaged(visible);
        txtPasswordVisible.setVisible(visible);
        txtPassword.setManaged(!visible);
        txtPassword.setVisible(!visible);

        ImageView icon = new ImageView(new Image(getClass().getResourceAsStream(visible ?
                "/images/icons/gatrix/eye-open-gray.png" : "/images/icons/gatrix/eye-closed-gray.png")));
        icon.setFitWidth(20);
        icon.setFitHeight(20);
        icon.setPreserveRatio(true);
        btnOjo.setGraphic(icon);
        (visible ? txtPasswordVisible : txtPassword).requestFocus();
    }

    @FXML private void minimizar(){
        Navigator.stage().setIconified(true);
    }

    @FXML private void maximizar(){
        Stage s = Navigator.stage();
        s.setMaximized(!s.isMaximized());
    }

    @FXML private void cerrar(){
        Navigator.stage().close();
    }

    private void limpiar(){
        errorUsuario.setText("");
        errorPassword.setText("");
        mensajeExito.setText("");
    }
}
