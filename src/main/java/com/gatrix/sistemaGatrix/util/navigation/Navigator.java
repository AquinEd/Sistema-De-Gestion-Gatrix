package com.gatrix.sistemaGatrix.util.navigation;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.WindowUtil;

import com.gatrix.sistemaGatrix.util.style.StyleManager;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.controller.global.SplashController;

import com.gatrix.sistemaGatrix.controller.global.ShellController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.stage.Screen;
import javafx.event.Event;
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
    private static boolean confirmandoCierre;
    private static boolean saliendo;
    private static boolean cerrandoSesion;
    private static SplashController splash;

    @Getter @Setter
    private static ApplicationContext applicationContext;

    private Navigator() {}

    public static void init(Stage primaryStage) {
        cerrandoSesion = false;
        splash = null;
        stage = primaryStage;
        WindowUtil.configureApplicationIcon(stage);
        confirmandoCierre = false;
        saliendo = false;
        stage.setOnCloseRequest(event -> {
            event.consume();
            confirmarSalida();
        });
        stage.setOnHidden(event -> {
            versionVista++;
            shell = null;
            cerrandoSesion = false;
            splash = null;
        });
    }

    public static Stage stage() {
        return stage;
    }

    public static void showLogin(){
        cerrandoSesion = false;
        splash = null;
        versionVista++;
        shell = null;
        cerrarHijas();
        if (stage.getScene() != null) stage.getScene().setRoot(new StackPane());
        var pantallas = Screen.getScreensForRectangle(stage.getX(), stage.getY(), Math.max(1, stage.getWidth()), Math.max(1, stage.getHeight()));
        var bounds = (pantallas.isEmpty() ? Screen.getPrimary() : pantallas.getFirst()).getVisualBounds();
        stage.setFullScreen(false);
        stage.setMaximized(false);
        stage.setIconified(false);
        stage.setResizable(false);
        stage.setMinWidth(Math.min(960, bounds.getWidth()));
        stage.setMinHeight(Math.min(620, bounds.getHeight()));
        double width = Math.min(1080, bounds.getWidth());
        double height = Math.min(680, bounds.getHeight());
        setScene("/views/global/login.fxml", width, height, SceneStyle.LOGIN);
        stage.setWidth(width);
        stage.setHeight(height);
        stage.setX(bounds.getMinX() + (bounds.getWidth() - width) / 2);
        stage.setY(bounds.getMinY() + (bounds.getHeight() - height) / 2);
        stage.getScene().lookup("#txtUsuario").requestFocus();
    }

    private static void cerrarHijas() {
        for (Window ventana : List.copyOf(Window.getWindows()).reversed()) {
            if (ventana instanceof Stage hija && perteneceA(hija, stage)) hija.close();
        }
    }

    public static void solicitarSalida() {
        Event.fireEvent(stage, new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST));
    }

    private static void confirmarSalida() {
        if (confirmandoCierre || saliendo || !stage.isShowing()) return;
        if (escrituraPendiente()) return;
        confirmandoCierre = true;
        long version = versionVista;
        SplashController splashActual = splash;
        if (splashActual != null) splashActual.pausar();
        try {
            if (!applicationContext.getBean(AlertManager.class).confirmar(stage, "Salir de la aplicación",
                    "¿Deseas salir de la aplicación? Revisa que hayas guardado los datos de los formularios abiertos.")) return;
            if (version != versionVista || !stage.isShowing()) return;
            saliendo = true;
            cerrandoSesion = false;
            cerrarHijas();
            var sesion = applicationContext.getBeanProvider(SesionManager.class).getIfAvailable();
            if (sesion != null) sesion.cerrarSesion();
            stage.close();
        } finally {
            confirmandoCierre = false;
            if (!saliendo && splashActual != null && splashActual == splash) splashActual.reanudar();
        }
    }

    /** Logout voluntario. La invalidación obligatoria conserva el camino directo showLogin de 3B. */
    public static void solicitarLogout(Window owner) {
        if (confirmandoCierre || cerrandoSesion || saliendo || bloqueaCargas() || !stage.isShowing()) return;
        if (escrituraPendiente()) return;
        var sesion = applicationContext.getBean(SesionManager.class);
        var usuario = sesion.getUsuarioActual();
        if (usuario == null) return;
        long version = versionVista;
        confirmandoCierre = true;
        try {
            applicationContext.getBean(AccesoService.class).cargoVigente();
            if (!applicationContext.getBean(AlertManager.class).confirmar(owner, "Cerrar sesión",
                    "¿Deseas cerrar sesión? Revisa que hayas guardado los datos de los formularios abiertos.")) return;
            if (version != versionVista || usuario != sesion.getUsuarioActual() || !stage.isShowing()) return;
            cerrandoSesion = true;
            versionVista++;
            shell = null;
            sesion.cerrarSesion();
            cerrarHijas();
            try {
                showSplash(SplashController.Destino.LOGIN);
            } catch (RuntimeException e) {
                showLogin(); // La sesión ya está cerrada; no dejar Shell utilizable si falla Splash.
                throw e;
            }
        } catch (RuntimeException e) {
            if (!tratarAutorizacion(e)) throw e;
        } finally { confirmandoCierre = false; }
    }

    private static boolean perteneceA(Stage hija, Stage principal) {
        for (Window owner = hija.getOwner(); owner != null; owner = owner instanceof Stage s ? s.getOwner() : null) {
            if (owner == principal) return true;
        }
        return false;
    }

    private static boolean escrituraPendiente() {
        if (!hayEscriturasPendientes()) return false;
        confirmandoCierre = true;
        try {
            applicationContext.getBean(AlertManager.class).advertencia(stage, "Operación en curso",
                    "Espera la confirmación del guardado o de la exportación antes de salir o cerrar sesión.");
        } finally { confirmandoCierre = false; }
        return true;
    }

    public static boolean hayEscriturasPendientes() {
        if (applicationContext == null) return false;
        var executor = applicationContext.getBeanProvider(FxExecutor.class).getIfAvailable();
        return executor != null && executor.hasWrites();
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
        if (cerrandoSesion || saliendo) return true;
        var manejador = autorizacionUi();
        return manejador != null && manejador.bloqueaCargas();
    }

    public static long versionVista() { return versionVista; }

    public static void proteger(Scene scene) {
        var manejador = autorizacionUi();
        if (manejador != null) manejador.proteger(scene);
    }

    public static void showSplash(){
        if (bloqueaCargas()) return;
        showSplash(SplashController.Destino.SHELL);
    }

    private static void showSplash(SplashController.Destino destino) {
        FXMLLoader loader = setScene(
                "/views/global/splash.fxml",
                Math.max(stage.getWidth(),1080),
                Math.max(stage.getHeight(),680),
                SceneStyle.SPLASH
        );
        splash = loader.getController();
        splash.iniciar(destino);
    }

    public static boolean showShell(String initial){
        return showShell(initial, null);
    }

    private static boolean showShell(String initial, Integer id){
        if (bloqueaCargas()) return false;
        long version = versionVista;
        try{
            FXMLLoader loader = new FXMLLoader(Navigator.class.getResource("/views/global/shell.fxml"));

            if (applicationContext != null) {
                loader.setControllerFactory(applicationContext::getBean);
            }

            Parent root = loader.load();
            ShellController nuevaShell = loader.getController();
            if (!nuevaShell.showContent(initial, id)) return false;
            if (version != versionVista || bloqueaCargas()) return false;

            Scene scene = new Scene(root, Math.max(stage.getWidth(),1080), Math.max(stage.getHeight(),680));
            StyleManager.applyModules(scene);
            proteger(scene);
            stage.setResizable(true);
            stage.setScene(scene);
            splash = null;
            shell = nuevaShell;
            return true;
        } catch (Exception e) {
            if (tratarAutorizacion(e)) return false;
            ErroresSeguros.registrar("No se pudo cargar shell.fxml", e);
            applicationContext.getBean(AlertManager.class).error(stage, "No se pudo abrir la ventana",
                    "Ocurrió un problema al abrir la ventana principal. Inténtalo de nuevo.");
            return false;
        }
    }

    /** true únicamente cuando el destino se cargó y se convirtió en el contenido visible. */
    public static boolean showModule(String fxml){
        return showModule(fxml, null);
    }

    public static boolean showModule(String fxml, Integer id){
        if (bloqueaCargas()) return false;
        return shell == null ? showShell(fxml, id) : shell.showContent(fxml, id);
    }

    public static void actualizarIndicadorAvisos() {
        if (shell != null && !bloqueaCargas()) shell.actualizarIndicador();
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

    private static FXMLLoader setScene(String resource,double w,double h,SceneStyle sceneStyle){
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
            return loader;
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
