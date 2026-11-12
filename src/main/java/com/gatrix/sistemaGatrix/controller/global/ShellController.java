
package com.gatrix.sistemaGatrix.controller.global;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
@Slf4j
public class ShellController {

    private final SesionManager sesionManager;
    private final AccesoService accesoService;
    private final AlertManager alertManager;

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

        Cargo cargo = usuario == null || usuario.getEmpleado() == null
                || !Boolean.TRUE.equals(usuario.getActivo())
                || !Boolean.TRUE.equals(usuario.getEmpleado().getActivo())
                ? null : usuario.getEmpleado().getCargo();

        configurarVisibilidad(btnDashboard, cargo != null);
        configurarVisibilidad(btnAtencion, cargo == Cargo.ADMINISTRADOR || cargo == Cargo.RECEPCIONISTA);
        configurarVisibilidad(btnFinanzas, cargo == Cargo.ADMINISTRADOR || cargo == Cargo.RECEPCIONISTA);
        configurarVisibilidad(btnAlmacen, cargo == Cargo.ADMINISTRADOR || cargo == Cargo.OPERARIO);
        configurarVisibilidad(btnEmpleados, cargo == Cargo.ADMINISTRADOR);

        if (usuario != null && usuario.getEmpleado() != null) {
            String nombresYApellidos =
                    usuario.getEmpleado().getNombres() + " "
                            + usuario.getEmpleado().getApellidos();

            if (btnUsuario != null) {
                btnUsuario.setText(nombresYApellidos);
            }
        }
    }

    private void configurarVisibilidad(Button boton, boolean permitido) {
        if (boton != null) {
            boton.setVisible(permitido);
            boton.setManaged(permitido);
        }
    }

    public boolean setInitialView(String resource) {
        return showContent(resource);
    }

    public boolean showContent(String resource) {
        if (Navigator.bloqueaCargas()) return false;
        long version = Navigator.versionVista();
        try {
            // Autorizar antes de cargar/inicializar el destino o alterar la vista actual.
            accesoService.verificarAccesoModulo(resource);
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
            if (version != Navigator.versionVista() || Navigator.bloqueaCargas()) return false;

            contentHost.getChildren().setAll(contenido);

            mark(resource);
            Animator.pageIn(contenido);
            return true;

        } catch (AccesoDenegadoException e) {
            if (Navigator.tratarAutorizacion(e)) return false;
            alertManager.advertencia(Navigator.stage(), "Acceso restringido", e.getMessage());
        } catch (Exception e) {
            if (Navigator.tratarAutorizacion(e)) return false;
            log.error("No se pudo cargar módulo {}", resource, e);
            alertManager.error(Navigator.stage(), "No se pudo abrir el módulo",
                    "Ocurrió un problema al abrir el módulo. Inténtalo de nuevo.");
        }
        return false;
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
        showContent("/views/modulos/empleados.fxml");
    }

    @FXML
    private void notificaciones() {
        DialogManager.show("/views/dialogos/notificaciones.fxml", null);
    }

    @FXML
    private void perfil() {
        DialogManager.show("/views/usuario/perfil.fxml", null);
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
        Navigator.solicitarSalida();
    }
}
