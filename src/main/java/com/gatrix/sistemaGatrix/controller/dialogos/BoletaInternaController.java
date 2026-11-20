package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.concurrent.FxRequest;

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
    private final FxExecutor executor;
    private FxRequest consulta, escritura;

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
    private boolean cerrado, incierto;
    private boolean emitidoConfirmado;

    @FXML
    public void initialize() {
        consulta = new FxRequest(executor);
        escritura = new FxRequest(executor);
        tipoComprobante.getItems().setAll(TipoComprobante.BOLETA, TipoComprobante.FACTURA);
        tipoComprobante.getSelectionModel().select(TipoComprobante.BOLETA);
        btnGuardarWord.setDisable(true);
        tipoComprobante.valueProperty().addListener((observado, anterior, actual) -> {
            if (!actualizandoTipo && !enOperacion && !legado) actualizarVista();
        });
    }

    public void configure(Pago pago) {
        if (pago == null || pago.getIdPago() == null) {
            throw new IllegalArgumentException("Selecciona un pago registrado.");
        }
        idPago = pago.getIdPago();
        actualizarVista();
    }

    /** Lectura autorizada y validación, sin emisión ni refresco del listado de Finanzas. */
    private void actualizarVista() {
        vistaValida = false;
        btnGuardarWord.setDisable(true);
        mensajeImpresion.setText("Consultando comprobante…");
        var servicio = comprobanteService;
        Integer pago = idPago;
        TipoComprobante tipo = tipoComprobante.getValue();
        consulta.read(() -> servicio.vistaPrevia(pago, tipo), this::presentarVista,
                e -> falloVista(e, false));
    }

    private void presentarVista(DatosComprobante vista) {
        emitidoConfirmado |= vista.emitido();
        actualizandoTipo = true;
        try {
            tipoComprobante.setValue(vista.tipo());
            tipoComprobante.setDisable(enOperacion || emitidoConfirmado || incierto);
        } finally {
            actualizandoTipo = false;
        }
        pintar(vista);
        mensajeImpresion.setText("");
        vistaValida = true;
        btnGuardarWord.setDisable(enOperacion || incierto);
    }

    private void falloVista(Throwable e, boolean paraGuardar) {
        vistaValida = false;
        try {
            if (e instanceof ComprobanteLegadoException) { mostrarLegado(); return; }
            if (!Navigator.tratarAutorizacion(e)) {
                mensajeImpresion.setText(ErroresSeguros.mensaje(e, "No se pudo consultar el comprobante. Vuelve a intentarlo."));
                if (paraGuardar && e instanceof IllegalArgumentException) {
                    alertManager.advertencia(dialogStage, "No se puede exportar el comprobante", mensajeImpresion.getText());
                } else if (!(e instanceof IllegalArgumentException)) {
                    alertManager.error(dialogStage, "No se pudo consultar el comprobante", mensajeImpresion.getText());
                }
            }
        } finally {
            if (paraGuardar) terminarOperacion();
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
        if (enOperacion || escritura.isBusy() || legado || cerrado || incierto || consulta.isBusy()) return;
        enOperacion = true;
        btnGuardarWord.setDisable(true);
        tipoComprobante.setDisable(true);
        mensajeImpresion.setText("Verificando comprobante…");
        var acceso = accesoService; var servicio = comprobanteService;
        Integer pago = idPago; TipoComprobante tipo = tipoComprobante.getValue();
        consulta.read(() -> {
            acceso.verificarAccesoModulo("/views/modulos/finanzas.fxml");
            return servicio.vistaPrevia(pago, tipo);
        }, vista -> {
            presentarVista(vista);
            elegirDestino(vista);
        }, e -> falloVista(e, true));
    }

    private void elegirDestino(DatosComprobante vista) {
        try {
            if (!alertManager.confirmar(dialogStage, "Guardar comprobante interno",
                    vista.emitido() ? "Se reexportará el comprobante existente. ¿Deseas continuar?"
                            : "Se registrará el comprobante interno antes de guardar el Word. ¿Deseas continuar?")) {
                terminarOperacion(); return;
            }
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Guardar comprobante interno como Word");
            chooser.setInitialFileName("Gatrix-" + vista.tipo() + "-OP-"
                    + String.format(Locale.ROOT, "%08d", idPago) + ".docx");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Documento Word (*.docx)", "*.docx"));
            File archivo = chooser.showSaveDialog(dialogStage);
            if (archivo == null) { terminarOperacion(); return; }
            var destino = archivo.toPath();
            mensajeImpresion.setText("Comprobando destino…");
            consulta.read(() -> java.nio.file.Files.exists(destino), existe -> {
                if (existe && !alertManager.confirmar(dialogStage, "Reemplazar archivo Word",
                        "El archivo ya existe. ¿Deseas reemplazarlo?")) { terminarOperacion(); return; }
                exportar(vista, destino);
            }, e -> {
                terminarOperacion();
                if (!Navigator.tratarAutorizacion(e))
                    mostrarError("No se pudo comprobar el destino", "Elige otro archivo para guardar el Word.");
            });
        } catch (RuntimeException e) {
            terminarOperacion();
            ErroresSeguros.registrar("seleccionar-destino-word", e);
            if (!Navigator.tratarAutorizacion(e))
                mostrarError("No se pudo seleccionar el archivo", "Elige otro destino para guardar el Word.");
        }
    }

    private void exportar(DatosComprobante vista, java.nio.file.Path destino) {
        mensajeImpresion.setText("Guardando Word… Espera la confirmación antes de cerrar.");
        var acceso = accesoService; var servicio = exportacionService;
        Integer pago = idPago; TipoComprobante tipo = vista.tipo();
        escritura.write(() -> {
            acceso.verificarAccesoModulo("/views/modulos/finanzas.fxml");
            return servicio.exportar(pago, tipo, destino);
        }, emitido -> {
            emitidoConfirmado = true;
            if (cerrado) {
                enOperacion = false;
                alertManager.advertencia(Navigator.stage(), "Archivo Word guardado",
                        "La exportación pendiente terminó. El archivo Word se guardó y el comprobante permanece registrado.");
                return;
            }
            // La emisión y publicación ya terminaron; un fallo visual no permite reemitir.
            try {
                pintar(emitido);
                tipoComprobante.setDisable(true);
                mensajeImpresion.setText("Archivo Word guardado. Ábrelo en Word para imprimirlo cuando desees.");
            } catch (RuntimeException e) {
                ErroresSeguros.registrar("presentar-word-confirmado", e);
                incierto = true;
                mostrarError("Archivo Word guardado", "El archivo se guardó, pero no se pudo actualizar la vista. Vuelve a consultar el comprobante.");
            } finally { terminarOperacion(); }
        }, this::falloExportacion);
    }

    private void falloExportacion(Throwable e) {
        if (cerrado) {
            enOperacion = false;
            if (e instanceof java.io.IOException) {
                emitidoConfirmado = true;
                alertManager.advertencia(Navigator.stage(), "Comprobante registrado",
                        "El comprobante permanece registrado. No se pudo guardar el documento en la ubicación seleccionada. Vuelve a exportarlo desde Finanzas.");
            } else if (!Navigator.tratarAutorizacion(e))
                alertManager.advertencia(Navigator.stage(), "Exportación sin confirmar",
                        "Verifica el comprobante registrado y el archivo de destino antes de volver a exportar.");
            return;
        }
        try {
            if (Navigator.tratarAutorizacion(e)) return;
            if (e instanceof java.io.IOException) {
                emitidoConfirmado = true;
                tipoComprobante.setDisable(true);
                mostrarError("No se pudo guardar el archivo", "El comprobante permanece registrado. Revisa el destino y vuelve a exportarlo.");
            } else if (e instanceof ComprobanteLegadoException) {
                mostrarLegado();
            } else if (e instanceof IllegalArgumentException) {
                vistaValida = false;
                mensajeImpresion.setText(ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
                alertManager.advertencia(dialogStage, "No se puede exportar el comprobante", ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
            } else if (e instanceof FxExecutor.SesionCambiadaException) {
                incierto = true;
                mostrarError("Sesión actualizada", "La sesión cambió. Vuelve a abrir el comprobante antes de continuar.");
            } else if (e instanceof java.util.concurrent.RejectedExecutionException) {
                mostrarError("Operaciones en curso", "Espera a que terminen las otras operaciones y vuelve a exportar.");
            } else {
                incierto = true;
                mostrarError("No se pudo confirmar la emisión",
                        "Verifica el comprobante registrado para este pago antes de volver a exportar.");
            }
        } finally { terminarOperacion(); }
    }

    private void terminarOperacion() {
        enOperacion = false;
        btnGuardarWord.setDisable(!vistaValida || legado || incierto);
        tipoComprobante.setDisable(legado || incierto || emitidoConfirmado);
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
        // La vista de carga puede estar abierta: el aviso pertenece a su ventana principal.
        var owner = dialogStage != null && dialogStage.getOwner() != null ? dialogStage.getOwner() : dialogStage;
        if (dialogStage != null && dialogStage.isShowing()) dialogStage.close();
        alertManager.advertencia(owner, titulo, detalle);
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
        if (dialogStage != null && !escritura.isBusy()) {
            dialogStage.close();
        }
    }

    @Override
    public void setDialogStage(Stage stage) {
        dialogStage = stage;
        stage.addEventFilter(javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST, e -> {
            if (escritura.isBusy()) e.consume();
        });
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, e -> {
            cerrado = true;
            consulta.close();
        });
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
