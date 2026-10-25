package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.Animator;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import com.gatrix.sistemaGatrix.util.ValidationUtils;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class ProductoFormController implements DialogController {
    private final ProductoService productoService;

    @FXML
    private Label titulo, error;
    @FXML
    private TextField nombre, stock, minimo, costo, proveedor;
    @FXML
    private ComboBox<String> categoria;

    private Stage stage;
    private Producto editando;
    private Runnable done;

    @FXML
    public void initialize() {
        categoria.getItems().addAll(
                "Químicos",
                "Accesorios",
                "Consumibles",
                "Herramientas");

        ValidationUtils.applyNumericMask(stock, 10);
        ValidationUtils.applyNumericMask(minimo, 10);
    }

    public void configure(Producto p, Runnable d) {
        editando = p;
        done = d;
        titulo.setText(p == null ? "Nuevo producto" : "Editar producto");

        if (p != null) {
            nombre.setText(p.getNombre());
            categoria.setValue(p.getCategoria());
            stock.setText(String.valueOf(p.getStock()));
            minimo.setText(String.valueOf(p.getMinimo()));
            costo.setText(String.valueOf(p.getCosto()));
            proveedor.setText(p.getProveedor() == null ? "" : p.getProveedor());
        }
    }

    @FXML
    private void guardar() {
        try {
            if (nombre.getText().isBlank() || categoria.getValue() == null) {
                throw new IllegalArgumentException("Completa los campos obligatorios.");
            }

            int stockActual = Integer.parseInt(stock.getText().trim());
            int stockMinimo = Integer.parseInt(minimo.getText().trim());
            BigDecimal costoUnitario = new BigDecimal(costo.getText().trim().replace(",", "."));

            if (stockActual < 0 || stockMinimo < 0 || costoUnitario.signum() < 0) {
                throw new IllegalArgumentException("Stock, mínimo y costo no pueden ser negativos.");
            }

            Producto producto = editando == null ? new Producto() : editando;
            producto.setNombre(nombre.getText().trim());
            producto.setCategoria(categoria.getValue());
            producto.setStock(stockActual);
            producto.setMinimo(stockMinimo);
            producto.setCosto(costoUnitario);
            producto.setProveedor(proveedor.getText().isBlank() ? null : proveedor.getText().trim());

            productoService.guardarProducto(producto);

            if (done != null) {
                done.run();
            }

            stage.close();
        } catch (NumberFormatException e) {
            mostrarError("Revisa los valores numéricos de stock, mínimo y costo.");
        } catch (IllegalArgumentException e) {
            mostrarError(e.getMessage());
        } catch (DataIntegrityViolationException e) {
            mostrarError(
                    "No se pudo guardar el producto. "
                            + "Compruebe que su nombre no esté registrado.");
        } catch (Exception e) {
            mostrarError("No se pudo guardar el producto.");
        }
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
