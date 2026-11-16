package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.formularios.EmpleadoFormController;
import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;

import java.net.URL;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Controles/FXML reales en el hilo FX, portapapeles sintético y fábrica Spring; sin BD. */
class EmpleadoMascarasTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @Test void escrituraRechazaCaracteresYExcesoSinCambiarCursor() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            for (char c : "00123456".toCharArray()) v.dni().replaceSelection(String.valueOf(c));
            assertEquals("00123456", v.dni().getText());
            for (String intento : List.of("7", "a", "-", " ", "９", "١")) {
                v.dni().replaceSelection(intento);
                assertEquals("00123456", v.dni().getText(), intento);
                assertEquals(8, v.dni().getCaretPosition());
            }
            v.dni().clear();
            for (String intento : List.of("a", "-", " ", "+", "９", "١")) {
                v.dni().replaceSelection(intento);
                assertEquals("", v.dni().getText(), intento);
            }
            verifyNoInteractions(v.service);
        }});
    }

    @Test void pegadoValidoMixtoLargoYParcialEsAtomico() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.pegar("00123456");
            assertEquals("00123456", v.dni().getText());
            for (String texto : List.of("123456789", "12a34567", " 12345678 ", "12-3456")) {
                v.dni().selectAll();
                var seleccion = v.dni().getSelection();
                int cursor = v.dni().getCaretPosition();
                v.pegar(texto);
                assertEquals("00123456", v.dni().getText(), texto);
                assertEquals(seleccion, v.dni().getSelection());
                assertEquals(cursor, v.dni().getCaretPosition());
            }
            v.dni().selectRange(2, 4); v.pegar("98");
            assertEquals("00983456", v.dni().getText());
            assertEquals(4, v.dni().getCaretPosition());
            v.dni().clear(); v.pegar("0012"); v.pegar("3456");
            assertEquals("00123456", v.dni().getText());
            v.dni().positionCaret(2); v.pegar("9");
            assertEquals("00123456", v.dni().getText());
            assertEquals(2, v.dni().getCaretPosition());
        }});
    }

    @Test void borradoIntermedioTotalYSustitucionConservanEdicion() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.controller.configure(empleado("00123456"), null);
            v.dni().positionCaret(4); v.dni().deletePreviousChar();
            assertEquals("0013456", v.dni().getText());
            assertEquals(3, v.dni().getCaretPosition());
            v.dni().insertText(3, "2");
            assertEquals("00123456", v.dni().getText());
            v.dni().selectAll(); v.dni().deleteNextChar();
            assertEquals("", v.dni().getText());
            v.dni().replaceSelection("00000001");
            v.dni().selectAll(); v.dni().replaceSelection("00000002");
            assertEquals("00000002", v.dni().getText());
        }});
    }

    @Test void historicosInvalidosSeMuestranIntegrosYExigenCorreccionExplicita() throws Exception {
        fx(() -> {
            for (String original : List.of("12A45678", "123456789", " 12345678 ")) {
                try (var v = new Vista()) {
                    v.controller.configure(empleado(original), null);
                    assertEquals(original, v.dni().getText());
                    v.guardar().fire();
                    verifyNoInteractions(v.service);
                    verify(v.alerts).advertencia(eq(v.stage), eq("Datos del empleado"), contains("8 dígitos"));
                    v.dni().positionCaret(1); v.dni().deletePreviousChar();
                    assertEquals(original.substring(1), v.dni().getText());
                    v.dni().selectAll(); v.dni().replaceSelection("00123456");
                    assertEquals("00123456", v.dni().getText());
                }
            }
        });
    }

    @Test void vacioYCortoMantienenErroresLocalesSinLlamarServicio() throws Exception {
        fx(() -> {
            for (String texto : List.of("", "1234567")) {
                try (var v = new Vista()) {
                    v.completar(); v.dni().setText(texto); v.guardar().fire();
                    verifyNoInteractions(v.service);
                    verify(v.alerts).advertencia(eq(v.stage), eq("Datos del empleado"), contains("8 dígitos"));
                    assertEquals("Revisa los campos señalados.", v.label("error").getText());
                    assertTrue(v.dni().getStyleClass().contains(
                            com.gatrix.sistemaGatrix.util.validation.FormValidator.ERROR_CLASS));
                }
            }
        });
    }

    @Test void altaEdicionSinCuentaYErroresDelServicioConservanFlujo() throws Exception {
        fx(() -> {
            for (boolean editar : List.of(false, true)) {
                try (var v = new Vista()) {
                    var llamadas = new AtomicInteger();
                    v.controller.configure(editar ? empleado("00123456") : null, llamadas::incrementAndGet);
                    v.completar(); v.stage.show(); v.guardar().fire();
                    verify(v.service).guardarEmpleado(editar ? 7 : null, "00123456", "Ana", "Perez",
                            Cargo.OPERARIO, true, false, "", "", true);
                    assertEquals(1, llamadas.get()); assertFalse(v.stage.isShowing());
                }
            }
            try (var v = new Vista()) {
                v.completar();
                doThrow(new IllegalArgumentException("Ya existe otro empleado con ese DNI."))
                        .when(v.service).guardarEmpleado(any(), anyString(), anyString(), anyString(), any(),
                                anyBoolean(), anyBoolean(), anyString(), anyString(), anyBoolean());
                v.stage.show(); v.guardar().fire();
                assertTrue(v.stage.isShowing());
                assertEquals("Ya existe otro empleado con ese DNI.", v.label("error").getText());
                verify(v.alerts).advertencia(eq(v.stage), eq("No se pudo guardar el empleado"), contains("DNI"));
            }
        });
    }

    @Test void aperturasIndependientesCancelanYLiberanSesionSinDuplicarFormatter() throws Exception {
        fx(() -> {
            for (int i = 0; i < 3; i++) {
                try (var v = new Vista()) {
                    var formatter = v.dni().getTextFormatter();
                    assertNotNull(formatter);
                    v.controller.configure(empleado("00123456"), null);
                    assertSame(formatter, v.dni().getTextFormatter());
                    v.stage.show(); v.boton("Cancelar").fire();
                    assertFalse(v.stage.isShowing()); verifyNoInteractions(v.service);
                    assertThrows(IllegalStateException.class, v.session::validateAll);
                }
            }
        });
    }

    static EmpleadoVista empleado(String dni) {
        return new EmpleadoVista(7, dni, "Ana", "Perez", Cargo.OPERARIO, true, null, true, null);
    }

    static class Vista implements AutoCloseable {
        final EmpleadoGestionService service = mock(EmpleadoGestionService.class);
        final AlertManager alerts = mock(AlertManager.class);
        final FormValidationSession session = new FormValidationSession();
        final GenericApplicationContext context = new GenericApplicationContext();
        final FXMLLoader loader;
        final EmpleadoFormController controller;
        final Stage stage = new Stage();
        final Parent root;
        Vista() throws Exception { this(EmpleadoMascarasTest.class.getResource("/views/formularios/empleado-form.fxml")); }
        Vista(URL recurso) throws Exception {
            var factory = mock(FormValidationSessionFactory.class);
            when(factory.create()).thenReturn(session);
            context.registerBean(EmpleadoFormController.class,
                    () -> new EmpleadoFormController(service, factory, alerts));
            context.refresh();
            loader = new FXMLLoader(recurso); loader.setControllerFactory(context::getBean);
            root = loader.load(); controller = loader.getController();
            stage.setScene(new Scene(root)); controller.setDialogStage(stage);
            controller.configure(null, null);
        }
        TextField campo(String id) { return (TextField) loader.getNamespace().get(id); }
        TextField dni() { return campo("dni"); }
        Label label(String id) { return (Label) loader.getNamespace().get(id); }
        Button boton(String texto) {
            return root.lookupAll(".button").stream().filter(Button.class::isInstance)
                    .map(Button.class::cast).filter(b -> texto.equals(b.getText())).findFirst().orElseThrow();
        }
        Button guardar() { return boton("Guardar empleado"); }
        void pegar(String texto) {
            var contenido = mock(Clipboard.class);
            when(contenido.hasString()).thenReturn(true);
            when(contenido.getString()).thenReturn(texto);
            try (var sistema = mockStatic(Clipboard.class)) {
                sistema.when(Clipboard::getSystemClipboard).thenReturn(contenido);
                dni().paste();
            }
        }
        @SuppressWarnings("unchecked") void completar() {
            dni().setText("00123456"); campo("nombres").setText("Ana"); campo("apellidos").setText("Perez");
            ((ComboBox<Cargo>) loader.getNamespace().get("cargo")).setValue(Cargo.OPERARIO);
        }
        public void close() { stage.close(); session.close(); context.close(); }
    }
}
