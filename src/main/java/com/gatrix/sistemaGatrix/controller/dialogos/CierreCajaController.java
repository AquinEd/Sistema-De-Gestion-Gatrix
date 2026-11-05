package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class CierreCajaController implements DialogController {
    @FXML private Label saldo;

    private Stage stage;

    public void configure(BigDecimal valor){
        saldo.setText(String.format("S/ %.2f",valor));
    }

    @FXML private void cerrarCaja(){
        stage.close();
    }

    @FXML private void cancelar(){
        stage.close();
    }

    public void setDialogStage(Stage s){
        stage = s;
    }
}
