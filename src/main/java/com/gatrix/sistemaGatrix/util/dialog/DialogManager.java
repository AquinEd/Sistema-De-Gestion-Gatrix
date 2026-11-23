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
import javafx.stage.Screen;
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

            if (root.getStyleClass().contains("dialog-size-content")) {
                // Opt-in para los tres diálogos compactos. Los formularios grandes conservan
                // su viewport anterior hasta revisar su desplazamiento y descarte.
                root.applyCss();
                var pantalla = Screen.getScreensForRectangle(owner.getX(), owner.getY(),
                        owner.getWidth(), owner.getHeight()).stream().findFirst().orElse(Screen.getPrimary());
                var limites = pantalla.getVisualBounds();
                width = Math.min(root.prefWidth(-1), limites.getWidth() - 48);
                height = Math.min(root.prefHeight(width), limites.getHeight() - 48);
                dialog.setWidth(width);
                dialog.setHeight(height);
                dialog.setMinWidth(width);
                dialog.setMinHeight(height);
                dialog.setX(Math.max(limites.getMinX(), Math.min(owner.getX() + (owner.getWidth() - width) / 2,
                        limites.getMaxX() - width)));
                dialog.setY(Math.max(limites.getMinY(), Math.min(owner.getY() + (owner.getHeight() - height) / 2,
                        limites.getMaxY() - height)));
            } else {
                dialog.setX(owner.getX());
                dialog.setY(owner.getY());
                dialog.setWidth(width);
                dialog.setHeight(height);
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
