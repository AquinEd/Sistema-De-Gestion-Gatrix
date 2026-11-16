package com.gatrix.sistemaGatrix.util.dialog;
import javafx.stage.Stage;

public interface DialogController {
    void setDialogStage(Stage stage);

    default boolean permiteApertura() {
        return true;
    }
}
