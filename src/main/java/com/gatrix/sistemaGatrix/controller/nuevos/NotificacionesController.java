package com.gatrix.sistemaGatrix.controller.nuevos;

import com.gatrix.sistemaGatrix.model.service.ProductoService;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificacionesController implements DialogController {
    private final ProductoService productoService;

    @FXML private Label mensaje;

    private Stage stage;

    @FXML public void initialize(){
        long bajoStock = productoService.contarProductosBajoStock();
        mensaje.setText(
                bajoStock == 0
                        ? "No tienes notificaciones pendientes."
                        : "Hay " + bajoStock + " producto(s) con stock bajo."
        );
    }

    @FXML private void cerrar(){
        stage.close();
    }

    public void setDialogStage(Stage s){
        stage = s;
    }
}
