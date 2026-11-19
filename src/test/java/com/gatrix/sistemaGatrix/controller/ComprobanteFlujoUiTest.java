package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.BoletaInternaController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import org.junit.jupiter.api.*;
import org.springframework.context.support.GenericApplicationContext;
import java.io.File;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ComprobanteFlujoUiTest {
    @BeforeAll static void iniciar() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException e) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @Test void legadoCierraLaVistaDeCargaYMuestraUnSoloAviso() throws Exception {
        enFx(() -> {
            try (var f = new Formulario()) {
                var finanzas = new javafx.stage.Stage();
                var filas = mock(com.gatrix.sistemaGatrix.model.repository.ComprobanteRepository.class);
                var pagos = mock(com.gatrix.sistemaGatrix.model.repository.PagoRepository.class);
                var detalles = mock(com.gatrix.sistemaGatrix.model.repository.DetalleOrdenRepository.class);
                var real = new ComprobanteService(pagos, detalles, filas, mock(AccesoService.class));
                var legado = Comprobante.builder().idComprobante(10).tipo(TipoComprobante.BOLETA).build();
                when(filas.findByPago_IdPago(5)).thenReturn(java.util.Optional.of(legado));
                when(f.service.vistaPrevia(5, TipoComprobante.BOLETA))
                        .thenAnswer(inv -> real.vistaPrevia(5, TipoComprobante.BOLETA));
                finanzas.setScene(new javafx.scene.Scene(new javafx.scene.layout.Pane(), 900, 600));
                finanzas.show();
                var anterior = (org.springframework.context.ApplicationContext)
                        org.springframework.test.util.ReflectionTestUtils.getField(DialogManager.class, "applicationContext");
                try (var nav = mockStatic(Navigator.class)) {
                    nav.when(Navigator::stage).thenReturn(finanzas);
                    DialogManager.setApplicationContext(f.context);
                    var abierto = DialogManager.<BoletaInternaController>show("/views/dialogos/boleta-interna.fxml",
                            c -> c.configure(Pago.builder().idPago(5).build()));
                    FxTestSupport.await(abierto);
                    verify(f.alertas).advertencia(eq(finanzas), eq("Comprobante antiguo sin información histórica"),
                            contains("Word original"));
                    assertNotNull(abierto, "La consulta comienza con una vista de carga");
                    assertTrue(finanzas.isShowing());
                    assertFalse(javafx.stage.Window.getWindows().stream()
                            .anyMatch(w -> w instanceof javafx.stage.Stage stage && stage.getOwner() == finanzas));
                } finally {
                    DialogManager.setApplicationContext(anterior);
                    finanzas.close();
                }
                verify(filas).findByPago_IdPago(5);
                verifyNoMoreInteractions(filas, f.alertas);
                verifyNoInteractions(pagos, detalles, f.exporter);
                assertNull(legado.getInstantanea());
            }
        });
    }
    @Test void legadoDetectadoAlRevalidarGuardarAvisaUnaVezSinAbrirSelector() throws Exception {
        enFx(() -> {
            try (var f = new Formulario(); var selector = mockConstruction(FileChooser.class)) {
                f.configurar();
                when(f.service.vistaPrevia(5, TipoComprobante.BOLETA)).thenThrow(new ComprobanteLegadoException());
                f.guardar();
                verify(f.alertas).advertencia(any(), contains("Comprobante antiguo"), contains("Word original"));
                verifyNoMoreInteractions(f.alertas);
                assertTrue(selector.constructed().isEmpty());
                assertTrue(f.boton().isDisabled());
                verifyNoInteractions(f.exporter);
            }
        });
    }
    @Test void tipoYReceptorActualizanBotonSinConsultasDuplicadas() throws Exception {
        enFx(() -> {
            try (var f = new Formulario()) {
                f.configurar();
                assertFalse(f.boton().isDisabled());
                when(f.service.vistaPrevia(5, TipoComprobante.FACTURA))
                        .thenThrow(new IllegalArgumentException("RUC inválido"));
                f.tipo().setValue(TipoComprobante.FACTURA); FxTestSupport.awaitAll();
                assertTrue(f.boton().isDisabled());
                doReturn(datos(TipoComprobante.FACTURA, false)).when(f.service)
                        .vistaPrevia(5, TipoComprobante.FACTURA);
                f.configurar(); // Receptor corregido a RUC válido y recargado.
                assertEquals(TipoComprobante.FACTURA, f.tipo().getValue());
                assertFalse(f.boton().isDisabled());
                f.tipo().setValue(TipoComprobante.BOLETA); FxTestSupport.awaitAll();
                assertFalse(f.boton().isDisabled());
                when(f.service.vistaPrevia(5, TipoComprobante.BOLETA))
                        .thenThrow(new IllegalArgumentException("Datos incompletos"));
                f.configurar(); // El receptor se presenta como etiquetas; se recarga al configurar.
                assertTrue(f.boton().isDisabled());
                doReturn(datos()).when(f.service).vistaPrevia(5, TipoComprobante.BOLETA);
                f.configurar();
                assertFalse(f.boton().isDisabled());
            }
        });
    }

    @Test void cancelarConfirmacionNoAbreSelectorNiEscribe() throws Exception {
        enFx(() -> {
            try (var f = new Formulario(); var selector = mockConstruction(FileChooser.class, (m, c) ->
                    when(m.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList()))) {
                f.configurar();
                f.guardar();
                verify(f.alertas).confirmar(isNull(), anyString(), anyString());
                assertTrue(selector.constructed().isEmpty());
                verifyNoInteractions(f.exporter);
                verify(f.service, never()).emitirOConsultar(anyInt(), any());
            }
        });
    }

    @Test void cancelarSelectorNoEmiteNiExporta() throws Exception {
        enFx(() -> {
            try (var f = new Formulario(); var selector = mockConstruction(FileChooser.class, (m, c) ->
                    when(m.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList()))) {
                f.configurar();
                when(f.alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
                f.guardar();
                assertEquals(1, selector.constructed().size());
                verifyNoInteractions(f.exporter);
                verify(f.service, never()).emitirOConsultar(anyInt(), any());
                assertFalse(f.mensaje().getText().contains("guardado"));
            }
        });
    }

    @Test void confirmacionModalNoReconsultaNiPermiteReentrada() throws Exception {
        enFx(() -> {
            try (var f = new Formulario()) {
                f.configurar();
                when(f.alertas.confirmar(any(), anyString(), anyString())).thenAnswer(inv -> {
                    assertTrue(f.boton().isDisabled());
                    assertTrue(f.tipo().isDisabled());
                    verify(f.service, times(2)).vistaPrevia(5, TipoComprobante.BOLETA);
                    f.guardar();
                    verify(f.service, times(2)).vistaPrevia(5, TipoComprobante.BOLETA);
                    return false;
                });
                f.guardar();
                verifyNoInteractions(f.exporter);
                assertFalse(f.boton().isDisabled());
            }
        });
    }

    @Test void comprobanteExistenteAjustaTipoSinSegundaConsulta() throws Exception {
        enFx(() -> {
            try (var f = new Formulario()) {
                when(f.service.vistaPrevia(5, TipoComprobante.BOLETA))
                        .thenReturn(datos(TipoComprobante.FACTURA, true));
                f.configurar();
                assertTrue(f.tipo().isDisabled());
                assertEquals(TipoComprobante.FACTURA, f.tipo().getValue());
                assertFalse(f.boton().isDisabled());
                verify(f.service, times(1)).vistaPrevia(anyInt(), any());
            }
        });
    }

    @Test void falloDeLecturaAlGuardarMuestraUnSoloErrorTecnico() throws Exception {
        enFx(() -> {
            try (var f = new Formulario()) {
                f.configurar();
                when(f.service.vistaPrevia(5, TipoComprobante.BOLETA))
                        .thenThrow(new org.springframework.dao.DataAccessResourceFailureException("Fallo simulado"));
                f.guardar();
                verify(f.alertas, times(1)).error(isNull(), anyString(), anyString());
                verify(f.alertas, never()).advertencia(any(), anyString(), anyString());
                assertTrue(f.boton().isDisabled());
                verifyNoInteractions(f.exporter);
            }
        });
    }

    @Test void exitoSoloDespuesDeExportarYErrorArchivoDiferenciado() throws Exception {
        enFx(() -> {
            try (var f = new Formulario(); var selector = mockConstruction(FileChooser.class, (m, c) -> {
                when(m.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList());
                when(m.showSaveDialog(any())).thenReturn(new File("no-se-escribe.docx"));
            })) {
                f.configurar();
                when(f.alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
                when(f.exporter.exportar(anyInt(), any(), any())).thenAnswer(inv -> {
                    assertFalse(f.mensaje().getText().contains("guardado"));
                    throw new java.io.IOException("Archivo abierto");
                });
                f.guardar();
                verify(f.alertas).error(isNull(), contains("archivo"), contains("permanece registrado"));
                assertFalse(f.mensaje().getText().contains("guardado"));
                doThrow(new org.springframework.transaction.TransactionSystemException("SQL privado"))
                        .when(f.exporter).exportar(anyInt(), any(), any());
                f.guardar();
                verify(f.alertas).error(isNull(), contains("confirmar"), contains("Verifica el comprobante"));
                assertFalse(f.mensaje().getText().contains("SQL privado"));
                assertFalse(f.mensaje().getText().contains("guardado"));
                doReturn(datos()).when(f.exporter).exportar(anyInt(), any(), any());
                f.guardar();
                assertFalse(f.mensaje().getText().contains("guardado"));
                verify(f.exporter, times(2)).exportar(anyInt(), any(), any());
                assertTrue(f.boton().isDisabled(), "Un commit incierto exige verificar el registro antes de reenviar");
            }
        });
    }

    @Test void reemplazoRequiereConfirmacion(@org.junit.jupiter.api.io.TempDir java.nio.file.Path carpeta) throws Exception {
        var destino = java.nio.file.Files.writeString(carpeta.resolve("previo.docx"), "original");
        enFx(() -> {
            try (var f = new Formulario(); var selector = mockConstruction(FileChooser.class, (m, c) -> {
                when(m.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList());
                when(m.showSaveDialog(any())).thenReturn(destino.toFile());
            })) {
                f.configurar();
                when(f.alertas.confirmar(any(), anyString(), anyString())).thenReturn(true, false, true, true);
                f.guardar();
                verifyNoInteractions(f.exporter);
                assertEquals("original", java.nio.file.Files.readString(destino));
                when(f.exporter.exportar(5, TipoComprobante.BOLETA, destino)).thenReturn(datos());
                f.guardar();
                verify(f.exporter).exportar(5, TipoComprobante.BOLETA, destino);
            }
        });
    }
    private static DatosComprobante datos() {
        return datos(TipoComprobante.BOLETA, false);
    }

    private static DatosComprobante datos(TipoComprobante tipo, boolean emitido) {
        return new DatosComprobante(5, 2, "OP-00000005", "Sin referencia", emitido ? "FI01-00000005" : "Pendiente",
                tipo, null, "Cliente sintético", tipo == TipoComprobante.FACTURA ? "RUC: 20123456789" : "DNI: 12345678",
                "Vehículo", "ABC123", "Efectivo", List.of(), BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, emitido);
    }

    private static class Formulario implements AutoCloseable {
        final ComprobanteService service = mock(ComprobanteService.class);
        final ComprobanteExportacionService exporter = mock(ComprobanteExportacionService.class);
        final AlertManager alertas = mock(AlertManager.class);
        final GenericApplicationContext context = new GenericApplicationContext();
        final FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/dialogos/boleta-interna.fxml"));
        final BoletaInternaController controller;
        Formulario() throws Exception {
            context.registerBean(AccesoService.class, () -> mock(AccesoService.class));
            context.registerBean(ComprobanteService.class, () -> service);
            context.registerBean(ComprobanteExportacionService.class, () -> exporter);
            context.registerBean(AlertManager.class, () -> alertas);
            context.registerBean(BoletaInternaController.class);
            FxTestSupport.register(context); context.refresh();
            loader.setControllerFactory(context::getBean);
            loader.load(); FxTestSupport.await(loader.getController());
            controller = loader.getController();
            when(service.vistaPrevia(5, TipoComprobante.BOLETA)).thenReturn(datos());
        }
        void configurar() { controller.configure(Pago.builder().idPago(5).build()); FxTestSupport.await(controller); }
        Button boton() {
            // Identificar el botón actual incluso antes de agregar su fx:id.
            var root = (javafx.scene.layout.Pane) loader.getRoot();
            var acciones = (javafx.scene.layout.HBox) ((javafx.scene.layout.VBox)
                    root.getChildren().getFirst()).getChildren().getLast();
            return (Button) acciones.getChildren().getLast();
        }
        @SuppressWarnings("unchecked") ComboBox<TipoComprobante> tipo() {
            return (ComboBox<TipoComprobante>) loader.getNamespace().get("tipoComprobante");
        }
        Label mensaje() { return (Label) loader.getNamespace().get("mensajeImpresion"); }
        void guardar() throws Exception {
            boolean pendiente = FxTestSupport.isBusy(controller);
            var metodo = BoletaInternaController.class.getDeclaredMethod("guardarWord");
            metodo.setAccessible(true);
            metodo.invoke(controller);
            if (!pendiente) FxTestSupport.await(controller);
        }
        public void close() { context.close(); }
    }
    private static void enFx(Accion accion) throws Exception {
        var task = new FutureTask<Void>(() -> { accion.run(); return null; });
        Platform.runLater(task);
        try { task.get(30, TimeUnit.SECONDS); }
        catch (ExecutionException e) {
            if (e.getCause() instanceof AssertionError error) throw error;
            throw e;
        }
    }
    interface Accion { void run() throws Exception; }
}
