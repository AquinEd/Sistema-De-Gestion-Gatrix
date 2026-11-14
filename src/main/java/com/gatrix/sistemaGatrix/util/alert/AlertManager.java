package com.gatrix.sistemaGatrix.util.alert;

import com.gatrix.sistemaGatrix.util.validation.FormValidator;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Modality;
import javafx.stage.Window;
import org.springframework.stereotype.Component;

import java.net.URL;
import java.util.List;

@Component
public final class AlertManager {
    public void informacion(Window owner, String titulo, String mensaje) {
        crear(owner, Alert.AlertType.INFORMATION, titulo, mensaje, "info-blue.png", ButtonType.OK).showAndWait();
    }

    public void advertencia(Window owner, String titulo, String mensaje) {
        crear(owner, Alert.AlertType.WARNING, titulo, mensaje, "alert-orange.png", ButtonType.OK).showAndWait();
    }

    public void error(Window owner, String titulo, String mensaje) {
        crear(owner, Alert.AlertType.ERROR, titulo, mensaje, "alert-orange.png", ButtonType.OK).showAndWait();
    }

    public boolean confirmar(Window owner, String titulo, String mensaje) {
        ButtonType si = new ButtonType("Sí", ButtonBar.ButtonData.YES);
        ButtonType no = new ButtonType("No", ButtonBar.ButtonData.NO);
        return crear(owner, Alert.AlertType.CONFIRMATION, titulo, mensaje, "info-blue.png", si, no)
                .showAndWait().filter(si::equals).isPresent();
    }

    public void erroresValidacion(Window owner, FormValidator.ValidationResult result) {
        error(owner, "Revisa los datos de la atención",
                AlertMessages.agrupar(result.getErrorMessages(), result.getWarningMessages()));
    }

    public boolean confirmarAdvertencias(Window owner, FormValidator.ValidationResult result) {
        if (!result.hasWarnings()) return true;
        String mensaje = AlertMessages.agrupar(List.of(), result.getWarningMessages())
                + "\n\n¿Deseas guardar de todas formas?";
        return confirmar(owner, "Hay advertencias de validación", mensaje);
    }

    private Alert crear(Window owner, Alert.AlertType tipo, String titulo, String contenido,
                        String icono, ButtonType... botones) {
        Alert alert = new Alert(tipo);
        com.gatrix.sistemaGatrix.util.WindowUtil.configureApplicationIcon(
                (javafx.stage.Stage) alert.getDialogPane().getScene().getWindow());
        if (owner != null) alert.initOwner(owner);
        alert.initModality(Modality.WINDOW_MODAL);
        alert.setTitle(titulo);
        alert.setHeaderText(titulo);
        alert.getDialogPane().getButtonTypes().setAll(botones);

        DialogPane pane = alert.getDialogPane();
        pane.getStyleClass().add("gatrix-alert");
        pane.getStyleClass().add("gatrix-alert-" + tipo.name().toLowerCase());
        pane.setMinWidth(490);
        pane.setPrefWidth(590);

        URL css = getClass().getResource("/css/alerts.css");
        if (css != null) pane.getStylesheets().add(css.toExternalForm());

        Text texto = new Text(contenido == null ? "" : contenido);
        TextFlow contenidoTexto = new TextFlow(texto);
        contenidoTexto.getStyleClass().add("gatrix-alert-message");
        contenidoTexto.setPadding(new Insets(8, 4, 8, 4));
        ScrollPane scroll = new ScrollPane(contenidoTexto);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(160);
        scroll.setMaxHeight(350);
        scroll.getStyleClass().add("gatrix-alert-scroll");
        pane.setContent(scroll);

        URL iconUrl = getClass().getResource("/images/icons/gatrix/" + icono);
        if (iconUrl != null) {
            ImageView view = new ImageView(new Image(iconUrl.toExternalForm()));
            view.setFitWidth(52);
            view.setFitHeight(52);
            view.setPreserveRatio(true);
            pane.setGraphic(view);
        }
        for (ButtonType bt : botones) {
            Node nodo = pane.lookupButton(bt);
            if (nodo != null) {
                nodo.getStyleClass().add("gatrix-alert-button");
                if (bt.getButtonData().isDefaultButton() || bt.getButtonData() == ButtonBar.ButtonData.YES) {
                    nodo.getStyleClass().add("gatrix-alert-button-primary");
                }
            }
        }
        return alert;
    }
}
