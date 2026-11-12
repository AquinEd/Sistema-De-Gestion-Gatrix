package com.gatrix.sistemaGatrix.controller.global;

import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import javafx.animation.*;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.shape.Circle;
import javafx.util.Duration;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class SplashController {
    public enum Destino { SHELL, LOGIN }

    @FXML private Node logoWrap, textos;
    @FXML private Circle ring1, ring2;
    @FXML private Label titulo, subtitulo;
    private ParallelTransition animacion;
    private boolean descartado;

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

        ParallelTransition all = new ParallelTransition(lf,ls,r1,rf1,r2,rf2);
        animacion = new ParallelTransition(all, new SequentialTransition(d, tf),
                new PauseTransition(Duration.millis(1800)));
        WindowUtil.onDiscard(logoWrap, () -> {
            descartado = true;
            animacion.stop();
            animacion.setOnFinished(null);
        });
    }

    /** El cargador configura el destino antes de iniciar; una vista descartada no puede reutilizarse. */
    public void iniciar(Destino destino) {
        if (descartado || animacion.getStatus() != Animation.Status.STOPPED) return;
        boolean cerrando = destino == Destino.LOGIN;
        titulo.setText(cerrando ? "Cerrando sesión..." : "Entrando al sistema");
        subtitulo.setText(cerrando ? "Hasta pronto" : "Preparando Gatrix...");
        animacion.setRate(cerrando ? 2.25 : 1); // Logout: 800 ms. Login conserva sus 1800 ms.
        long version = Navigator.versionVista();
        animacion.setOnFinished(e -> {
            if (descartado || version != Navigator.versionVista() || !Navigator.stage().isShowing()) return;
            if (cerrando) Navigator.showLogin();
            else Navigator.showShell("/views/modulos/dashboard.fxml");
        });
        animacion.play();
    }

    public void pausar() { if (!descartado) animacion.pause(); }
    public void reanudar() { if (!descartado && animacion.getStatus() == Animation.Status.PAUSED) animacion.play(); }
}
