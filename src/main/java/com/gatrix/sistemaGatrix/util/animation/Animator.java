package com.gatrix.sistemaGatrix.util.animation;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.util.Duration;

public final class Animator {
    private static final Object SHAKE = new Object();
    private Animator() {}

    public static void pageIn(Node node) {
        node.setOpacity(0);
        node.setTranslateY(12);

        FadeTransition fade = new FadeTransition(Duration.millis(320), node);
        fade.setToValue(1);

        TranslateTransition move = new TranslateTransition(Duration.millis(320), node);
        move.setToY(0);

        new ParallelTransition(fade, move).play();
    }

    public static void overlayIn(Node node) {
        node.setOpacity(0);
        FadeTransition fade = new FadeTransition(Duration.millis(160), node);
        fade.setToValue(1);
        fade.play();
    }

    public static void pop(Node node) {
        node.setOpacity(0);
        node.setScaleX(.965);
        node.setScaleY(.965);
        node.setTranslateY(10);

        FadeTransition fade = new FadeTransition(Duration.millis(210), node);
        fade.setToValue(1);

        ScaleTransition scale = new ScaleTransition(Duration.millis(210), node);
        scale.setToX(1);
        scale.setToY(1);

        TranslateTransition move = new TranslateTransition(Duration.millis(210), node);
        move.setToY(0);

        new ParallelTransition(fade, scale, move).play();
    }

    public static void shake(Node node) {
        stopShake(node);
        TranslateTransition t = new TranslateTransition(Duration.millis(55), node);
        t.setFromX(-5);
        t.setToX(5);
        t.setAutoReverse(true);
        t.setCycleCount(4);
        node.getProperties().put(SHAKE, t);
        t.setOnFinished(e -> stopShake(node));
        t.play();
    }

    public static void stopShake(Node node) {
        if (node.getProperties().remove(SHAKE) instanceof TranslateTransition anterior) anterior.stop();
        node.setTranslateX(0);
    }

}
