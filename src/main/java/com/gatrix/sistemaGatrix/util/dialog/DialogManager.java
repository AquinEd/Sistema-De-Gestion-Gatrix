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
        try {
            FXMLLoader loader = new FXMLLoader(DialogManager.class.getResource(resource));

            if (applicationContext != null) {
                loader.setControllerFactory(applicationContext::getBean);
            }

            Parent root = loader.load();
            T controller = loader.getController();

            Stage owner = Navigator.stage();
            Stage dialog = new Stage(StageStyle.TRANSPARENT);
            dialog.initOwner(owner);
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.setResizable(false);

            double width = Math.max(owner.getWidth(), 900);
            double height = Math.max(owner.getHeight(), 600);

            Scene scene = new Scene(root, width, height);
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

            dialog.show();

            Animator.overlayIn(root);

            if (root instanceof Pane pane && !pane.getChildren().isEmpty()) {
                Animator.pop(pane.getChildren().get(0));
            }

            return controller;

        } catch (Exception e) {
            throw new RuntimeException("No se pudo abrir " + resource, e);
        }
    }
}
