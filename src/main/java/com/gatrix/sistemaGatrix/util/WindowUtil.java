package com.gatrix.sistemaGatrix.util;

import javafx.scene.Node;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import javafx.beans.value.ChangeListener;
import javafx.scene.Scene;
import javafx.stage.Window;

public final class WindowUtil {
    private WindowUtil() {}

    /** Recursos del classpath: también funciona dentro del JAR. No configura el launcher nativo. */
    public static void configureApplicationIcon(Stage stage) {
        if (!stage.getIcons().isEmpty()) return;
        var logo = java.util.Objects.requireNonNull(WindowUtil.class.getResource("/images/negocio/logo.jpeg"),
                "No se encontró el logo oficial de Gatrix");
        for (int size : new int[]{16, 32, 48, 64, 128, 256}) {
            stage.getIcons().add(new javafx.scene.image.Image(logo.toExternalForm(), size, size, true, true));
        }
    }

    public static void makeDraggable(Node bar, Stage stage){
        final double[] offset=new double[2];
        bar.setOnMousePressed(e->{
            offset[0]=e.getSceneX();
            offset[1]=e.getSceneY();
        });

        bar.setOnMouseDragged(e->{
            if(!stage.isMaximized()) {
                stage.setX(e.getScreenX()-offset[0]);
                stage.setY(e.getScreenY()-offset[1]);
            }});

        bar.setOnMouseClicked(e->{
            if(e.getClickCount()==2 && stage.isResizable()) stage.setMaximized(!stage.isMaximized());
        });
    }

    /** Libera una vista al salir de su Scene o al ocultar su ventana, una sola vez. */
    public static void onDiscard(Node node, Runnable cleanup) {
        if (node.getScene() != null) {
            new ViewCleanup(node, node.getScene(), cleanup).attach();
            return;
        }
        node.sceneProperty().addListener(new ChangeListener<Scene>() {
            @Override public void changed(javafx.beans.value.ObservableValue<? extends Scene> obs, Scene old, Scene scene) {
                if (scene == null) return;
                node.sceneProperty().removeListener(this);
                new ViewCleanup(node, scene, cleanup).attach();
            }
        });
    }

    private static final class ViewCleanup {
        private final Node node;
        private final Scene scene;
        private final Runnable cleanup;
        private boolean disposed;
        private Window window;
        private final javafx.event.EventHandler<WindowEvent> hidden = e -> dispose();
        private final ChangeListener<Window> changed = (obs, old, current) -> {
            if (old != null) dispose(); else observe(current);
        };
        private final ChangeListener<Scene> detached = (obs, old, current) -> dispose();
        private ViewCleanup(Node node, Scene scene, Runnable cleanup) { this.node = node; this.scene = scene; this.cleanup = cleanup; }
        private void attach() {
            node.sceneProperty().addListener(detached);
            scene.windowProperty().addListener(changed);
            observe(scene.getWindow());
        }
        private void observe(Window current) {
            window = current;
            if (window != null) window.addEventHandler(WindowEvent.WINDOW_HIDDEN, hidden);
        }
        private void dispose() {
            if (disposed) return;
            disposed = true;
            node.sceneProperty().removeListener(detached);
            scene.windowProperty().removeListener(changed);
            if (window != null) window.removeEventHandler(WindowEvent.WINDOW_HIDDEN, hidden);
            cleanup.run();
        }
    }
}
