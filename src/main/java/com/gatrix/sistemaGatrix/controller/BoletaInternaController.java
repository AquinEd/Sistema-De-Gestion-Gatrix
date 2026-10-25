package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Cliente;
import com.gatrix.sistemaGatrix.model.entity.Pago;
import javafx.fxml.FXML;
import javafx.print.PrinterJob;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class BoletaInternaController implements DialogController {

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML private VBox contenidoImprimible;
    @FXML private Label numeroComprobante;
    @FXML private Label fechaPago;
    @FXML private Label nombreCliente;
    @FXML private Label documentoCliente;
    @FXML private Label numeroOrden;
    @FXML private Label metodoPago;
    @FXML private Label numeroOperacion;
    @FXML private Label importe;
    @FXML private Label mensajeImpresion;

    private Stage dialogStage;

    public void configure(Pago pago) {
        if (pago == null || pago.getIdPago() == null) {
            throw new IllegalArgumentException("Selecciona un pago registrado.");
        }

        Cliente cliente = pago.getOrdenAtencion().getCliente();
        numeroComprobante.setText(String.format(Locale.US, "REC-%06d", pago.getIdPago()));
        fechaPago.setText(pago.getFechaHora() == null
                ? "Sin fecha" : pago.getFechaHora().format(FECHA));
        nombreCliente.setText(cliente.getNombreRazon());
        documentoCliente.setText(cliente.getTipoDocumento() + ": " + cliente.getNroDocumento());
        numeroOrden.setText("Orden #" + pago.getOrdenAtencion().getIdOrden());
        metodoPago.setText(pago.getMetodoPago().getNombre());
        numeroOperacion.setText(pago.getNroOperacion() == null || pago.getNroOperacion().isBlank()
                ? "No registrada" : pago.getNroOperacion());
        importe.setText(String.format(Locale.US, "S/ %,.2f",
                pago.getMonto() == null ? BigDecimal.ZERO : pago.getMonto()));
    }

    @FXML
    private void imprimir() {
        mensajeImpresion.setText("");
        PrinterJob trabajo = PrinterJob.createPrinterJob();
        if (trabajo == null) {
            mensajeImpresion.setText("No hay una impresora disponible.");
            return;
        }

        // Se puede elegir «Microsoft Print to PDF» si está disponible en Windows.
        if (!trabajo.showPrintDialog(dialogStage)) {
            trabajo.cancelJob();
            return;
        }

        contenidoImprimible.applyCss();
        contenidoImprimible.layout();
        if (trabajo.printPage(contenidoImprimible)) {
            trabajo.endJob();
            mensajeImpresion.setText("Comprobante enviado a imprimir.");
        } else {
            trabajo.cancelJob();
            mensajeImpresion.setText("No se pudo imprimir el comprobante.");
        }
    }

    @FXML
    private void cerrar() {
        if (dialogStage != null) {
            dialogStage.close();
        }
    }

    @Override
    public void setDialogStage(Stage stage) {
        dialogStage = stage;
    }
}
