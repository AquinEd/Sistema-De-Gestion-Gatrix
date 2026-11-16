package com.gatrix.sistemaGatrix.util.dialog;

import com.gatrix.sistemaGatrix.util.animation.Animator;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.style.StyleManager;

import java.util.function.Consumer;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import lombok.Setter;
import org.springframework.context.ApplicationContext;

public final class DialogManager {
    private DialogManager() {}

    @Setter
    private static ApplicationContext applicationContext;

    public static <T> T show(String resource, Consumer<T> configure) {
        if (Navigator.bloqueaCargas()) return null;
        long version = Navigator.versionVista();
        Stage dialog = null;
        try {
            FXMLLoader loader = new FXMLLoader(DialogManager.class.getResource(resource));

            if (applicationContext != null) {
                loader.setControllerFactory(applicationContext::getBean);
            }

            Parent root = loader.load();
            if (version != Navigator.versionVista() || Navigator.bloqueaCargas()) return null;
            T controller = loader.getController();

            Stage owner = Navigator.stage();
            dialog = new Stage(StageStyle.TRANSPARENT);
            com.gatrix.sistemaGatrix.util.WindowUtil.configureApplicationIcon(dialog);
            dialog.initOwner(owner);
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.setResizable(false);

            double width = Math.max(owner.getWidth(), 900);
            double height = Math.max(owner.getHeight(), 600);

            Scene scene = new Scene(root, width, height);
            Navigator.proteger(scene);
            scene.setFill(Color.TRANSPARENT);
            StyleManager.applyForms(scene);

            dialog.setScene(scene);
            dialog.setX(owner.getX());
            dialog.setY(owner.getY());
            dialog.setWidth(width);
            dialog.setHeight(height);

            if (controller instanceof DialogController dc) {
                dc.setDialogStage(dialog);
            }

            if (configure != null) {
                configure.accept(controller);
            }
            if (version != Navigator.versionVista() || Navigator.bloqueaCargas()
                    || (controller instanceof DialogController dc && !dc.permiteApertura())) {
                dialog.close();
                return null;
            }

            dialog.show();

            Animator.overlayIn(root);

            if (root instanceof Pane pane && !pane.getChildren().isEmpty()) {
                Animator.pop(pane.getChildren().get(0));
            }

            return controller;

        } catch (Exception e) {
            if (dialog != null) dialog.close();
            if (Navigator.tratarAutorizacion(e)) return null;
            throw new RuntimeException("No se pudo abrir " + resource, e);
        }
    }
}
