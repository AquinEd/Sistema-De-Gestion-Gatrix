package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.finanzas.reportes.PeriodoReporte;
import com.gatrix.sistemaGatrix.model.service.ReporteExportacionService;
import com.gatrix.sistemaGatrix.model.service.ReporteExportacionService.Formato;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.concurrent.*;
import com.gatrix.sistemaGatrix.util.dialog.DialogController;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;
import java.nio.file.Files;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import javafx.util.StringConverter;
import javafx.util.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@Scope("prototype")
@RequiredArgsConstructor
public class ReporteIngresosController implements DialogController {
    public enum Periodo { Diario, Semanal, Mensual, Personalizado }
    private final ReporteExportacionService servicio;
    private final FxExecutor executor;
    private final SesionManager sesion;
    private final Clock clock;
    private final AlertManager alertas;
    private final FormValidationSessionFactory validationFactory;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private FormValidationSession validation;
    private final PauseTransition validarEntrada = new PauseTransition(Duration.millis(300));
    private final AtomicBoolean vigente=new AtomicBoolean(true);
    private FxRequest exportacion;
    private Stage stage;
    @FXML private VBox reporte;
    @FXML private ComboBox<Periodo> tipo;
    @FXML private DatePicker desde,hasta;
    @FXML private ComboBox<Formato> formato;
    @FXML private Label estado,periodoAplicado,desdeError,hastaError,rangoError;
    @FXML private Button generar;

    @FXML public void initialize() {
        exportacion=new FxRequest(executor);
        validation = validationFactory.create();
        configurarFecha(desde);
        configurarFecha(hasta);
        tipo.getItems().setAll(Periodo.values());tipo.setValue(Periodo.Diario);
        formato.getItems().setAll(Formato.values());formato.setValue(Formato.PDF);
        desde.setValue(LocalDate.now(clock.withZone(PeriodoReporte.ZONA)));
        hasta.setValue(desde.getValue());
        validation.validateOnInput(desde, "Fecha de inicio", campo -> errorFecha(campo, "inicio").isEmpty());
        validation.validateOnInput(hasta, "Fecha de fin", campo -> !personalizado() || errorFecha(campo, "fin").isEmpty());
        validation.showMessageBelow(desde, desdeError, () -> errorFecha(desde, "inicio"));
        validation.showMessageBelow(hasta, hastaError, () -> errorFecha(hasta, "fin"));
        validation.neutralWhenValid(desde, () -> true);
        validation.neutralWhenValid(hasta, () -> true);
        validarEntrada.setOnFinished(e -> validation.validateAll());
        validation.observe(tipo.valueProperty(), (o,a,b)-> {
            actualizarPeriodo();
            validation.validateAll();
        });
        validation.observe(exportacion.busyProperty(), (o,a,b)->actualizarPeriodo());
        for (DatePicker campo : new DatePicker[]{desde, hasta}) {
            validation.observe(campo.getEditor().textProperty(), (o,a,b) -> {
                actualizarPeriodo();
                validarEntrada.playFromStart();
            });
        }
        generar.textProperty().bind(javafx.beans.binding.Bindings.when(exportacion.busyProperty()).then("Generando…").otherwise("Guardar reporte"));
        WindowUtil.onDiscard(reporte,()-> {
            vigente.set(false);
            validarEntrada.stop();
            validarEntrada.setOnFinished(null);
            validation.close();
            exportacion.close();
        });
        actualizarPeriodo();
    }

    private void configurarFecha(DatePicker campo) {
        campo.setPromptText("dd/MM/aaaa");
        String[] rechazado = {null};
        boolean[] recuperarTexto = {false};
        campo.setConverter(new StringConverter<>() {
            @Override public String toString(LocalDate fecha) {
                if (rechazado[0] != null) return rechazado[0];
                return fecha == null ? "" : FECHA.format(fecha);
            }
            @Override public LocalDate fromString(String texto) {
                if (texto == null || texto.isEmpty()) {
                    rechazado[0] = null;
                    recuperarTexto[0] = false;
                    return null;
                }
                try {
                    LocalDate fecha = leerFecha(texto);
                    rechazado[0] = null;
                    recuperarTexto[0] = false;
                    return fecha;
                } catch (DateTimeException e) {
                    // DatePicker confirma al perder el foco. No normalizar ni descartar lo inválido.
                    rechazado[0] = texto;
                    recuperarTexto[0] = campo.getValue() == null;
                    // La protección solo pertenece a esta confirmación de la skin;
                    // no debe impedir que el usuario borre después su entrada.
                    javafx.application.Platform.runLater(() -> recuperarTexto[0] = false);
                    return campo.getValue();
                }
            }
        });
        validation.observe(campo.valueProperty(), (o, anterior, fecha) -> {
            rechazado[0] = null;
            recuperarTexto[0] = false;
            campo.getEditor().setText(campo.getConverter().toString(fecha));
        });
        validation.observe(campo.getEditor().textProperty(), (o, anterior, texto) -> {
            // La skin JavaFX vacía el editor si el valor seleccionado es null, incluso
            // cuando el converter conserva un borrador inválido. Restaurar solo ese cambio.
            if (recuperarTexto[0] && texto.isEmpty() && rechazado[0] != null) {
                recuperarTexto[0] = false;
                campo.getEditor().setText(rechazado[0]);
            }
        });
    }

