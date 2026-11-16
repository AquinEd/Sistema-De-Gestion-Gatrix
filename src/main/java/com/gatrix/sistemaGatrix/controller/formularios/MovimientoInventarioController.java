package com.gatrix.sistemaGatrix.controller.formularios;

import com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario;
import static com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario.texto;
import java.util.Arrays;
import java.util.List;

import com.gatrix.sistemaGatrix.controller.AlmacenAvisos;
import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import com.gatrix.sistemaGatrix.util.validation.ValidationUtils;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import com.gatrix.sistemaGatrix.util.validation.FormValidator;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class MovimientoInventarioController implements DialogController {
    private final ProductoService productoService;
    private final FormValidationSessionFactory validationFactory;
    @FXML private ComboBox<TipoMovimiento> tipo;
    @FXML private ComboBox<Producto> producto;
    @FXML private TextField cantidad;
    @FXML private TextArea motivo;
    @FXML private Label error;
    @FXML private Label tipoError, productoError, cantidadError, motivoError;

    private Stage stage;
    private Runnable alGuardar;
    private FormValidationSession validation;

    @FXML
    public void initialize() {
        tipo.getItems().setAll(TipoMovimiento.values());
        producto.getItems().setAll(productoService.listarProductos());
        ValidationUtils.applyNumericMask(cantidad, 10);
        producto.setCellFactory(lista -> new ListCell<>() {
            @Override protected void updateItem(Producto p, boolean empty) {
                super.updateItem(p, empty);
                setText(empty || p == null ? "" : p.getNombre() + " · Stock " + p.getStock());
            }
        });
        producto.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Producto p, boolean empty) {
                super.updateItem(p, empty);
                setText(empty || p == null ? "" : p.getNombre());
            }
        });
        configurarValidacion();
    }

    private void configurarValidacion() {
        validation = validationFactory.create();
        validation.validateOnInput(tipo, "Tipo", FormValidator.selected(), "Selecciona el tipo de movimiento.");
        validation.validateOnInput(producto, "Producto", FormValidator.selected(), "Selecciona un producto.");
        validation.validateOnInput(cantidad, "Cantidad", campo -> ValidationUtils.isPositive(leerCantidad()),
                "Ingresa una cantidad entera válida.");
        validation.validateOnInput(motivo, "Motivo", campo -> campo.getText() == null || campo.getText().length() <= 250,
                "El motivo no puede superar 250 caracteres.");
        validation.neutralWhenValid(motivo, () -> motivo.getText() == null || motivo.getText().isBlank());
        validation.showMessageBelow(tipo, tipoError, () -> "Selecciona el tipo de movimiento.");
        validation.showMessageBelow(producto, productoError, () -> "Selecciona un producto.");
        validation.showMessageBelow(cantidad, cantidadError, () -> {
            try { leerCantidad(); return ""; }
            catch (IllegalArgumentException e) { return e.getMessage(); }
        });
        validation.showMessageBelow(motivo, motivoError, () -> "El motivo no puede superar 250 caracteres.");
    }

    private int leerCantidad() {
        int unidades;
        try { unidades = Integer.parseInt(cantidad.getText().strip()); }
        catch (RuntimeException e) { throw new IllegalArgumentException("Ingresa una cantidad entera válida."); }
        if (!ValidationUtils.isPositive(unidades)) throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        return unidades;
    }

    public void configure(Runnable alGuardar) { this.alGuardar = alGuardar; }

    @FXML private void guardar() {
        error.setText("");
        try {
            FormValidator.ValidationResult resultado = validation.validateAll();
            if (!resultado.isValid()) {
                resultado.getErrors().getFirst().control().requestFocus();
                return;
            }
            int unidades = leerCantidad();

            if (!AlmacenAvisos.confirmar(stage, "Confirmar movimiento",
                    "¿Registrar " + tipo.getValue() + " de " + unidades
                    + " unidades de «" + producto.getValue().getNombre() + "»?")) return;
            productoService.registrarMovimiento(producto.getValue(), tipo.getValue(), unidades,
                    motivo.getText() == null ? "" : motivo.getText().strip());
            if (alGuardar != null) alGuardar.run();
            cerrar();
        } catch (IllegalArgumentException e) {
            error.setText(e.getMessage());
            Animator.shake(error);
            AlmacenAvisos.advertencia(stage, "Revisa el movimiento", e.getMessage());
        } catch (RuntimeException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            error.setText("No se pudo registrar el movimiento.");
            Animator.shake(error);
            AlmacenAvisos.error(stage, "Error de inventario", "No se pudo registrar el movimiento.");
        }
    }

    private void cerrar() {
        validation.close();
        error.setText("");
        stage.close();
    }
    @FXML private void cancelar() { DescarteFormulario.solicitar(stage); }
    @Override public void setDialogStage(Stage stage) {
        this.stage = stage;
        DescarteFormulario.instalar(stage, this::estadoEditable, AlmacenAvisos::confirmar);
        FormValidationSession sesion = validation;
        stage.addEventHandler(WindowEvent.WINDOW_HIDDEN, evento -> {
            sesion.close();
            error.setText("");
        });
    }

    private List<?> estadoEditable() {
        return Arrays.asList(tipo.getValue(),
                producto.getValue() == null ? null : producto.getValue().getIdProducto(), texto(cantidad), texto(motivo));
    }
}
