package com.gatrix.sistemaGatrix.util.shortcuts;

import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;

public final class ShortcutUtils {

    private ShortcutUtils() {}

    public static void configurarAtajosDialogo(Stage stage, Runnable onConfirmar, Runnable onCancelar) {
        if (stage == null) return;

        javafx.event.EventHandler<KeyEvent> handler = event -> {
            switch (event.getCode()) {
                case ENTER -> {
                    if (!(event.getTarget() instanceof TextArea) && onConfirmar != null) {
                        onConfirmar.run();
                        event.consume();
                    }
                }
                case ESCAPE -> {
                    if (onCancelar != null) {
                        onCancelar.run();
                        event.consume();
                    }
                }
                default -> { }
            }
        };

        if (stage.getScene() != null) {
            stage.getScene().addEventHandler(KeyEvent.KEY_PRESSED, handler);
        } else {
            javafx.beans.value.ChangeListener<Scene> sceneListener = new javafx.beans.value.ChangeListener<>() {
                @Override
                public void changed(javafx.beans.value.ObservableValue<? extends Scene> obs,
                                    Scene oldScene, Scene newScene) {
                    if (newScene != null) {
                        newScene.addEventHandler(KeyEvent.KEY_PRESSED, handler);
                        stage.sceneProperty().removeListener(this);
                    }
                }
            };
            stage.sceneProperty().addListener(sceneListener);
            stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN,
                    e -> stage.sceneProperty().removeListener(sceneListener));
        }

        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, e -> {
            if (stage.getScene() != null) {
                stage.getScene().removeEventHandler(KeyEvent.KEY_PRESSED, handler);
            }
        });
    }

    public static void onEnter(Scene scene, Runnable accion) {
        if (scene == null || accion == null) return;
        scene.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                if (!(event.getTarget() instanceof TextArea)) {
                    accion.run();
                    event.consume();
                }
            }
        });
    }
}