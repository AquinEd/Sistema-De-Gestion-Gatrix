package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.formularios.PagoFormController;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.stage.*;
import org.junit.jupiter.api.*;
import org.springframework.context.support.GenericApplicationContext;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VentanasIconoTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }

    @Test void principalDialogoYAlertaCarganLogoClasspathEnVariosTamanosSinDuplicados() throws Exception {
        FinanzasFiltrosTest.fx(() -> {
            Stage stage = new Stage();
            try (var context = new GenericApplicationContext()) {
                var service = mock(PagoService.class);
                context.registerBean(PagoFormController.class, () -> new PagoFormController(mock(AccesoService.class), service, mock(AlertManager.class)));
                context.refresh();
                stage.setScene(new Scene(new StackPane(), 960, 620));
                Navigator.init(stage); stage.show();
                WindowUtil.configureApplicationIcon(stage);
                comprobar(stage);
                DialogManager.setApplicationContext(context);
                assertNotNull(DialogManager.show("/views/formularios/pago-form.fxml", c -> {}));
                Stage dialogo = (Stage) List.copyOf(Window.getWindows()).stream()
                        .filter(w -> w instanceof Stage s && s.getOwner() == stage).findFirst().orElseThrow();
                comprobar(dialogo); dialogo.hide();
                var crear = AlertManager.class.getDeclaredMethod("crear", Window.class, Alert.AlertType.class,
                        String.class, String.class, String.class, ButtonType[].class);
                crear.setAccessible(true);
                Alert alerta = (Alert) crear.invoke(new AlertManager(), stage, Alert.AlertType.INFORMATION,
                        "Prueba", "Datos sintéticos", "info-blue.png", new ButtonType[]{ButtonType.OK});
                comprobar((Stage) alerta.getDialogPane().getScene().getWindow());
                alerta.close();
            } finally {
                DialogManager.setApplicationContext(null); stage.hide();
            }
        });
    }

    static void comprobar(Stage stage) {
        assertEquals(6, stage.getIcons().size());
        assertEquals(List.of(16d,32d,48d,64d,128d,256d), stage.getIcons().stream().map(javafx.scene.image.Image::getWidth).toList());
        stage.getIcons().forEach(icono -> {
            assertFalse(icono.isError()); assertNotNull(icono.getPixelReader());
            assertTrue(icono.getUrl().endsWith("/images/negocio/logo.jpeg"));
        });
    }
}
