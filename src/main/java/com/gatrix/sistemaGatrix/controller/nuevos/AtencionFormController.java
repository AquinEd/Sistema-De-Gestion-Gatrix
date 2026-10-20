package com.gatrix.sistemaGatrix.controller.nuevos;

import com.gatrix.sistemaGatrix.model.entity.DetalleOrden;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.entity.Servicio;
import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;
import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.model.service.EmpleadoService;
import com.gatrix.sistemaGatrix.model.service.ServicioService;
import com.gatrix.sistemaGatrix.util.Animator;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AtencionFormController implements DialogController {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ServicioService servicioService;
    private final EmpleadoService empleadoService;
    private final AtencionService atencionService;

    @FXML private Label titulo,error;
    @FXML private TextField cliente,telefono,documento,placa,vehiculo,hora;
    @FXML private ComboBox<TipoDocumento> tipoDocumento;
    @FXML private ComboBox<Empleado> operario;
    @FXML private ListView<Servicio> servicios;
    @FXML private TextArea observaciones;

    private Stage stage;
    private OrdenAtencion editando;
    private Runnable onSaved;

    @FXML public void initialize(){
        tipoDocumento.getItems().setAll(TipoDocumento.values());
        servicios.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        cargarServicios();
        cargarOperarios();
    }

    private void cargarServicios() {
        try {
            List<Servicio> listaServicios = servicioService.listarServiciosActivos();
            servicios.getItems().setAll(listaServicios);

            servicios.setCellFactory(param -> new ListCell<>() {
                @Override
                protected void updateItem(Servicio item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(
                            empty || item == null
                                    ? ""
                                    : item.getNombre() + "  ·  S/ " + item.getPrecioBase()
                    );
                }
            });
        } catch (Exception e) {
            error.setText("No se pudieron cargar los servicios.");
        }
    }

    private void cargarOperarios() {
        try {
            operario.getItems().setAll(empleadoService.listarOperariosActivos());
            configurarCeldaOperario(operario);
        } catch (Exception e) {
            error.setText("No se pudieron cargar los operarios.");
        }
    }

    private void configurarCeldaOperario(ComboBox<Empleado> comboBox) {
        comboBox.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(Empleado item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : nombreEmpleado(item));
            }
        });

        comboBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Empleado item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : nombreEmpleado(item));
            }
        });
    }

    public void configure(OrdenAtencion editando,Runnable onSaved){
        this.editando = editando;
        this.onSaved = onSaved;

        titulo.setText(
                editando != null
                        ? "Editar atención"
                        : "Nueva atención"
        );

        if (editando != null) {
            cliente.setText(editando.getCliente().getNombreRazon());
            telefono.setText(valor(editando.getCliente().getTelefono()));
            tipoDocumento.setValue(editando.getCliente().getTipoDocumento());
            documento.setText(editando.getCliente().getNroDocumento());
            placa.setText(editando.getVehiculo().getPlaca());
            vehiculo.setText(editando.getVehiculo().getMarca());
            operario.setValue(editando.getOperario());
            hora.setText(editando.getFechaHoraIngreso().format(FECHA_HORA));
            observaciones.setText(valor(editando.getObservaciones()));
            seleccionarServicios(editando.getDetalles());
        } else {
            hora.setText(LocalDateTime.now().format(FECHA_HORA));
        }
    }

    @FXML private void guardar(){
        error.setText("");

        try {
            validarCampos();

            List<Servicio> serviciosSeleccionados = new ArrayList<>(
                    servicios.getSelectionModel().getSelectedItems()
            );

            LocalDateTime fechaHora = obtenerFechaHora();

            atencionService.guardarOrden(
                    editando,
                    cliente.getText().trim(),
                    tipoDocumento.getValue(),
                    documento.getText().trim(),
                    telefono.getText().trim(),
                    placa.getText().trim(),
                    vehiculo.getText().trim(),
                    fechaHora,
                    operario.getValue(),
                    serviciosSeleccionados,
                    observaciones.getText().trim()
            );

            if (onSaved != null) {
                onSaved.run();
            }

            stage.close();
        } catch (IllegalArgumentException | IllegalStateException e) {
            mostrarError(e.getMessage());
        } catch (Exception e) {
            mostrarError("No se pudo guardar la atención. Revisa los datos ingresados.");
        }
    }

    private void validarCampos() {
        if (cliente.getText().isBlank()
                || tipoDocumento.getValue() == null
                || documento.getText().isBlank()
                || placa.getText().isBlank()
                || vehiculo.getText().isBlank()
                || operario.getValue() == null) {
            throw new IllegalArgumentException("Completa los campos obligatorios.");
        }

        if (servicios.getSelectionModel().getSelectedItems().isEmpty()) {
            throw new IllegalArgumentException("Selecciona al menos un servicio.");
        }
    }

    private LocalDateTime obtenerFechaHora() {
        if (hora.getText().isBlank()) {
            return LocalDateTime.now();
        }

        try {
            return LocalDateTime.parse(hora.getText().trim(), FECHA_HORA);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Usa el formato de fecha dd/MM/yyyy HH:mm.");
        }
    }

    private void seleccionarServicios(List<DetalleOrden> detalles) {
        if (detalles == null) {
            return;
        }

        for (var detalle : detalles) {
            for (Servicio item : servicios.getItems()) {
                if (item.getIdServicio().equals(detalle.getServicio().getIdServicio())) {
                    servicios.getSelectionModel().select(item);
                    break;
                }
            }
        }
    }

    private String nombreEmpleado(Empleado empleado) {
        return empleado.getNombres() + " " + empleado.getApellidos();
    }

    private String valor(String texto) {
        return texto == null ? "" : texto;
    }

    private void mostrarError(String mensaje) {
        error.setText(mensaje == null || mensaje.isBlank() ? "Revisa los datos ingresados." : mensaje);
        Animator.shake(error);
    }

    @FXML private void cancelar(){
        stage.close();
    }

    public void setDialogStage(Stage s){
        stage = s;
    }
}
