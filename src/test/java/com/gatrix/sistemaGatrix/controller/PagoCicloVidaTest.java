package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.formularios.PagoFormController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.application.Platform;
import javafx.stage.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** JavaFX y FXML reales, fábrica Spring con scope anotado; servicios sintéticos, sin BD. */
class PagoCicloVidaTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @Test void aperturaAnteriorNoPuedeCambiarLosDatosDeLaOrdenVigente() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var primera = f.abrir(f.a);
            primera.stage.close();
            var segunda = f.abrir(f.b);
            primera.orden().setValue(f.b);
            primera.orden().setValue(f.a);
            assertSame(f.b, segunda.orden().getValue());
            assertEquals("Cliente B", segunda.texto("cliente").getText());
            assertEquals(String.format("S/ %.2f", f.b.getTotal()), segunda.texto("monto").getText());
        }});
    }

    @Test void unBotonDeUnaVentanaCerradaNoPuedeRegistrarNiCerrarLaNueva() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var primera = f.abrir(f.a);
            primera.stage.close();
            var segunda = f.abrir(f.b);
            segunda.metodo().setValue(f.efectivo);
            segunda.texto("nroOperacion").setText("OP-B");
            primera.boton("Registrar pago").fire(); FxTestSupport.awaitAll();
            verify(f.service, never()).registrarPago(any(), any(), any());
            assertTrue(segunda.stage.isShowing());
            assertEquals(0, f.callbacks.get());
        }});
    }

    @Test void cadaAperturaObtieneUnControladorDistintoDeSpring() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var primera = f.abrir(null);
            primera.stage.close();
            var segunda = f.abrir(null);
            assertNotSame(primera.controller, segunda.controller);
            assertTrue(f.context.isPrototype("pagoFormController"));
        }});
    }

    @Test void caracterizacionTresAperturasEmpiezanConCamposEditablesVacios() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            for (int i = 0; i < 3; i++) {
                var v = f.abrir(null);
                assertNull(v.orden().getValue());
                assertNull(v.metodo().getValue());
                assertEquals("", v.texto("nroOperacion").getText());
                assertEquals("", v.texto("cliente").getText());
                assertEquals("", v.texto("monto").getText());
                v.orden().setValue(i == 0 ? f.a : f.b);
                v.metodo().setValue(f.efectivo);
                v.texto("nroOperacion").setText("OP-" + i);
                v.stage.close();
            }
            verify(f.service, times(3)).listarOrdenesPendientesPago();
            verify(f.service, times(3)).listarMetodosPago();
            verify(f.service, never()).registrarPago(any(), any(), any());
        }});
    }

    @Test void caracterizacionSeleccionActualizaClienteYMontoYNullLosLimpia() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(f.a);
            assertEquals("Cliente A", v.texto("cliente").getText());
            v.orden().setValue(f.b);
            assertEquals("Cliente B", v.texto("cliente").getText());
            assertEquals(String.format("S/ %.2f", f.b.getTotal()), v.texto("monto").getText());
            v.orden().setValue(null);
            assertEquals("", v.texto("cliente").getText());
            assertEquals("", v.texto("monto").getText());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"orden", "metodo", "nroOperacion"})
    void cadaCampoEditableProtegeCancelarYRevertirElValorInicialPermiteCerrar(String campo) throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(null);
            switch (campo) {
                case "orden" -> v.orden().setValue(f.a);
                case "metodo" -> v.metodo().setValue(f.efectivo);
                case "nroOperacion" -> v.texto(campo).setText(" OP-001 ");
            }
            v.boton("Cancelar").fire(); FxTestSupport.awaitAll();
            assertTrue(v.stage.isShowing(), "No debe perder la edición si se elige seguir editando");
            verify(f.alerts).confirmar(eq(v.stage), eq("Descartar cambios"), anyString());
            switch (campo) {
                case "orden" -> { assertSame(f.a, v.orden().getValue()); v.orden().setValue(null); }
                case "metodo" -> { assertSame(f.efectivo, v.metodo().getValue()); v.metodo().setValue(null); }
                case "nroOperacion" -> { assertEquals(" OP-001 ", v.texto(campo).getText()); v.texto(campo).clear(); }
            }
            v.boton("Cancelar").fire(); FxTestSupport.awaitAll();
            assertFalse(v.stage.isShowing());
            verifyNoMoreInteractions(f.alerts);
            verify(f.service, never()).registrarPago(any(), any(), any());
        }});
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void cancelarOCierreExternoSinCambiosCierranSinPreguntar(boolean externo) throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(f.a);
            v.texto("cliente").setText("Datos derivados actualizados");
            v.texto("monto").setText("S/ 10.00");
            v.texto("nroOperacion").requestFocus();
            cerrar(v, externo);
            assertFalse(v.stage.isShowing());
            verifyNoInteractions(f.alerts);
            verify(f.service, never()).registrarPago(any(), any(), any());
        }});
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void descarteUsaUnaSolaConfirmacionYLiberaLaSesion(boolean externo) throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(f.a);
            v.texto("nroOperacion").setText("001");
            when(f.alerts.confirmar(eq(v.stage), eq("Descartar cambios"), anyString())).thenAnswer(inv -> {
                // Una petición reentrante durante el diálogo no debe abrir otra alerta.
                v.stage.fireEvent(new WindowEvent(v.stage, WindowEvent.WINDOW_CLOSE_REQUEST));
                return true;
            });
            cerrar(v, externo);
            assertFalse(v.stage.isShowing());
            verify(f.alerts, times(1)).confirmar(eq(v.stage), eq("Descartar cambios"), anyString());
            assertNull(Fixture.stageDe(v.controller));
            assertFalse(v.stage.getProperties().containsKey(com.gatrix.sistemaGatrix.util.dialog.DescarteFormulario.class));
            String clienteCerrado = v.texto("cliente").getText();
            v.orden().setValue(f.b);
            assertEquals(clienteCerrado, v.texto("cliente").getText(), "Listener retirado al ocultar");
            verify(f.service, never()).registrarPago(any(), any(), any());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"Sí", "No"})
    void confirmacionRealEsUnicaModalYPropiedadDePago(String respuesta) throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(f.a);
            assertSame(f.owner, v.stage.getOwner());
            assertEquals(Modality.WINDOW_MODAL, v.stage.getModality());
            assertEquals(StageStyle.TRANSPARENT, v.stage.getStyle());
            v.metodo().setValue(f.efectivo);
            when(f.alerts.confirmar(eq(v.stage), anyString(), anyString())).thenCallRealMethod();
            var fallo = new java.util.concurrent.atomic.AtomicReference<Throwable>();
            var respondido = new java.util.concurrent.atomic.AtomicBoolean();
            Platform.runLater(() -> {
                var dialogos = Window.getWindows().stream().filter(Stage.class::isInstance).map(Stage.class::cast)
                        .filter(s -> s.getScene().getRoot() instanceof DialogPane).toList();
                try {
                    assertEquals(1, dialogos.size());
                    var alerta = dialogos.getFirst();
                    assertSame(v.stage, alerta.getOwner());
                    assertEquals(Modality.WINDOW_MODAL, alerta.getModality());
                    var pane = (DialogPane) alerta.getScene().getRoot();
                    var tipo = pane.getButtonTypes().stream().filter(b -> respuesta.equals(b.getText())).findFirst().orElseThrow();
                    ((Button) pane.lookupButton(tipo)).fire(); FxTestSupport.awaitAll();
                    respondido.set(true);
                } catch (Throwable ex) { fallo.set(ex); }
                finally { dialogos.forEach(Stage::hide); }
            });
            v.boton("Cancelar").fire(); FxTestSupport.awaitAll();
            if (fallo.get() != null) throw new AssertionError(fallo.get());
            assertTrue(respondido.get());
            assertEquals(respuesta.equals("No"), v.stage.isShowing());
            verify(f.alerts).confirmar(eq(v.stage), eq("Descartar cambios"), anyString());
            verify(f.service, never()).registrarPago(any(), any(), any());
        }});
    }

    @Test void caracterizacionEscapeNoAbandonaPagoNiRegistra() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(f.a);
            v.texto("nroOperacion").setText("OP");
            javafx.event.Event.fireEvent(v.texto("nroOperacion"), new KeyEvent(KeyEvent.KEY_PRESSED,
                    "", "", KeyCode.ESCAPE, false, false, false, false));
            assertTrue(v.stage.isShowing());
            assertEquals("OP", v.texto("nroOperacion").getText());
            verifyNoInteractions(f.alerts);
            verify(f.service, never()).registrarPago(any(), any(), any());
        }});
    }

    @Test void tresGuardadosUsanLaOrdenActualSinRepetirCallbackNiDescarte() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            for (var seleccion : List.of(f.a, f.b, f.a)) {
                var v = f.abrir(null);
                v.orden().setValue(seleccion == f.a ? f.b : f.a);
                v.orden().setValue(seleccion);
                v.metodo().setValue(f.efectivo);
                v.texto("nroOperacion").setText(" OP-" + seleccion.getIdOrden() + " ");
                v.boton("Registrar pago").fire(); FxTestSupport.awaitAll();
                assertFalse(v.stage.isShowing());
                v.boton("Registrar pago").fire(); FxTestSupport.awaitAll(); // Evento tardío de la ventana ya cerrada.
            }
            verify(f.service, times(2)).registrarPago(f.a, f.efectivo, "OP-1");
            verify(f.service, times(1)).registrarPago(f.b, f.efectivo, "OP-2");
            assertEquals(3, f.callbacks.get());
            verifyNoInteractions(f.alerts);
        }});
    }

    @Test void guardadoReentranteNoRepiteLaOperacion() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(f.b);
            v.metodo().setValue(f.efectivo);
            var entradas = new AtomicInteger();
            when(f.service.registrarPago(any(), any(), any())).thenAnswer(inv -> {
                if (entradas.incrementAndGet() == 1) v.boton("Registrar pago").fire(); FxTestSupport.awaitAll();
                return Pago.builder().idPago(7).build();
            });
            v.boton("Registrar pago").fire(); FxTestSupport.awaitAll();
            verify(f.service).registrarPago(f.b, f.efectivo, "");
            assertEquals(1, f.callbacks.get());
            assertFalse(v.stage.isShowing());
        }});
    }

    @Test void tresCancelacionesLiberanStageCallbackYListenerSinAcumularAcciones() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            when(f.alerts.confirmar(any(), anyString(), anyString())).thenReturn(true);
            for (int i = 0; i < 3; i++) {
                var v = f.abrir(f.a);
                v.metodo().setValue(f.efectivo);
                v.texto("nroOperacion").setText("OP-" + i);
                // Reinstalar el mismo Stage no duplica los manejadores compartidos.
                v.controller.setDialogStage(v.stage);
                v.boton("Cancelar").fire(); FxTestSupport.awaitAll();
                assertNull(Fixture.stageDe(v.controller));
                var callback = PagoFormController.class.getDeclaredField("done");
                callback.setAccessible(true);
                assertNull(callback.get(v.controller));
                v.orden().setValue(f.b);
                assertEquals("Cliente A", v.texto("cliente").getText());
                v.boton("Registrar pago").fire(); FxTestSupport.awaitAll();
            }
            verify(f.alerts, times(3)).confirmar(any(), eq("Descartar cambios"), anyString());
            verify(f.service, never()).registrarPago(any(), any(), any());
            assertEquals(0, f.callbacks.get());
        }});
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void denegacionEnUiOEnServicioSeDelegaSinErrorTecnicoNiPerdidaDeDatos(boolean desdeServicio) throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(f.b);
            v.metodo().setValue(f.efectivo);
            v.texto("nroOperacion").setText("OP-B");
            var permiso = new com.gatrix.sistemaGatrix.security.AccesoDenegadoException("Permiso revocado");
            if (desdeServicio) doThrow(new RuntimeException(permiso)).when(f.service).registrarPago(any(), any(), any());
            else doThrow(permiso).when(f.acceso).verificarAccesoModulo(anyString());
            v.boton("Registrar pago").fire(); FxTestSupport.awaitAll();
            assertTrue(v.stage.isShowing());
            assertEquals("OP-B", v.texto("nroOperacion").getText());
            assertEquals("", v.error().getText());
            assertEquals(0, f.callbacks.get());
            verify(f.alerts).advertencia(eq(f.owner), eq("Acceso restringido"), eq("No tienes permisos para realizar esta operación."));
            verify(f.alerts, never()).error(any(), anyString(), anyString());
            if (!desdeServicio) verify(f.service, never()).registrarPago(any(), any(), any());
        }});
    }

    @Test void llamadaRealDeFinanzasAbrePagoYRefrescaUnaVezConFiltrosConservados() throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            f.context.registerBean(com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.class,
                    () -> new com.gatrix.sistemaGatrix.controller.modulos.FinanzasController(f.service, f.alerts, CLOCK, FxTestSupport.executor()));
            var loader = new javafx.fxml.FXMLLoader(getClass().getResource("/views/modulos/finanzas.fxml"));
            loader.setControllerFactory(f.context::getBean);
            javafx.scene.Parent root = loader.load(); FxTestSupport.await(loader.getController());
            f.owner.setScene(new Scene(root, 960, 620));
            ((ComboBox<com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.Periodo>) loader.getNamespace().get("periodo"))
                    .setValue(com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.Periodo.HOY);
            ((ComboBox<String>) loader.getNamespace().get("estadoFiltro")).setValue("Confirmado");
            ((ComboBox<String>) loader.getNamespace().get("metodoFiltro")).setValue("Efectivo");
            ((Button) root.lookup(".fin-action-primary")).fire(); FxTestSupport.awaitAll();
            Stage dialogo = Window.getWindows().stream().filter(w -> w instanceof Stage s && s.getOwner() == f.owner)
                    .map(Stage.class::cast).findFirst().orElseThrow();
            ((ComboBox<OrdenAtencion>) dialogo.getScene().lookup("#orden")).setValue(f.b);
            ((ComboBox<MetodoPago>) dialogo.getScene().lookup("#metodo")).setValue(f.efectivo);
            ((TextField) dialogo.getScene().lookup("#nroOperacion")).setText("OP-B");
            Pago pago = Pago.builder().idPago(7).ordenAtencion(f.b).metodoPago(f.efectivo)
                    .estadoPago(EstadoPago.CONFIRMADO).monto(f.b.getTotal()).fechaHora(HOY.atTime(12, 0)).build();
            when(f.service.listarPagos()).thenReturn(List.of(pago));
            clearInvocations(f.service);
            ((Button) dialogo.getScene().lookup(".primary-btn")).fire(); FxTestSupport.awaitAll();
            verify(f.service).registrarPago(f.b, f.efectivo, "OP-B");
            verify(f.service).listarPagos();
            verify(f.service).listarMetodosPago();
            verifyNoMoreInteractions(f.service);
            assertFalse(dialogo.isShowing());
            assertEquals(List.of(pago), ((TableView<Pago>) loader.getNamespace().get("tabla")).getItems());
            assertEquals("Efectivo", ((ComboBox<?>) loader.getNamespace().get("metodoFiltro")).getValue());
            assertEquals("Confirmado", ((ComboBox<?>) loader.getNamespace().get("estadoFiltro")).getValue());
            verifyNoInteractions(f.alerts);
        }});
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void rechazoPermiteCorregirYResultadoInciertoBloqueaReenvioSinContaminarReapertura(boolean tecnico) throws Exception {
        fx(() -> { try (var f = new Fixture()) {
            var v = f.abrir(f.a);
            v.metodo().setValue(f.efectivo);
            v.texto("nroOperacion").setText(" OP-A ");
            RuntimeException fallo = tecnico ? new RuntimeException("Fallo sintético")
                    : new IllegalArgumentException("Operación inválida");
            when(f.service.registrarPago(any(), any(), any())).thenThrow(fallo);
            v.boton("Registrar pago").fire(); FxTestSupport.awaitAll();
            assertTrue(v.stage.isShowing());
            assertSame(f.a, v.orden().getValue());
            assertSame(f.efectivo, v.metodo().getValue());
            assertEquals(" OP-A ", v.texto("nroOperacion").getText());
            assertEquals(tecnico ? com.gatrix.sistemaGatrix.util.dialog.GuardadoFormulario.resultadoNoConfirmado("el registro del pago")
                    : "Operación inválida", v.error().getText());
            v.boton("Cancelar").fire(); FxTestSupport.awaitAll();
            assertTrue(v.stage.isShowing());
            assertFalse(v.error().getText().isEmpty());
            assertEquals(0, f.callbacks.get());
            doReturn(Pago.builder().idPago(7).build()).when(f.service).registrarPago(any(), any(), any());
            v.orden().setValue(f.b);
            v.texto("nroOperacion").setText("OP-B");
            v.boton("Registrar pago").fire(); FxTestSupport.awaitAll();
            if (tecnico) {
                verify(f.service, never()).registrarPago(f.b, f.efectivo, "OP-B");
                verify(f.service, times(1)).registrarPago(any(), any(), any());
                assertTrue(v.boton("Registrar pago").isDisabled());
                assertTrue(v.stage.isShowing()); assertEquals(0, f.callbacks.get());
                v.stage.hide();
            } else {
                verify(f.service).registrarPago(f.b, f.efectivo, "OP-B");
                assertFalse(v.stage.isShowing()); assertEquals(1, f.callbacks.get());
            }
            var siguiente = f.abrir(f.b);
            assertNull(siguiente.metodo().getValue());
            assertEquals("", siguiente.texto("nroOperacion").getText());
            assertEquals("", siguiente.error().getText());
        }});
    }

    private static void cerrar(Vista v, boolean externo) {
        if (externo) v.stage.fireEvent(new WindowEvent(v.stage, WindowEvent.WINDOW_CLOSE_REQUEST));
        else v.boton("Cancelar").fire(); FxTestSupport.awaitAll();
    }

    static class Fixture implements AutoCloseable {
        final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        final PagoService service = mock(PagoService.class);
        final AccesoService acceso = mock(AccesoService.class);
        final AlertManager alerts = mock(AlertManager.class);
        final Stage owner = new Stage();
        final AtomicInteger callbacks = new AtomicInteger();
        final OrdenAtencion a = orden(1, "A", "10.00");
        final OrdenAtencion b = orden(2, "B", "27.50");
        final MetodoPago efectivo = MetodoPago.builder().idMetodo(1).nombre("Efectivo").build();

        Fixture() {
            when(service.listarOrdenesPendientesPago()).thenReturn(List.of(a, b));
            when(service.listarMetodosPago()).thenReturn(List.of(efectivo));
            context.registerBean(PagoService.class, () -> service);
            context.registerBean(AccesoService.class, () -> acceso);
            context.registerBean(AlertManager.class, () -> alerts);
            context.registerBean(com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi.class,
                    () -> new com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi(
                            mock(com.gatrix.sistemaGatrix.security.SesionManager.class), alerts));
            context.register(PagoFormController.class);
            FxTestSupport.register(context); context.refresh();
            Navigator.setApplicationContext(context);
            DialogManager.setApplicationContext(context);
            owner.setScene(new Scene(new StackPane(), 960, 620));
            Navigator.init(owner);
            owner.show();
        }

        Vista abrir(OrdenAtencion inicial) {
            Stage[] ventana = new Stage[1];
            PagoFormController controller = DialogManager.show("/views/formularios/pago-form.fxml", c -> {
                c.configure(callbacks::incrementAndGet);
                Stage s = stageDe(c);
                ventana[0] = s;
                // setDialogStage/configure preceden WINDOW_SHOWN: orden inicial no es edición.
                ((ComboBox<OrdenAtencion>) s.getScene().lookup("#orden")).setValue(inicial);
            });
            assertNotNull(controller);
            return new Vista(controller, ventana[0]);
        }

        static Stage stageDe(PagoFormController controller) {
            // El Stage todavía no mostrado no está en Window.getWindows(). Se observa el
            // asignado por DialogManager, sin pedir otro bean prototype al contexto.
            try {
                var campo = PagoFormController.class.getDeclaredField("stage");
                campo.setAccessible(true);
                return (Stage) campo.get(controller);
            } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        }

        @Override public void close() {
            for (Window w : List.copyOf(Window.getWindows())) if (w instanceof Stage s && s.getOwner() == owner) s.close();
            owner.hide();
            DialogManager.setApplicationContext(null);
            Navigator.setApplicationContext(null);
            context.close();
        }

        static OrdenAtencion orden(int id, String letra, String total) {
            return OrdenAtencion.builder().idOrden(id).estado(EstadoOrden.FINALIZADA)
                    .cliente(Cliente.builder().nombreRazon("Cliente " + letra).build())
                    .vehiculo(Vehiculo.builder().placa("TEST-" + letra).build())
                    .total(new BigDecimal(total)).build();
        }
    }

    record Vista(PagoFormController controller, Stage stage) {
        ComboBox<OrdenAtencion> orden() { return (ComboBox<OrdenAtencion>) stage.getScene().lookup("#orden"); }
        ComboBox<MetodoPago> metodo() { return (ComboBox<MetodoPago>) stage.getScene().lookup("#metodo"); }
        TextField texto(String id) { return (TextField) stage.getScene().lookup("#" + id); }
        Label error() { return (Label) stage.getScene().lookup("#error"); }
        Button boton(String texto) {
            return stage.getScene().getRoot().lookupAll(".button").stream().filter(Button.class::isInstance)
                    .map(Button.class::cast).filter(b -> texto.equals(b.getText())).findFirst().orElseThrow();
        }
    }
}
