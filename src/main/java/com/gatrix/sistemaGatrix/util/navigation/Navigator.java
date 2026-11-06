package com.gatrix.sistemaGatrix.util.navigation;

import com.gatrix.sistemaGatrix.util.style.StyleManager;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;

import com.gatrix.sistemaGatrix.controller.global.ShellController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;

@Slf4j
public final class Navigator {
    private static Stage stage;
    private static ShellController shell;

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
        setScene("/views/global/login.fxml", 1080, 680, SceneStyle.LOGIN);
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
        try{
            FXMLLoader loader = new FXMLLoader(Navigator.class.getResource("/views/global/shell.fxml"));

            if (applicationContext != null) {
                loader.setControllerFactory(applicationContext::getBean);
            }

            Parent root = loader.load();
            ShellController nuevaShell = loader.getController();
            if (!nuevaShell.setInitialView(initial)) return false;

            Scene scene = new Scene(root, Math.max(stage.getWidth(),1080), Math.max(stage.getHeight(),680));
            StyleManager.applyModules(scene);
            stage.setScene(scene);
            shell = nuevaShell;
            return true;
        } catch (Exception e) {
            log.error("No se pudo cargar shell.fxml", e);
            applicationContext.getBean(AlertManager.class).error(stage, "No se pudo abrir la ventana",
                    "Ocurrió un problema al abrir la ventana principal. Inténtalo de nuevo.");
            return false;
        }
    }

    /** true únicamente cuando el destino se cargó y se convirtió en el contenido visible. */
    public static boolean showModule(String fxml){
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
