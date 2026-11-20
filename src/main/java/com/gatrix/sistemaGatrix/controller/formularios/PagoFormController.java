package com.gatrix.sistemaGatrix.controller.formularios;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario;
import com.gatrix.sistemaGatrix.util.dialog.GuardadoFormulario;
import lombok.extern.slf4j.Slf4j;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;

import com.gatrix.sistemaGatrix.security.AccesoService;

import com.gatrix.sistemaGatrix.model.entity.MetodoPago;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import javafx.fxml.FXML;
import javafx.beans.value.ChangeListener;
import javafx.event.EventHandler;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import javafx.stage.Window;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Slf4j
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class PagoFormController implements DialogController {
    private final AccesoService accesoService;
    private final PagoService pagoService;
    private final AlertManager alertManager;

    @FXML private ComboBox<OrdenAtencion> orden;
    @FXML private ComboBox<MetodoPago> metodo;
    @FXML private TextField cliente,monto,nroOperacion;
    @FXML private Label error;

    @FXML private javafx.scene.control.Button btnGuardar;
    private Stage stage;
    private Runnable done;
    private boolean guardando, incierto;
    private boolean registrado;
    private final ChangeListener<OrdenAtencion> cambioOrden = (obs, anterior, nueva) -> mostrarDatosOrden(nueva);
    private final EventHandler<WindowEvent> alOcultar = this::liberar;

    @FXML public void initialize(){
        orden.getItems().setAll(pagoService.listarOrdenesPendientesPago());
        metodo.getItems().setAll(pagoService.listarMetodosPago());
        configurarOrdenCombo();
        configurarMetodoCombo();

        orden.valueProperty().addListener(cambioOrden);

        if (orden.getItems().isEmpty()) {
            error.setText("No hay órdenes finalizadas pendientes de pago.");
        }
    }

    public void configure(Runnable d){
        done = d;
    }

    @FXML private void guardar(){
        if (stage == null || incierto || guardando || registrado) return;
        guardando = true;
        error.setText("");

        try {
            GuardadoFormulario.exigirSinTransaccion();
            accesoService.verificarAccesoModulo("/views/modulos/finanzas.fxml");
            pagoService.registrarPago(
                    orden.getValue(),
                    metodo.getValue(),
                    nroOperacion.getText().trim()
            );
        } catch (IllegalArgumentException | IllegalStateException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            incierto = !ErroresSeguros.rechazoConfirmado(e);
            if (incierto) ErroresSeguros.registrar("registrar-pago", e);
            mostrarError(ErroresSeguros.escritura(e, "el registro del pago"));
            return;
        } catch (Exception e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("Resultado de registrar pago no confirmado", e);
            incierto = !ErroresSeguros.rechazoConfirmado(e);
            mostrarError(ErroresSeguros.escritura(e, "el registro del pago"));
            return;
        } finally {
            guardando = false;
            btnGuardar.setDisable(incierto);
        }

        registrado = true;
        DescarteFormulario.marcarGuardado(stage);
        Window propietario = stage.getOwner();
        Runnable alGuardar = done;
        // El pago ya se registró: cerrar directamente y liberar antes de refrescar Finanzas.
        stage.close();
        try {
            if (alGuardar != null) alGuardar.run();
        } catch (RuntimeException e) {
            if (!Navigator.tratarAutorizacion(e)) {
                ErroresSeguros.registrar("Pago registrado; fallo al actualizar Finanzas", e);
                alertManager.advertencia(propietario, "Pago registrado",
                        "El pago se registró, pero no se pudo actualizar Finanzas. Usa Refrescar para volver a cargarlo.");
            }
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
        if (stage != null) DescarteFormulario.solicitar(stage);
    }

    public void setDialogStage(Stage s){
        if (stage == s) return;
        stage = s;
        DescarteFormulario.instalar(s, this::estadoEditable, alertManager::confirmar);
        s.addEventHandler(WindowEvent.WINDOW_HIDDEN, alOcultar);
    }

    private List<?> estadoEditable() {
        return Arrays.asList(
                orden.getValue() == null ? null : orden.getValue().getIdOrden(),
                metodo.getValue() == null ? null : metodo.getValue().getIdMetodo(),
                DescarteFormulario.texto(nroOperacion));
    }

    private void liberar(WindowEvent evento) {
        orden.valueProperty().removeListener(cambioOrden);
        ((Stage) evento.getSource()).removeEventHandler(WindowEvent.WINDOW_HIDDEN, alOcultar);
        done = null;
        stage = null;
    }
}
