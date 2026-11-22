package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.JavaFxApplication;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.ScrollPane;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Window;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InicioSeguroTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }
    @Test void falloDeInicioSinEscenaMuestraAlertaRealSinExponerDatosPrivados() throws Exception {
        FinanzasFiltrosTest.fx(() -> {
            var app = new JavaFxApplication();
            var campo = JavaFxApplication.class.getDeclaredField("falloInicio"); campo.setAccessible(true);
            campo.set(app, new SQLException("jdbc:postgresql://privado password=privada", "08001"));
            var owner = new Stage(); // Igual que start(): aún no hay Scene ni Login.
            var observada = new AtomicBoolean();
            var fallo = new AtomicReference<Throwable>();
            Platform.runLater(() -> {
                Stage dialog = null;
                try {
                    dialog = (Stage) List.copyOf(Window.getWindows()).stream()
                            .filter(w -> w instanceof Stage s && "No se pudo iniciar Gatrix".equals(s.getTitle()))
                            .findFirst().orElseThrow();
                    var pane = (DialogPane) dialog.getScene().getRoot();
                    var contenido = (TextFlow) ((ScrollPane) pane.getContent()).getContent();
                    String mensaje = ((Text) contenido.getChildren().getFirst()).getText();
                    assertTrue(dialog.isShowing());
                    assertTrue(mensaje.contains("base de datos"));
                    assertFalse(mensaje.contains("jdbc:"));
                    assertFalse(mensaje.contains("privada"));
                    assertNull(dialog.getOwner(), "La ventana inicial sin escena no puede ser propietaria");
                    observada.set(true);
                    ((Button) pane.lookupButton(ButtonType.OK)).fire();
                } catch (Throwable e) { fallo.set(e); }
                finally { if (dialog != null && dialog.isShowing()) dialog.hide(); }
            });
            try {
                var informar = JavaFxApplication.class.getDeclaredMethod("informarFalloInicio", Stage.class);
                informar.setAccessible(true);
                assertTrue((boolean) assertDoesNotThrow(() -> informar.invoke(app, owner)));
                if (fallo.get() != null) throw new AssertionError(fallo.get());
                assertTrue(observada.get(), "Se debe mostrar y aceptar la alerta real");
                assertNull(campo.get(app));
                app.stop();
            } finally { owner.close(); }
        });
    }
    @Test void falloDeInicioSePresentaEnFxSinPropagarCausaPrivadaNiArrancarDatasource() throws Exception {
        FinanzasFiltrosTest.fx(() -> {
            var app = new JavaFxApplication();
            var campo = JavaFxApplication.class.getDeclaredField("falloInicio"); campo.setAccessible(true);
            campo.set(app, new IllegalStateException("jdbc:postgresql://privado password=privada", new SQLException("detalle privado", "08006")));
            try (var alertas = mockConstruction(AlertManager.class)) {
                var informar = JavaFxApplication.class.getDeclaredMethod("informarFalloInicio", Stage.class); informar.setAccessible(true);
                assertTrue((boolean) informar.invoke(app, new Stage()));
                assertEquals(1, alertas.constructed().size());
                verify(alertas.constructed().getFirst()).error(any(), eq("No se pudo iniciar Gatrix"),
                        argThat(m -> m.contains("base de datos") && !m.contains("jdbc:") && !m.contains("privada")));
                assertNull(campo.get(app));
                app.stop();
            }
        });
    }
}
