package com.gatrix.sistemaGatrix.controller.formularios;

import com.gatrix.sistemaGatrix.controller.AlmacenAvisos;
import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import com.gatrix.sistemaGatrix.util.validation.ValidationUtils;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MovimientoInventarioController implements DialogController {
    private final ProductoService productoService;
    @FXML private ComboBox<TipoMovimiento> tipo;
    @FXML private ComboBox<Producto> producto;
    @FXML private TextField cantidad;
    @FXML private TextArea motivo;
    @FXML private Label error;

    private Stage stage;
    private Runnable alGuardar;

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
    }

    public void configure(Runnable alGuardar) { this.alGuardar = alGuardar; }

    @FXML private void guardar() {
        try {
            if (tipo.getValue() == null) throw new IllegalArgumentException("Selecciona el tipo de movimiento.");
            if (producto.getValue() == null) throw new IllegalArgumentException("Selecciona un producto.");
            int unidades;
            try { unidades = Integer.parseInt(cantidad.getText().strip()); }
            catch (RuntimeException e) { throw new IllegalArgumentException("Ingresa una cantidad entera válida."); }
            if (unidades <= 0) throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
            if (motivo.getText() != null && motivo.getText().length() > 250)
                throw new IllegalArgumentException("El motivo no puede superar 250 caracteres.");

            if (!AlmacenAvisos.confirmar(stage, "Confirmar movimiento",
                    "¿Registrar " + tipo.getValue() + " de " + unidades
                    + " unidades de «" + producto.getValue().getNombre() + "»?")) return;
            productoService.registrarMovimiento(producto.getValue(), tipo.getValue(), unidades,
                    motivo.getText() == null ? "" : motivo.getText().strip());
            if (alGuardar != null) alGuardar.run();
            stage.close();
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

    @FXML private void cancelar() { stage.close(); }
    @Override public void setDialogStage(Stage stage) { this.stage = stage; }
}
