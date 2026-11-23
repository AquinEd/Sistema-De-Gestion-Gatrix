package com.gatrix.sistemaGatrix.controller.formularios;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario;
import com.gatrix.sistemaGatrix.util.dialog.GuardadoFormulario;
import lombok.extern.slf4j.Slf4j;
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

@Slf4j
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

    @FXML private javafx.scene.control.Button btnGuardar;
    private Stage stage;
    private boolean guardando, registrado, cerrado, incierto;
    private Runnable alGuardar;
    private FormValidationSession validation;

    @FXML
    public void initialize() {
        tipo.getItems().setAll(TipoMovimiento.values());
        producto.getItems().setAll(productoService.listarProductos());
        ValidationUtils.applyIntegerMask(cantidad, 10);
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
            catch (IllegalArgumentException e) { return ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."); }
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
        if (stage == null || incierto || guardando || registrado || cerrado) return;
        guardando = true;
        try { guardarCambios(); }
        finally { guardando = false; btnGuardar.setDisable(incierto); }
    }

    private void guardarCambios() {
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
            GuardadoFormulario.exigirSinTransaccion();
            productoService.registrarMovimiento(producto.getValue(), tipo.getValue(), unidades,
                    motivo.getText() == null ? "" : motivo.getText().strip());
        } catch (IllegalArgumentException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            incierto = !ErroresSeguros.rechazoConfirmado(e);
            if (incierto) ErroresSeguros.registrar("registrar-movimiento", e);
            error.setText(ErroresSeguros.escritura(e, "el registro del movimiento"));
            Animator.shake(error);
            AlmacenAvisos.advertencia(stage, "Revisa el movimiento", ErroresSeguros.escritura(e, "el registro del movimiento"));
            return;
        } catch (RuntimeException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("Resultado de registrar movimiento no confirmado", e);
            incierto = !ErroresSeguros.rechazoConfirmado(e);
            error.setText(ErroresSeguros.escritura(e, "el registro del movimiento"));
            Animator.shake(error);
            AlmacenAvisos.error(stage, "Error de inventario", error.getText());
            return;
        }
        registrado = true;
        DescarteFormulario.marcarGuardado(stage);
        try {
            if (alGuardar != null) alGuardar.run();
        } catch (RuntimeException e) {
            if (!Navigator.tratarAutorizacion(e)) {
                ErroresSeguros.registrar("Movimiento guardado; fallo al actualizar Almacén", e);
                AlmacenAvisos.advertencia(stage, "Movimiento guardado",
                        "El movimiento se guardó, pero no se pudo actualizar Almacén. Usa Refrescar para volver a cargarlo.");
            }
        } finally {
            cerrar();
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
            cerrado = true;
            alGuardar = null;
            sesion.close();
            error.setText("");
        });
    }

    private List<?> estadoEditable() {
        return Arrays.asList(tipo.getValue(),
                producto.getValue() == null ? null : producto.getValue().getIdProducto(), texto(cantidad), texto(motivo));
    }
}
