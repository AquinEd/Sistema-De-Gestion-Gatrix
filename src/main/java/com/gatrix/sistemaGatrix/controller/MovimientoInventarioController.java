package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.Animator;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.gatrix.sistemaGatrix.util.ValidationUtils;

@Component
@RequiredArgsConstructor
public class MovimientoInventarioController implements DialogController {
    private final ProductoService productoService;

    @FXML
    private ComboBox<TipoMovimiento> tipo;
    @FXML
    private ComboBox<Producto> producto;
    @FXML
    private TextField cantidad;
    @FXML
    private TextArea motivo;
    @FXML
    private Label error;

    private Stage stage;
    private Runnable done;

    @FXML
    public void initialize() {
        tipo.getItems().setAll(TipoMovimiento.values());
        producto.getItems().setAll(productoService.listarProductos());

        configurarProductoCombo();

        ValidationUtils.applyNumericMask(cantidad, 10);
    }

    public void configure(Runnable d) {
        done = d;
    }

    @FXML
    private void guardar() {
        try {
            int valor = Integer.parseInt(cantidad.getText().trim());

            productoService.registrarMovimiento(
                    producto.getValue(),
                    tipo.getValue(),
                    valor,
                    motivo.getText().trim());

            if (done != null) {
                done.run();
            }

            stage.close();
        } catch (NumberFormatException e) {
            mostrarError("Ingresa una cantidad numérica válida.");
        } catch (IllegalArgumentException e) {
            mostrarError(e.getMessage());
        } catch (Exception e) {
            mostrarError("No se pudo registrar el movimiento.");
        }
    }

    private void configurarProductoCombo() {
        producto.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(Producto item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getNombre() + " · Stock " + item.getStock());
            }
        });

        producto.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Producto item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getNombre());
            }
        });
    }

    private void mostrarError(String mensaje) {
        error.setText(mensaje);
        Animator.shake(error);
    }

    @FXML
    private void cancelar() {
        stage.close();
    }

    public void setDialogStage(Stage s) {
        stage = s;
    }
}
