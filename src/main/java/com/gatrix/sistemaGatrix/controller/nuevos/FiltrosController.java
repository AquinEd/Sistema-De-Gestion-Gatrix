package com.gatrix.sistemaGatrix.controller.nuevos;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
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