    private static LocalDate leerFecha(String texto) {
        if (texto == null || !texto.matches("[0-9]{2}/[0-9]{2}/[0-9]{4}"))
            throw new DateTimeException("Formato de fecha inválido.");
        return LocalDate.parse(texto, FECHA);
    }

    private String errorFecha(DatePicker campo, String nombre) {
        String texto = campo.getEditor().getText();
        if (texto == null || texto.isBlank()) return "La fecha de " + nombre + " es obligatoria.";
        try { leerFecha(texto); return ""; }
        catch (DateTimeException e) {
            return "Ingresa una fecha de " + nombre + " válida. Utiliza el formato dd/MM/aaaa.";
        }
    }

    private boolean personalizado() { return tipo.getValue() == Periodo.Personalizado; }

    private PeriodoReporte periodo() {
        if(tipo.getValue()==null)throw new IllegalArgumentException("Selecciona el período.");
        LocalDate inicio = leerFecha(desde.getEditor().getText());
        return switch(tipo.getValue()) {
            case Diario->PeriodoReporte.diario(inicio);
            case Semanal->PeriodoReporte.semanal(inicio);
            case Mensual->PeriodoReporte.mensual(inicio);
            case Personalizado->PeriodoReporte.rango(inicio,leerFecha(hasta.getEditor().getText()));
        };
    }
    private void actualizarPeriodo() {
        hasta.setDisable(tipo.getValue()!=Periodo.Personalizado||exportacion.isBusy());
        tipo.setDisable(exportacion.isBusy());desde.setDisable(exportacion.isBusy());formato.setDisable(exportacion.isBusy());
        boolean invertido = errorFecha(desde, "inicio").isEmpty()
                && personalizado() && errorFecha(hasta, "fin").isEmpty()
                && leerFecha(desde.getEditor().getText()).isAfter(leerFecha(hasta.getEditor().getText()));
        rangoError.setText(invertido ? "La fecha de inicio no puede ser posterior a la fecha de fin." : "");
        rangoError.setVisible(invertido);
        try {
            periodoAplicado.setText("Período: "+periodo().etiqueta()+" · America/Lima");
            generar.setDisable(exportacion.isBusy());
        } catch(IllegalArgumentException|DateTimeException e) {
            periodoAplicado.setText("Selecciona fechas válidas para ver el período.");generar.setDisable(true);
        }
    }
    @FXML private void exportar() {
        if(exportacion.isBusy()||!vigente.get())return;
        boolean valido = validation.validateAll().isValid();
        actualizarPeriodo();
        if (!valido || generar.isDisabled()) return;
        final PeriodoReporte rango;
        try { rango=periodo(); }catch(IllegalArgumentException|DateTimeException e){actualizarPeriodo();return;}
        var eleccion=formato.getValue();
        if(eleccion==null)return;
        var actor=sesion.getUsuarioActual();
        var selector=new FileChooser();
        selector.setTitle("Guardar reporte de ingresos");
        var extension=eleccion==Formato.PDF?"pdf":"xlsx";
        selector.setInitialFileName("gatrix-ingresos-"+rango.desde()+"."+extension);
        selector.getExtensionFilters().add(new FileChooser.ExtensionFilter(eleccion==Formato.PDF?"Documento PDF":"Excel XLSX","*."+extension));
        var archivo=selector.showSaveDialog(stage);
        if(archivo==null)return;
        var destino=archivo.toPath();boolean reemplazar=Files.exists(destino);
        if(reemplazar&&!alertas.confirmar(stage,"Reemplazar archivo","El archivo ya existe. ¿Deseas reemplazarlo por el reporte terminado?"))return;
        estado.setText("Generando reporte…");
        var servicioExportacion=servicio;var vista=vigente;
        exportacion.read(()->{servicioExportacion.exportar(rango,eleccion,destino,reemplazar,actor,vista::get);return true;},
                ok->estado.setText("Reporte guardado correctamente."),
                error->{
                    if(Navigator.tratarAutorizacion(error)||error instanceof java.util.concurrent.CancellationException)return;
                    estado.setText("No se pudo guardar el reporte.");
                    alertas.error(stage,"Error al exportar","No se pudo generar o guardar el reporte. Comprueba el destino y vuelve a intentarlo.");
                });
    }
    @FXML private void cerrar(){if(stage!=null)stage.close();}
    @Override public void setDialogStage(Stage stage){this.stage=stage;}
}
