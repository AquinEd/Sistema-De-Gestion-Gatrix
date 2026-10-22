package com.gatrix.sistemaGatrix.util;

import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;

public final class ShortcutUtils {

    private ShortcutUtils() {}

    public static void configurarAtajosDialogo(Stage stage, Runnable onConfirmar, Runnable onCancelar) {
        if (stage == null) return;

        if (stage.getScene() != null) {
            vincularEventos(stage.getScene(), onConfirmar, onCancelar);
        } else {
            stage.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene != null) {
                    vincularEventos(newScene, onConfirmar, onCancelar);
                }
            });
        }
    }

    private static void vincularEventos(Scene scene, Runnable onConfirmar, Runnable onCancelar) {
        scene.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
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
                default -> {}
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