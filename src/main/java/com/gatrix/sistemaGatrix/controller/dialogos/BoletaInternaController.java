package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;

import com.gatrix.sistemaGatrix.security.AccesoService;

import com.gatrix.sistemaGatrix.model.entity.Pago;
import com.gatrix.sistemaGatrix.model.entity.TipoComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteLegadoException;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteExportacionService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import java.io.File;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.stream.Collectors;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class BoletaInternaController implements DialogController {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final AccesoService accesoService;
    private final ComprobanteService comprobanteService;
    private final ComprobanteExportacionService exportacionService;
    private final AlertManager alertManager;

    @FXML private ComboBox<TipoComprobante> tipoComprobante;
    @FXML private ScrollPane contenidoComprobante;
    @FXML private Button btnGuardarWord;
    @FXML private Label numeroComprobante, fechaPago, nombreCliente, documentoCliente;
    @FXML private Label numeroOrden, nombreVehiculo, placaVehiculo;
    @FXML private Label metodoPago, numeroOperacion, referenciaExterna;
    @FXML private Label servicios, subtotal, igv, importe, mensajeImpresion;

    private Stage dialogStage;
    private Integer idPago;
    private boolean actualizandoTipo;
    private boolean enOperacion;
    private boolean vistaValida;
    private boolean legado;

    @FXML
    public void initialize() {
        tipoComprobante.getItems().setAll(TipoComprobante.BOLETA, TipoComprobante.FACTURA);
        tipoComprobante.getSelectionModel().select(TipoComprobante.BOLETA);
        btnGuardarWord.setDisable(true);
        tipoComprobante.valueProperty().addListener((observado, anterior, actual) -> {
            if (!actualizandoTipo && !enOperacion && !legado) actualizarVista(true);
        });
    }

    public void configure(Pago pago) {
        if (pago == null || pago.getIdPago() == null) {
            throw new IllegalArgumentException("Selecciona un pago registrado.");
        }
        idPago = pago.getIdPago();
        actualizarVista(true);
    }

    /** Lectura autorizada y validación, sin emisión ni refresco del listado de Finanzas. */
    private DatosComprobante actualizarVista(boolean notificarErrorTecnico) {
        vistaValida = false;
        btnGuardarWord.setDisable(true);
        try {
            if (idPago == null) throw new IllegalArgumentException("Selecciona un pago válido.");
            DatosComprobante vista = comprobanteService.vistaPrevia(idPago, tipoComprobante.getValue());
            actualizandoTipo = true;
            try {
                tipoComprobante.setValue(vista.tipo());
                tipoComprobante.setDisable(vista.emitido());
            } finally {
                actualizandoTipo = false;
            }
            pintar(vista);
            mensajeImpresion.setText("");
            vistaValida = true;
            return vista;
        } catch (ComprobanteLegadoException e) {
            mostrarLegado();
            return null;
        } catch (RuntimeException e) {
            if (!notificarErrorTecnico && !(e instanceof IllegalArgumentException)) throw e;
            if (!Navigator.tratarAutorizacion(e)) {
                mensajeImpresion.setText(e instanceof IllegalArgumentException ? e.getMessage() : "Revisa la conexión e intenta consultar de nuevo.");
                if (!(e instanceof IllegalArgumentException)) {
                    alertManager.error(dialogStage, "No se pudo consultar el comprobante", mensajeImpresion.getText());
                }
            }
            return null;
        } finally {
            btnGuardarWord.setDisable(enOperacion || !vistaValida);
        }
    }

    private void pintar(DatosComprobante d) {
        numeroComprobante.setText(d.serieNumero());
        fechaPago.setText(d.fecha() == null ? "Sin fecha" : d.fecha().format(FECHA));
        nombreCliente.setText(d.cliente());
        documentoCliente.setText(d.documentoCliente());
        numeroOrden.setText("Orden #" + d.idOrden());
        nombreVehiculo.setText(d.vehiculo());
        placaVehiculo.setText(d.placa());
        metodoPago.setText(d.metodo());
        numeroOperacion.setText(d.numeroOperacion());
        referenciaExterna.setText(d.referenciaBancaria());
        servicios.setText(d.servicios().stream()
                .map(s -> s.nombre() + "  x" + s.cantidad() + "  —  " + moneda(s.total()))
                .collect(Collectors.joining("\n")));
        subtotal.setText(moneda(d.subtotal()));
        igv.setText(moneda(d.igv()));
        importe.setText(moneda(d.total()));
    }

    @FXML
    private void guardarWord() {
        if (enOperacion || legado) return;
        enOperacion = true;
        btnGuardarWord.setDisable(true);
        try {
            mensajeImpresion.setText("");
            accesoService.verificarAccesoModulo("/views/modulos/finanzas.fxml");
            DatosComprobante vista;
            try {
                vista = actualizarVista(false);
            } catch (RuntimeException e) {
                if (!Navigator.tratarAutorizacion(e)) {
                    mostrarError("No se pudo consultar el comprobante", "Revisa la conexión y vuelve a consultar el pago.");
                }
                return;
            }
            if (vista == null) {
                if (!legado && !mensajeImpresion.getText().isBlank()) {
                    alertManager.advertencia(dialogStage, "No se puede exportar el comprobante", mensajeImpresion.getText());
                }
                return;
            }
            if (!alertManager.confirmar(dialogStage, "Guardar comprobante interno",
                    vista.emitido() ? "Se reexportará el comprobante existente. ¿Deseas continuar?"
                            : "Se registrará el comprobante interno antes de guardar el Word. ¿Deseas continuar?")) return;
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Guardar comprobante interno como Word");
            chooser.setInitialFileName("Gatrix-" + vista.tipo() + "-OP-"
                    + String.format(Locale.ROOT, "%08d", idPago) + ".docx");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Documento Word (*.docx)", "*.docx"));
            File archivo = chooser.showSaveDialog(dialogStage);
            if (archivo == null) return;
            var destino = archivo.toPath();
            if (java.nio.file.Files.exists(destino) && !alertManager.confirmar(dialogStage,
                    "Reemplazar archivo Word", "El archivo ya existe. ¿Deseas reemplazarlo?")) return;
            accesoService.verificarAccesoModulo("/views/modulos/finanzas.fxml");
            DatosComprobante emitido = exportacionService.exportar(idPago, vista.tipo(), destino);
            pintar(emitido);
            tipoComprobante.setDisable(true);
            mensajeImpresion.setText("Archivo Word guardado. Ábrelo en Word para imprimirlo cuando desees.");
        } catch (java.io.IOException e) {
            tipoComprobante.setDisable(true);
            mostrarError("No se pudo guardar el archivo", "El comprobante permanece registrado. Revisa el destino y vuelve a exportarlo.");
        } catch (java.nio.file.InvalidPathException e) {
            mostrarError("Destino inválido", "Elige otro archivo para guardar el Word.");
        } catch (ComprobanteLegadoException e) {
            mostrarLegado();
        } catch (IllegalArgumentException e) {
            vistaValida = false;
            mensajeImpresion.setText(e.getMessage());
            alertManager.advertencia(dialogStage, "No se puede exportar el comprobante", e.getMessage());
        } catch (RuntimeException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            if (e instanceof org.springframework.dao.DataAccessException
                    || e instanceof org.springframework.transaction.TransactionException) {
                mostrarError("No se pudo confirmar la emisión",
                        "Verifica el comprobante registrado para este pago antes de volver a exportar.");
            } else {
                mostrarError("No se pudo exportar", "Verifica el registro del pago antes de volver a intentar.");
            }
        } finally {
            enOperacion = false;
            btnGuardarWord.setDisable(!vistaValida);
        }
    }

    private void mostrarLegado() {
        legado = true;
        vistaValida = false;
        String titulo = "Comprobante antiguo sin información histórica";
        String detalle = "Este comprobante fue emitido antes de incorporar el almacenamiento de datos históricos "
                + "y no dispone de una instantánea original.\n\n"
                + "No es posible garantizar una reexportación fiel de sus datos. "
                + "Si conservas el archivo Word original, utilízalo como referencia.\n\n"
                + "El comprobante registrado y sus datos de emisión permanecerán sin cambios.";
        // Durante configure, DialogManager todavía no ha mostrado el Stage del comprobante.
        var owner = dialogStage != null && !dialogStage.isShowing() ? dialogStage.getOwner() : dialogStage;
        alertManager.advertencia(owner, titulo, detalle);
        if (dialogStage != null && dialogStage.isShowing()) cerrar();
    }

    @Override
    public boolean permiteApertura() {
        return !legado;
    }

    private void mostrarError(String titulo, String detalle) {
        mensajeImpresion.setText(titulo + ": " + detalle);
        alertManager.error(dialogStage, titulo, detalle);
    }

    private String moneda(BigDecimal importe) {
        return String.format(Locale.US, "S/ %,.2f", importe);
    }

    @FXML private void cerrar() {
        if (dialogStage != null) {
            dialogStage.close();
        }
    }

    @Override
    public void setDialogStage(Stage stage) {
        dialogStage = stage;
        ajustarAlturaVistaPrevia();
        stage.heightProperty().addListener((obs, antes, ahora) -> ajustarAlturaVistaPrevia());
    }

    private void ajustarAlturaVistaPrevia() {
        if (dialogStage == null || contenidoComprobante == null) {
            return;
        }
        // DialogManager crea una capa superpuesta del tamaño de la ventana.
        // Limitar solo la hoja evita una tarjeta gigante con fondo vacío.
        double alto = Math.min(590, Math.max(300, dialogStage.getHeight() - 180));
        contenidoComprobante.setPrefHeight(alto);
    }
}
