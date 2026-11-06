package com.gatrix.sistemaGatrix.util.navigation;

import com.gatrix.sistemaGatrix.util.style.StyleManager;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;

import com.gatrix.sistemaGatrix.controller.global.ShellController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.scene.layout.StackPane;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;

@Slf4j
public final class Navigator {
    private static Stage stage;
    private static ShellController shell;
    private static long versionVista;

    @Getter @Setter
    private static ApplicationContext applicationContext;

    private Navigator() {}

    public static void init(Stage primaryStage) {
        stage = primaryStage;
    }

    public static Stage stage() {
        return stage;
    }

    public static void showLogin(){
        versionVista++;
        shell = null;
        for (Window ventana : List.copyOf(Window.getWindows()).reversed()) {
            if (ventana instanceof Stage hija && perteneceA(hija, stage)) hija.close();
        }
        if (stage.getScene() != null) stage.getScene().setRoot(new StackPane());
        setScene("/views/global/login.fxml", 1080, 680, SceneStyle.LOGIN);
    }

    private static boolean perteneceA(Stage hija, Stage principal) {
        for (Window owner = hija.getOwner(); owner != null; owner = owner instanceof Stage s ? s.getOwner() : null) {
            if (owner == principal) return true;
        }
        return false;
    }

    private static AutorizacionUi autorizacionUi() {
        return applicationContext == null ? null : applicationContext.getBeanProvider(AutorizacionUi.class).getIfAvailable();
    }

    public static boolean tratarAutorizacion(Throwable error) {
        if (!AutorizacionUi.esAutorizacion(error)) return false;
        var manejador = autorizacionUi();
        return manejador != null && manejador.manejar(error);
    }

    public static boolean bloqueaCargas() {
        var manejador = autorizacionUi();
        return manejador != null && manejador.bloqueaCargas();
    }

    public static long versionVista() { return versionVista; }

    public static void proteger(Scene scene) {
        var manejador = autorizacionUi();
        if (manejador != null) manejador.proteger(scene);
    }

    public static void showSplash(){
        setScene(
                "/views/global/splash.fxml",
                Math.max(stage.getWidth(),1080),
                Math.max(stage.getHeight(),680),
                SceneStyle.SPLASH
        );
    }

    public static boolean showShell(String initial){
        if (bloqueaCargas()) return false;
        long version = versionVista;
        try{
            FXMLLoader loader = new FXMLLoader(Navigator.class.getResource("/views/global/shell.fxml"));

            if (applicationContext != null) {
                loader.setControllerFactory(applicationContext::getBean);
            }

            Parent root = loader.load();
            ShellController nuevaShell = loader.getController();
            if (!nuevaShell.setInitialView(initial)) return false;
            if (version != versionVista || bloqueaCargas()) return false;

            Scene scene = new Scene(root, Math.max(stage.getWidth(),1080), Math.max(stage.getHeight(),680));
            StyleManager.applyModules(scene);
            proteger(scene);
            stage.setScene(scene);
            shell = nuevaShell;
            return true;
        } catch (Exception e) {
            if (tratarAutorizacion(e)) return false;
            log.error("No se pudo cargar shell.fxml", e);
            applicationContext.getBean(AlertManager.class).error(stage, "No se pudo abrir la ventana",
                    "Ocurrió un problema al abrir la ventana principal. Inténtalo de nuevo.");
            return false;
        }
    }

    /** true únicamente cuando el destino se cargó y se convirtió en el contenido visible. */
    public static boolean showModule(String fxml){
        if (bloqueaCargas()) return false;
        return shell == null ? showShell(fxml) : shell.showContent(fxml);
    }

    public static Parent load(String resource){
        try{
            FXMLLoader loader = new FXMLLoader(Navigator.class.getResource(resource));

            if (applicationContext != null) {
                loader.setControllerFactory(applicationContext::getBean);
            }

            return loader.load();
        } catch (Exception e) {
            if (tratarAutorizacion(e)) return null;
            throw new RuntimeException("No se pudo cargar "+ resource,e);
        }
    }

    private static void setScene(String resource,double w,double h,SceneStyle sceneStyle){
        try{
            FXMLLoader loader=new FXMLLoader(Navigator.class.getResource(resource));

            if (applicationContext != null) {
                loader.setControllerFactory(applicationContext::getBean);
            }

            Parent root = loader.load();
            Scene scene = new Scene(root,w,h);

            if (sceneStyle == SceneStyle.LOGIN) {
                StyleManager.applyLogin(scene);
            } else if (sceneStyle == SceneStyle.SPLASH) {
                StyleManager.applySplash(scene);
            } else {
                StyleManager.applyModules(scene);
            }

            stage.setScene(scene);
            proteger(scene);
        } catch (Exception e) {
            throw new RuntimeException("No se pudo cargar "+ resource,e);
        }
    }

    private enum SceneStyle {
        LOGIN,
        SPLASH,
        MODULES
    }
}
