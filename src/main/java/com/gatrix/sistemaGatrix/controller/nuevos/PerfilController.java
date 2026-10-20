package com.gatrix.sistemaGatrix.controller.nuevos;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.Navigator;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PerfilController implements DialogController {

    private final SesionManager sesionManager;
    private Stage stage;

    @FXML private Label nombre,cargo,usuario;

    @FXML public void initialize(){
        Usuario usuarioActual = sesionManager.getUsuarioActual();

        if (usuarioActual == null) {
            return;
        }

        usuario.setText("Usuario: " + usuarioActual.getNombreUsuario());

        if (usuarioActual.getEmpleado() != null) {
            nombre.setText(
                    usuarioActual.getEmpleado().getNombres()
                            + " "
                            + usuarioActual.getEmpleado().getApellidos()
            );
            cargo.setText(formatearCargo(usuarioActual.getEmpleado().getCargo().name()));
        }
    }

    @FXML private void cerrar(){
        stage.close();
    }

    @FXML private void logout(){
        sesionManager.cerrarSesion();
        stage.close();
        Navigator.showLogin();
    }

    private String formatearCargo(String texto) {
        String valor = texto.toLowerCase().replace('_',' ');
        return Character.toUpperCase(valor.charAt(0)) + valor.substring(1);
    }

    public void setDialogStage(Stage s){
        stage = s;
    }
}
