package com.gatrix.sistemaGatrix.controller.formularios;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;

import com.gatrix.sistemaGatrix.security.AccesoService;

import com.gatrix.sistemaGatrix.model.entity.MetodoPago;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PagoFormController implements DialogController {
    private final AccesoService accesoService;
    private final PagoService pagoService;

    @FXML private ComboBox<OrdenAtencion> orden;
    @FXML private ComboBox<MetodoPago> metodo;
    @FXML private TextField cliente,monto,nroOperacion;
    @FXML private Label error;

    private Stage stage;
    private Runnable done;

    @FXML public void initialize(){
        orden.getItems().setAll(pagoService.listarOrdenesPendientesPago());
        metodo.getItems().setAll(pagoService.listarMetodosPago());
        configurarOrdenCombo();
        configurarMetodoCombo();

        orden.valueProperty().addListener((o,a,b) -> mostrarDatosOrden(b));

        if (orden.getItems().isEmpty()) {
            error.setText("No hay órdenes finalizadas pendientes de pago.");
        }
    }

    public void configure(Runnable d){
        done = d;
    }

    @FXML private void guardar(){
        error.setText("");

        try {
            accesoService.verificarAccesoModulo("/views/modulos/finanzas.fxml");
            pagoService.registrarPago(
                    orden.getValue(),
                    metodo.getValue(),
                    nroOperacion.getText().trim()
            );

            if (done != null) {
                done.run();
            }

            stage.close();
        } catch (IllegalArgumentException | IllegalStateException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            mostrarError(e.getMessage());
        } catch (Exception e) {
            if (Navigator.tratarAutorizacion(e)) return;
            mostrarError("No se pudo registrar el pago.");
        }
    }

    private void configurarOrdenCombo() {
        orden.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(OrdenAtencion item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : descripcionOrden(item));
            }
        });

        orden.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(OrdenAtencion item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : descripcionOrden(item));
            }
        });
    }

    private void configurarMetodoCombo() {
        metodo.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(MetodoPago item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getNombre());
            }
        });

        metodo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(MetodoPago item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getNombre());
            }
        });
    }

    private void mostrarDatosOrden(OrdenAtencion ordenSeleccionada) {
        if (ordenSeleccionada == null) {
            cliente.clear();
            monto.clear();
            return;
        }

        cliente.setText(ordenSeleccionada.getCliente().getNombreRazon());
        monto.setText(String.format("S/ %.2f", ordenSeleccionada.getTotal()));
    }

    private String descripcionOrden(OrdenAtencion item) {
        return "Orden #" + item.getIdOrden() + " · " + item.getVehiculo().getPlaca();
    }

    private void mostrarError(String mensaje) {
        error.setText(mensaje);
        Animator.shake(error);
    }

    @FXML private void cancelar(){
        stage.close();
    }

    public void setDialogStage(Stage s){
        stage = s;
    }
}
