package com.gatrix.sistemaGatrix.util.shortcuts;

import javafx.beans.value.ChangeListener;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;

/** Atajos locales. Instalar y cerrar únicamente en el JavaFX Application Thread. */
public final class ShortcutUtils {
    private static final Object DIALOGO = new Object();
    private static final Object ESCENA = new Object();

    private ShortcutUtils() {}

    @FunctionalInterface
    public interface Registro extends AutoCloseable {
        /** Desinstala solo este registro; llamadas repetidas no tienen efecto. */
        @Override void close();
    }

    /** Un registro vigente por ventana; reinstalar sustituye el anterior. */
    public static Registro configurarAtajosDialogo(Stage stage, Runnable onConfirmar, Runnable onCancelar) {
        if (stage == null) return () -> {};
        if (stage.getProperties().get(DIALOGO) instanceof Registro anterior) anterior.close();
        var registro = new AtajosDialogo(stage, onConfirmar, onCancelar);
        stage.getProperties().put(DIALOGO, registro);
        registro.instalar();
        return registro;
    }

    /** Un registro vigente por escena. El propietario debe cerrarlo al abandonar su vista. */
    public static Registro onEnter(Scene scene, Runnable accion) {
        if (scene == null || accion == null) return () -> {};
        return new AtajosEscena(scene, accion, null);
    }

    private static final class AtajosDialogo implements Registro {
        private final Stage stage;
        private final Runnable confirmar;
        private final Runnable cancelar;
        private final ChangeListener<Scene> cambioEscena = (obs, anterior, nueva) -> trasladar(nueva);
        private final EventHandler<WindowEvent> ocultar = e -> close();
        private Registro teclas;
        private boolean cerrado;

        private AtajosDialogo(Stage stage, Runnable confirmar, Runnable cancelar) {
            this.stage = stage;
            this.confirmar = confirmar;
            this.cancelar = cancelar;
        }

        private void instalar() {
            stage.sceneProperty().addListener(cambioEscena);
            stage.addEventHandler(WindowEvent.WINDOW_HIDDEN, ocultar);
            trasladar(stage.getScene());
        }

        private void trasladar(Scene scene) {
            if (teclas != null) teclas.close();
            teclas = scene == null ? null : new AtajosEscena(scene, confirmar, cancelar);
        }

        @Override public void close() {
            if (cerrado) return;
            cerrado = true;
            if (teclas != null) teclas.close();
            stage.sceneProperty().removeListener(cambioEscena);
            stage.removeEventHandler(WindowEvent.WINDOW_HIDDEN, ocultar);
            if (stage.getProperties().get(DIALOGO) == this) stage.getProperties().remove(DIALOGO);
        }
    }

    private static final class AtajosEscena implements Registro {
        private final Scene scene;
        private final EventHandler<KeyEvent> handler;
        private final ChangeListener<Window> cambioVentana = (obs, anterior, nueva) -> {
            if (anterior != null) close();
            else observarVentana(nueva);
        };
        private final EventHandler<WindowEvent> ocultar = e -> close();
        private Window window;
        private boolean cerrado;

        private AtajosEscena(Scene scene, Runnable confirmar, Runnable cancelar) {
            this.scene = scene;
            // Estos dos métodos comparten Enter: en una escena solo permanece el último registro.
            if (scene.getProperties().get(ESCENA) instanceof Registro anterior) anterior.close();
            handler = event -> {
                if (cerrado || event.isConsumed()) return;
                Window actual = scene.getWindow();
                if (actual != null && (!actual.isShowing() || actual.getScene() != scene)) return;
                if (event.getTarget() instanceof Node node && node.getScene() != scene) return;
                Runnable accion = switch (event.getCode()) {
                    case ENTER -> event.getTarget() instanceof TextArea ? null : confirmar;
                    case ESCAPE -> cancelar;
                    default -> null;
                };
                if (accion != null) {
                    event.consume();
                    accion.run();
                }
            };
            scene.getProperties().put(ESCENA, this);
            scene.addEventHandler(KeyEvent.KEY_PRESSED, handler);
            scene.windowProperty().addListener(cambioVentana);
            observarVentana(scene.getWindow());
        }

        private void observarVentana(Window nueva) {
            window = nueva;
            if (window != null) window.addEventHandler(WindowEvent.WINDOW_HIDDEN, ocultar);
        }

        @Override public void close() {
            if (cerrado) return;
            cerrado = true;
            scene.removeEventHandler(KeyEvent.KEY_PRESSED, handler);
            scene.windowProperty().removeListener(cambioVentana);
            if (window != null) window.removeEventHandler(WindowEvent.WINDOW_HIDDEN, ocultar);
            if (scene.getProperties().get(ESCENA) == this) scene.getProperties().remove(ESCENA);
        }
    }
}
