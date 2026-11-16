package com.gatrix.sistemaGatrix.controller;

import javafx.stage.WindowEvent;
import javafx.stage.Window;
import javafx.stage.Stage;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.DialogPane;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DescarteEmpleadoTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @Test void cancelarConservaLaEdicion() throws Exception { verificar(false); }
    @Test void cierreExternoConservaLaEdicion() throws Exception { verificar(true); }

    @ParameterizedTest @ValueSource(strings = {"Sí", "No"})
    void alertaModalPerteneceAlFormulario(String respuesta) throws Exception {
        fx(() -> { try (var vista = new EmpleadoMascarasTest.Vista()) {
            vista.stage.show();
            vista.campo("nombres").setText("Ana");
            when(vista.alerts.confirmar(eq(vista.stage), anyString(), anyString())).thenCallRealMethod();
            var respondido = new java.util.concurrent.atomic.AtomicBoolean();
            Platform.runLater(() -> {
                var dialogo = Window.getWindows().stream().filter(Stage.class::isInstance)
                        .map(Stage.class::cast).filter(s -> s.getScene().getRoot() instanceof DialogPane)
                        .findFirst().orElseThrow();
                try {
                    var pane = (DialogPane) dialogo.getScene().getRoot();
                    var boton = pane.getButtonTypes().stream().filter(b -> respuesta.equals(b.getText()))
                            .findFirst().orElseThrow();
                    respondido.set(dialogo.getOwner() == vista.stage
                            && dialogo.getModality() == javafx.stage.Modality.WINDOW_MODAL);
                    ((Button) pane.lookupButton(boton)).fire();
                } finally { dialogo.hide(); }
            });
            vista.boton("Cancelar").fire();
            assertTrue(respondido.get());
            assertEquals(respuesta.equals("No"), vista.stage.isShowing());
            verifyNoInteractions(vista.service);
        }});
    }

    @Test void borrarLaClaveNuevaRestableceLaFichaInicial() throws Exception {
        fx(() -> { try (var vista = new EmpleadoMascarasTest.Vista()) {
            var empleado = new com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista(
                    7, "00123456", "Ana", "Perez", com.gatrix.sistemaGatrix.model.entity.Cargo.OPERARIO,
                    true, "cuenta", true, null);
            vista.controller.configure(empleado, null);
            vista.stage.show();
            var clave = vista.campo("clave");
            clave.setText("prueba-local");
            vista.boton("Cancelar").fire();
            assertTrue(vista.stage.isShowing());
            assertEquals("prueba-local", clave.getText());
            clave.clear();
            vista.boton("Cancelar").fire();
            assertFalse(vista.stage.isShowing());
            verify(vista.alerts).confirmar(eq(vista.stage), anyString(), anyString());
            verifyNoInteractions(vista.service);
        }});
    }

    private void verificar(boolean externo) throws Exception {
        fx(() -> { try (var vista = new EmpleadoMascarasTest.Vista()) {
            vista.stage.show();
            vista.dni().setText("00123456");
            Runnable cerrar = externo
                    ? () -> vista.stage.fireEvent(new WindowEvent(vista.stage, WindowEvent.WINDOW_CLOSE_REQUEST))
                    : () -> vista.boton("Cancelar").fire();
            cerrar.run();
            assertTrue(vista.stage.isShowing());
            assertEquals("00123456", vista.dni().getText());
            verify(vista.alerts).confirmar(eq(vista.stage), anyString(), anyString());
            when(vista.alerts.confirmar(eq(vista.stage), anyString(), anyString())).thenReturn(true);
            cerrar.run();
            assertFalse(vista.stage.isShowing());
            verify(vista.alerts, times(2)).confirmar(eq(vista.stage), anyString(), anyString());
            verifyNoInteractions(vista.service);
            assertThrows(IllegalStateException.class, vista.session::validateAll);
        }});
    }
}
