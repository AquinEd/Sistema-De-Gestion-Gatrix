package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;

import com.gatrix.sistemaGatrix.security.AccesoService;

import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FinalizarServicioController implements DialogController {
    private final AccesoService accesoService;
    private final AtencionService atencionService;

    private Stage stage;
    private OrdenAtencion atencion;
    private Runnable done;

    @FXML private Label descripcion;

    public void configure(OrdenAtencion a,Runnable d){
        atencion = a;
        done = d;
        descripcion.setText(
                "¿Finalizar la orden de "
                        + a.getCliente().getNombreRazon()
                        + " · "
                        + a.getVehiculo().getPlaca()
                        + "?"
        );
    }

    @FXML private void confirmar(){
        try {
            accesoService.verificarAccesoModulo("/views/modulos/atencion.fxml");
            atencionService.finalizarOrden(atencion);

            if (done != null) {
                done.run();
            }

            stage.close();
        } catch (IllegalArgumentException | IllegalStateException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            descripcion.setText(e.getMessage());
            Animator.shake(descripcion);
        }
    }

    @FXML private void cancelar(){
        stage.close();
    }

    public void setDialogStage(Stage s){
        stage = s;
    }
}
