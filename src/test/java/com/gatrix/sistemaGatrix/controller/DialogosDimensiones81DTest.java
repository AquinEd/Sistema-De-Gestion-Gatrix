package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.CierreCajaController;
import com.gatrix.sistemaGatrix.controller.dialogos.ReporteIngresosController;
import com.gatrix.sistemaGatrix.controller.formularios.PagoFormController;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.scene.Scene;
import javafx.scene.layout.*;
import javafx.stage.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DialogosDimensiones81DTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @ParameterizedTest @CsvSource({
            "formularios/pago-form.fxml,false", "formularios/pago-form.fxml,true",
            "dialogos/cierre-caja.fxml,false", "dialogos/cierre-caja.fxml,true",
            "dialogos/reporte-ingresos.fxml,false", "dialogos/reporte-ingresos.fxml,true"})
    void modalSeAjustaAlContenidoSinHeredarElTamanoDelPropietario(String ruta, boolean maximizada) throws Exception {
        var propietario = fxValor(() -> {
            var ventana = new Stage();
            ventana.setScene(new Scene(new StackPane(), 960, 620)); ventana.show();
            ventana.setMaximized(maximizada);
            return ventana;
        });
        ReportesFechas81DTest.esperarValidacion(); // Pulsos reales para completar maximización.
        try {
            fx(() -> {
                var anterior = (org.springframework.context.ApplicationContext) ReflectionTestUtils.getField(DialogManager.class, "applicationContext");
                var principal = Navigator.stage();
                try (var contexto = new GenericApplicationContext()) {
                    var pagos = mock(PagoService.class);
                    contexto.registerBean(PagoFormController.class, () -> new PagoFormController(mock(AccesoService.class), pagos, mock(AlertManager.class)));
                    contexto.registerBean(CierreCajaController.class, CierreCajaController::new);
                    // Reutiliza la fábrica del fixture de reportes: no consulta PostgreSQL.
                    try (var reportes = new Reportes81UiTest.Vista(getClass().getResource("/views/dialogos/reporte-ingresos.fxml"))) {
                        contexto.registerBean(ReporteIngresosController.class, () -> reportes.context.getBean(ReporteIngresosController.class));
                        contexto.refresh();
                        Navigator.init(propietario); DialogManager.setApplicationContext(contexto);
                        assertNotNull(DialogManager.show("/views/" + ruta, c -> {
                            if (c instanceof CierreCajaController cierre) cierre.configure(java.math.BigDecimal.TEN);
                        }));
                        Stage dialogo = (Stage) java.util.List.copyOf(Window.getWindows()).stream()
                                .filter(w -> w instanceof Stage s && s.getOwner() == propietario).findFirst().orElseThrow();
                        try {
                            var root = (StackPane) dialogo.getScene().getRoot(); root.applyCss(); root.layout();
                            var card = (Region) root.getChildren().getFirst();
                            assertSame(propietario, dialogo.getOwner());
                            assertEquals(Modality.WINDOW_MODAL, dialogo.getModality());
                            assertEquals(StageStyle.TRANSPARENT, dialogo.getStyle());
                            assertFalse(dialogo.isResizable());
                            assertTrue(card.getHeight() <= card.prefHeight(card.getWidth()) + 2,
                                    "La tarjeta no debe rellenar el alto del propietario: " + ruta);
                            assertTrue(dialogo.getWidth() <= root.prefWidth(-1) + 2, "Ancho derivado del contenido");
                            assertTrue(dialogo.getHeight() <= root.prefHeight(dialogo.getWidth()) + 2, "Alto derivado del contenido");
                            var visual = Screen.getScreensForRectangle(propietario.getX(), propietario.getY(),
                                    propietario.getWidth(), propietario.getHeight()).getFirst().getVisualBounds();
                            double esperadoX = Math.max(visual.getMinX(), Math.min(
                                    propietario.getX() + (propietario.getWidth() - dialogo.getWidth()) / 2,
                                    visual.getMaxX() - dialogo.getWidth()));
                            assertEquals(esperadoX, dialogo.getX(), 3, "Centrado dentro de pantalla");
                            for (var nodo : root.lookupAll(".label")) {
                                if (nodo instanceof javafx.scene.control.Label label && label.isVisible() && label.isWrapText())
                                    assertTrue(label.getHeight() + 1 >= label.prefHeight(label.getWidth()),
                                            "Mensaje completo sin elipsis: " + label.getText());
                            }
                            ReportesFechas81DTest.guardarCaptura(root,
                                    ruta.substring(ruta.indexOf('/') + 1).replace(".fxml", "")
                                            + (maximizada ? "-maximizada" : "-normal"));
                        } finally { dialogo.close(); }
                    }
                } finally {
                    DialogManager.setApplicationContext(anterior);
                    if (principal != null) Navigator.init(principal);
                }
            });
        } finally { fx(propietario::close); }
    }
}
