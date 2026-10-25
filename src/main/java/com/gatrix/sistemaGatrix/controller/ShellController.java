
package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.Animator;
import com.gatrix.sistemaGatrix.util.DialogManager;
import com.gatrix.sistemaGatrix.util.Navigator;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class ShellController {

    private final SesionManager sesionManager;

    @FXML private StackPane contentHost;
    @FXML private HBox titleBar;

    @FXML
    private Button btnDashboard, btnAtencion, btnAlmacen,
            btnFinanzas, btnEmpleados, btnUsuario;

    @FXML
    public void initialize() {
        Platform.runLater(() ->
                WindowUtil.makeDraggable(titleBar, Navigator.stage())
        );

        cargarDatosUsuarioSesion();
    }

    private void cargarDatosUsuarioSesion() {
        Usuario usuario = sesionManager.getUsuarioActual();

        boolean administrador = usuario != null
                && usuario.getEmpleado() != null
                && usuario.getEmpleado().getCargo() == Cargo.ADMINISTRADOR;

        if (btnEmpleados != null) {
            btnEmpleados.setVisible(administrador);
            btnEmpleados.setManaged(administrador);
        }

        if (usuario != null && usuario.getEmpleado() != null) {
            String nombresYApellidos =
                    usuario.getEmpleado().getNombres() + " "
                            + usuario.getEmpleado().getApellidos();

            if (btnUsuario != null) {
                btnUsuario.setText(nombresYApellidos);
            }
        }
    }

    public void setInitialView(String resource) {
        showContent(resource);
    }

    public void showContent(String resource) {
        try {
            java.net.URL ubicacion = getClass().getResource(resource);

            if (ubicacion == null) {
                throw new IllegalArgumentException(
                        "No existe el recurso FXML: " + resource
                );
            }

            FXMLLoader loader = new FXMLLoader(ubicacion);

            loader.setControllerFactory(
                    Navigator.getApplicationContext()::getBean
            );

            Parent contenido = loader.load();

            contentHost.getChildren().setAll(contenido);

            mark(resource);
            Animator.pageIn(contenido);

        } catch (Exception e) {
            throw new RuntimeException(
                    "No se pudo cargar módulo " + resource, e
            );
        }
    }

    private void mark(String resource) {
        for (Button boton : new Button[]{
                btnDashboard,
                btnAtencion,
                btnAlmacen,
                btnFinanzas,
                btnEmpleados
        }) {
            if (boton != null) {
                boton.getStyleClass().remove("nav-active");
            }
        }

        if (resource.contains("dashboard")) {
            btnDashboard.getStyleClass().add("nav-active");

        } else if (resource.contains("atencion")) {
            btnAtencion.getStyleClass().add("nav-active");

        } else if (resource.contains("almacen")) {
            btnAlmacen.getStyleClass().add("nav-active");

        } else if (resource.contains("finanzas")) {
            btnFinanzas.getStyleClass().add("nav-active");

        } else if (resource.contains("empleados") && btnEmpleados != null) {
            btnEmpleados.getStyleClass().add("nav-active");
        }
    }

    @FXML
    private void dashboard() {
        showContent("/views/modulos/dashboard.fxml");
    }

    @FXML
    private void atencion() {
        showContent("/views/modulos/atencion.fxml");
    }

    @FXML
    private void almacen() {
        showContent("/views/modulos/almacen.fxml");
    }

    @FXML
    private void finanzas() {
        showContent("/views/modulos/finanzas.fxml");
    }

    @FXML
    private void empleados() {
        Usuario usuario = sesionManager.getUsuarioActual();

        if (usuario != null
                && usuario.getEmpleado() != null
                && usuario.getEmpleado().getCargo() == Cargo.ADMINISTRADOR) {

            showContent("/views/modulos/empleados.fxml");
        }
    }

    @FXML
    private void notificaciones() {
        DialogManager.show("/views/notificaciones.fxml", null);
    }

    @FXML
    private void perfil() {
        DialogManager.show("/views/perfil.fxml", null);
    }

    @FXML
    private void minimizar() {
        Navigator.stage().setIconified(true);
    }

    @FXML
    private void maximizar() {
        Stage stage = Navigator.stage();
        stage.setMaximized(!stage.isMaximized());
    }

    @FXML
    private void cerrar() {
        Navigator.stage().close();
    }
}
