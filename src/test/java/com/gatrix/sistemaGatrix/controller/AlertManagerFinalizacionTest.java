package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.stage.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

/** Alertas nativas reales: no se simula showAndWait ni el cierre de ventana. */
class AlertManagerFinalizacionTest {
    @BeforeAll static void iniciar() throws Exception {
        var latch = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); latch.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException e) { Platform.runLater(inicio); }
        assertTrue(latch.await(20, TimeUnit.SECONDS));
    }
    @ParameterizedTest @ValueSource(strings = {"Sí", "No", "X"})
    void respuestaModalConPropietarioYEstilos(String accion) throws Exception {
        var tarea = new FutureTask<Void>(() -> {
            Stage owner = new Stage(); owner.setScene(new Scene(new StackPane(), 200, 100)); owner.show();
            var fallo = new AtomicReference<Throwable>();
            Platform.runLater(() -> {
                Stage dialog = null;
                DialogPane pane = null;
                try {
                    dialog = (Stage)List.copyOf(Window.getWindows()).stream()
                            .filter(w -> w instanceof Stage s && s.getOwner() == owner).findFirst().orElseThrow();
                    assertEquals(Modality.WINDOW_MODAL, dialog.getModality());
                    assertTrue(dialog.isShowing());
                    pane = (DialogPane)dialog.getScene().getRoot();
                    assertTrue(pane.getStyleClass().contains("gatrix-alert-confirmation"));
                    assertTrue(pane.getStylesheets().stream().anyMatch(s -> s.endsWith("/css/alerts.css")));
                    for (var b : pane.getButtonTypes()) assertTrue(paneButtonFocusable(dialog, b));
                    if (accion.equals("X")) {
                        Event.fireEvent(dialog, new WindowEvent(dialog, WindowEvent.WINDOW_CLOSE_REQUEST));
                        assertFalse(dialog.isShowing(), "Cerrar con X debe cancelar la confirmación");
                    } else {
                        ButtonType respuesta = pane.getButtonTypes().stream().filter(b -> b.getText().equals(accion)).findFirst().orElseThrow();
                        ((Button)pane.lookupButton(respuesta)).fire();
                    }
                } catch (Throwable e) { fallo.set(e); }
                finally {
                    if (dialog != null && dialog.isShowing() && pane != null) {
                        var no = pane.getButtonTypes().stream().filter(b -> b.getText().equals("No")).findFirst().orElseThrow();
                        ((Button)pane.lookupButton(no)).fire();
                    }
                }
            });
            try {
                boolean resultado = new AlertManager().confirmar(owner, "Finalizar servicio", "¿Finalizar ATN-00001?");
                if (fallo.get() != null) throw new AssertionError(fallo.get());
                assertEquals(accion.equals("Sí"), resultado);
                assertTrue(owner.isShowing());
            } finally { owner.close(); }
            return null;
        });
        Platform.runLater(tarea); tarea.get(20, TimeUnit.SECONDS);
    }
    private static boolean paneButtonFocusable(Stage dialog, ButtonType tipo) {
        return ((DialogPane)dialog.getScene().getRoot()).lookupButton(tipo).isFocusTraversable();
    }
}

