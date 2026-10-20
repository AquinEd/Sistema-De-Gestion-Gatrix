package com.gatrix.sistemaGatrix.controller.nuevos;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.Animator;
import com.gatrix.sistemaGatrix.util.DialogManager;
import com.gatrix.sistemaGatrix.util.Navigator;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ShellController {

    private final SesionManager sesionManager;

    @FXML private StackPane contentHost;
    @FXML private HBox titleBar;
    @FXML private Button btnDashboard,btnAtencion,btnAlmacen,btnFinanzas, btnUsuario;


    @FXML public void initialize(){
        javafx.application.Platform.runLater(()-> WindowUtil.makeDraggable(titleBar, Navigator.stage()));
        cargarDatosUsuarioSesion();
    }

    private void cargarDatosUsuarioSesion() {
        if (sesionManager != null && sesionManager.getUsuarioActual() != null) {
            Usuario usuario = sesionManager.getUsuarioActual();

            if (usuario.getEmpleado() != null) {
                String nombresYApellidos = usuario.getEmpleado().getNombres() + " " + usuario.getEmpleado().getApellidos();

                if (btnUsuario != null) {
                    btnUsuario.setText(nombresYApellidos);
                }
            }
        }
    }

    public void setInitialView(String resource){
        showContent(resource);
    }

    public void showContent(String resource){
        try{
            FXMLLoader l = new FXMLLoader(getClass().getResource(resource));
            l.setControllerFactory(Navigator.getApplicationContext()::getBean);

            Parent p = l.load();
            contentHost.getChildren().setAll(p);
            mark(resource);
            Animator.pageIn(p);
        } catch (Exception e) {
            throw new RuntimeException("No se pudo cargar módulo "+ resource,e);
        }
    }

    private void mark(String r){
        for (Button b : new Button[]{btnDashboard,btnAtencion,btnAlmacen,btnFinanzas}) {
            b.getStyleClass().remove("nav-active");
        }

        if (r.contains("dashboard")) btnDashboard.getStyleClass().add("nav-active");
        else if(r.contains("atencion"))btnAtencion.getStyleClass().add("nav-active");
        else if(r.contains("almacen"))btnAlmacen.getStyleClass().add("nav-active");
        else if(r.contains("finanzas"))btnFinanzas.getStyleClass().add("nav-active");
    }

    @FXML private void dashboard(){
        showContent("/views/nuevas/modulos/dashboard.fxml");
    }
    @FXML private void atencion(){
        showContent("/views/nuevas/modulos/atencion.fxml");
    }
    @FXML private void almacen(){
        showContent("/views/nuevas/modulos/almacen.fxml");
    }
    @FXML private void finanzas(){
        showContent("/views/nuevas/modulos/finanzas.fxml");
    }
    @FXML private void notificaciones(){
        DialogManager.show("/views/nuevas/notificaciones.fxml",null);
    }
    @FXML private void perfil(){
        DialogManager.show("/views/nuevas/perfil.fxml",null);
    }
    @FXML private void minimizar(){
        Navigator.stage().setIconified(true);
    }
    @FXML private void maximizar(){
        Stage s = Navigator.stage();
        s.setMaximized(!s.isMaximized());
    }
    @FXML private void cerrar(){
        Navigator.stage().close();
    }
}
