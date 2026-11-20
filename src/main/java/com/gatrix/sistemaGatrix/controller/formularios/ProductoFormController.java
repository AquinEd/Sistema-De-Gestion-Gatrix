package com.gatrix.sistemaGatrix.controller.formularios;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.concurrent.FxRequest;

import com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario;
import com.gatrix.sistemaGatrix.util.dialog.GuardadoFormulario;
import lombok.extern.slf4j.Slf4j;
import static com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario.texto;
import java.util.Arrays;

import com.gatrix.sistemaGatrix.controller.AlmacenAvisos;
import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;

import com.gatrix.sistemaGatrix.model.entity.Producto;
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
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Slf4j
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class ProductoFormController implements DialogController {
    private final ProductoService productoService;
    private final FormValidationSessionFactory validationFactory;
    private final FxExecutor executor;
    private FxRequest consulta, escritura;
    @FXML private Button btnGuardar, btnCancelar;
    @FXML private Label titulo, error;
    @FXML private Label nombreError, categoriaError, proveedorError, stockError, minimoError, costoError;
    @FXML private TextField nombre, stock, minimo, costo, proveedor;
    @FXML private ComboBox<String> categoria;

    private Stage stage;
    private boolean guardando, registrado, cerrado, incierto;
    private boolean cargandoNombre;
    private Integer idEditando;
    private Runnable alGuardar;
    private FormValidationSession validation;

    @FXML
    public void initialize() {
        consulta = new FxRequest(executor);
        escritura = new FxRequest(executor);
        ValidationUtils.applyLengthLimit(nombre, 120, () -> cargandoNombre);
        Set<String> categorias = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        categorias.addAll(List.of("Químicos", "Accesorios", "Consumibles", "Herramientas"));
        categoria.getItems().setAll(categorias);
        ValidationUtils.applyNumericMask(stock, 10);
        ValidationUtils.applyNumericMask(minimo, 10);
        costo.setTextFormatter(new TextFormatter<>(c ->
                c.getControlNewText().matches("[0-9]{0,10}([\\.,][0-9]{0,2})?") ? c : null));
        configurarValidacion();
        categoria.setPromptText("Cargando categorías…");
        error.setText("Cargando categorías…");
        var servicio = productoService;
        consulta.read(servicio::listarCategoriasParaFormulario, resultado -> {
            resultado.stream().filter(s -> s != null && !s.isBlank()).forEach(categorias::add);
            String seleccion = categoria.getValue();
            if (seleccion != null) categorias.add(seleccion);
            categoria.getItems().setAll(categorias);
            categoria.setValue(seleccion);
            categoria.setPromptText("Selecciona una categoría");
            if ("Cargando categorías…".equals(error.getText())) error.setText("");
        }, fallo -> {
            if (!Navigator.tratarAutorizacion(fallo)) {
                categoria.setPromptText("Categorías habituales disponibles");
                error.setText("No se pudo consultar el catálogo de categorías. Puedes elegir una categoría habitual.");
            }
        });
    }

    private void configurarValidacion() {
        validation = validationFactory.create();
        // Comprobaciones locales; los duplicados y las reglas de negocio siguen en guardar/servicio.
        validation.validateOnInput(nombre, "Nombre", campo ->
                        !campo.getText().strip().isEmpty() && campo.getText().strip().length() <= 120,
                "El nombre no puede superar 120 caracteres.");
        validation.validateOnInput(categoria, "Categoría", campo ->
                        FormValidator.<String>selected().test(campo) && !campo.getValue().isBlank()
                                && campo.getValue().length() <= 60,
                "La categoría no puede superar 60 caracteres.");
        // Opcional no significa advertencia: superar el límite continúa bloqueando el guardado.
        validation.validateOnInput(proveedor, "Proveedor", campo ->
                        campo.getText() == null || campo.getText().strip().length() <= 120,
                "El proveedor no puede superar 120 caracteres.");
        validation.neutralWhenValid(proveedor, () -> proveedor.getText() == null || proveedor.getText().isBlank());
        validation.validateOnInput(stock, "Stock inicial", campo ->
                        idEditando != null || ValidationUtils.isNonNegative(entero(campo.getText(), "Stock inicial")),
                "Stock inicial: ingresa un entero mayor o igual a cero.");
        validation.neutralWhenValid(stock, () -> idEditando != null);
        validation.validateOnInput(minimo, "Stock mínimo", campo ->
                        ValidationUtils.isNonNegative(entero(campo.getText(), "Stock mínimo")),
                "Stock mínimo: ingresa un entero mayor o igual a cero.");
        validation.validateOnInput(costo, "Costo", campo -> ValidationUtils.isNonNegative(decimal(campo.getText())),
                "Costo: ingresa un importe válido no negativo.");
        validation.showMessageBelow(nombre, nombreError, () -> nombre.getText().strip().isEmpty()
                ? "Completa el nombre y la categoría del producto." : "El nombre no puede superar 120 caracteres.");
        validation.showMessageBelow(categoria, categoriaError, () -> categoria.getValue() == null || categoria.getValue().isBlank()
                ? "Completa el nombre y la categoría del producto." : "La categoría no puede superar 60 caracteres.");
        validation.showMessageBelow(proveedor, proveedorError, () -> "El proveedor no puede superar 120 caracteres.");
        validation.showMessageBelow(stock, stockError, () -> "Stock inicial: ingresa un entero mayor o igual a cero.");
        validation.showMessageBelow(minimo, minimoError, () -> "Stock mínimo: ingresa un entero mayor o igual a cero.");
        validation.showMessageBelow(costo, costoError, () -> "Costo: ingresa un importe válido no negativo.");
    }

    public void configure(Producto producto, Runnable done) {
        this.idEditando = producto == null ? null : producto.getIdProducto();
        stock.setEditable(producto == null);
        stock.setTooltip(producto == null ? null : new Tooltip("Usa un movimiento para cambiar el stock."));
        this.alGuardar = done;
        titulo.setText(producto == null ? "Nuevo producto" : "Editar producto");
        if (producto != null) {
            cargandoNombre = true;
            try { nombre.setText(producto.getNombre()); }
            finally { cargandoNombre = false; }
            if (producto.getCategoria() != null && !categoria.getItems().contains(producto.getCategoria()))
                categoria.getItems().add(producto.getCategoria());
            categoria.setValue(producto.getCategoria());
            stock.setText(String.valueOf(producto.getStock()));
            minimo.setText(String.valueOf(producto.getMinimo()));
            costo.setText(producto.getCosto() == null ? "" : producto.getCosto().toPlainString());
            proveedor.setText(producto.getProveedor() == null ? "" : producto.getProveedor());
        }
        validation.clearStyles();
    }

    @FXML private void guardar() {
        if (stage == null || guardando || escritura.isBusy() || registrado || cerrado || incierto) return;
        guardando = true;
        try { guardarCambios(); }
        finally { if (!escritura.isBusy()) guardando = false; }
    }

    private void guardarCambios() {
        error.setText("");
        try {
            FormValidator.ValidationResult resultado = validation.validateAll();
            String nombreLimpio = nombre.getText() == null ? "" : nombre.getText().strip();
            if (!resultado.isValid()) {
                // Conserva la prioridad conjunta de obligatorios anterior a las demás reglas.
                if (nombreLimpio.isEmpty()) nombre.requestFocus();
                else if (categoria.getValue() == null || categoria.getValue().isBlank()) categoria.requestFocus();
                else resultado.getErrors().getFirst().control().requestFocus();
                return;
            }

            Integer stockInicial = idEditando == null ? entero(stock.getText(), "Stock inicial") : null;
            int minimoActual = entero(minimo.getText(), "Stock mínimo");
            BigDecimal precio = decimal(costo.getText());

            String accion = idEditando == null ? "registrar" : "guardar los cambios de";
            if (!AlmacenAvisos.confirmar(stage, "Confirmar producto", "¿Deseas " + accion + " «" + nombreLimpio + "»?"))
                return;

            Producto p = new Producto();
            p.setIdProducto(idEditando);
            p.setNombre(nombreLimpio);
            p.setCategoria(categoria.getValue());
            p.setStock(stockInicial);
            p.setMinimo(minimoActual);
            p.setCosto(precio);
            p.setProveedor(proveedor.getText() == null || proveedor.getText().isBlank()
                    ? null : proveedor.getText().strip());
            GuardadoFormulario.exigirSinTransaccion();
            estadoGuardado(true);
            var servicio = productoService;
            escritura.write(() -> {
                GuardadoFormulario.exigirSinTransaccion();
                if (servicio.existeNombreParaFormulario(p.getNombre(), p.getIdProducto()))
                    throw new IllegalArgumentException("Ya existe un producto con ese nombre.");
                servicio.guardarProducto(p);
                return null;
            }, ignorado -> guardadoConfirmado(), this::falloGuardado);
        } catch (IllegalArgumentException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            mostrarError(ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."), true);
            return;
        } catch (RuntimeException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("Resultado de guardar producto no confirmado", e);
            mostrarError(ErroresSeguros.escritura(e, "el guardado del producto"), false);
            return;
        }
    }

    private void falloGuardado(Throwable e) {
        guardando = false;
        if (cerrado) {
            if (!Navigator.tratarAutorizacion(e))
                AlmacenAvisos.advertencia(Navigator.stage(), "Guardado sin confirmar",
                        ErroresSeguros.escritura(e, "el guardado del producto"));
            return;
        }
        estadoGuardado(false);
        if (Navigator.tratarAutorizacion(e)) return;
        if (ErroresSeguros.rechazoConfirmado(e)) {
            mostrarError(ErroresSeguros.escritura(e, "el guardado del producto"), true);
        } else if (e instanceof FxExecutor.SesionCambiadaException) {
            incierto = true;
            btnGuardar.setDisable(true);
            mostrarError("La sesión cambió. Vuelve a abrir el formulario antes de continuar.", false);
        } else if (e instanceof java.util.concurrent.RejectedExecutionException) {
            mostrarError("Hay varias operaciones en curso. Espera y vuelve a guardar.", false);
        } else {
            incierto = true;
            btnGuardar.setDisable(true);
            mostrarError(ErroresSeguros.escritura(e, "el guardado del producto"), false);
        }
    }

    private void estadoGuardado(boolean activo) {
        for (Control control : List.of(nombre, categoria, stock, minimo, costo, proveedor, btnGuardar, btnCancelar))
            control.setDisable(activo);
        btnGuardar.setText(activo ? "Guardando…" : "Guardar producto");
        if (activo) error.setText("Guardando producto. Espera la confirmación antes de cerrar.");
    }

    private void guardadoConfirmado() {
        registrado = true;
        DescarteFormulario.marcarGuardado(stage);
        if (cerrado) {
            AlmacenAvisos.advertencia(Navigator.stage(), "Producto guardado",
                    "La operación pendiente terminó y el producto se guardó. Actualiza Almacén para consultar el registro.");
            return;
        }
        // La transacción ya terminó: un fallo de presentación no autoriza reintentar la escritura.
        try {
            if (alGuardar != null) alGuardar.run();
        } catch (RuntimeException e) {
            if (!Navigator.tratarAutorizacion(e)) {
                ErroresSeguros.registrar("Producto guardado; fallo al actualizar Almacén", e);
                AlmacenAvisos.advertencia(stage, "Producto guardado",
                        "El producto se guardó, pero no se pudo actualizar Almacén. Usa Refrescar para volver a cargarlo.");
            }
        } finally {
            cerrar();
        }
    }
    private int entero(String valor, String nombre) {
        try {
            int n = Integer.parseInt(valor.strip());
            if (n < 0) throw new NumberFormatException();
            return n;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(nombre + ": ingresa un entero mayor o igual a cero.");
        }
    }
    private BigDecimal decimal(String valor) {
        try {
            BigDecimal n = new BigDecimal(valor.strip().replace(',', '.'));
            if (n.signum() < 0 || n.scale() > 2 || n.precision() - n.scale() > 10)
                throw new NumberFormatException();
            return n;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Costo: ingresa un importe válido no negativo.");
        }
    }
    private void mostrarError(String mensaje, boolean advertencia) {
        error.setText(mensaje);
        Animator.shake(error);
        if (advertencia) AlmacenAvisos.advertencia(stage, "Revisa los datos", mensaje);
        else AlmacenAvisos.error(stage, "Error de inventario", mensaje);
    }
    private void cerrar() {
        validation.close();
        error.setText("");
        stage.close();
    }
    @FXML private void cancelar() { if (!guardando) DescarteFormulario.solicitar(stage); }
    @Override public void setDialogStage(Stage stage) {
        this.stage = stage;
        stage.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, evento -> {
            if (guardando) evento.consume();
        });
        DescarteFormulario.instalar(stage, this::estadoEditable, AlmacenAvisos::confirmar);
        FormValidationSession sesion = validation;
        stage.addEventHandler(WindowEvent.WINDOW_HIDDEN, evento -> {
            cerrado = true;
            consulta.close();
            alGuardar = null;
            sesion.close();
            error.setText("");
        });
    }

    private List<?> estadoEditable() {
        return Arrays.asList(texto(nombre), categoria.getValue(), stock.isEditable() ? texto(stock) : null,
                texto(minimo), texto(costo), texto(proveedor));
    }
}
