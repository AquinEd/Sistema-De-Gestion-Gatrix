package com.gatrix.sistemaGatrix.controller.global;

import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.animation.*;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.shape.Circle;
import javafx.util.Duration;
import org.springframework.stereotype.Component;

@Component
public class SplashController {
    @FXML private Node logoWrap, textos;
    @FXML private Circle ring1, ring2;

    @FXML public void initialize(){
        logoWrap.setScaleX(.2);
        logoWrap.setScaleY(.2);
        logoWrap.setOpacity(0);
        textos.setOpacity(0);

        FadeTransition lf = new FadeTransition(Duration.millis(300),logoWrap);
        lf.setToValue(1);

        ScaleTransition ls = new ScaleTransition(Duration.millis(600),logoWrap);
        ls.setToX(1);
        ls.setToY(1);

        ScaleTransition r1 = new ScaleTransition(Duration.millis(900),ring1);
        r1.setFromX(.3);
        r1.setFromY(.3);
        r1.setToX(1.7);
        r1.setToY(1.7);

        FadeTransition rf1 = new FadeTransition(Duration.millis(900),ring1);
        rf1.setFromValue(.7);
        rf1.setToValue(0);

        ScaleTransition r2 = new ScaleTransition(Duration.millis(950),ring2);
        r2.setFromX(.3);
        r2.setFromY(.3);
        r2.setToX(1.9);
        r2.setToY(1.9);

        FadeTransition rf2 = new FadeTransition(Duration.millis(950),ring2);
        rf2.setFromValue(.5);
        rf2.setToValue(0);

        PauseTransition d = new PauseTransition(Duration.millis(350));

        FadeTransition tf = new FadeTransition(Duration.millis(300),textos);
        tf.setToValue(1);

        d.setOnFinished(e -> tf.play());

        ParallelTransition all = new ParallelTransition(lf,ls,r1,rf1,r2,rf2);
        all.play();
        d.play();

        PauseTransition end = new PauseTransition(Duration.millis(1800));
        end.setOnFinished(
                e -> Navigator.showShell("/views/modulos/dashboard.fxml"));
        end.play();
    }
}
