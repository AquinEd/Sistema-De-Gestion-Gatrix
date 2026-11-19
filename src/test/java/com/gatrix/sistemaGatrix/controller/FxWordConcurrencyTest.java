package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.BoletaInternaController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.io.File;
import java.util.List;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.fx;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FxWordConcurrencyTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void exitoSePresentaEnFxYUnFalloVisualNoRepiteLaExportacion(boolean falloVisual) throws Exception {
        fx(() -> {
            var servicio = mock(ComprobanteService.class); var exportador = mock(ComprobanteExportacionService.class);
            var alertas = mock(AlertManager.class);
            when(servicio.vistaPrevia(anyInt(), any())).thenReturn(datos(false));
            when(alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
            var controller = new BoletaInternaController(mock(AccesoService.class), servicio, exportador, alertas, FxTestSupport.executor());
            var loader = new FXMLLoader(getClass().getResource("/views/dialogos/boleta-interna.fxml"));
            loader.setControllerFactory(t -> controller); loader.load();
            controller.configure(Pago.builder().idPago(1).build()); FxTestSupport.await(controller);
            var numero = (Label) loader.getNamespace().get("numeroComprobante");
            when(exportador.exportar(anyInt(), any(), any())).thenAnswer(inv -> {
                assertFalse(Platform.isFxApplicationThread());
                if (falloVisual) Platform.runLater(() -> numero.textProperty().bind(new javafx.beans.property.SimpleStringProperty("Fallo controlado")));
                return datos(true);
            });
            try (var selectores = mockConstruction(FileChooser.class, (m, c) -> {
                when(m.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList());
                when(m.showSaveDialog(any())).thenReturn(new File("target/fx-word-controlado-no-escrito.docx"));
            })) {
                FxWriteAuditTest.invocar(controller, "guardarWord"); FxTestSupport.await(controller);
                var mensaje = (Label) loader.getNamespace().get("mensajeImpresion");
                var boton = (Button) loader.getNamespace().get("btnGuardarWord");
                var tipo = (ComboBox<?>) loader.getNamespace().get("tipoComprobante");
                assertTrue(tipo.isDisabled());
                if (falloVisual) {
                    assertTrue(boton.isDisabled()); assertTrue(mensaje.getText().contains("se guardó"));
                    FxWriteAuditTest.invocar(controller, "guardarWord"); FxTestSupport.await(controller);
                    verify(alertas).error(any(), eq("Archivo Word guardado"), contains("se guardó"));
                } else {
                    assertFalse(boton.isDisabled()); assertTrue(mensaje.getText().contains("Archivo Word guardado"));
                    assertEquals("BI01-00000001", numero.getText()); verify(alertas, never()).error(any(), anyString(), anyString());
                }
                verify(exportador, times(1)).exportar(anyInt(), any(), any());
            } finally { numero.textProperty().unbind(); }
        });
    }

    private static ComprobanteService.DatosComprobante datos(boolean emitido) {
        return new ComprobanteService.DatosComprobante(1, 2, "OP-1", "", emitido ? "BI01-00000001" : "Pendiente",
                TipoComprobante.BOLETA, null, "Cliente sintético", "DNI: 12345678", "Auto", "ABC123", "Efectivo",
                List.of(), BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, emitido);
    }
}
