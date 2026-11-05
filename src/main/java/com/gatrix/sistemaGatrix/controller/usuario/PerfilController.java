package com.gatrix.sistemaGatrix.controller.usuario;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;

import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class PerfilController implements DialogController {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy  HH:mm");

    private final SesionManager sesionManager;
    private Stage stage;

    @FXML private Label nombre;
    @FXML private Label cargo;
    @FXML private Label usuario;
    @FXML private Label estadoCuenta;
    @FXML private Label nombreCompleto;
    @FXML private Label dni;
    @FXML private Label cargoDetalle;
    @FXML private Label usuarioCuenta;
    @FXML private Label empleadoId;
    @FXML private Label usuarioId;
    @FXML private Label fechaCreacion;
    @FXML private Label ultimoAcceso;
    @FXML private HBox estadoBadge;
    @FXML private Circle avatarEstado;

    @FXML
    public void initialize() {
        Usuario actual = sesionManager.getUsuarioActual();

        if (actual == null) {
            nombre.setText("Sin sesión activa");
            nombreCompleto.setText("—");
            cargo.setText("—");
            cargoDetalle.setText("—");
            usuario.setText("Usuario: —");
            usuarioCuenta.setText("—");
            dni.setText("—");
            empleadoId.setText("—");
            usuarioId.setText("—");
            fechaCreacion.setText("—");
            ultimoAcceso.setText("—");
            estadoCuenta.setText("Inactivo");
            actualizarEstado(false);
            return;
        }

        Empleado empleado = actual.getEmpleado();
        String nombreMostrado = empleado == null
                ? actual.getNombreUsuario()
                : empleado.getNombres() + " " + empleado.getApellidos();
        String cargoMostrado = empleado == null || empleado.getCargo() == null
                ? "Sin cargo"
                : formatearCargo(empleado.getCargo().name());

        nombre.setText(nombreMostrado);
        nombreCompleto.setText(nombreMostrado);
        cargo.setText(cargoMostrado);
        cargoDetalle.setText(cargoMostrado);
        dni.setText(empleado == null ? "—" : texto(empleado.getDni()));
        empleadoId.setText(empleado == null ? "—" : id(empleado.getIdEmpleado()));
        usuarioId.setText(id(actual.getIdUsuario()));
        usuarioCuenta.setText(texto(actual.getNombreUsuario()));
        usuario.setText("Usuario: " + texto(actual.getNombreUsuario()));
        fechaCreacion.setText(formatearFecha(actual.getFechaCreacion(), false));
        ultimoAcceso.setText(formatearFecha(actual.getUltimoAcceso(), true));

        boolean activo = Boolean.TRUE.equals(actual.getActivo());
        estadoCuenta.setText(activo ? "Activo" : "Inactivo");
        actualizarEstado(activo);
    }

    private void actualizarEstado(boolean activo) {
        estadoBadge.getStyleClass().remove("gx-inactive-badge");
        if (!activo) {
            estadoBadge.getStyleClass().add("gx-inactive-badge");
        }
        avatarEstado.setFill(Color.web(activo ? "#40bb3c" : "#cc4a4a"));
    }

    private String formatearFecha(LocalDateTime fecha, boolean conHora) {
        if (fecha == null) {
            return "Sin registro";
        }
        return fecha.format(conHora ? FECHA_HORA : FECHA);
    }

    private String formatearCargo(String valor) {
        String cargoFormateado = valor.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(cargoFormateado.charAt(0)) + cargoFormateado.substring(1);
    }

    private String texto(String valor) {
        return valor == null || valor.isBlank() ? "—" : valor;
    }

    private String id(Integer valor) {
        return valor == null ? "—" : valor.toString();
    }

    @FXML
    private void cerrar() {
        stage.close();
    }

    @FXML
    private void logout() {
        sesionManager.cerrarSesion();
        stage.close();
        Navigator.showLogin();
    }

    @Override
    public void setDialogStage(Stage stage) {
        this.stage = stage;
    }
}
