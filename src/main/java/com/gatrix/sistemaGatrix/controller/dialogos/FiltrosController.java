package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.springframework.stereotype.Component;

@Component
//@RequiredArgsConstructor
public class FiltrosController implements DialogController{
    @FXML private Label titulo;

    private Stage stage;

    public void configure(String modulo){
        titulo.setText("Filtros · " + modulo);
    }

    @FXML private void aplicar(){
        stage.close();
    }

    @FXML private void cancelar(){
        stage.close();
    }

    public void setDialogStage(Stage s){
        stage=s;
    }
}
