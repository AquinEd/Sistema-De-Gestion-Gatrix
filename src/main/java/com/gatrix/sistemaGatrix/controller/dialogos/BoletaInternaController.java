package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;

import com.gatrix.sistemaGatrix.security.AccesoService;

import com.gatrix.sistemaGatrix.model.entity.Pago;
import com.gatrix.sistemaGatrix.model.entity.TipoComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteExportacionService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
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
    @FXML private Label numeroComprobante, fechaPago, nombreCliente, documentoCliente;
    @FXML private Label numeroOrden, nombreVehiculo, placaVehiculo;
    @FXML private Label metodoPago, numeroOperacion, referenciaExterna;
    @FXML private Label servicios, subtotal, igv, importe, mensajeImpresion;

    private Stage dialogStage;
    private Integer idPago;

    @FXML
    public void initialize() {
        tipoComprobante.getItems().setAll(TipoComprobante.BOLETA, TipoComprobante.FACTURA);
        tipoComprobante.getSelectionModel().select(TipoComprobante.BOLETA);
        tipoComprobante.valueProperty().addListener((observado, anterior, actual) -> {
            if (idPago != null && actual != null) {
                try {
                    pintar(comprobanteService.vistaPrevia(idPago, actual));
                    mensajeImpresion.setText("");
                } catch (IllegalArgumentException e) {
                    mensajeImpresion.setText(e.getMessage());
                }
            }
        });
    }

    public void configure(Pago pago) {
        if (pago == null || pago.getIdPago() == null) {
            throw new IllegalArgumentException("Selecciona un pago registrado.");
        }
        idPago = pago.getIdPago();
        try {
            DatosComprobante vista = comprobanteService.vistaPrevia(idPago, tipoComprobante.getValue());
            tipoComprobante.setValue(vista.tipo());
            tipoComprobante.setDisable(vista.emitido());
            pintar(vista);
        } catch (IllegalArgumentException e) {
            mensajeImpresion.setText(e.getMessage());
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
        mensajeImpresion.setText("");
        if (idPago == null) {
            mensajeImpresion.setText("Selecciona un pago válido.");
            return;
        }
        try {
            accesoService.verificarAccesoModulo("/views/modulos/finanzas.fxml");
            comprobanteService.vistaPrevia(idPago, tipoComprobante.getValue());
        } catch (IllegalArgumentException | IllegalStateException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            mensajeImpresion.setText(e.getMessage());
            alertManager.advertencia(dialogStage, "No se puede exportar el comprobante", e.getMessage());
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Guardar comprobante interno como Word");
        chooser.setInitialFileName("Gatrix-" + tipoComprobante.getValue() + "-OP-"
                + String.format(Locale.ROOT, "%08d", idPago) + ".docx");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Documento Word (*.docx)", "*.docx"));
        File archivo = chooser.showSaveDialog(dialogStage);
        if (archivo == null) {
            return; // No crear registros si el usuario cancela el guardado.
        }
        try {
            accesoService.verificarAccesoModulo("/views/modulos/finanzas.fxml");
            DatosComprobante emitido = exportacionService.exportar(idPago, tipoComprobante.getValue(), archivo.toPath());
            pintar(emitido);
            tipoComprobante.setDisable(true);
            mensajeImpresion.setText("Archivo Word guardado. Ábrelo en Word para imprimirlo cuando desees.");
        } catch (Exception e) {
            if (Navigator.tratarAutorizacion(e)) return;
            mensajeImpresion.setText("No se pudo guardar: " + e.getMessage());
            alertManager.error(dialogStage, "No se pudo exportar", e.getMessage());
        }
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
